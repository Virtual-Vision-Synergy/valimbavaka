# Guide d'intégration — SRV-07 · Une coupure Internet ne fait plus échouer une mise à jour

Statut : écrit le 24/12/2026 · [description](description.md) · [scénario](scenario-test.md)

## Contrat exposé

| Réglage | Défaut | Rôle |
|---|---|---|
| `PULL_ATTEMPTS` | 5 | nombre d'essais de téléchargement |
| `PULL_PAUSE` | 15 | secondes entre deux essais |

- `pull_images` dans `deploy/deploy.sh`, appelée par `up_version`, donc aussi par le retour arrière.

## Points d'attention

- Le téléchargement a lieu avant tout redémarrage : tant qu'il n'est pas fini, l'ancienne version tourne.
- La limite de 45 minutes est dans `.github/workflows/deploy.yml` ; elle compte à partir du moment où l'EliteBook répond.
