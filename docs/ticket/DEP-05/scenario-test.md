# Scénario de test — DEP-05 · Corriger un montant reçu mal tapé

[description](description.md) · [guide](guide.md)

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Corriger après la clôture | 29 000 préparés, 28 820 tapés, puis 28 500 | montant changé, écart −500, caisse identique | `WithdrawalCorrectionIT.correct_dayClosed_movesTheGapAndNoTill` | ✅ | ✅ main |
| 2 | Le bon montant est le préparé | 28 820 → 29 000 | plus d'écart à vérifier, motif gardé | `WithdrawalCorrectionIT.correct_wholeAmount_closesTheGapWithTheMotive`, `ClosingHandOverGapsTest.correct_wholeAmountReceived_closesTheGapWithTheMotive` | ✅ | ✅ main |
| 3 | Pas d'écart avant, un écart après | 29 000 → 28 500 | l'écart est créé, au nom de la vendeuse | `ClosingHandOverGapsTest.correct_noGapBefore_createsItOnlyWhenTheAmountsDiffer` | ✅ | ✅ main |
| 4 | Écart déjà vérifié | décision prise, puis correction | repasse « à vérifier » | `ClosingHandOverGapsTest.correct_reviewedGap_followsTheAmountAndWaitsAgain` | ✅ | — |
| 5 | Journal | 92 942 → 929 420 | les deux montants et le motif | `WithdrawalPreparationServiceImplTest.correct_anotherAmount_tracesBothAmountsAndMovesTheGap` | ✅ | ✅ main |
| 6 | Même montant | 340 420 → 340 420 | 422, rien ne change | `WithdrawalPreparationServiceImplTest.correct_sameAmount_throwsBusinessExceptionWithoutTrace` | ✅ | ✅ main |
| 7 | Saisie invalide | −1, vide, 3 décimales, motif vide ou de 201 caractères | 422 | `WithdrawalCorrectionIT.correct_invalidBody_returns422AndChangesNothing` | ✅ | ✅ main |
| 8 | Direct, préparé ou annulé | DEC-0001, DEC-0011, DEC-0009 | 409 avec la raison | `WithdrawalTest.correctReceived_directPreparedOrCancelled_throwsConflictException` | ✅ | ✅ main |
| 9 | Inconnu | identifiant au hasard | 404 | `WithdrawalCorrectionIT.correct_unknownOrCancelled_returns404Or409` | ✅ | ✅ main |
| 10 | Droits | sans jeton, vendeuse, livreur | 401, 403, 403 | `WithdrawalCorrectionIT.correct_withoutTokenOrNotAdministrator_isRefused` | ✅ | ✅ main (sauf livreur) |
| 11 | Bouton | liste mélangée | seulement sur une remise confirmée | `withdrawals-page.spec.ts` « corrige une remise confirmée seulement » | ✅ | ✅ main |
| 12 | Fenêtre de correction | 1 366 px et 390 px | l'effet sur l'écart se lit avant d'enregistrer, rien ne dépasse | `withdrawal-correct-dialog.spec.ts` | ✅ | ✅ main |
| 13 | Refus du serveur | 409 | message dans la fenêtre, saisie gardée | `withdrawal-correct-dialog.spec.ts` « garde la saisie et le message » | ✅ | — |

## Résultat de l'exécution

- À la main, le 26/12/2026 : application réelle et PostgreSQL 16, cinq corrections sur DEC-0007 et DEC-0011, journées
  clôturées. Caisses du 23 et du 25/12 relues avant et après : identiques.
- Tests automatiques : passés dans la CI de la PR 347, le 26/12/2026.
