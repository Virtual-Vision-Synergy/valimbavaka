# Guide d'intégration — VTE-19 · Caisse : quantités au kilo et ticket gardé

Statut : écrit le 29/12/2026, tests automatiques passés en CI (PR #378) · [description](description.md) · [scénario](scenario-test.md)

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| `SaleArticleRDto.unit` | `GET /api/v1/sales/form` | `PIECE`, `KILOGRAM` ou `LITER` |
| `PosArticleRDto.isDivisible` | caisse | absent = vendu à la pièce |
| `HeldTicket.split` | `shared/data-access/held-ticket-store.ts` | absent = un seul mode ; les tickets déjà gardés restent lisibles |
| `PosPage.keepTicket` | caisse | appelé au départ et au rechargement |

## Points d'attention

- Un catalogue gardé hors ligne par une version plus ancienne n'a pas l'unité : tout s'y vend à la pièce.
- Les tickets en attente sont comptés à la clôture : un ticket abandonné doit y être vidé.
- Le serveur refuse déjà une fraction à la pièce (422).
