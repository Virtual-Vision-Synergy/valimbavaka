# Guide d'intégration — STK-08 · Stock, réceptions et inventaire : chiffres justes

Statut : écrit le 29/12/2026, tests automatiques passés en CI (PR #384) · [description](description.md) · [scénario](scenario-test.md)

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| `locations[].moved` | `GET /api/v1/stocks` | faux si l'article n'a jamais bougé à cet emplacement |
| `X-Entered-At` | `PUT /api/v1/inventories/{id}/lines/{lineId}/count` | facultatif ; heure du comptage fait hors ligne |
| `StockMovementService.getBalancesOf` | `feature/stock/service` | ce qu'une opération a laissé, par article et emplacement |

## Points d'attention

- Pour inverser une opération, partir de `getBalancesOf`, jamais des lignes du document.
- Un `null` de coût veut dire « inconnu », jamais zéro.
