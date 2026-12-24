# Scénario de test — DEP-02 · Décaissement

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Journée ouverte avec des ventes en espèces ; une vendeuse et un administrateur.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Décaissement en journée | attendu 867 000, remis 300 000 | attendu 567 000, net inchangé à 874 000 | `ExpenseIT.recordWithdrawal_seller_lowersTheTillButNotTheNetOfTheDay` | ☐ | ✅ main |
| 2 | Total des dépenses | 33 000 dépensés, 500 000 remis | total 33 000, remis 500 000 | `ExpenseServiceImplTest.getSummary_severalMethods_groupsByCategoryAndKeepsTheWithdrawalsApart` | ☐ | ✅ main |
| 3 | Personne absente, vide, ou MVola | « Remis à » vide | 422, rien n'est enregistré | `ExpenseIT.recordWithdrawal_notInCashOrToNobody_returns422` | ☐ | ✅ main |
| 4 | Formulaire | décaissement puis dépense | catégorie et règlement cachés, champs obligatoires échangés | `expense-form.spec.ts` « enregistre l'argent remis au chef… », « redemande le motif… » | ☐ | ✅ main |
| 5 | Caisse déjà comptée | décaissement après le comptage | « La caisse a bougé », recompter | `DayClosingCashTest`, `ClosingCashFreezerTest` | ☐ | ✅ main |
| 6 | Verrouillage | 25 000 dépensés, 75 000 remis | montants figés, nommés au journal | `ClosingCashFreezerTest.freeze_cashExpensesAndWithdrawals_areFrozenAndNamedInTheJournal` | ☐ | — |
| 7 | Clôture à l'écran | 300 000 remis | ligne « Décaissements déduits » −300 000 Ar | `day-close-cash.spec.ts` « should show the cash handed over… » | ☐ | ✅ main |
| 8 | Cloche | saisi par la vendeuse | l'administrateur voit montant, personne et auteur | `notification-sources.spec.ts` « dit combien, à qui et qui a saisi » | ☐ | ✅ main |
| 9 | Annulation | vendeuse, puis administrateur | 403, puis la caisse remonte ; 409 une fois la journée fermée | `ExpenseIT.cancelExpense_*` (DEP-01, même code) | ☐ | — |
| 10 | Droits | sans jeton, livreur | 401, 403 | `ExpenseIT.expenses_*` (DEP-01) | ☐ | — |
| 11 | Hors ligne | pas de réseau | « en attente du réseau », envoyé au retour | `expense-form.spec.ts` | ☐ | — |

## Résultat de l'exécution

- 24/12/2026, à la main : application réelle et PostgreSQL 16 sur une base de démonstration, migration passée sur une
  base déjà remplie ; écrans vus à 1366 et 390 px.
- Tests automatiques : compilés, **non exécutés** ; à lancer en CI.

## Anomalies

- Aucune ouverte.
