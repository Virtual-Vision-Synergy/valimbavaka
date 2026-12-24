# Guide d'intégration — COM-07 · Total des ventes à côté des commissions

Statut : écrit le 24/12/2026, tests automatiques à lancer en CI · [description](description.md) · [scénario](scenario-test.md)

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| `SellerCommissionRDto.revenue` | `GET /api/v1/commissions/sellers` | ventes et prestations de la période, commissions annulées exclues |

- Lecture : `CommissionRepository.totalsBySellerAndStatus` rend aussi `totalRevenue` ; pas de requête en plus.
- Le suivi (`CommissionFollowUpRDto.revenue`) existait déjà : seul l'affichage change.

## Points d'attention

- Le total peut dépasser celui de « Ventes & factures » : il comprend les prestations du salon.
- Dans le suivi, les quatre chiffres ont leur propre ligne : à côté de l'anneau, un total à huit chiffres écrasait la carte.
