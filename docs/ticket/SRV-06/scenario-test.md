# Scénario de test — SRV-06 · Sauvegardes gardées dans le temps et ouverture plus rapide

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Migration `2026_12_24-80-changelog.sql`. Pour l'ouverture : 100 articles en stock à l'entrepôt, journée non ouverte.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main (voir « Résultat »).

## Sauvegardes

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Rotation | 400 jours simulés, puis 30 h toutes les 30 min | 48 `auto-`, 30 `jour-`, 12 `mois-` ; la dernière copie est présente | script du conteneur, horloge simulée | — | ✅ main |
| 1b | Restauration | copie `jour-` dans une base neuve | mêmes mouvements, somme du stock, journal, articles, migrations, index et déclencheurs ; l'application démarre dessus | — | — | ✅ main |
| 1c | Avant un déploiement du staging | sans `BACKUP_DIR` | `avant-v9.9.8-….sql.gz` dans `~/valimbavaka/backups/staging`, puis déploiement | `deploy.sh`, Docker simulé | — | ✅ main |
| 1d | Export coupé avant un déploiement | sortie tronquée, code 0 | déploiement annulé, aucun fichier gardé | `deploy.sh`, Docker simulé | — | ✅ main |
| 1e | Prod sans `BACKUP_DIR` | variable absente | déploiement refusé avec un message | `deploy.sh`, `docker compose config` | — | ✅ main |
| 2 | Sauvegarde ratée | export tronqué (code 0), en échec, vide | `ECHEC`, dossier inchangé | script du conteneur | — | ✅ main |
| 2b | Fichiers étrangers | `avant-…`, `notes.txt`, `auto-perso.sql.gz`, `jour-20200101-copie.sql.gz` | jamais supprimés | script du conteneur | — | ✅ main |
| 2c | Horloge déréglée | une copie datée 2099, puis retour à la vraie date | les 48 vraies copies restent | script du conteneur | — | ✅ main |
| 2d | `BACKUP_KEEP` incorrect | vide, `0`, `abc`, `-3` | 48 | script du conteneur | — | ✅ main |
| 3 | Santé | dossier vide ; copie récente ; copie de 3 h | malade ; saine ; malade | commande du healthcheck | — | ✅ main |
| 4 | Deuxième dossier | renseigné ; absent ; variable vide | copies du jour et du mois ; `ECHEC` signalé et sauvegarde gardée ; rien | script du conteneur | — | ✅ main |
| 6 | Journaux | staging, prod, QA | `max-size` et `max-file` sur chaque service | `docker compose config` | — | ✅ main |

## Ouverture et mouvements groupés

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 7 | Ouverture | 100 articles vers 2 destinations | 3 121 → 1 036 requêtes ; stock total inchangé | `BusinessDayServiceImplTest.openDay_twoDestinations_recordsOneMorningTransferPerDestinationFromTheWarehouse` | ☐ | ✅ main |
| 7b | Transfert | 100 lignes | 1 606 → 513 requêtes | `StockMovementServiceImplTest.recordAll_twoLegs_savesBothInOrderAndTracesThemInOneCall` | ☐ | ✅ main |
| 7c | Même article deux fois | stock 5 : −3 puis −2 ; −3 puis −3 | accepté ; 409 « 2 disponible » | `StockMovementPolicyTest.check_sameArticleTwice_theSecondMovementSeesWhatTheFirstLeft` | ☐ | ✅ main |
| 7d | Article inconnu | un connu, un inconnu | 404 qui nomme l'inconnu | `StockMovementPolicyTest.check_unknownArticle_throwsNotFound`, `TransferPolicyTest.check_unknownArticle_throwsNotFoundNamingIt` | ☐ | — |
| 7e | Auteur du journal | 2 lignes | un seul chargement du compte, une ligne de journal par mouvement | `JournalServiceImplTest.recordAll_severalSubjects_readsTheAuthorOnceAndKeepsOneLineEach` | ☐ | ✅ main |
| 7f | Rien à mouvoir | liste vide | aucune lecture, aucune trace | `StockMovementServiceImplTest.recordAll_nothingToMove_readsAndTracesNothing`, `StockMovementPolicyTest.lock_nothing_asksNoLock` | ☐ | — |
| 8 | Ouverture et transferts en même temps | 3 destinations, transferts de 2 articles | tout en 201, stock total inchangé, aucun interblocage | `DayOpeningConcurrencyIT.openDay_severalDestinationsDuringCrossedTransfers_neverFailsAndKeepsTheStock` | ☐ | ✅ main |
| 8b | Ordre des verrous | mouvements croisés | un verrou par article et emplacement, triés, avant toute lecture | `StockMovementPolicyTest.check_crossedMovements_locksEveryArticleAndLocationOnceInSortedOrder`, `TransferServiceImplTest.recordAll_twoTransfers_locksAllTheirStockBeforeMovingAny`, `TransferLedgerTest.lock_twoTransfers_asksBothEndsOfEveryLineAtOnce`, `StockMovementRepositoryIT.lockInOrder_severalKeys_takesOneLockEachUntilTheEndOfTheTransaction` | ☐ | — |

