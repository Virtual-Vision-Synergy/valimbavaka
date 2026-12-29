# Scénario de test — SYS-20 · Sauvegarde surveillée et mise à jour plus sûre

Statut : tests automatiques passés en CI le 29/12/2026 (PR #386) · Vérifié à la main le 29/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Un dossier avec une sauvegarde de l'avant-veille ; un faux Docker pour les cas de mise à jour.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Sauvegarde de 24 h pile | — | pas d'alerte | `BackupStatusServiceImplTest.getStatus_exactlyOneDayOld_isNotLateYet` | ✅ | — |
| 1b | Sauvegarde de 24 h et 1 s | — | alerte | `BackupStatusServiceImplTest.getStatus_moreThanOneDayOld_isLate` | ✅ | ✅ main |
| 2 | Dossier absent ou fichiers incomplets | — | alerte | `BackupStatusServiceImplTest.getStatus_missingFolder_isLate`, `…getStatus_onlyUnfinishedOrDeploymentFiles_isLate` | ✅ | — |
| 3 | Deuxième copie arrêtée | 3 jours | alerte de la copie seule | `BackupStatusServiceImplTest.getStatus_secondCopyStopped_warnsAboutTheCopyOnly` | ✅ | ✅ main |
| 4 | Droits | sans jeton, vendeuse | 401, 403 | `BackupStatusIT.getStatus_noToken_returns401`, `…getStatus_seller_returns403` | ✅ | ✅ main |
| 5 | Cloche | deux retards | deux messages avec leur date | `notification-sources.spec.ts` « dit la date de la dernière sauvegarde, à revoir chaque jour » | ✅ | ✅ main |
| 6 | Port déjà pris | Docker refuse | retour à la version précédente | — | — | ✅ main |
| 7 | Serveur en panne | réponse « unhealthy » | retour à la version précédente | — | — | ✅ main |
| 8 | Téléchargement coupé | 2 essais | rien n'a changé | — | — | ✅ main |
| 9 | Ménage | 24 fichiers dont 21 d'avant déploiement | 15 gardés, les autres noms intacts | — | — | ✅ main |

## Résultat de l'exécution

- 29/12/2026, à la main : script de déploiement joué avec un faux Docker, script de sauvegarde joué avec un faux `pg_dump`,
  fichiers Docker validés pour staging et prod. **Pas encore joué sur le poste de la boutique** : à vérifier à la mise à jour.
- Tests automatiques : passés en CI le 29/12/2026 (PR #386).

## Anomalies

- Aucune.
