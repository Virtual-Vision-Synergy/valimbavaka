# Scénario de test — DEP-04 · Préparer un décaissement à la clôture

[description](description.md) · [guide](guide.md)

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Préparer | compté 9 000, préparé 7 000 | fond 2 000, attendu inchangé | `DayClosingPreparationIT.prepare_seller_putsTheCashAsideAndKeepsTheCount` | ✅ | ✅ main |
| 2 | Montant refusé | plus que le compté, 0, négatif, vide | 422, rien enregistré | `DayClosingPreparationIT.prepare_invalidAmount_returns422AndSavesNothing` | ✅ | ✅ main |
| 3 | Doublon | deux préparations le même soir | 409 | `DayClosingPreparationIT.prepare_twice_returns409` | ✅ | ✅ main |
| 4 | Journée fermée | préparer après le verrouillage | 409 | `DayClosingPreparationIT.prepare_dayClosed_returns409` | ✅ | ✅ main |
| 5 | Droits | sans jeton, livreur | 401, 403 | `DayClosingPreparationIT.preparations_withoutToken_return401`, `preparations_deliveryDriver_return403` | ✅ | ✅ main |
| 6 | Recompter sans le préparé | préparé 7 000, compté 2 000 | 422, « Comptez aussi l'argent préparé » | `DayClosingPreparationIT.saveCash_countWithoutThePreparedCash_returns422` | ✅ | ✅ main |
| 7 | Annuler avant le verrouillage | vendeuse | argent revenu, on peut préparer à nouveau | `DayClosingPreparationIT.cancel_seller_putsTheCashBackOnceAndMayPrepareAgain` | ✅ | ✅ main |
| 8 | Confirmer un autre montant | préparé 7 000, reçu 6 500 | Effectué, écart −500 à vérifier | `DayClosingPreparationIT.confirm_lessThanPrepared_isAGapInTheNameOfTheSeller` | ✅ | ✅ main |
| 9 | Nom de l'écart | préparé par la vendeuse, ou par l'administrateur qui confirme | à vérifier, ou déjà vérifié | `ClosingHandOverGapsTest` | ✅ | ✅ main |
| 10 | Annuler après le verrouillage | administrateur, le lendemain | argent dans la caisse du jour ouvert | `DayClosingPreparationIT.cancelWithdrawal_preparedYesterday_comesBackInTheTillOfToday` | ✅ | ✅ main |
| 11 | Lendemain | fond 34 000 gardé | fond du matin 34 000, pas de « Pas encore remis hier » | `DayClosingCashTest.count_cashPrepared_staysOutOfTheNextDay` | ✅ | ✅ main |
| 12 | Vente après la préparation | une vente en espèces de plus | à recompter, préparation gardée | — | — | ✅ main |
| 13 | Écran de clôture | compté 486 500, fond du matin 50 000 | 436 500 proposé, fond de demain 50 000 | `day-close-preparation.spec.ts` | ✅ | ✅ main |
| 14 | Rappel avant de verrouiller | rien de préparé | avertissement avec la caisse et le montant | `day-close-lock.spec.ts` « should recall before the lock… » | ✅ | ✅ main |
| 15 | Page Décaissements | remise en attente | montant reçu vide au départ, manque affiché | `withdrawals-page.spec.ts` « confirme une remise… » | ✅ | ✅ main |
| 16 | Notification | préparé, pas confirmé | montant, personne et date | `notification-sources.spec.ts` « rappelle l'argent préparé… » | ✅ | ✅ main |

## Parcours joué sur l'application (26/12/2026)

1. Veille fermée avec l'ancienne version : fond 34 000 et 310 420 « pas encore remis ».
2. Ventes et dépense du jour, 379 420 comptés. La vendeuse prépare 345 420 au téléphone : fond de demain 34 000.
3. Verrouillage. Le lendemain, la caisse commence à 34 000, sans « Pas encore remis hier ».
4. L'administrateur confirme 340 420 reçus : écart −5 000 au nom de la vendeuse, caisse du jour inchangée.
5. Deuxième soir : manque de 1 000 et 15 000 préparés. Le lendemain, l'administrateur annule : 15 000 reviennent en caisse.

## Résultat de l'exécution

- À la main : application réelle et PostgreSQL 16, sur ordinateur et à 390 px. Migration et retour arrière joués sur une
  base déjà remplie.
- Tests automatiques : verts en CI sur la PR #337, le 26/12/2026.
