# Guide d'intégration — COM-09 · Objectif unique et marge masquée aux vendeuses

Statut : écrit le 29/12/2026, tests automatiques passés en CI (PR #374) · [description](description.md) · [scénario](scenario-test.md)

## Contrat exposé

| Élément | Où | Remarque |
|---|---|---|
| `SellerPerformanceRDto.achieved` | tableau de bord, vue d'ensemble et période | ventes et prestations ; nul sans objectif |
| `MonthGoalRDto.achieved` | tableau de bord, vue d'ensemble | somme des lignes des vendeuses actives avec objectif |
| `CommissionFollowUpService.getRevenueBySeller` | interne | seule source de l'avancement |
| `CommissionRDto.baseAmount`, `rate`, `ruleId` | suivi et relevé | nuls pour une vendeuse sur la marge |
| `SaleDetailCommissionRDto.baseAmount`, `rate`, `ruleId`, `ruleName` | détail d'une vente | idem |

- Masquage : `CommissionRDto.withoutMargin`, appliqué par le serveur. Tout nouvel écran qui montre une commission à une
  vendeuse doit l'appeler.

## Points d'attention

- Une vente créditée à personne ne compte dans aucun objectif, mais reste dans le chiffre d'affaires du mois.
- Une vente annulée sort de l'objectif du mois de la vente, comme dans « Mes commissions ».
