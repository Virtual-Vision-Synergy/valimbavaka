# Scénario de test — STK-08 · Stock, réceptions et inventaire : chiffres justes

Statut : tests automatiques passés en CI le 29/12/2026 (PR #384) · Vérifié à la main le 29/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Un article gardé seulement en boutique ; un article désactivé avec du stock ; une matière sans coût.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Rupture par emplacement | article jamais gardé au Salon | pas de rupture au Salon | `StockServiceImplTest.getStock_locationWithoutMovement_isMarkedAsNeverMovedUnlikeAnEmptiedOne`, `stock-page-shortages.spec.ts` | ✅ | ✅ main |
| 2 | Message de refus | 3 en stock, retrait de 5 | 409 qui nomme l'article | `StockMovementPolicyTest.check_withdrawalAboveBalance_throwsConflictNamingTheArticle` | ✅ | — |
| 3 | Réception corrigée puis annulée | 10 à l'entrepôt, corrigée à 12 en boutique | stock revenu : 12 et 30 | `SupplierReceiptCorrectionIT.reverse_afterACorrectionInAnotherLocation_leavesNothingOfTheReceiptAnywhere` | ✅ | ✅ main |
| 4 | Comptage hors ligne dépassé | vente faite depuis | 409 « abandonnez cette saisie et recomptez l'article » | `InventoryCountIT.countLine_offlineCountOlderThanTheLastMovement_returns409AskingForARecount` | ✅ | ✅ main |
| 4b | Comptage hors ligne à jour | aucun mouvement | enregistré | `InventoryCountServiceImplTest.countLine_offlineCountAndStockUnmoved_isRecorded` | ✅ | — |
| 5 | Même comptage renvoyé | même quantité | heure rafraîchie, rien au journal | `InventoryClosingIT.closeSession_sameCountAgainAfterTheEveningClosing_correctsTheGapSeenAgain` | ✅ | — |
| 6 | Export | article désactivé avec stock, puis sans | présent, puis absent | `StockExportIT.exportStocks_deactivatedArticle_staysInTheReportOnlyWhileItHasStock` | ✅ | — |
| 7 | Coût manquant | une matière sans coût | « Inconnu » | `production-page-costs.spec.ts` | ✅ | — |
| 8 | Date de nuit | 23:30 UTC | lendemain à Madagascar | `production-mapping.spec.ts`, `recent-receipts.spec.ts` | ✅ | — |
| 9 | Tri | seuil à 0 | ruptures en tête | `stock-levels.spec.ts` | ✅ | — |
| 10 | Droits | 401, 403 | inchangés | tests de STK-01 et INV-02 | ✅ | — |

## Résultat de l'exécution

- 29/12/2026, à la main : application réelle et PostgreSQL 16 sur une base de démonstration ; écran Stocks contrôlé à 390 px.
- Tests automatiques : passés en CI le 29/12/2026 (PR #384).

## Anomalies

- Aucune.
