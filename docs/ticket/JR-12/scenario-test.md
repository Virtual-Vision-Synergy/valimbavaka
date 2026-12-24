# Scénario de test — JR-12 · Fond de caisse gardé et reste à remettre au chef

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Journée ouverte avec des ventes en espèces ; un administrateur et une vendeuse.

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Fond gardé | compté 550, fond 50 | à remettre 500 | `DayClosingCashTest.count_floatKept_leavesTheRestToHandOverAndEverythingToTheNextDay` | ☐ | ✅ main |
| 2 | Champ vide | compté 450 | fond 450, à remettre 0 | `DayClosingCashTest.count_anyAmount_staysInTheTillForTheNextDay` | ☐ | — |
| 3 | Fond trop grand ou négatif | compté 100, fond 100,01 ou −1 | 422 ; champ en erreur | `DayClosingCashIT.saveCash_invalidAmountOrDuplicateOrEmpty_returns422`, `closing-cash-state.spec.ts` « should refuse a float above… » | ☐ | ✅ main |
| 4 | Seul le fond change | fond 50 puis 60 | nouvel enregistrement | `DayClosingCashTest.count_anotherFloatOnly_isAChange` | ☐ | — |
| 5 | Remise après le comptage | compté 550, remis 500 | compté 50, écart 0, à remettre 0 | `DayClosingCashTest.settle_cashHandedOverAfterTheCount_leavesTheCountedCashWithoutGap` | ☐ | ✅ main |
| 6 | Remise plus grande que prévu | reste 500, remis 520 | fond 30 | `DayClosingCashTest.settle_moreHandedOverThanPlanned_takesTheRestFromTheFloat` | ☐ | — |
| 7 | Écart déjà expliqué | manque 5, remis 100 | manque 5, explication gardée | `DayClosingCashTest.settle_gapExplained_keepsTheGapAndItsExplanation` | ☐ | — |
| 8 | Compté après le départ de l'argent | manque 300, remis 300 | recompter | `DayClosingCashTest.settle_countAlreadyShortOfTheCashHandedOver_asksForANewCount` | ☐ | — |
| 9 | Vente après le comptage | une vente et une remise | recompter | `DayClosingCashTest.settle_saleAfterTheCount_asksForANewCount` | ☐ | — |
| 10 | Remise avant d'enregistrer le comptage | 874 000 tapés, 100 000 remis | 774 000, écart 0 | `closing-cash-state.spec.ts` « should take the cash handed over off the typed count » | ☐ | ✅ main |
| 11 | Montant proposé | reste 436 500 | formulaire prérempli | `day-close-cash.spec.ts` « should offer to record what is to hand over… » | ☐ | ✅ main |
| 12 | Verrouillage | compté 9 000, fond 2 000 | fond 2 000, à remettre 7 000 figés | `DayClosingCashIT.lock_floatKept_leavesTheRestToHandOver` | ☐ | — |
| 13 | Lendemain, reste non remis | fond 50 000, reste 300 000 | la journée commence à 350 000, dont 300 000 pas encore remis | `DayClosingCashIT.getCash_restNotHandedOverYesterday_startsTheDayWithTheFloatAndTheRest` | ☐ | — |
| 14 | Calcul affiché | vendeuse | fond, encaissé, décaissé, attendu | `day-close-cash.spec.ts` « should show how the expected cash is made » | ☐ | ✅ main |

## Résultat de l'exécution

- 24/12/2026, à la main : application réelle et PostgreSQL 16 sur une base de démonstration. Attendu 874 000, compté
  874 000, fond 50 000 ; 100 000 remis avant l'enregistrement, 724 000 après : attendu 50 000, compté 50 000, écart 0.
  Écran vu à 1 366 et 390 px, sans débordement.
- Tests automatiques : compilés, **non exécutés** ; à lancer en CI.

## Anomalies

- Aucune ouverte.
