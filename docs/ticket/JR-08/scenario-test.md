# Scénario de test — JR-08 · Clôture : corriger le stock selon le comptage du soir

Statut : tests automatiques à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Écart motivé, journée en cours | 10 en stock, 8 comptés, perte | stock 8 après le verrouillage | `DayClosingLockIT.lock_gapWithReason_bringsTheStockToTheCountAndKeepsShowingTheGap` | ☐ | ✅ main |
| 1b | Lignes sans écart, stock trouvé en plus | −2, 0, +1 | deux mouvements seulement | `ClosingStockCorrectorTest.correct_today_recordsOnlyTheLinesThatChangeTheStock` | ☐ | ☐ |
| 2 | Clôture relue après le verrouillage | 8 comptés pour 10 | théorique 10, compté 8, motif gardé | `DayClosingLockIT` (cas 1), `DayClosingServiceImplTest.getClosing_stockCorrectedByItsOwnLock_keepsTheTheoreticalOfTheCount` | ☐ | ✅ main |
| 2b | Journal | perte de 2 | « … (ART-0031 -2 LOSS), stock corrigé pour 1 ligne(s) » | `DayClosingLockServiceImplTest.lock_gapCounted_bringsTheStockToTheCountAndSaysSoInTheJournal` | ☐ | ✅ main |
| 3 | Confirmation | une ligne avec écart | « Le stock de 1 ligne prendra la quantité comptée… » | `day-close-lock.spec.ts` « should announce how many lines of stock the lock will correct » | ☐ | ✅ main |
| 4 | Journée oubliée | hier, 38 comptés pour 40 | verrouillée, stock inchangé | `ClosingStockCorrectorTest.correct_forgottenDay_leavesTheStock` | ☐ | ✅ main |
| 4b | Autour de minuit | 22:30 UTC, déjà demain à Madagascar | le jour malgache fait foi | `ClosingStockCorrectorTest.correct_today_recordsOnlyTheLinesThatChangeTheStock` | ☐ | ☐ |

## Sécurité et erreurs

- Aucune route ni aucun droit modifié : 401, 403, 409 et 422 du verrouillage restent couverts par `DayClosingLockIT`.
- Un verrouillage refusé (ligne non comptée, écart sans motif, espèces manquantes) n'écrit aucun mouvement.

## Résultat de l'exécution

- À la main le 24/12/2026, sur une base de démonstration, vendeuse et administrateur : cas ✅ main ci-dessus.
- Tests automatiques : à lancer en CI.
