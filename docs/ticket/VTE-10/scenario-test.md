# Scénario de test — VTE-10 · Produit offert, retour de stock réservé et net du jour

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 23/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Migration `2026_12_23-40-changelog.sql` ; journée du jour ouverte ; un administrateur, une vendeuse.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Produit offert

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Une unité offerte | 3 savons à 8 500, 1 offert | sous-total 25 500, remise 8 500, net 17 000, stock −3 | `SaleIT.createSale_offeredByTheAdministrator_takesAllTheStockButOnlyChargesTheRest` | ☐ | ✅ main |
| 1b | Tout le ticket offert | 2 sur 2 | 201, net 0, stock −2 | `SaleIT.createSale_wholeTicketOffered_isRecordedAtZero`, `SaleTest.record_everythingOffered_isASaleOfZeroWithoutPromotion` | ☐ | ✅ main |
| 1c | Avec une promotion | 15 % et 1 savon offert sur 2 | 8 500 offerts, puis 15 % des 8 500 payés | `SaleDiscountsTest.of_partlyOfferedLine_pricesThePaidQuantityOnlyAndAddsTheValueGiven`, `pos-cart.spec.ts` « applique la promotion à la part payée seulement » | ☐ | — |
| 1d | Promotion sur un autre article | 1 savon offert, −5 000 sur l'huile | chaque ligne garde sa part | `SaleTest.record_offeredUnitAndPromotion_eachLineKeepsItsOwnPart` | ☐ | — |
| 1e | Coût d'achat repris de la réception | fiche sans coût | l'unité offerte est gardée | `SaleCostsTest.freeze_offeredLineWithoutCost_keepsWhatIsOffered` | ☐ | — |
| 1f | Bornes | offert 4 sur 3 ; −1 ; 0,5 pièce | 422, stock inchangé | `SaleIT.createSale_offeredAboveTheLineNegativeOrNotWhole_returns422`, `SalePolicyTest.check_offeredOutOfTheLineOrNotWhole_throwsBusinessException` | ☐ | ✅ main |
| 1g | Caisse : offrir puis se raviser | 2 savons | net 8 500, puis 17 000 | `pos-ticket.spec.ts` « l'administrateur offre une unité… » | ☐ | ✅ main (offrir) |
| 1h | Caisse : unité retirée | 2 offerts sur 2, puis − | 1 offert sur 1 | `pos-cart.spec.ts` « n'offre jamais plus que la quantité… » | ☐ | — |
| 1i | Ticket mis en attente | 3 offerts, stock 2 | administrateur : 2 offerts ; vendeuse : 2 payants | `held-ticket.spec.ts` « unités offertes d'un ticket en attente » | ☐ | — |
| 2 | Vendeuse | `offeredQuantity` 1 | 403, stock inchangé ; bouton absent | `SaleIT.createSale_offeredBySeller_returns403AndTakesNoStock`, `pos-ticket.spec.ts` « ne propose pas d'offrir à une vendeuse » | ☐ | ✅ main |
| 3 | Reçu, détail, journal | 1 offert sur 3 | « (dont 1 offert) », « dont 1 offert(s) », « · 1 offert(s) » | `SaleIT` (cas 1), `sale-detail-panel.spec.ts`, `SaleLedgerTest.post_offeredUnit_takesTheWholeQuantityOutOfTheStockAndTracesTheGift` | ☐ | ✅ main |
| 3b | Avoir d'une vente à 0 Ar | motif quelconque | 201, avoir de 0 Ar | — (à la main) | — | ✅ main |

## Retour de stock réservé

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 4 | Vendeuse, retour | 5 savons | 403, stock inchangé | `StockReturnIT.recordReturn_withSellerRole_returns403AndMovesNothing` | ☐ | ✅ main |
| 4b | Vendeuse, transfert vers l'entrepôt | 4 savons | 403, stock inchangé | `ManualTransferIT.createTransfer_sellerBackToTheWarehouse_returns403AndMovesNothing`, `TransferPolicyTest.check_manualTransferToTheWarehouse_needsTheReturnPermission` | ☐ | ✅ main |
| 4c | Vendeuse, transfert vers la boutique | 1 article | 201 | `ManualTransferIT.createTransfer_withSellerRole_returns201AndMovesTheStock` | ☐ | ✅ main |
| 4d | Écrans de la vendeuse | Stocks, nouveau transfert | pas de bouton « Retour de stock », entrepôt absent des destinations | `stock-page.spec.ts`, `manual-transfer.spec.ts` | ☐ | ✅ main |
| 4e | Administrateur | retour et transfert vers l'entrepôt | 201 | `StockReturnIT`, `TransferPolicyTest` | ☐ | ✅ main |

## Net du jour

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 5 | Clôture | 14 000 de ventes, 3 000 de dépenses dont 1 000 MVola | net 11 000 | `DayClosingCashIT.getCash_salesAndExpenses_givesWhatTheDayLeavesWhateverTheMethods`, `day-close-cash.spec.ts` | ☐ | ✅ main |
| 5b | Fichier de clôture | journée verrouillée | lignes « Dépenses internes » et « Net du jour » | `DayClosingExportIT` | ☐ | — |
| 5c | Tableau de bord | CA 15 500, dépenses 2 500 | net 13 000, CA inchangé | `DashboardServiceImplTest`, `dashboard-kpis.spec.ts` | ☐ | ✅ main |
| 5d | Page Ventes | 42 500 de ventes, 12 500 de dépenses | net 30 000 ; absent si une vendeuse ou un canal est choisi | `sales-page.spec.ts` | ☐ | ✅ main |

## Recette manuelle

| # | Étape | Attendu | Statut |
|---|---|---|---|
| R1 | Administrateur : caisse, 2 articles, « Offrir 1 », encaisser | un seul payé, reçu « (dont 1 offert) » | 🧪 |
| R2 | Vendeuse : caisse | pas de bouton « Offrir 1 » | 🧪 |
| R3 | Vendeuse : Stocks | pas de bouton « Retour de stock » | 🧪 |
| R4 | Clôture verrouillée, puis PDF et Excel | ventes, dépenses et net identiques à l'écran | 🧪 |

## Résultat de l'exécution

- 23/12/2026, à la main : application réelle et PostgreSQL 16 sur une base v1.3.2 jetable, migrée ; API, écran PC
  (1366 px) et téléphone (390 px).
- Tests automatiques : compilés, **non exécutés** ; à lancer en CI.

## Anomalies

- Aucune.
