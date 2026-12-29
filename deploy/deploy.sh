#!/usr/bin/env bash
# Deploie une version sur l'EliteBook : bash deploy/deploy.sh <staging|prod> <vX.Y.Z>
#
# 1. sauvegarde de la base avant toute chose (staging compris : la boutique y saisit ses donnees) ;
# 2. tire les images de la version et relance la stack ;
# 3. attend que le backend reponde "UP" sur /actuator/health ;
# 4. si ce n'est pas le cas : revient automatiquement a la version precedente et echoue ;
# 5. sinon : memorise la version deployee, supprime les vieilles images (10 gardees) et les vieilles
#    sauvegardes d'avant deploiement (15 gardees).
#
# ATTENTION : revenir a une image precedente NE restaure PAS la base. Les changesets Liquibase
# deja appliques restent. D'ou la regle du projet : changesets uniquement additifs (on ajoute
# des tables/colonnes, on n'en supprime ni n'en renomme jamais dans la meme release).
# Pour restaurer les donnees elles-memes : voir deploy/README.md, "Restaurer une sauvegarde".

set -euo pipefail

ENVIRONMENT="${1:?Usage: deploy.sh <staging|prod> <vX.Y.Z>}"
TAG="${2:?Usage: deploy.sh <staging|prod> <vX.Y.Z>}"
export TAG  # docker compose l'utilise pour choisir les images (${TAG} dans docker-compose.yml)

case "$ENVIRONMENT" in staging|prod) ;; *) echo "Environnement inconnu : $ENVIRONMENT" >&2; exit 1;; esac

DEPLOY_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
VVS_HOME="${VVS_HOME:-$HOME/valimbavaka}"
ENV_FILE="$VVS_HOME/.env.$ENVIRONMENT"
STATE_DIR="$VVS_HOME/state"
STATE_FILE="$STATE_DIR/$ENVIRONMENT.tag"
HEALTH_TIMEOUT="${HEALTH_TIMEOUT:-240}"
KEEP_IMAGES="${KEEP_IMAGES:-10}"
KEEP_BACKUPS="${KEEP_BACKUPS:-15}"
PULL_ATTEMPTS="${PULL_ATTEMPTS:-5}"
PULL_PAUSE="${PULL_PAUSE:-15}"

log() { printf '[%s] %s\n' "$(date '+%H:%M:%S')" "$*"; }

[ -f "$ENV_FILE" ] || { echo "Fichier introuvable : $ENV_FILE (modele : deploy/env.example)" >&2; exit 1; }
mkdir -p "$STATE_DIR"

compose() {
  docker compose -p "valimbavaka-$ENVIRONMENT" --env-file "$ENV_FILE" \
    -f "$DEPLOY_DIR/docker-compose.yml" -f "$DEPLOY_DIR/docker-compose.$ENVIRONMENT.yml" "$@"
}

# Charge DB_USERNAME / DB_NAME / BACKUP_DIR depuis le fichier d'environnement.
env_value() { grep -E "^$1=" "$ENV_FILE" | tail -n 1 | cut -d= -f2- || true; }

# Meme dossier par defaut que docker-compose.staging.yml ; en prod, la variable est obligatoire.
backup_dir_path() {
  local backup_dir
  backup_dir="$(env_value BACKUP_DIR)"
  if [ -z "$backup_dir" ] && [ "$ENVIRONMENT" = "staging" ]; then
    backup_dir="$HOME/valimbavaka/backups/staging"
  fi
  printf '%s' "$backup_dir"
}

backup_before_deploy() {
  local backup_dir db_user db_name db_container file
  backup_dir="$(backup_dir_path)"
  db_user="$(env_value DB_USERNAME)"
  db_name="$(env_value DB_NAME)"
  [ -n "$backup_dir" ] || { echo "BACKUP_DIR manquant dans $ENV_FILE" >&2; exit 1; }
  mkdir -p "$backup_dir"

  db_container="$(TAG="${PREVIOUS_TAG:-$TAG}" compose ps -q db 2>/dev/null || true)"
  if [ -z "$db_container" ] && [ -n "$PREVIOUS_TAG" ]; then
    echo "La base de $ENVIRONMENT ne tourne pas alors que $PREVIOUS_TAG est deployee : sauvegarde impossible," \
      "deploiement annule. Relancer la base puis recommencer (deploy/README.md)." >&2
    exit 1
  fi
  if [ -z "$db_container" ]; then
    log "Pas de base en cours d'execution (premier deploiement) : pas de sauvegarde prealable."
    return
  fi

  file="$backup_dir/avant-$TAG-$(date +%Y%m%d-%H%M%S).sql.gz"
  log "Sauvegarde de la base avant deploiement -> $file"
  if ! docker exec "$db_container" pg_dump -U "$db_user" -d "$db_name" --no-owner | gzip > "$file.tmp"; then
    rm -f "$file.tmp"
    echo "La sauvegarde a echoue : deploiement annule, rien n'a ete modifie." >&2
    exit 1
  fi
  if ! gunzip -c "$file.tmp" | tail -n 20 | grep 'PostgreSQL database dump complete' >/dev/null; then
    rm -f "$file.tmp"
    echo "La sauvegarde est incomplete : deploiement annule, rien n'a ete modifie." >&2
    exit 1
  fi
  mv "$file.tmp" "$file"
}

