# Scénario de test — COM-09 · Objectif unique et marge masquée aux vendeuses

Statut : tests automatiques passés en CI le 29/12/2026 (PR #374) · Vérifié à la main le 29/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Journée ouverte ; Hanta, objectif 2 000 000 Ar ; Lova, objectif 1 500 000 Ar ; une règle de 12 % sur la marge.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Ventes et prestations | 17 000 + 40 000 sur 114 000 | 57 000 des deux côtés, 50 % | `DashboardOverviewIT.getOverview_salonServiceOfTheSeller_countsTowardsHerTargetLikeHerFollowUp` | ✅ | ✅ main |
| 1b | À valider et validée | 8 500 + 8 500 | 17 000 | `CommissionFollowUpServiceImplTest.getRevenueBySeller_severalStatuses_addsThem` | ✅ | — |
| 2 | Objectif de la boutique | Fara vend sans objectif | ses ventes n'avancent pas l'objectif des autres | `DashboardOverviewServiceImplTest.getOverview_severalTargets_addsThoseOfTheActiveSellers` | ✅ | ✅ main |
| 3 | Affichage | 325 000 de ventes, 390 000 réalisés sur 650 000 | « 21 ventes · 325 000 Ar », 60 % | `period-analysis.spec.ts` « classe les articles et les vendeuses, l'objectif seulement s'il est donné » | ✅ | ✅ main |
| 3b | Période qui n'est pas un mois | 3 jours | pas d'objectif | `DashboardPeriodServiceImplTest.getPeriod_daysOfAMonth_leavesTheMonthlyTargetOfTheSellersOut` | ✅ | ✅ main |
| 4 | Suivi et relevé sur la marge | vente 17 000, coût 6 241 | commission 1 076 ; base, taux et règle absents | `CommissionCalculationIT.createSale_channelRuleOnMargin_commissionIsTheMarginTimesTheRuleRate` | ✅ | ✅ main |
| 4b | Détail d'une vente | même cas | idem, nom de la règle compris | `SaleDetailServiceImplTest.getDetail_sellerOnHerCommissionOnTheMargin_hidesTheBaseTheRateAndTheRule`, `sale-detail-panel.spec.ts` « sur la marge, une vendeuse ne voit ni la base ni le taux » | ✅ | ✅ main |
| 4c | Tableau « Détail par vente » | même cas | « Marge brute » et « — » | `commissions-page.spec.ts` « should show the base, the rate, the commission and the status of each sale » | ✅ | — |
| 5 | Administrateur | même vente | base, taux et règle affichés | `CommissionCalculationIT` (même test), `SaleDetailServiceImplTest` | ✅ | ✅ main |
| 6 | Droits | inchangés | 401, 403 | tests existants de DSH-01 et COM-04 | ✅ | — |

## Résultat de l'exécution

- 29/12/2026, à la main : application réelle et PostgreSQL 16 sur une base de démonstration. Hanta : 945 400 et 47 % sur
  les deux écrans. Vente de 35 000 Ar à coût 15 000 : la vendeuse lit 2 400 Ar de commission, sans base ni taux ;
  l'administrateur lit 20 000 et 12 %. Affichage contrôlé à 1366 et 390 px.
- Tests automatiques : passés en CI le 29/12/2026 (PR #374).

## Anomalies

- Trouvée pendant le ticket : le détail d'une vente donnait lui aussi la base à la vendeuse. Corrigée ici.