## Cloche, livraisons, clôture

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 9 | État de la journée | journée ouverte | mêmes valeurs que `/days/opening`, 8 → 3 requêtes | `DayStatusIT.getStatus_openedToday_returnsItWithoutTheGrid`, `BusinessDayServiceImplTest.getStatus_previousDayForgotten_tellsBothStatusesWithoutTheGrid` | ☐ | ✅ main |
| 9b | Aucune journée | base neuve | statuts `null`, 200 | `DayStatusIT.getStatus_noDayYet_returnsNullStatuses`, `BusinessDayServiceImplTest.getStatus_firstDayNotOpened_hasNoStatusAtAll` | ☐ | — |
| 9c | Droits | sans jeton ; livreur ; vendeuse | 401 ; 403 ; 200 | `DayStatusIT.getStatus_noToken_returns401`, `DayStatusIT.getStatus_driver_returns403` | ☐ | ✅ main |
| 9d | Cloche | veille non clôturée ; clôture à faire | mêmes notifications qu'avant | `notification-sources.spec.ts`, `notification-service.spec.ts` | ☐ | — |
| 9e | Liste des livraisons | 20 commandes | 24 → 5 requêtes | — (à la main) | — | ✅ main |
| 9f | Index des mouvements | base migrée, puis retour arrière | index créé, puis supprimé | — (à la main) | — | ✅ main |

## Recette manuelle

| # | Étape | Attendu | Statut |
|---|---|---|---|
| R1 | Après le déploiement en staging : `ls -lh ~/valimbavaka/backups/staging` | un `avant-…`, un `auto-…`, un `jour-…`, un `mois-…` non vides | 🧪 |
| R2 | `docker ps` 10 minutes après | `backup` est `(healthy)` | 🧪 |
| R3 | Deuxième dossier sur le Drive | le fichier du jour est visible sur drive.google.com | 🧪 |
| R4 | Tâche Windows : redémarrer sans ouvrir de session (`deploy/README.md`) | application joignable depuis un téléphone | 🧪 |
| R5 | Ouvrir la journée le matin | réponse en 1 à 2 secondes, stock juste | 🧪 |

## Résultat de l'exécution

- 24/12/2026, à la main : PostgreSQL 16 et application jetables ; script extrait de `docker-compose.backup.yml` et
  exécuté avec BusyBox (le shell de l'image Alpine). Pas de moteur Docker disponible : le conteneur lui-même n'a pas
  tourné, la configuration a été validée par `docker compose config`.
- Ouverture de 100 articles vers 2 destinations : 8,95 s avant, 1,74 s après, sur une machine chargée (indicatif).
- 6 ouvertures vers 3 destinations pendant des transferts : avant, 6 refus 409 et 7 interblocages ; après, 0 et 0.
- Tests automatiques : compilés, **non exécutés** ; à lancer en CI.
- 5 étapes 🧪 restantes.
