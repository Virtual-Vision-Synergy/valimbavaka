# Scénario de test — VTE-13 · Détail des paiements dans les ventes

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Permission `days.review-gaps` (JR-09) donnée à l'administrateur ; deux vendeuses, un livreur ; veille clôturée, jour ouvert.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Montants par vente

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Paiement partagé | 3 000 espèces, 6 000 MVola, 15 000 Orange Money | trois lignes, trois montants | `sales-page.spec.ts` « montre pour chaque vente le montant de chaque moyen » | ☐ | ✅ main |
| 1b | Un seul moyen | 20 000 en espèces | « Espèces 20 000 Ar » | `payment-label.spec.ts` « donne le montant de chaque moyen… » | ☐ | ✅ main |
| 1c | Largeurs | 1366 px, avec puis sans détail ouvert ; 390 px | aucun défilement de côté | — (à la main) | — | ✅ main |
| 1d | Détail et facture à l'écran | cas 1 | les trois montants | — (à la main) | — | ✅ main |

## Totaux du jour

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 2 | Ventes, prestations, remboursements | 73 000 + 40 000 − 45 000 en espèces | 68 000, détail à part | `DayPaymentsServiceImplTest.getPayments_administrator_addsTheServicesAndTakesTheRefundsOff`, `day-payments.spec.ts` « donne le total de chaque moyen… » | ☐ | ✅ main |
| 2b | Accord avec la clôture | même journée | espèces 68 000, autres moyens 206 000 des deux côtés | — (à la main) | — | ✅ main |
| 2c | Vente annulée le jour même | 40 000 en MVola | absente du total | `SaleQueryIT.getPayments_filteredOnTheSeller_addsUpEachMethodAndHidesTheCashOfTheOpenDay` | ☐ | ✅ main |
| 2d | Remboursement sans vente du moyen | carte, 500 rendus | 0 vente, 500 remboursés | `SalePaymentServiceImplTest.getMethodSummary_salesAndRefunds_areKeptApartInTheOrderOfTheMethods` | ☐ | — |
| 2e | Filtre vendeuse ou canal | une vendeuse ; Facebook | ses ventes seules, sans prestations | `DayPaymentsServiceImplTest.getPayments_oneSeller_leavesTheSalonServicesOut` | ☐ | ✅ main |
| 2f | Jour jamais ouvert | 01/12/2026 | aucun moyen | — (à la main) | — | ✅ main |

## Filtre sur un moyen

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 3 | Paiements partagés compris | MVola, page de 1 | 2 ventes, 2 pages | `SaleQueryIT.getSales_paymentMethod_keepsTheSalesPaidEvenPartlyWithIt` | ☐ | ✅ main |
| 3b | Moyen touché, puis touché de nouveau | MVola | page 1 filtrée, puis toutes | `sales-page.spec.ts` « ne garde que les ventes du moyen touché… », `day-payments.spec.ts` « choisit un moyen… » | ☐ | ✅ main (filtre) |
| 3c | Moyen absent chez la vendeuse choisie | MVola | reste affiché, 0 Ar | `day-payments.spec.ts` « garde affiché le moyen choisi… » | ☐ | — |
| 3d | Moyen inconnu | `CHEQUE` | 400 | `SaleQueryIT` (cas 3) | ☐ | ✅ main |

## Espèces masquées et sécurité

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 4 | Vendeuse, jour ouvert | sans `days.review-gaps` | espèces et somme masquées, autres moyens lisibles, phrase d'explication | `DayPaymentsServiceImplTest.getPayments_sellerWhileTheDayIsOpen_hidesOnlyWhatGoesToTheTill`, `day-payments.spec.ts` « dit pourquoi les espèces sont masquées… » | ☐ | ✅ main |
| 4b | Vendeuse, jour clôturé | veille | tout est lisible | `DayPaymentsServiceImplTest.getPayments_sellerOnceTheDayIsClosed_showsTheCash` | ☐ | ✅ main |
| 5 | Sans jeton, puis livreur | `GET /api/v1/days/payments` | 401, 403 | `SaleQueryIT.getPayments_withoutTokenOrAsDeliveryDriver_returns401Then403` | ☐ | ✅ main |

## Recette manuelle

| # | Étape | Attendu | Statut |
|---|---|---|---|
| R1 | Vendre en deux moyens, ouvrir Ventes | les deux montants sur la ligne, totaux à jour | 🧪 |
| R2 | Comparer avec la caisse de clôture | mêmes montants, hors fond et dépenses | 🧪 |
| R3 | Ouvrir Ventes avec un compte vendeuse avant la clôture | espèces masquées, phrase d'explication | 🧪 |

## Résultat de l'exécution

- 24/12/2026, à la main : application réelle et PostgreSQL 16 sur une base jetable, permission de JR-09 ajoutée à la
  main ; écrans relus à 1366 px et 390 px. Les ventes de la veille ont été datées directement en base.
- Tests automatiques : compilés, **non exécutés** ; à lancer en CI.

## Anomalies

- Aucune.
