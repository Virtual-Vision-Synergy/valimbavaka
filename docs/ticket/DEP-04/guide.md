# Guide d'intégration — DEP-04 · Préparer un décaissement à la clôture

Statut : écrit le 26/12/2026, tests automatiques verts en CI (PR #337) · [description](description.md) · [scénario](scenario-test.md)

## API

- `POST /api/v1/days/closing/cash/preparations?date` : `{count: {locationId, counted, note}, amount}`. Enregistre le
  comptage et prépare, tout ou rien. 409 si la journée est fermée ou si la caisse a déjà une préparation, 422 au-dessus
  du compté.
- `POST /api/v1/days/closing/cash/preparations/{locationId}/cancellation?date` : avant le verrouillage.
- `POST /api/v1/withdrawals/{id}/confirmation` : `{received, beneficiary}`, même si la journée est fermée.
- `POST /api/v1/withdrawals/{id}/cancellation` : un décaissement encore préparé s'annule aussi après le verrouillage ;
  `returnedOn` dit quelle caisse reprend l'argent. 409 si la journée du jour n'est pas ouverte.
- `GET /api/v1/days/closing/cash` : `prepared`, `preparation` et `returned` en plus. `PUT` n'a plus `floatLeft`.
- `GET /api/v1/withdrawals/summary` : `total` est l'argent reçu ; `pendingCount` et `pendingTotal`, ce qui attend.
- Permissions : `withdrawals.prepare` (administrateur, vendeuse), `withdrawals.confirm` (administrateur).

## Base

Migration `2026_12_26-98-changelog.sql` : colonnes et contraintes de `withdrawals`, `day_closing_cash.prepared_amount`,
`closing_gaps.withdrawal_id`, permissions. Les décaissements existants deviennent « Effectué », reçus en entier.

## Où regarder

- Serveur : `WithdrawalPreparationServiceImpl`, `DayClosingPreparationServiceImpl`, `DayClosingCash.count`,
  `ClosingCashReader.totals`. Le port `HandOverGapRecorder` est implémenté par `ClosingHandOverGaps`.
- Écran : `closing-cash-card`, `closing-preparation-form`, `pending-withdrawals`, `withdrawal-confirm-dialog`.

## Points d'attention

- L'argent préparé est compté le soir avec le reste : il n'est pas retiré des espèces attendues, seulement du fond du
  lendemain. Ainsi un manque reste visible.
- Une journée fermée avant cette version garde « À remettre au chef », puis « Pas encore remis hier » le lendemain.
- Confirmer ne change aucune caisse. Un montant différent crée un écart au nom de la personne qui a préparé.
- Annuler le même jour un décaissement déjà confirmé avec un écart laisse l'écart à vérifier : l'administrateur décide.
- Revenir à v1.8.1 après avoir préparé un décaissement : l'ancienne version ne connaît pas l'état « Préparé ». Confirmer
  ou annuler les remises en attente avant.
