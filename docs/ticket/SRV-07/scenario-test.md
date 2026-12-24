# Scénario de test — SRV-07 · Une coupure Internet ne fait plus échouer une mise à jour

Statut : vérifié à la main le 24/12/2026, Docker simulé · [description](description.md) · [guide](guide.md)

## Pré-requis

- `deploy/deploy.sh` lancé avec une commande `docker` simulée qui coupe les N premiers téléchargements.
- ✅ main = passé à la main. Aucun test automatique : le script n'a pas de suite de tests.

## Cas

| # | Cas | Exemple | Résultat attendu | Main |
|---|---|---|---|---|
| 1 | Sans coupure | 0 coupure | 1 téléchargement, version v1.7.0 | ✅ main |
| 1b | Coupures passagères | 2 coupures | 3 téléchargements, un seul redémarrage, version v1.7.0 | ✅ main |
| 2 | Coupure totale | 9 coupures | 5 essais, aucun redémarrage, version v1.6.0 gardée, code 1 | ✅ main |
| 3 | Connexion lente | plus de 20 minutes | le déploiement va au bout | ☐ |

## Recette manuelle

| # | Étape | Attendu | Statut |
|---|---|---|---|
| R1 | Prochaine version sur l'EliteBook, Wi-Fi coupé 20 secondes pendant le téléchargement | « Telechargement interrompu », puis « OK » | 🧪 |

## Résultat de l'exécution

- 24/12/2026 : cas 1, 1b et 2 passés avec Docker simulé. Pas encore essayé sur l'EliteBook.

## Anomalies

- Aucune.
