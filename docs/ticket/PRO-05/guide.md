# Guide d'intégration — PRO-05 · Promotion pour les commandes à livrer

Statut : écrit le 29/12/2026, tests automatiques passés en CI (PR #377) · [description](description.md) · [scénario](scenario-test.md)

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| `PROMOTION_CHANNELS` | `features/promotions/data-access/promotion-models.ts` | canaux de la caisse, et Livraison |
| `CHANNEL_CODES` | `promotion-request.ts` | code du référentiel pour chaque canal |
| `journal.resource.CLOSING_GAP` | `fr.json`, `mg.json` | libellé du journal |

## Points d'attention

- Un nouveau type d'élément au journal demande son libellé dans les deux langues.
- `SaleChannel` reste limité aux trois canaux de la caisse.
