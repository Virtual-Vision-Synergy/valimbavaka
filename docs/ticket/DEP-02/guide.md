# Guide d'intégration — DEP-02 · Décaissement

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## API

| Méthode | Route | Permission | Entrée | Sortie | Erreurs |
|---|---|---|---|---|---|
| GET | `/api/v1/withdrawals` | `withdrawals.read` | `from`, `to` obligatoires ; `status`, page | `PageResponse<WithdrawalRDto>` | 400, 401, 403, 422 |
| GET | `/api/v1/withdrawals/export`, `/export/pdf` | `withdrawals.read` | mêmes filtres | fichier | idem |
| GET | `/api/v1/withdrawals/summary` | `withdrawals.read` | `from`, `to` | `WithdrawalSummaryRDto` | idem |
| POST | `/api/v1/withdrawals` | `withdrawals.create` | `WithdrawalWDto` | 201 `WithdrawalRDto` | 400, 401, 403, 409, 422 |
| POST | `/api/v1/withdrawals/{id}/cancellation` | `withdrawals.cancel` | `WithdrawalCancellationWDto` | `WithdrawalRDto` | 401, 403, 404, 409, 422 |

- `withdrawals.read` et `withdrawals.create` : administrateur et vendeuse. `withdrawals.cancel` : administrateur seul.
- `GET /api/v1/days/closing/cash` : `withdrawals` est déjà déduit de `expected` ; `floatLeft` vaut le montant compté.
- `PUT /api/v1/days/closing/cash` n'attend plus `floatLeft` ; une ancienne page qui l'envoie encore n'est pas refusée.
- Migration `2026_12_24-100-changelog.sql` : table `withdrawals`, numéros `DEC-0001`, trois permissions, colonne
  `day_closing_cash.withdrawals_amount` figée au verrouillage.

## Où regarder

- Serveur : `feature/withdrawal`. `WithdrawalService.getCashTotals` est le port lu par `ClosingCashReader` ; `CashTotals`
  porte le calcul des espèces attendues ; `DayClosingCash.count` garde tout le compté comme fond de caisse.
- Écran : `features/withdrawals` ; `closing-entry-dialog` ouvre les deux formulaires depuis la clôture ; `tillsOf` donne
  les caisses aux deux écrans ; `withdrawalNotifications` alimente la cloche.

## Points d'attention

- L'argent pris sans décaissement manque le lendemain : la journée commence avec tout ce qui a été compté la veille.
- Une journée comptée avant cette version garde le fond qui avait été dit, plus petit que le compté.
- Un montant plus grand que la caisse est signalé à l'écran, pas refusé : `withdrawal` ne connaît pas la clôture.
- « Dans la caisse » et « Tout prendre » n'apparaissent pas hors ligne ni sans journée ouverte.
- Une ancienne dépense « Autre » saisie à la place d'un décaissement reste une dépense.
