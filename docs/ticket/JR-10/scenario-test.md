# Scénario de test — JR-10 · Journée clôturée intouchable, demi-pièces et messages lisibles

Statut : tests automatiques à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

- Statuts : ☐ = non exécuté ; ✅ main = passé sur l'application, base jetable (voir « Résultat »).

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Transfert et retour après la clôture | 2 savons entrepôt → boutique | 409 « …Boutique est compté : enregistrez ce transfert demain. », stock inchangé | `LockedDayStockIT.createTransfer_toTheCountedStore_returns409SayingWhatToDoAndMovesNothing`, `recordReturn_fromTheCountedStore_returns409AndMovesNothing`, `TransferServiceImplTest.createTransfer_storeAlreadyCounted_isRefusedAndMovesNothing` | ☐ | ✅ main |
| 1b | Sortie shooting | depuis la boutique, puis depuis l'entrepôt | 409, puis 201 | `ShootingServiceImplTest.createShooting_storeAlreadyCounted_isRefusedAndMovesNothing` | ☐ | ✅ main |
| 1c | Réception | en boutique, puis à l'entrepôt | 409, puis 201 | `SupplierReceiptServiceImplTest.receive_storeAlreadyCounted_isRefusedAndSavesNothing` | ☐ | ✅ main |
| 1d | Correction de réception | quantité en boutique ; coût seul | 409 ; acceptée | `SupplierReceiptCorrectionServiceImplTest.correct_quantityInAStoreAlreadyCounted_isRefusedAndMovesNothing`, `correct_costOnly_isAllowedWhateverTheDay` | ☐ | ✅ main (quantité) |
| 1e | Journée ouverte, pas encore ouverte, entrepôt seul | — | rien n'est refusé | `CountedStockGuardImplTest` (4 tests) | ☐ | ☐ |
| 2 | Clôture signée après des gestes permis | retour de shooting, échec, commande annulée, réception à l'entrepôt | clôture et caisse identiques | `LockedDayStockIT.getClosing_movementAfterTheLock_isNotShownOnTheSignedClosing`, `DayClosingServiceImplTest.getClosing_dayLockedInTheEvening_leavesOutWhatMovedAfterTheLock` | ☐ | ✅ main |
| 2b | Journée verrouillée le lendemain | 10:00 le jour suivant | lecture arrêtée à minuit | `DayClosingServiceImplTest.getClosing_dayLockedTheNextMorning_stillStopsAtMidnight` | ☐ | ☐ |
| 3 | Demi-pièce | 0,5 crème en prestation, en recette, en shooting | 422 qui nomme l'article | `ServiceRecordPolicyTest.draft_halfPieceOfAnArticleCountedByThePiece_throwsBusinessExceptionNamingIt`, `SalonCatalogServiceImplTest.createService_halfPieceInTheRecipe_throwsBusinessExceptionWithoutSaving` | ☐ | ✅ main |
| 3b | Fraction permise | 0,035 L d'huile | 201 | `ServiceRecordIT` | ☐ | ✅ main |
| 4 | Format français | 17000.00 ; 1.965 ; −0.015 ; 0 | « 17 000 Ar » ; « 1,965 » ; « -0,015 » ; « 0 » | `FrenchNumbersTest` et les textes attendus des tests existants | ☐ | ✅ main |
| 5 | Utilisateur inchangé, email entouré d'espaces | « ␣hanta@exemple.mg␣ » | 200, aucune ligne au journal | `UserServiceImplTest.updateUser_sameFormWithSpacesAroundTheEmail_recordsNothingInTheJournal` | ☐ | ✅ main |
| 5b | Commission ou rôle changé | 5 % → 6,5 % | « … · commission : 5 % → 6,5 % » | `UserServiceImplTest.updateUser_administratorDemotedWhileAnotherIsActive_updatesAndRecordsInJournal`, `SellerTargetIT` | ☐ | ✅ main (commission) |
| 6 | Avoir après une livraison payée par MVola | vente de 20 000 Ar | « Vente annulée » sur la carte et le détail | `DeliveryOrderAssemblerTest`, `DeliveryCompletionIT.getOrder_saleCreditedAfterTheDelivery_saysTheSaleNoLongerCounts`, `delivery-mapping.spec.ts` | ☐ | ✅ main |
| 7 | Carte du livreur | 1 savon | « 1 × Savon coco » | `delivery-articles.spec.ts`, `driver-round-page.spec.ts` | ☐ | ✅ main |

## Sécurité et erreurs

- Aucune route ni aucun droit modifié : 401 et 403 restent couverts par les tests existants de chaque écran.
- Un refus n'écrit ni mouvement, ni document, ni ligne de journal.
- Concurrence : un transfert et un verrouillage simultanés s'attendent (journée verrouillée en lecture). Non testé.

## Résultat de l'exécution

- À la main le 24/12/2026 sur une base jetable, par l'API puis à l'écran (tableau des livraisons, carte du livreur) : cas
  ✅ main ci-dessus.
- Tests automatiques : à lancer en CI.
