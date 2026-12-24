# Guide d'intégration — SRV-06 · Sauvegardes gardées dans le temps et ouverture plus rapide

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## En bref

Les mouvements groupés se lisent en une fois ; les verrous de stock se prennent ensemble et triés. Le staging et la prod
partagent la même sauvegarde, décrite dans [deploy/README.md](../../../deploy/README.md).

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| `GET /api/v1/days/status` | `BusinessDayController` | `days.open` ; `DayStatusRDto`, statuts `null` si la journée n'existe pas |
| `StockMovementService.recordAll` | `feature/stock/service` | inchangé à l'appel ; une lecture par type de donnée, quel que soit le nombre de lignes |
| `StockMovementService.lock` | `feature/stock/service` | verrouille des couples article et emplacement (`StockPlace`) jusqu'à la fin de la transaction |
| `TransferService.recordAll` | `feature/transfer/service` | plusieurs transferts dans une transaction, verrous pris d'abord |
| `JournalService.recordAll` | `feature/journal/service` | une ligne par sujet, auteur lu une fois |

- Données : index `ix_stock_movements_occurred_at`, migration `2026_12_24-80`.
- Déploiement : `docker-compose.backup.yml` est repris par `extends` dans les fichiers staging et prod ; variables
  `BACKUP_DIR`, `BACKUP_SECOND_DIR`, `BACKUP_KEEP`, `BACKUP_INTERVAL_SECONDS`.

## Points d'attention

- **Plusieurs `recordAll` dans une même transaction** : appeler `StockMovementService.lock` avec tous les couples avant le
  premier. Sinon deux opérations croisées peuvent se bloquer, et l'une reçoit un 409.
- **Boucle de `record`** : la remplacer par un seul `recordAll`.
- **Premier déploiement** : les conteneurs `db`, `core` et `ui` sont recréés à cause de la limite des journaux ; le volume
  `db-data` n'est pas touché.
- **Staging** : si la base est arrêtée alors qu'une version est déployée, `deploy.sh` refuse désormais de continuer.
- **Retour à une version antérieure à ce ticket** : l'ancien dossier `deploy/` n'a pas de sauvegarde pour le staging. Les
  fichiers existants restent ; les copies reprennent à la version suivante.
- **Script de sauvegarde** : dans le fichier compose, `$` s'écrit `$$`. Il doit rester compatible BusyBox.
- **Démarrage avec Windows** : étapes non encore essayées sur le portable.