# Garde les KEEP_BACKUPS dernieres sauvegardes d'avant deploiement. Seuls les noms ecrits par ce script sont
# concernes : "avant-restauration-..." et tout autre fichier du dossier ne sont jamais supprimes.
prune_deploy_backups() {
  local backup_dir old
  backup_dir="$(backup_dir_path)"
  [ -d "$backup_dir" ] || return 0
  while read -r old; do
    rm -f -- "$backup_dir/$old"
  done < <(find "$backup_dir" -maxdepth 1 -type f -printf '%f\n' \
    | grep -E '^avant-v[0-9]+(\.[0-9]+)*-[0-9]{8}-[0-9]{6}\.sql\.gz$' \
    | sed -E 's/^(.*)-([0-9]{8}-[0-9]{6})(\.sql\.gz)$/\2 &/' | sort -r \
    | tail -n +"$((KEEP_BACKUPS + 1))" | cut -d' ' -f2-)
}

wait_healthy() {
  local container status elapsed=0
  container="$(compose ps -q core)"
  [ -n "$container" ] || return 1
  while [ "$elapsed" -lt "$HEALTH_TIMEOUT" ]; do
    status="$(docker inspect -f '{{.State.Health.Status}}' "$container" 2>/dev/null || echo absent)"
    case "$status" in
      healthy) return 0 ;;
      unhealthy) return 1 ;;
    esac
    sleep 5
    elapsed=$((elapsed + 5))
  done
  return 1
}

# Une connexion coupee pendant le telechargement ne fait pas echouer la mise a jour : on reprend.
# L'ancienne version tourne toujours a ce moment-la, et les couches deja recues sont gardees.
pull_images() {
  local tag="$1" attempt
  shift
  for attempt in $(seq 1 "$PULL_ATTEMPTS"); do
    if TAG="$tag" compose pull "$@"; then
      return 0
    fi
    log "Telechargement interrompu (essai $attempt sur $PULL_ATTEMPTS)."
    [ "$attempt" -eq "$PULL_ATTEMPTS" ] || sleep "$PULL_PAUSE"
  done
  echo "Images non telechargees : l'application n'a pas ete modifiee. Verifier Internet et docker login ghcr.io." >&2
  return 1
}

# Les images de release sont immuables (vX.Y.Z) : si elles sont deja sur le poste, on ne les
# retelecharge pas. Un retour arriere vers une version locale marche donc meme sans internet.
fetch_version() {
  local app missing=()
  for app in core ui; do
    if ! docker image inspect "ghcr.io/virtual-vision-synergy/valimbavaka-$app:$1" >/dev/null 2>&1; then
      missing+=("$app")
    fi
  done
  if [ "${#missing[@]}" -gt 0 ]; then
    log "Telechargement des images ${missing[*]} ($1)..."
    pull_images "$1" "${missing[@]}"
  else
    log "Images $1 deja presentes sur le poste : pas de telechargement."
  fi
}

# Demarre une version et attend sa reponse. Un demarrage refuse tout de suite par Docker (port deja pris,
# dossier introuvable...) compte comme un echec, et non comme la fin du script : le retour arriere suit.
start_version() {
  if ! TAG="$1" compose up -d --remove-orphans; then
    log "Docker n'a pas pu demarrer $1."
    return 1
  fi
  log "Attente du health check du backend (max ${HEALTH_TIMEOUT}s)..."
  wait_healthy
}

prune_images() {
  local app
  for app in core ui; do
    docker images "ghcr.io/virtual-vision-synergy/valimbavaka-$app" --format '{{.Repository}}:{{.Tag}}' \
      | tail -n +"$((KEEP_IMAGES + 1))" | xargs -r docker rmi >/dev/null 2>&1 || true
  done
  docker image prune -f >/dev/null 2>&1 || true
}

# N'arrete pas le deploiement : la sauvegarde prealable suffit a le couvrir.
warn_if_backup_unhealthy() {
  local health
  health="$(docker inspect -f '{{.State.Health.Status}}' "valimbavaka-$ENVIRONMENT-backup-1" 2>/dev/null || true)"
  if [ "$health" = "unhealthy" ]; then
    log "ATTENTION : aucune sauvegarde automatique depuis 2 h (docker logs valimbavaka-$ENVIRONMENT-backup-1)."
  fi
}

PREVIOUS_TAG="$(cat "$STATE_FILE" 2>/dev/null || true)"
log "Deploiement $ENVIRONMENT : ${PREVIOUS_TAG:-aucune version} -> $TAG"

warn_if_backup_unhealthy
backup_before_deploy

# Echec du telechargement : le script s'arrete ici, la version en place continue de tourner.
fetch_version "$TAG"

if start_version "$TAG"; then
  echo "$TAG" > "$STATE_FILE"
  prune_images
  prune_deploy_backups || true
  log "OK : $ENVIRONMENT tourne en $TAG."
  exit 0
fi

log "ECHEC : le backend $TAG ne repond pas. Derniers logs :"
TAG="$TAG" compose logs --tail 80 core || true

if [ -n "$PREVIOUS_TAG" ] && [ "$PREVIOUS_TAG" != "$TAG" ]; then
  log "Retour automatique a $PREVIOUS_TAG..."
  if fetch_version "$PREVIOUS_TAG" && start_version "$PREVIOUS_TAG"; then
    log "Retour arriere reussi : $ENVIRONMENT tourne de nouveau en $PREVIOUS_TAG."
  else
    log "Le retour arriere ne repond pas non plus : intervention manuelle necessaire."
  fi
else
  log "Aucune version precedente connue : pas de retour arriere possible."
fi
exit 1
