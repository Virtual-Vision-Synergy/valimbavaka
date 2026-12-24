# Scénario de test — SRV-05 · Prestations encaissées et retours de shooting partiels

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Migration `2026_12_24-50-changelog.sql` ; journée du jour ouverte ; un administrateur, une vendeuse.
- Un soin à 35 000 Ar, recette 0,015 L d'huile ; du stock d'huile au salon, des savons (pièce) à la boutique.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Paiement et caisse

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Moyen absent | ancienne application | `CASH`, espèces attendues +35 000 | `ServiceCancellationIT.recordService_cashAndMobileMoney_enterTheShopTillOnly`, `ServiceRecordPolicyTest` | ☐ | ✅ main |
| 1b | MVola | même soin | autres moyens +35 000, espèces inchangées, caisse du salon inchangée | `ServiceCancellationIT` (cas 1), `ServicePaymentServiceImplTest.getPaymentTotals_twoMethods_areBothInTheShopTill` | ☐ | ✅ main |
| 1c | Avec des ventes et une dépense | 20 000 + 35 000 − 5 000 | 50 000 attendus | `ClosingCashReaderServicesTest.totals_salesAndServices_areAddedInTheSameTill` | ☐ | — |
| 1d | Ancienne prestation | moyen vide | hors caisse, « Paiement non saisi » | `ServiceCancellationIT.recordService_beforeThePaymentMethodExisted_staysOutOfTheCash`, `services-page.spec.ts` | ☐ | ✅ main |
| 1e | Moyen inconnu | `ON_DELIVERY` | 400 | `ServiceCancellationIT.recordService_unknownPaymentMethod_returns400` | ☐ | ✅ main |
| 1f | Écran | MVola, puis prestation suivante | MVola envoyé, puis retour aux espèces | `salon-form.spec.ts` « envoie le moyen de paiement choisi… » | ☐ | ✅ main |
| 2 | Journée non ouverte ou clôturée | — | 409, rien d'écrit | `ServiceCancellationIT.recordService_dayClosed_returns409AndWritesNothing`, `ServiceRecordServiceImplTest.recordService_dayNotOpen_isRefusedBeforeAnythingIsWritten` | ☐ | ✅ main |

## Annulation et recette

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 3 | Administrateur | « Saisie deux fois » | stock, commission et caisse remis, journal avec le motif | `ServiceCancellationIT.cancelService_administrator_putsBackStockMoneyAndCommissionOnce`, `ServiceCancellationServiceImplTest` | ☐ | ✅ main |
| 3b | Deux fois, ou 5 à la fois | — | une seule passe, 409 ensuite | `ServiceCancellationServiceImplTest.cancelService_alreadyCancelled_throwsConflictWithoutASecondStockMovement` | ☐ | ✅ main |
| 3c | Journée verrouillée | aussi pendant le verrouillage | 409 « La journée du JJ/MM/AAAA est déjà clôturée. » | `ServiceCancellationIT.cancelService_dayClosed_returns409AndKeepsTheService` | ☐ | ✅ main |
| 3d | Droits | sans jeton ; vendeuse | 401 ; 403 | `ServiceCancellationIT.cancelService_withoutToken_returns401`, `cancelService_seller_returns403` | ☐ | ✅ main |
| 3e | Motif, identifiant | vide, 201 caractères ; inconnu | 422 ; 404 | `ServiceCancellationIT.cancelService_blankOrTooLongReason_returns422`, `cancelService_unknownId_returns404` | ☐ | ✅ main |
| 3f | Consommation salon de la clôture | prestation annulée | disparaît des deux côtés | `ClosingSalonConsumptionIT.getSalonConsumption_cancelledService_disappearsFromBothSides` | ☐ | ✅ main |
| 3g | Écran | refus du serveur | message dans le dialogue, saisie gardée | `service-day-panel.spec.ts` | ☐ | — |
| 4 | Au-dessus de la recette | 0,15 L au lieu de 0,015 L | 201, signalé à l'administrateur et au journal | `ServiceCancellationIT.recordService_aboveTheRecipe_isRecordedAndFlagged`, `service-day-panel.spec.ts` | ☐ | ✅ main |
| 4b | Hors recette | gants | signalé « hors recette » | `ServiceRecordPolicyTest.draft_productOutsideTheRecipe_isAboveRecipeFromZero` | ☐ | — |
| 4c | Vendeuse | sa liste du jour | ni signalement ni annulation | `service-day-panel.spec.ts` | ☐ | ✅ main |
| 4d | Autre jour | 01/12/2026 | liste de ce jour | `ServiceCancellationIT.getServiceRecords_ofOneDay_keepsTheCancelledOnes` | ☐ | ✅ main |

