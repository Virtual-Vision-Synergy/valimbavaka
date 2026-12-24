# Scénario de test — JR-07 · Clôture : compter le stock reçu en boutique

Statut : tests automatiques à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Réception en boutique | 10 reçus, 3 vendus | reçu 10, théorique 7, écart 0 | `DayClosingIT.getClosing_receiptInTheStore_countsItInTheTheoreticalWithoutAnyGap`, `DayClosingServiceImplTest.getClosing_receiptInTheShopDuringTheDay_countsItInTheTheoretical`, `ClosingTallyTest.gap_receiptInTheShopThenSales_isZero` | ☐ | ✅ main |
| 1b | Réception, production et inventaire | +10, +5, −2 | reçu 13 | `ClosingTallyTest.received_receiptProductionAndInventory_addsTheEntriesAndTheCorrection` | ☐ | ☐ |
| 1c | Inventaire seul | 10 transférés, −2 | reçu −2, théorique 8, écart 0 | `DayClosingIT.getClosing_inventoryAdjustment_countsTheCorrectionWithoutAnyGap` | ☐ | ☐ |
| 1d | Article seulement reçu | 1 reçu | la ligne est affichée | `ClosingTallyTest.isEmpty_receiptOnly_isFalse` | ☐ | ☐ |
| 2 | Comptage égal au stock réel | 60 comptés, 60 en stock | enregistré sans motif (422 avant la correction) | `closing-state.spec.ts` « ne demande aucun motif pour un article reçu en boutique dans la journée » | ☐ | ✅ main |
| 3 | Vrai écart | 6 comptés pour 7 | motif obligatoire | `closing-state.spec.ts` « demande un motif quand le comptage diffère de ce qui a été reçu et vendu » | ☐ | ☐ |
| 3b | Tableau de bord | 7 reçus ; 48 comptés pour 50 | écart inchangé ; −2 | `DashboardIT.getDashboard_receiptInTheStore_leavesTheStockGap`, `getDashboard_eveningCountBelowTheTheoretical_movesTheStockGap` | ☐ | ☐ |
| 4 | Écran | 1366 px | colonne « Reçu », tableau sans défilement | `day-close-page.spec.ts` « should show the components of the day, the theoretical, the count and the gap of each article » | ☐ | ✅ main |

## Sécurité et erreurs

- Aucune route ni aucun droit modifié : les cas 401, 403, 409 et 422 de JR-04 à JR-06 restent valables.

## Résultat de l'exécution

- À la main le 24/12/2026, sur une base de démonstration : cas ✅ main ci-dessus, avant et après la correction.
- Tests automatiques : à lancer en CI.
