# Scénario de test — DEP-02 · Décaissement

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Journée ouverte avec des ventes en espèces ; une vendeuse, un administrateur et un livreur.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## Cas

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Décaissement en journée | attendu 847 000, remis 300 000 | attendu 547 000, dépenses et net inchangés | `WithdrawalIT.closingCash_withdrawal_isTakenOffItsOwnTillAndNeitherTheExpensesNorTheNet` | ☐ | ✅ main |
| 2 | Champs du serveur envoyés par le client | numéro, statut, jour | ignorés, tracé au journal | `WithdrawalIT.recordWithdrawal_administrator_ignoresTheServerFieldsAndTracesIt` | ☐ | — |
| 3 | Données refusées | montant 0, négatif, 3 décimales ; personne vide ou 101 caractères ; entrepôt | 422 | `WithdrawalIT.recordWithdrawal_invalidData_returns422` | ☐ | ✅ main |
| 4 | Journée fermée | saisie, puis annulation | 409 | `WithdrawalIT.recordWithdrawal_dayClosed_returns409`, `cancelWithdrawal_dayClosed_returns409` | ☐ | — |
| 5 | Annulation | vendeuse, administrateur, deux fois, inconnu | 403, la caisse remonte, 409, 404 | `WithdrawalIT.cancelWithdrawal_*`, `WithdrawalTest` | ☐ | ✅ main |
| 6 | Droits | sans jeton, livreur, vendeuse (DEP-03) | 401, 403 | `WithdrawalIT.withdrawals_withoutToken_return401`, `withdrawals_notAdministrator_return403` | ☐ | ✅ main |
| 7 | Liste, total, période | un annulé, période à l'envers, 367 jours | l'annulé reste dans la liste, hors du total ; 422 | `WithdrawalIT.getWithdrawals_*`, `WithdrawalServiceImplTest.getSummary_*` | ☐ | ✅ main |
| 8 | Formulaire | « Tout prendre » 530 000, puis 530 001 | montant rempli, puis avertissement | `withdrawal-form.spec.ts` (4 tests) | ☐ | ✅ main |
| 9 | Page | administrateur, retour du réseau | annulation d'un décaissement valable seulement, tout est relu | `withdrawals-page.spec.ts` | ☐ | ✅ main |
| 10 | Toute la vente prise à la clôture | attendu 486 500, tout pris | attendu 0, ligne « Décaissements déduits » | `day-close-cash.spec.ts` « should record the takings handed to the owner… » | ☐ | ✅ main |
| 11 | Fond de caisse | compté 485 000 | « Fond de caisse (reste de vente) » 485 000, rien à saisir | `day-close-cash.spec.ts` « should keep the counted cash… », `DayClosingCashTest.count_anyAmount_staysInTheTillForTheNextDay` | ☐ | ✅ main |
| 12 | Lendemain | 9 000 comptés et verrouillés | 9 000 gardés, fond du matin suivant | `DayClosingCashIT.lock_countedCash_staysInTheTillOfTheClosedDay`, `getCash_cashLeftByTheLastClosing_startsTheNextDayInItsOwnTillOnly` | ☐ | — |
| 13 | Verrouillage | 25 000 dépensés, 75 000 remis | montants figés, nommés au journal | `ClosingCashFreezerTest.freeze_cashExpensesAndWithdrawals_areFrozenAndNamedInTheJournal` | ☐ | — |
| 14 | Cloche | saisi par la vendeuse | l'administrateur voit montant, personne et auteur | `notification-sources.spec.ts` « dit combien, à qui et qui a saisi » | ☐ | ✅ main |
| 15 | Hors ligne | pas de réseau | « en attente du réseau », nommé dans Synchronisation | `withdrawal-form.spec.ts`, `entry-description.spec.ts` | ☐ | — |

## Résultat de l'exécution

- 24/12/2026, à la main : application réelle et PostgreSQL 16 sur une base de démonstration ; écrans vus à 1366 et 390 px.
- Tests automatiques : compilés, **non exécutés** ; à lancer en CI.

## Anomalies

- Aucune ouverte.