## Retour de shooting

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 5 | En deux fois | 5 sortis : 2 rendus, 1 cassé ; puis 1 rendu, 1 perdu | stock +2 puis +1 ; Sorti puis Réintégré ; 2 lignes au journal | `ShootingReturnIT.returnShooting_partlyBrokenAndLost_onlyWhatIsReturnedComesBack` | ☐ | ✅ main |
| 5b | Trop, vide, doublon, étranger, négatif | 6 sur 5 ; 4 + 1 + 1 | 422 avec l'article nommé, stock inchangé | `ShootingReturnIT.returnShooting_invalidQuantities_return422AndChangeNothing`, `ShootingTest`, `ShootingPolicyTest` | ☐ | ✅ main |
| 5c | 5 retours à la fois | même contenu | un seul passe | — (à la main) | — | ✅ main |
| 5d | Sans corps | ancienne application | tout ce qui est dehors est rendu | `ShootingPolicyTest.settlements_withoutRequest_returnsEverythingStillOut`, `ShootingReturnIT` | ☐ | ✅ main |
| 5e | Vendeuse | — | 403 | `ShootingSecurityIT.returnShooting_withSellerRole_returns403AndKeepsTheExitOut` | ☐ | ✅ main |
| 5f | Écran | 1 cassé sur 5 | rendu passe à 4 ; bouton bloqué au-delà de 5 | `shooting-return-dialog.spec.ts`, `shooting-list.spec.ts` | ☐ | ✅ main |
| 6 | Demi-pièce | sortie de 0,5 savon ; retour de 0,5 rendu, cassé ou perdu | 422 « se compte à la pièce » | `ShootingPolicyTest.draft_halfAPiece_throwsBusinessExceptionNamingTheArticle`, `settlements_halfAPieceReturnedBrokenOrLost_throwsBusinessException` | ☐ | ✅ main |
| 6b | Ancienne sortie de 0,5 | rendue | acceptée | `ShootingPolicyTest.settlements_exitRecordedWithAFractionBeforeTheRule_canStillBeClosed` | ☐ | — |

## Recette manuelle

| # | Étape | Attendu | Statut |
|---|---|---|---|
| R1 | Vendeuse : une prestation en espèces, une en MVola, puis clôture | les deux montants sont à la bonne place dans la caisse de la boutique | 🧪 |
| R2 | Administrateur : annuler l'une des deux avec un motif | « Annulée », total et caisse diminués, stock revenu | 🧪 |
| R3 | Administrateur : sortie de 5 articles, 3 rendus, 1 cassé, 1 perdu | stock +3, sortie Réintégrée avec le détail | 🧪 |
| R4 | Clôture verrouillée, puis annuler une prestation du jour | refus avec la date de la journée | 🧪 |

## Résultat de l'exécution

- 24/12/2026, à la main : application réelle et PostgreSQL 16 sur une base jetable ; API (46 contrôles), écran PC
  (1366 px) et téléphone (390 px), vrai verrouillage de la journée.
- Migration : annulée par ses blocs de retour, puis rejouée sur d'anciennes données (moyen vide, sorties déjà réintégrées).
- Tests automatiques : compilés, **non exécutés** ; à lancer en CI.

## Anomalies

- Aucune.
