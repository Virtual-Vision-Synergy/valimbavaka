# Guide d'intégration — DEP-01 · Dépenses internes

Statut : écrit le 22/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## En bref

Écran `/expenses` (menu Commerce → Dépenses). Une dépense porte toujours la date du jour. Payée en espèces, elle est
déduite des espèces attendues de sa caisse ; le montant est figé au verrouillage. Elle ne se supprime pas, elle s'annule.

## Contrat exposé

| Méthode | URL | Permission | Entrée | Sortie | Erreurs |
|---|---|---|---|---|---|
| GET | `/api/v1/expenses` | `expenses.read` | `from`, `to` obligatoires ; `category`, `status`, page | `PageResponse<ExpenseRDto>` | 400, 401, 403, 422 |
| GET | `/api/v1/expenses/export`, `/export/pdf` | `expenses.read` | mêmes filtres | fichier | idem |
| GET | `/api/v1/expenses/summary` | `expenses.read` | `from`, `to` | `ExpenseSummaryRDto` | idem |
| POST | `/api/v1/expenses` | `expenses.create` | `ExpenseWDto` | 201 `ExpenseRDto` | 400, 401, 403, 409, 422 |
| POST | `/api/v1/expenses/{id}/cancellation` | `expenses.cancel` | `ExpenseCancellationWDto` | `ExpenseRDto` | 401, 403, 404, 409, 422 |

- `expenses.read` et `expenses.create` : administrateur et vendeuse. `expenses.cancel` : administrateur seul.
- Port Java : `feature.expense.service.ExpenseService.getCashTotals`, lu par `ClosingCashReader` (JR-06).
- Clôture : `ClosingCashLineRDto.cashExpenses`, `CashTotals.expected`, colonne « Dépenses déduites (Ar) » de l'export.
- Écran : `features/expenses/pages/expenses-page`, `components/expense-form`, `components/expense-cancel-dialog`.
- Données : table `expenses`, séquence `expense_number_seq`, colonne `day_closing_cash.expenses_amount` (0 pour les
  journées clôturées avant ce ticket).

## Points d'attention

- Espèces attendues négatives : possible si l'on dépense plus que les ventes en espèces du jour. L'argent vient alors du
  fond de caisse, qui n'est pas saisi dans l'application : l'écart affiché est positif, ce n'est pas une erreur.
- Journée oubliée : on ne peut pas y ajouter ni y annuler une dépense une fois clôturée ; la dépense se saisit le jour même.
- MVola, Orange Money et carte n'apparaissent que dans l'écran Dépenses ; la ligne « MVola / Orange / Carte » de la
  clôture reste celle des ventes.
- L'export de l'écran laisse de côté les dépenses annulées ; l'API les donne si `status` est absent.
- `ExpensePayment` est propre à la feature : les domaines ne dépendent pas les uns des autres (ArchUnit).
- Saisie hors ligne : envoyée par la file ordonnée (`core/offline/sync-order.ts`). Rejouée après la clôture, elle est
  refusée (409). L'annulation demande le réseau.

## Complément du 23/12/2026 (v1.4.0)

- Le total des dépenses du jour, tous moyens de paiement, est retiré des ventes à la clôture, au tableau de bord et sur la
  page Ventes ([VTE-10](../VTE-10/guide.md)). Le chiffre d'affaires et les espèces attendues gardent leur calcul.
