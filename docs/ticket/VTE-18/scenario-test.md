# Scénario de test — VTE-18 · Ventes faites sans réseau au bon prix

Statut : tests automatiques passés en CI le 28/12/2026 · Vérifié à la main le 28/12/2026 · [description](description.md) · [guide](guide.md)

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Code terminé pendant la coupure | 2 savons à 8 500 Ar, code 20 % | 13 600 Ar, utilisation comptée | `PromotionReplayTest.priceBasketAt_codeEndedSinceTheSale_stillGivesItsDiscount`, `SaleReplayIT.createSale_codeEndedDuringTheCut_isAcceptedAtThePricePaid` | ✅ | — |
| 2 | Code arrêté après la vente | baume 8 000 Ar, code 20 %, arrêté avant le retour du réseau | 6 400 Ar enregistrés | `PromotionReplayTest.priceBasketAt_codeStoppedAfterTheSale_stillGivesItsDiscount` | ✅ | ✅ main |
| 3 | Code déjà terminé ou arrêté avant la vente | arrêté 5 min avant | 422 | `PromotionReplayTest.priceBasketAt_codeStoppedBeforeTheSale_isRefused`, `PromotionReplayTest.priceBasketAt_codeEndedBeforeTheSale_isRefused` | ✅ | — |
| 4 | Limite du code atteinte pendant la coupure | limite 1, déjà utilisée | acceptée, 2 utilisations | `PromotionReplayTest.priceBasketAt_limitReachedSinceTheSale_stillGivesTheDiscountOfTheCode`, `SaleReplayIT.createSale_limitOfTheCodeReachedDuringTheCut_isAcceptedAndCounted` | ✅ | — |
| 5 | Promotion automatique terminée ou arrêtée | 10 % sur 17 000 Ar | 15 300 Ar | `SaleReplayIT.createSale_automaticPromotionEndedOrStoppedDuringTheCut_isStillApplied` | ✅ | — |
| 6 | Code et promotion automatique | 10 % contre 15 % | la plus avantageuse, une seule | `PromotionReplayTest.priceBasketAt_automaticPromotionOfTheSaleDay_winsWhenItGivesMore` | ✅ | — |
| 7 | Prix changé pendant la coupure | 7 000 Ar affichés, 8 000 Ar au serveur | 8 000 Ar, message au poste, écart de 1 000 Ar au journal | `SaleReplayIT.createSale_priceChangedDuringTheCut_isRecordedAtTheServerPriceAndTraced`, `SaleLedgerTest.traceDifference_displayedLessThanRecorded_saysWhatIsMissingAndWhen`, `outbox-reload.spec.ts` « should tell or not when the sale comes back with %s (VTE-18) », `sync-status.spec.ts` « should tell when a sale made offline is recorded at another amount than the one paid » | ✅ | ✅ main |
| 8 | Même montant, arrondi, montant inconnu | écart de 0,40 Ar | aucun message, aucune trace | `SaleLedgerTest.traceDifference_sameAmountRoundingOrUnknown_tracesNothing` | ✅ | ✅ main |
| 9 | Vente en direct avec un code terminé | — | 422, comme avant | `SaleReplayIT.createSale_sameCodeOnASaleMadeNow_isStillRefused` | ✅ | — |
| 10 | Total affiché inventé | 1 Ar sur une vente de 17 000 Ar | 17 000 Ar : le champ ne fixe pas le prix | `SaleReplayIT.createSale_displayedTotalOnASaleMadeNow_neverSetsThePriceNorTracesAnything` | ✅ | — |
| 11 | Total affiché négatif | -1 | 422 | `SaleReplayIT.createSale_negativeDisplayedTotal_isRefused` | ✅ | — |
| 12 | Horloge du poste en avance | 400 jours | promotions de maintenant | `PromotionReplayTest.priceBasketAt_tillClockInTheFuture_usesThePromotionsOfNow` | ✅ | — |
| 13 | Total envoyé par la caisse | 2 × 8 500 Ar | 17 000 | `finished-sale.spec.ts` « envoie le net affiché, pour que le serveur signale un écart après une coupure (VTE-18) » | ✅ | ✅ main |
| 14 | Téléphone | 390 px | message lisible, rien ne dépasse | — | — | ✅ main |
| 15 | Ticket abandonné très long | 15 articles, 525 000 Ar | le journal garde le début et le montant | `outbox-entry.spec.ts` « coupe un ticket très long au milieu et garde le montant à la fin (VTE-18) » | ☐ | — |

## Résultat de l'exécution

- À la main, le 28/12/2026 : application réelle et PostgreSQL 16, compte vendeuse, réseau coupé puis rétabli,
  1 366 px et 390 px.
- Tests automatiques : passés en CI le 28/12/2026 (PR #365).
