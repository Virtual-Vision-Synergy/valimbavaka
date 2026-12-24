# Scénario de test — JR-11 · Clôture : tout afficher aux vendeuses, motifs limités

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Journée ouverte, articles transférés à la boutique ; une vendeuse et un administrateur.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Tout est visible | vendeuse, 10 attendus | attendu 10, transféré 10, avant tout comptage | `DayClosingCountIT.getClosing_seller_seesTheExpectedQuantityBeforeCounting`, `day-close-page.spec.ts` « should show the movements and propose what is expected » | ☐ | ✅ main |
| 2 | Rien ne diffère | enregistrer sans rien changer | tout est compté, verrou possible | `day-close-page.spec.ts` « should save what is expected when nothing differs » | ☐ | ✅ main |
| 3 | Article manquant | 8 pour 10 | « Casse » et « Vol ou perte » seulement, sans note | `DayClosingCountIT.saveCounts_sellerWithAMissingArticle_choosesBreakageOrLossOnly`, `day-close-page.spec.ts` « should offer a seller a breakage or a loss… » | ☐ | ✅ main |
| 3b | Motif interdit envoyé quand même | « Erreur de saisie », « Échantillon », « Autre » | 422, rien n'est enregistré | `DayClosingCountServiceImplTest.saveCounts_sellerWithAnotherReasonForAMissingArticle_isRefused` | ☐ | ✅ main |
| 4 | Article en trop | 11 pour 10 | « Autre » avec une phrase, sinon 422 | `DayClosingCountServiceImplTest.saveCounts_sellerWithOneArticleTooMany_mustChooseOtherAndSayWhy` | ☐ | ✅ main |
| 5 | Motif envoyé sans écart | 10 pour 10 | motif ignoré | `DayClosingCountServiceImplTest.saveCounts_sellerReasonWithoutGap_isIgnored` | ☐ | — |
| 6 | Stock négatif | attendu −2 | champ vide, à compter | `closing-state.spec.ts` « should not propose a negative stock » | ☐ | — |
| 7 | Vente après le comptage | 12 comptés, puis une vente | champ vide, « Le stock a bougé, recomptez » ; verrou refusé | `closing-state.spec.ts` « should empty the field of a line whose stock moved… », `DayClosingLockServiceImplTest.lock_stockMovedAfterTheCount_asksToCountAgainAndClosesNothing` | ☐ | ✅ main |
| 8 | Écart de caisse | 485 000 pour 486 500 | −1 500 affiché ; verrou possible sans explication | `ClosingCashFreezerTest.freeze_gap_isTracedWithoutAskingWhy`, `day-close-cash.spec.ts` « should show the expected cash… » | ☐ | ✅ main |
| 9 | Écarts envoyés à l'administrateur | −1, +1 et −2 000 Ar | trois lignes ; « Autre » est « À approuver » | `ClosingGapRecorderTest` | ☐ | ✅ main |
| 10 | Ventes & factures | vendeuse, journée ouverte | espèces, total et net affichés | `SaleQueryIT.getPayments_filteredOnTheSeller_addsUpEachMethodOfTheOpenDay`, `day-payments.spec.ts` | ☐ | ✅ main |
| 11 | Droits | sans jeton, livreur | 401, 403 | `DayClosingCountIT.saveCounts_withoutToken_returns401`, `saveCounts_deliveryDriver_return403` | ☐ | — |
| 12 | Téléphone | 390 px | une fiche par article, rien ne déborde | — | — | ✅ main |

## Résultat de l'exécution

- 24/12/2026, à la main : application réelle et PostgreSQL 16 sur une base de démonstration, comptages commencés avec la
  v1.6.0 puis finis avec cette version. Clôture faite par une vendeuse jusqu'au verrouillage.
- Tests automatiques : compilés, **non exécutés** ; à lancer en CI.

## Anomalies

- Marges décalées sur téléphone au premier essai : corrigé.
