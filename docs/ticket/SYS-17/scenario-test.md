# Scénario de test — SYS-17 · Aucune vente perdue pendant une coupure, sessions qui tiennent

Statut : tests automatiques écrits, ☐ à lancer en CI · Vérifié à la main le 24/12/2026 · [description](description.md) · [guide](guide.md)

## Pré-requis

- Migration `2026_12_24-70-changelog.sql` ; journée ouverte ; un administrateur, une vendeuse, un livreur.
- Statuts : ☐ = test automatique non exécuté ; ✅ main = passé à la main sur l'application (voir « Résultat »).

## File d'attente

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 1 | Longue coupure | 2 ventes, serveur arrêté 34 s | « 2 saisies en attente d'envoi », rien à traiter | `outbox-service.spec.ts` « should keep an entry pending however long… » | ☐ | ✅ main |
| 1b | Retour du serveur | mêmes ventes | parties seules, une fois chacune | idem | ☐ | ✅ main |
| 1c | Clôture derrière une vente | vente puis verrouillage | le verrouillage attend | `outbox-order.spec.ts` « should never let an operation, day closing included… » | ☐ | — |
| 1d | Erreur interne répétée | 5 fois 500 | à traiter, la suivante part | `outbox-refusal.spec.ts` « should hand over an entry… » | ☐ | — |
| 1e | Saisie d'une ancienne version | `FAILED` après une coupure | remise en attente | `outbox-refusal.spec.ts` « should put back in the queue… » | ☐ | — |
| 1f | Essai à la demande | « Essayer maintenant » | envoi immédiat | `outbox-refusal.spec.ts` « should try at once on demand » | ☐ | ✅ main |
| 8 | Wi-Fi coupé sur le poste | `localhost` | pas « Hors ligne », la vente passe | `connectivity-service.spec.ts` | ☐ | ✅ main |

## Page Synchronisation et clôture

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 2 | Saisie d'un autre compte | vente de la vendeuse, clôture par l'administrateur | verrouillage impossible, lien vers Synchronisation | `day-close-lock.spec.ts` « should keep the lock disabled while this device holds… » | ☐ | ✅ main |
| 2b | Bandeau | même cas | « 1 saisie d'un autre compte », pas « Synchronisé » | `sync-status.spec.ts` | ☐ | ✅ main |
| 3 | Contenu lisible | 2 savons, 24 000 Ar | « Vente : 2 × Savon coco · 24 000 Ar », aucune adresse | `sync-page.spec.ts`, `entry-description.spec.ts` | ☐ | ✅ main (sans montant) |
| 4 | Abandon | confirmer | une ligne au journal, aucune vente | `outbox-refusal.spec.ts`, `DiscardedEntryIT.traceDiscard_anyRole_writesOneJournalLineInItsOwnName` | ☐ | ✅ main |
| 4b | Trace refusée | sans jeton ; 251 caractères | 401 ; 422 | `DiscardedEntryIT` | ☐ | ✅ main |
| 4c | Droit d'abandonner | vendeuse, saisie d'une collègue | impossible ; possible pour l'administrateur | `outbox-refusal.spec.ts` « should show the entries of another account… » | ☐ | ✅ main (administrateur) |

## Saisie d'un autre jour

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 5 | Vente d'hier envoyée aujourd'hui | saisie le 23, envoyée le 24 | 409 `LATE_ENTRY`, rien d'enregistré, annonce à l'écran | `LateEntryIT.replay_entryOfAnotherDay_returns409LateEntryAndRecordsNothing` | ☐ | ✅ main |
| 5b | Acceptée | « Compter sur aujourd'hui » | une seule vente, une ligne au journal | `LateEntryIT.replay_sameKeyOnceAccepted_recordsItTodayAndTracesIt` | ☐ | ✅ main |
| 5c | Journée d'hier verrouillée | même vente | le message le dit | `LateEntryServiceImplTest.checkOperation_saleOfALockedDay_isRefusedAndSaysWhatToDo` | ☐ | — |
| 5d | Journée du jour déjà verrouillée | vente du matin | 409, « elle n'y est pas comptée » | `LateEntryServiceImplTest.checkOperation_madeTodayOnceTheDayIsLocked_saysItIsNotCounted` | ☐ | — |
| 5e | Minuit | saisie à 00:30 | comptée ce jour-là | `LateEntryServiceImplTest.checkOperation_acceptedOrMadeToday_passes` | ☐ | — |
| 5f | Clôture d'hier sans date | rejouée | refusée même acceptée | `LateEntryIT.replay_dayStepOfAnotherDay_isRefusedUnlessItNamesItsDay` | ☐ | ✅ main |

## Sessions

| # | Cas | Exemple | Résultat attendu | Test | Auto | Main |
|---|---|---|---|---|---|---|
| 6 | Même jeton, onglets simultanés | 6 requêtes | 200 partout, aucun 409 | `AuthSecurityIT.refresh_sameCookieFromTwoTabs_keepsBothSignedIn`, `AuthServiceImplTest.refresh_tokenRotatedByAnotherTabMeanwhile_opensANewTokenInsteadOfAConflict` | ☐ | ✅ main |
| 6b | Après la fenêtre | 31 s | 401, session fermée | `AuthSecurityIT.refresh_cookieReusedAfterTheGraceWindow_isRejectedAndRevokesTheWholeSession` | ☐ | ✅ main |
| 6c | Après déconnexion | dans la fenêtre | 401 | `AuthSecurityIT.refresh_rotatedCookieAfterLogout_returns401EvenInTheGraceWindow` | ☐ | ✅ main |
| 7 | Bon mot de passe pendant le blocage | 5 échecs puis le bon | 401, heure de fin inchangée | `AuthSecurityIT.login_afterFiveFailures_locksTheAccountEvenWithTheRightPassword` | ☐ | ✅ main |
| 7b | Mauvais mot de passe pendant le blocage | — | compte comme un échec | `AuthServiceImplTest.login_wrongPasswordOnLockedAccount_stillCountsAsAFailure` | ☐ | — |
| 7c | Compte inconnu | — | même message | `login-page.spec.ts`, `AuthServiceImplTest.login_unknownEmail_throwsSameBadCredentialsAndComparesAgainstDummyHash` | ☐ | ✅ main |

## Recette manuelle

| # | Étape | Attendu | Statut |
|---|---|---|---|
| R1 | Arrêter le serveur, faire 2 ventes, attendre une minute, le relancer | « 2 saisies en attente », puis « Synchronisé » ; 2 ventes en plus | 🧪 |
| R2 | Une vente en attente, changer de compte, ouvrir la clôture | bouton de verrouillage inactif, lien vers Synchronisation | 🧪 |

## Résultat de l'exécution

- 24/12/2026 : tests automatiques **à lancer** (CI). Compilation, spotless, tsc, ESLint, Prettier et `ng build` : passés.
- 24/12/2026 : passé à la main avec un PostgreSQL jetable et un navigateur piloté ; serveur tué pendant les ventes.
