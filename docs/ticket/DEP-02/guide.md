# Guide d'intégration — DEP-02 · Décaissement

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## API

| Élément | Route | Remarque |
|---|---|---|
| `category = WITHDRAWAL` | `POST /api/v1/expenses` | mêmes droits qu'une dépense ; `paymentMethod` = `CASH`, `beneficiary` obligatoire |
| `ExpenseSummaryRDto.withdrawn` | `GET /api/v1/expenses/summary` | hors de `count`, `total`, `cashTotal` et `categories` |
| `ClosingCashLineRDto.withdrawals` | `GET /api/v1/days/closing/cash` | déjà déduit de `expected` |

- Migration `2026_12_24-100-changelog.sql` : catégorie `WITHDRAWAL`, contrainte sur la personne et les espèces, colonne
  `day_closing_cash.withdrawals_amount` figée au verrouillage.

## Où regarder

- `ExpenseServiceImpl.getSummary` sépare dépenses et décaissements : le net et le tableau de bord s'en servent tous.
- `ExpensePolicy.checkWithdrawal` porte les refus ; `CashTotals` porte le calcul des espèces attendues.
- Écran : `expense-form` (choix en haut du formulaire), `withdrawalNotifications` pour la cloche.

## Points d'attention

- Le même numéro `DEP-0001` sert aux deux : ils sont dans la même liste, le filtre « Décaissement » les isole.
- Dans les exports, un décaissement a sa ligne mais n'entre pas dans le total des dépenses.
- Le montant n'est pas comparé à ce que contient la caisse : `expense` ne connaît pas la clôture. Trop grand, il rend
  les espèces attendues négatives.
- Revenir à une version plus ancienne après un premier décaissement : elle ne connaît pas cette catégorie.
- Une ancienne dépense « Autre » saisie à la place d'un décaissement reste une dépense.
