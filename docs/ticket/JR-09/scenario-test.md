# Scénario de test — JR-09 · Clôture : compter à l'aveugle et vérifier les écarts

Statut : tests automatiques à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Rien de prérempli | 2 articles | champs vides, « 0 comptés sur 2 » | `day-close-page.spec.ts` « should leave every count empty… » | ☐ | ✅ main |
| 1b | Vendeuse à l'aveugle | 14 attendus | aucune quantité ni espèces attendues | `day-close-page.spec.ts` « should let a seller count… », `day-close-cash.spec.ts` « should hide the expected cash… » | ☐ | ✅ main |
| 2 | Premier comptage différent | 14 pour 15 | « À recompter », champ vide | `DayClosingCountServiceImplTest.saveCounts_blindUserWithAGap_isAskedToCountAgainAndTheReasonIsIgnored`, `DayClosingCountTest` | ☐ | ✅ main |
| 2b | Second comptage | 14 encore | « −1, attendu 15 » et motifs | `closing-state.spec.ts` | ☐ | ✅ main |
| 2c | Caisse | 580 000 pour 581 000 | recomptage, puis −1 000 Ar à expliquer | `DayClosingCashTest`, `day-close-cash.spec.ts` « should ask a seller to count the cash again… » | ☐ | ✅ main |
| 3 | Motifs des vendeuses | article manquant | « Casse », « Vol ou perte », « Autre » | `day-close-page.spec.ts` « should ask a seller for one of her reasons… » | ☐ | ✅ main |
| 3b | Motif réservé à l'administrateur | vendeuse envoie « Erreur de saisie » | 422 | `DayClosingCountServiceImplTest.saveCounts_blindUserBlamingTheEntry_isRefused` | ☐ | ☐ |
| 3c | Sans explication écrite | motif seul | rien n'est envoyé ; 422 au serveur | `closing-state.spec.ts`, `DayClosingCountServiceImplTest.saveCounts_blindUserGivingAReasonWithoutNote_isRefused` | ☐ | ✅ main |
| 3d | Article en trop | 31 pour 29 | « Autre » seulement, motif « Casse » retiré | `closing-state.spec.ts` « should not offer a breakage… » | ☐ | ✅ main |
| 4 | « Autre » | flacon donné | journée verrouillée, « À approuver » | `ClosingGapRecorderTest.record_gapOfASeller_waitsForTheAdministratorWithItsValue`, `closing-gaps-page.spec.ts` | ☐ | ✅ main |
| 5 | Décision | « Vol ou perte », note | écart « Vérifié », tracé au journal | `ClosingGapIT.review_reasonAndNote_leavesTheListToReviewAndIsTraced`, `closing-gap-dialog.spec.ts` | ☐ | ✅ main |
| 5b | Piste | caisse +15 000, savon −1 | « vente oubliée ? » | `ClosingGapIT.getGaps_cashSurplusEqualToTheMissingArticle_suggestsAForgottenSale` | ☐ | ☐ |
| 5c | Cloche | 3 écarts | « 3 écarts de clôture à vérifier » | `notification-sources.spec.ts`, `notification-service.spec.ts` | ☐ | ✅ main |
| 6 | Vente après le comptage | 15 comptés, 1 vendu | verrouillage refusé, puis accepté après recomptage | `DayClosingLockIT.lock_stockMovedAfterTheCount_returns422ThenPassesOnceRecounted` | ☐ | ☐ |
| 6b | Caisse comptée puis vente | 1 vente | recompter la caisse | `ClosingCashFreezerTest.freeze_saleAfterTheCount_asksToCountTheTillAgain` | ☐ | ☐ |
| 7 | Quantités refusées | « abc », −1, 1,2345, demi-pièce | ligne signalée ; 422 au serveur | `closing-state.spec.ts`, `DayClosingCountServiceImplTest.saveCounts_fractionOfAPiece_isRefusedNamingTheArticle` | ☐ | ☐ |

## Sécurité et erreurs

- 401 sans jeton, 403 pour une vendeuse sur les écarts : `ClosingGapIT.getGaps_withoutTokenOrPermission_isRefused` ☐, 403 ✅ main.
- Période inversée 422, écart inconnu 404, article sans motif 422 : `ClosingGapIT` ☐.
- Refus du serveur : le texte saisi reste à l'écran (`day-close-page.spec.ts`, `day-close-cash.spec.ts`) ☐.

## Résultat de l'exécution

- À la main le 24/12/2026, sur une base de démonstration passée de la v1.5.0 à cette version, vendeuse et administrateur,
  en 1366 × 657 et 390 × 844 : cas ✅ main ci-dessus.
- Tests automatiques : à lancer en CI.
