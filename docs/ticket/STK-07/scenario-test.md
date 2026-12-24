# Scénario de test — STK-07 · Corriger une réception, un inventaire ou un lot

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Migration `2026_12_24-40-changelog.sql` ; un administrateur, une vendeuse.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé sur l'application (voir « Résultat »).

## Réception

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Un zéro de trop, unités déjà en boutique | 100 reçus au lieu de 10, 95 transférés | 409 depuis l'entrepôt ; −90 en boutique | `SupplierReceiptCorrectionIT.correct_unitsAlreadyInTheStore_movesOnlyTheDifferenceWhereTheyAre` | ☐ | ✅ main |
| 1b | Emplacement par défaut | 100 → 10 | un seul mouvement de −90 à l'emplacement de la réception | `SupplierReceiptCorrectionServiceImplTest.correct_quantity100To10_movesOnlyTheDifferenceFromTheReceiptLocation` | ☐ | ✅ main |
| 1c | Coût seul | 3 000 → 3 200 | aucun mouvement, coût au journal | `SupplierReceiptCorrectionServiceImplTest.correct_costOnly_movesNothingAndTracesTheCost` | ☐ | ✅ main |
| 1d | Saisies refusées | mêmes valeurs ; −1 ; 2,5 pièces ; motif vide | 422, stock inchangé | `SupplierReceiptCorrectionIT.correct_invalidRequest_returns422AndMovesNothing` | ☐ | ✅ main |
| 1e | Réception annulée, article absent | — | 409 ; 404 | `SupplierReceiptCorrectionIT.correct_reversedReceiptOrUnknownArticle_returns409And404` | ☐ | ✅ main |
| 1f | Droits | vendeuse ; sans jeton | 403 ; 401 | `SupplierReceiptCorrectionIT.correct_withSellerRole_returns403`, `correct_withoutToken_returns401` | ☐ | ✅ main |
| 1g | Écran | entrepôt 5, boutique 95, 100 → 10 | la boutique est proposée ; un emplacement insuffisant bloque l'envoi | `receipt-correction.spec.ts` | ☐ | ✅ main (proposition) |
| 2 | Annuler la réception d'un bon | 35 reçus sur 40 | le bon revient en attente ; il peut être reçu une fois de plus, pas deux | `SupplierReceiptCorrectionIT.reverse_receiptOfAnOrder_reopensItSoThatItCanBeReceivedAgain`, `RestockOrderServiceImplTest.reopen_receivedOrder_becomesPendingAgainAndTracesTheReversedReceipt` | ☐ | ✅ main |
| 3 | Livraison incomplète | 35 sur 40 | écart affiché pendant la saisie, dans la liste et au journal | `SupplierReceiptServiceImplTest.receive_fewerUnitsThanOrdered_showsTheShortageAndNamesItInTheJournal`, `supplier-receipt-page.spec.ts` | ☐ | ✅ main |
| 4 | Coût différent de la fiche | fiche 3 000, reçu 3 200 | proposition ; seuls les articles cochés changent | `article-cost-offer.spec.ts`, `ArticleCostIT.changeCost_byAdmin_changesOnlyTheCost` | ☐ | ✅ main |
| 4b | Vendeuse | réception de 3 savons | coûts vides, aucune proposition | `SupplierReceiptCorrectionIT.receive_bySeller_neverShowsTheCostOfTheSheet`, `supplier-receipt-page.spec.ts` | ☐ | ✅ main |

## Inventaire

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 5 | Transfert après le comptage | compté 10 sur 12, puis +4 | mouvement −2, stock 14 | `InventoryClosingIT.closeSession_transferBetweenCountAndClosing_keepsTheTransfer` | ☐ | ✅ main |
| 5b | Clôture du soir après le comptage | le soir corrige déjà l'article | pas de seconde correction | `InventoryClosingIT.closeSession_correctedByTheEveningClosingAfterTheCount_correctsItOnlyOnce`, `InventoryClosingServiceImplTest.closeSession_gapSettledByTheEveningClosing_doesNotApplyItTwice` | ☐ | ✅ main |
| 5c | Stock devenu trop bas | écart −10, reste 7 | 409, l'article à recompter est nommé | `InventoryClosingIT.closeSession_stockTooLowSinceTheCount_returns409AndChangesNothing` | ☐ | ✅ main |
| 6 | Vendeuse responsable | — | absente de la liste ; 422 | `InventoryOpeningPolicyTest.check_sellerAsResponsible_throwsBusinessException`, `inventory-open-page.spec.ts` | ☐ | ✅ main |

## Production

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 7 | Coûts cachés | vendeuse sur un lot terminé | quantités visibles, coûts vides | `ProductionCostIT.getBatchCost_seller_seesQuantitiesButNoCost`, `ProductionIndicatorsIT.getIndicators_seller_seesTheUnitsButNoCost`, `production-lot-page.spec.ts` | ☐ | ✅ main |
| 8 | Annuler un lot | 30 savons, 0,45 kg d'huile | stock comme avant, statut « Annulé », une seule fois | `ProductionCompletionIT.cancelBatch_completedBatch_returnsTheStockAsBeforeAndRefusesASecondTime` | ☐ | ✅ main |
| 8b | Produit fini déjà parti | 1 unité transférée | 409, rien ne bouge | `ProductionCompletionIT.cancelBatch_outputAlreadyGone_returns409AndMovesNothing` | ☐ | ✅ main |
| 8c | Refus | lot planifié ; motif vide ; vendeuse ; sans jeton | 409 ; 422 ; 403 ; 401 | `ProductionCompletionIT.cancelBatch_*` | ☐ | ✅ main (sauf 401) |

## Pièces et verrous

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 9 | Fraction de pièce | 0,5 au transfert ; 2,5 au comptage ; 1,5 en production | 422 | `TransferPolicyTest.check_fractionOfAPiece_throwsBusinessException`, `InventoryCountServiceImplTest.countLine_fractionOfAPiece_throwsBusinessExceptionAndKeepsTheLine`, `ProductionBatchPolicyTest.check_fractionOf*` | ☐ | ✅ main |
| 9b | Passer à la pièce | 2,5 kg en stock, puis 10 kg | 422, puis accepté | `ArticleServiceImplTest.updateArticle_toPiece*`, `ArticleStockCheckImplTest` | ☐ | ✅ main |
| 10 | Ouverture et transferts simultanés | 14 articles, 2 destinations, 12 transferts en même temps | tout passe, aucun blocage | `BusinessDayServiceImplTest.openDay_twoDestinations_locksEveryStockBeforeTheFirstTransfer`, `StockLockServiceImplTest` | ☐ | ✅ main |

## Résultat de l'exécution

- Tests automatiques : écrits et compilés, **non lancés** (à exécuter en CI).
- À la main le 24/12/2026, sur un serveur et une base PostgreSQL jetables : 47 contrôles par l'API sur les réceptions,
  l'inventaire, la production et les unités, tous passés ; 6 ouvertures de journée avec 12 transferts simultanés chacune,
  sans refus ni blocage ; stock égal à la somme des mouvements à la fin.
- Écrans parcourus dans le navigateur en 1366 px et 390 px : correction, proposition de coût, livraison incomplète,
  annulation de lot, lot vu par une vendeuse.
