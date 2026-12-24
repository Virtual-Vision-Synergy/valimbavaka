# Scénarios de test — JR-06 · Verrouillage de la clôture du jour

Statut : ✅ auto (CI verte le 12/11/2026), recette passée le 22/12/2026 · Ticket : [#93](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/93) · [description](description.md) · [guide](guide.md)

Convention (VVS V2.1) : tests backend `methode_scenario_resultatAttendu`, SUT nommé `sut`, Arrange / Act / Assert, Testcontainers PostgreSQL ; tests frontend Vitest sur le comportement visible.

## Pré-requis

| Élément | Valeur |
|---|---|
| Rôle(s) utilisé(s) | `ADMIN` (permission `days.close`, JR-04) ; `SELLER` et `DELIVERY_DRIVER` pour le refus |
| Données de départ | Journée du jour ouverte (JR-01) ; un article fini reçu à l'entrepôt (200 pièces) puis 10 pièces transférées à la boutique : théorique 10 ; le comptage du soir (JR-05) enregistré pour toutes les lignes |
| Tickets à avoir déployés avant | JNL-01 (journal), JR-01 / JR-02 (journée, reprise de la veille), JR-04 (réconciliation, permission), JR-05 (comptage et motifs) |

Le ticket ajoute `POST /api/v1/days/closing/lock` (sans corps, `days.close`). Au verrouillage le serveur **relit** la réconciliation d'aujourd'hui, vérifie que **chaque ligne est comptée** (sinon 422) et que **chaque écart a son motif** sur le théorique d'aujourd'hui (sinon 422), remplace les lignes de `day_closing_counts` dont le théorique a bougé depuis le comptage (le théorique est ainsi figé au verrouillage), passe la journée à `CLOSED`, écrit **une ligne de journal** (écarts compris) et renvoie la réconciliation. Une fois la journée `CLOSED`, vente, annulation de vente (donc avoir FAC-04 et annulation de livraison LIV-05), livraison réussie et comptage sont refusés en 409. Aucune migration : le statut `CLOSED` existe depuis JR-01.

## Scénarios issus des critères d'acceptation

Critère unique : « Un message confirme l'enregistrement et l'écart est consigné au journal. » Il est découpé en scénarios numérotés 1, 1 bis, etc.

| # | Critère d'acceptation | Étant donné / Quand / Alors | Résultat attendu | Test auto | OK |
|---|---|---|---|---|---|
| 1 | Verrouillage confirmé | Toutes les lignes comptées, aucun écart ; POST `/api/v1/days/closing/lock` | 200, `status` `CLOSED`, `businessDayId` renseigné ; la journée est `CLOSED` en base ; `GET /api/v1/days/closing` reste lisible (statut `CLOSED`) | `DayClosingLockIT.lock_everyLineCounted_returns200WithTheClosedDayAndKeepsTheClosingReadable`, `DayClosingLockServiceImplTest.lock_everyLineCountedAndJustified_closesTheDayAndWritesOneJournalLine` | ✅ auto |
| 1 bis | Écran : message de confirmation | Comptage enregistré ; clic sur « Verrouiller la journée » puis confirmation | `POST /api/v1/days/closing/lock` ; bandeau « Journée verrouillée à 18:42 · consultation seule. » et toast « Journée verrouillée à 18:42 : la clôture est enregistrée au journal. » ; bouton et saisies désactivés | `day-close-lock.spec.ts` « should enable the lock once every count is saved and lock the day with the server » | ✅ auto |
| 2 | L'écart est consigné au journal | Théorique 10, compté 8, motif `LOSS`, puis verrouillage | une ligne `UPDATE` sur `BUSINESS_DAY` : « Clôture de la journée du 11/11/2026 : 2 ligne(s) comptée(s), 1 écart(s) (ART-0031 -2 LOSS) » | `DayClosingLockIT.lock_gapWithReason_recordsTheGapsInTheJournal` (la base partagée peut porter d'autres écarts : l'IT vérifie que la ligne compte au moins un écart), `DayClosingLockServiceImplTest.lock_everyLineCountedAndJustified_closesTheDayAndWritesOneJournalLine` (libellé exact) | ✅ auto |
| 2 bis | Une seule ligne de journal | Verrouillage sans écart | exactement une ligne « Clôture de la journée du … » de plus | `DayClosingLockIT.lock_everyLineCounted_writesOneJournalLineOnTheDay` | ✅ auto |
| 3 | Ligne non comptée refuse le verrouillage | Une ligne de la clôture sans comptage enregistré | 422 `VALIDATION_FAILED`, « Toutes les lignes doivent être comptées avant le verrouillage : ART-0032. » ; la journée reste `OPEN`, aucune ligne de journal | `DayClosingLockIT.lock_lineNotCounted_returns422AndTheDayStaysOpen`, `DayClosingLockServiceImplTest.lock_lineNotCounted_throwsBusinessExceptionAndClosesNothing` | ✅ auto |
| 3 bis | Message lisible | 12 lignes non comptées | 10 références puis « et 2 autre(s) » | `DayClosingLockServiceImplTest.lock_moreThanTenNotCounted_listsTenAndCountsTheOthers` | ✅ auto |
| 4 | Vente après le comptage : l'écart est relu | Compté 10 = théorique 10 (sans motif), puis vente de 2 : théorique 8 | 422 « Un motif est obligatoire pour chaque écart : ART-0031. » ; après un nouveau comptage (compté 8) le verrouillage passe | `DayClosingLockIT.lock_saleAfterTheCountLeavesAGapWithoutReason_returns422ThenPassesOnceRecounted`, `DayClosingLockServiceImplTest.lock_saleAfterTheCount_theNewGapWithoutReasonRefusesTheLock` | ✅ auto |
| 4 bis | Vente après le comptage, motif déjà donné | Compté 8 motif `BREAKAGE` pour un théorique de 10 ; une vente de 1 : théorique 9 | 200 ; la ligne est remplacée : théorique figé 9, motif gardé, `counted_at` = heure du verrouillage | `DayClosingLockServiceImplTest.lock_saleAfterTheCountWithTheReasonAlreadyGiven_freezesTheNewTheoretical` | ✅ auto |
| 4 ter | Vente qui supprime l'écart | Compté 8 motif `BREAKAGE` pour 10 ; deux ventes : théorique 8 | 200 ; théorique figé 8, motif effacé (contrainte `ck_day_closing_counts_reason_gap`) | `DayClosingLockIT.lock_saleAfterTheCountRemovesTheGap_freezesTheNewTheoreticalAndClearsTheReason`, `DayClosingLockServiceImplTest.lock_saleAfterTheCountRemovesTheGap_clearsTheReason` | ✅ auto |
| 4 quater | Comptages déjà à jour | Rien n'a bougé depuis le comptage | 200 ; aucune ligne de comptage réécrite | `DayClosingLockServiceImplTest.lock_countsAlreadyUpToDate_savesNothingNew` | ✅ auto |
| 4 quinquies | Journée sans aucune ligne | Réconciliation vide | 200, la journée est clôturée | `DayClosingLockServiceImplTest.lock_emptyReconciliation_closesTheDay` | ✅ auto |
| 5 | Plus aucune écriture sur la journée close : vente | Journée `CLOSED` ; vente d'un article en boutique | 409 `CONFLICT`, « La journée du … est déjà clôturée. » | `DayClosingLockIT.afterTheLock_aSaleIsRefusedWith409`, `BusinessDayServiceImplTest.requireOpenDay_closedDay_throwsConflictSayingItIsClosed` | ✅ auto |
| 5 bis | Plus aucune écriture : comptage | Journée `CLOSED` ; `PUT /api/v1/days/closing/counts` | 409 « … est déjà clôturée » ; les lignes figées ne changent pas | `DayClosingLockIT.afterTheLock_aCountIsRefusedWith409AndTheFrozenCountsStay` | ✅ auto |
| 5 ter | Annulation, avoir, annulation de livraison | Journée `CLOSED` ; annulation d'une vente du jour | 409 : ces trois parcours passent par `SaleService.cancel`, qui exige la journée ouverte (existants : VTE, FAC-04, LIV-05) | ⏭ déjà couvert : `SaleServiceImplTest` (annulation, journée close) et les tests FAC-04 / LIV-05 ; pas de nouveau test | ⏭ |
| 6 | Le lendemain (JR-02) | Journée verrouillée ; le lendemain matin | la grille d'ouverture reprend la veille clôturée comme `previousDay` (ses quantités du matin) et l'ouverture de la nouvelle journée donne 201 | `DayClosingLockIT.lock_thenTheNextDay_opensWithTheClosedDayAsTheDayBefore` | ✅ auto |
| 7 | Entité et service de journée | Journée ouverte puis `closeDay()` ; journée close | statut `CLOSED` et sauvegarde ; 409 (« est déjà clôturée » ou « n'est pas ouverte ») sinon ; lecture sous verrou en écriture | `BusinessDayServiceImplTest.closeDay_openedToday_setsTheStatusToClosedAndSaves`, `closeDay_alreadyClosed_throwsConflictAndSavesNothing`, `closeDay_noDayToday_throwsConflict`, `lockOpenDay_openedToday_readsTheDayLockedInWriting`, `lockOpenDay_closedDay_throwsConflict` | ✅ auto |
| 8 | Écran : verrouillage bloqué | Comptage non enregistré (lignes sans comptage serveur) | bouton « Verrouiller la journée » désactivé, texte « … le comptage est enregistré. » | `day-close-lock.spec.ts` « should keep the lock disabled until the counts shown are the ones saved by the server » | ✅ auto |
| 8 bis | Écran : refus du serveur | Le serveur répond 422 « Un motif est obligatoire… » | message dans une alerte `role="alert"` sous le bouton ; journée toujours ouverte | `day-close-lock.spec.ts` « should show the refusal of the server when the lock is refused (422) » | ✅ auto |
| 8 ter | Écran : hors ligne | Réseau coupé : le verrouillage est mis en file | toast « Saisie enregistrée hors connexion » ; la page reste ouverte | `day-close-lock.spec.ts` « should leave the day open when the lock is only queued for the network » | ✅ auto |
| 8 quater | Écran : journée déjà clôturée | Chargement d'une réconciliation `CLOSED` | bandeau « Journée verrouillée · consultation seule. », pas de bouton, saisies désactivées | `day-close-lock.spec.ts` « should show a day already closed as read only, without the lock button » | ✅ auto |
| 9 | Data-access | `lock()` | `POST /api/v1/days/closing/lock` sans corps par la file hors ligne ; réponse rangée par colonne avec `status` ; `saved` vrai pour une ligne déjà comptée | `day-service.spec.ts` « verrouille la clôture par la file hors ligne, sans corps (POST /api/v1/days/closing/lock) », « range la réconciliation de la journée clôturée renvoyée par le verrouillage », « marque comme enregistrée une ligne que le serveur a déjà comptée (JR-06) » | ✅ auto |

## Sécurité et erreurs

| Cas | Résultat attendu | Test auto | OK |
|---|---|---|---|
| Appel sans jeton | 401 `UNAUTHENTICATED` | `DayClosingLockIT.lock_withoutToken_returns401` | ✅ auto |
| Appel avec un mauvais rôle (vendeuse, livreur) | 403 `FORBIDDEN` ; la journée reste `OPEN` | `DayClosingLockIT.lock_sellerAndDeliveryDriver_return403AndTheDayStaysOpen` | ✅ auto |
| Champ interdit dans le corps (`role`, `id`, `status`) | ignoré : l'endpoint ne lit aucun corps, le statut ne vient jamais du client | `DayClosingLockIT.lock_bodyWithRoleAndId_isIgnored` | ✅ auto |
| Données invalides | 422 `VALIDATION_FAILED` : ligne non comptée, écart sans motif (aucune donnée saisie par le client) | `DayClosingLockIT.lock_lineNotCounted_returns422AndTheDayStaysOpen`, `lock_saleAfterTheCountLeavesAGapWithoutReason_returns422ThenPassesOnceRecounted` | ✅ auto |
| Ressource introuvable | sans objet : l'endpoint agit sur la journée du jour et ne reçoit aucun identifiant ; une journée absente est un 409 | ⏭ sans objet | ⏭ |
| Journée non ouverte | 409 `CONFLICT`, « La journée du … n'est pas ouverte. » | `DayClosingLockIT.lock_dayNotOpened_returns409`, `DayClosingLockServiceImplTest.lock_dayNotOpen_propagatesTheConflictAndReadsNothing`, `BusinessDayServiceImplTest.closeDay_noDayToday_throwsConflict` | ✅ auto |
| Journée déjà clôturée | 409 `CONFLICT`, « La journée du … est déjà clôturée. » | `DayClosingLockIT.lock_twiceInARow_secondReturns409`, `BusinessDayServiceImplTest.closeDay_alreadyClosed_throwsConflictAndSavesNothing` | ✅ auto |
| Deux verrouillages simultanés | l'un répond 200, l'autre 409 ; une seule ligne de journal ; la journée est `CLOSED` | `DayClosingLockIT.lock_twoSimultaneousRequests_oneClosesTheDayTheOtherGets409` | ✅ auto |
| Journal | une ligne `UPDATE` sur `BUSINESS_DAY` (id de la journée) par verrouillage réussi, aucune pour un refus | `DayClosingLockIT.lock_everyLineCounted_writesOneJournalLineOnTheDay`, `lock_lineNotCounted_returns422AndTheDayStaysOpen` | ✅ auto |
| Accessibilité de l'écran | inchangée : le spec axe de la page couvre l'écran chargé ; le bandeau (`role="status"`) et l'alerte (`role="alert"`) ajoutés ne portent que du texte | `day-close-page.spec.ts` « should have no detectable accessibility violation » | ✅ auto |

## Cas limites et hors ligne

- **Écart relu au verrouillage** : le théorique change quand une vente ou un mouvement est posté après le comptage ; le verrouillage compare le comptage enregistré au théorique d'**aujourd'hui** (scénarios 4, 4 bis, 4 ter). Un écart devenu nul efface le motif ; un écart apparu sans motif refuse (422) : l'administrateur recompte et motive.
- **Ligne dont toutes les composantes sont à zéro** : omise de la réconciliation (JR-04), donc non exigée au verrouillage.
- **Concurrence** : le verrouillage et l'enregistrement du comptage (JR-05) prennent d'abord le verrou en écriture de la ligne de la journée (`BusinessDayRepository.findByBusinessDateForUpdate`) : deux verrouillages passent l'un après l'autre (le second voit `CLOSED`, 409) et un comptage simultané attend la fin du verrouillage puis reçoit 409. Une vente simultanée n'est pas verrouillée : si elle est validée entre la relecture et le passage à `CLOSED`, son mouvement n'est pas dans le comptage figé (écart de théorique d'une unité de temps très courte, visible à la lecture suivante).
- **Hors ligne** : l'écriture passe par la file (`OutboxService.submit('POST', …)`), rejouée avec la même `Idempotency-Key` ; un rejeu après un verrouillage réussi reçoit la réponse mémorisée, sinon 409 « déjà clôturée ».
- **Pas de réouverture** : le ticket ne demande pas de rouvrir une journée close ; aucune route ne repasse en `OPEN` (les corrections passent par une contre-opération du lendemain, texte de l'écran).
- **Journée clôturée lisible** : `GET /api/v1/days/closing` répond 200 avec `status` `CLOSED` ; `GET /api/v1/days/live` (JR-03) idem.
- **Base partagée entre classes de test** : `DayClosingLockIT` remet la journée à `OPEN` et supprime les lignes de `day_closing_counts` après chaque test ; elle ne laisse jamais la journée du jour `CLOSED`. Elle crée une vendeuse (prénom « Zoé ») qu'elle désactive ensuite.
- **Journée clôturée avant la caisse** : aucune ligne dans `day_closing_cash`, l'écran affiche « — » (scénario C9).

## Complément du 21/12/2026 : caisse et liste de contrôle

| # | Étant donné / Quand | Résultat attendu | Test auto | OK |
|---|---|---|---|---|
| C1 | Ventes du jour : 10 000 CASH, 4 000 MVola, 2 000 Orange Money, 1 000 carte | attendu +10 000, autres moyens +7 000, compté vide | `DayClosingCashIT.getCash_salesOfTheDay_splitsTheCashFromTheOtherMethods` | ✅ auto |
| C2 | Livraison payée 8 500 `ON_DELIVERY` | attendu Livraison +8 500 | `DayClosingCashIT.getCash_paymentOnDelivery_isExpectedCashOfTheDeliveryLocation` | ✅ auto |
| C3 | Vente annulée le jour même | attendu inchangé | `DayClosingCashIT.getCash_saleCancelledTheSameDay_doesNotCount` | ✅ auto |
| C4 | Ventes de la veille contre-passées aujourd'hui (3 000 CASH, 1 200 MVola) | attendu −3 000, autres moyens −1 200 | `DayClosingCashIT.getCash_yesterdaysSalesReversedToday_areTakenOffTheirOwnMethod`, `SalePaymentServiceImplTest` (2 tests) | ✅ auto |
| C5 | Articles de cette vente remis en stock aujourd'hui | colonne « Retour » du jour, écart nul | `DayClosingCashIT.getClosing_yesterdaysSaleReversedToday_countsTheArticlesAsReturnedToday` | ✅ auto |
| C6 | Comptage enregistré, puis rejoué | montant, auteur, date, écart ; une seule ligne de journal ; les autres emplacements gardent leur comptage | `DayClosingCashIT.saveCash_countedAmount_isSavedWithItsAuthorTheGapAndOneJournalLine`, `saveCash_oneLocation_keepsTheCountOfTheOthers`, `DayClosingCashTest` (3 tests) | ✅ auto |
| C7 | Attendu non nul, rien de compté, verrouillage | 422 qui nomme l'emplacement ; journée `OPEN` | `DayClosingCashIT.lock_expectedCashNotCounted_returns422NamingTheLocationAndLeavesTheDayOpen`, `ClosingCashFreezerTest` (4 tests), `DayClosingLockServiceImplTest.lock_cashNotCounted_throwsBusinessExceptionAndLeavesTheDayOpen` | ✅ auto |
| C8 | Caisse comptée, verrouillage | attendu figé, écart au journal, nouveau comptage refusé (409) | `DayClosingCashIT.lock_cashCounted_freezesTheExpectedCashAndRefusesANewCount`, `DayClosingLockServiceImplTest.lock_everyLineCounted_freezesTheCashBeforeClosingTheDay` | ✅ auto |
| C9 | Journée clôturée avant la caisse | tous les montants à `null`, « — » à l'écran | `DayClosingCashIT.getCash_dayClosedBeforeTheCashWasRecorded_hasNoAmount`, `day-close-lock.spec.ts` « should show dashes for the cash of a day closed before it was recorded » | ✅ auto |
| C10 | Montant négatif, 3 décimales, vide, doublon, liste vide ; entrepôt ; journée non ouverte | 422 ; 404 ; 409 | `DayClosingCashIT.saveCash_invalidAmountOrDuplicateOrEmpty_returns422`, `saveCash_warehouse_returns404`, `cash_dayNotOpened_returns409` | ✅ auto |
| C11 | Sans jeton ; vendeuse, livreur | 401 ; 403 | `DayClosingCashIT.cashAndChecklist_withoutToken_return401`, `cashAndChecklist_sellerAndDeliveryDriver_return403` | ✅ auto |
| C12 | 7 livraisons terminées sur 10, 2 shootings en retard | `7 / 10`, `2` | `DayClosingChecklistServiceImplTest.getChecklist_mixedStatuses_countsDeliveredFailedAndCancelledAsDone`, `DayClosingCashIT.getChecklist_administrator_returnsTheServerCounts` | ✅ auto |
| C13 | Écran : champ vide, écart, montant illisible, échec partiel, liste de contrôle | voir les noms des tests | `day-close-cash.spec.ts` (6 tests), `day-close-lock.spec.ts` (5 tests ajoutés), `closing-cash-state.spec.ts` (5 tests), `day-service.spec.ts` (2 tests ajoutés) | ✅ auto |
| C14 | `/services?view=shooting` | onglet Shooting ouvert | `services-page.spec.ts` « ouvre l'onglet Shooting quand l'adresse le demande (lien de la clôture de journée) » | ✅ auto |

## Tests existants

- Backend : `feature/dayclosing/controller/DayClosingLockIT.java` (nouveau), `feature/dayclosing/service/impl/DayClosingLockServiceImplTest.java` (nouveau), `feature/day/service/impl/BusinessDayServiceImplTest.java` (6 tests ajoutés), `feature/dayclosing/service/impl/DayClosingCountServiceImplTest.java` (constructeur : service de journée ajouté).
- Frontend : `features/day/pages/day-close-page/day-close-lock.spec.ts` (nouveau, 5 tests), `features/day/data-access/day-service.spec.ts` (3 tests ajoutés, fixture `saved` complétée).

## Recette manuelle (🧪)

| # | Étape | Résultat attendu | Statut |
|---|---|---|---|
| R1 | Ouvrir `/day/close`, enregistrer le comptage avec un motif pour chaque écart | le bouton « Verrouiller la journée » devient actif une fois stock et caisse enregistrés | ✅ recette |
| R2 | Faire une vente au comptoir, revenir sur `/day/close` sans recharger puis verrouiller | refus 422 si un écart sans motif est apparu (message nommant l'article) ; sinon verrouillage | ✅ recette |
| R3 | Verrouiller | toast et bandeau « Journée verrouillée à hh:mm », saisies désactivées | ✅ recette |
| R4 | Tenter une vente au comptoir après le verrouillage | refus « La journée du … est déjà clôturée » | ✅ recette |
| R5 | Consulter le journal | une ligne « Clôture de la journée du … » avec les écarts, signée par l'administrateur | ✅ recette |
| R6 | Le lendemain, ouvrir la journée en reprenant les quantités de la veille | les quantités de la veille clôturée sont proposées (JR-02) | ✅ recette |

## Résultat de l'exécution

- Date : 12/11/2026
- Environnement : CI GitHub Actions sur la branche `feature/JR-06-verrouillage-cloture-jour` (commit `c3dd1ec4`) : `ci.yml` verte (Backend Spring Boot : 995 tests, 0 échec, dont `DayClosingLockIT` 15 tests, `DayClosingLockServiceImplTest` 9, `BusinessDayServiceImplTest` 13 ; Frontend Angular : 878 tests, 0 échec) ; `conventions.yml` verte (Spotless, Checkstyle, Prettier, ESLint, migrations) ; Qodana for JVM : aucun nouveau problème.
- Anomalies ouvertes : aucune connue. Constats en cours de route : la base de test est partagée, la journée du jour porte des centaines de lignes laissées par les autres classes (dont des théoriques négatifs) : `DayClosingLockIT` compte toutes les lignes (0 avec motif `OTHER` pour un théorique négatif) et ne vérifie pas le nom de son article dans le libellé du journal, limité à 10 écarts. 6 étapes 🧪 restantes.
- Complément du 21/12/2026 (C1 à C14) : tests écrits, exécutés en CI le 21/12/2026 : tout est vert (PR #256).

## Recette du 22/12/2026

Rejouée dans l’application (navigateur Chromium piloté, base neuve, journée simulée du [scénario complet](../../recette/journee-complete.md)).

| Cas | Constat | Statut |
|---|---|---|
| Caisse et liste de contrôle | montants réels | ✅ recette |
| R1, comptage avec un écart motivé et espèces comptées | le verrou devient actif | ✅ recette |
| R2, vente pendant la clôture | verrou refusé (422), l’article est nommé | ✅ recette |
| R3, verrouiller | bandeau avec l’heure, saisies désactivées | ✅ recette |
| R4, vente ensuite | refusée, ticket conservé | ✅ recette |
| R5, journal | ligne de clôture avec l’écart, signée | ✅ recette |
| R6, lendemain | stocks du soir repris le matin | ✅ recette |
| Portable de 1 280 et 1 366 px | anomalie trouvée puis corrigée : « Écart » et « Motif » étaient hors de l’écran | ✅ recette |

Aucune étape restante.

## Complément du 22/12/2026 (v1.1.0) : journée oubliée et course vente / verrouillage

| Cas | Exemple | Attendu | Test | Statut |
|---|---|---|---|---|
| J1 · Journée oubliée | journée du 21 restée ouverte, on est le 22 | signalée par la liste de contrôle, comptée puis clôturée avec sa date ; 2ᵉ verrouillage 409 | `DayClosingForgottenDayIT.lock_forgottenDayWithItsDate_closesItAndTheChecklistStopsNamingIt` | ☐ |
| J2 · Date jamais ouverte | `?date=2020-01-02` | 409, le message nomme le 02/01/2020 | `DayClosingForgottenDayIT.closing_dateNeverOpened_returns409NamingThatDate` | ☐ |
| J3 · Date illisible | `?date=hier` | 400 | `DayClosingForgottenDayIT.closing_dateThatIsNotADate_returns400` | ☐ |
| J4 · Vente en cours | verrouillage demandé pendant une vente | il attend la fin de la vente | `DayClosingForgottenDayIT.lock_saleBeingRecorded_waitsForItsEnd` | ☐ |
| J5 · Service journée | veille ouverte, aujourd'hui aussi | seule la veille est clôturée ; date oubliée ou `null` | `BusinessDayServiceImplTest.closeDay_forgottenDay_closesThatDayAndNotToday`, `findForgottenDate_dayLeftOpen_returnsItsDate`, `findForgottenDate_everyPastDayClosed_returnsNull` | ☐ |
| J6 · Liste de contrôle datée | 3 livraisons livrées le 20 | 3 sur 3, journée oubliée nommée | `DayClosingChecklistServiceImplTest.getChecklist_forgottenDay_countsTheDeliveriesOfThatDayAndNamesIt` | ☐ |
| J7 · Appels du front | date transmise aux six appels | `?date=` sur chaque URL | `day-service-closing-date.spec.ts` | ☐ |
| J8 · Écran | aucune journée oubliée ; oubliée alors qu'aujourd'hui n'est pas ouvert ; clôture ; retour à aujourd'hui | avis absent ; avis avec la date ; verrouillage daté ; relecture d'aujourd'hui | `day-close-forgotten.spec.ts` (4 tests) | ☐ |

**Résultat de l'exécution** : tests automatiques à lancer en CI. Essai manuel du 22/12/2026 sur le vrai serveur et une base jetable : journée du 21 clôturée le 22 depuis Chrome ; 15 verrouillages lancés en même temps que 3 ventes chacun, aucune vente hors du comptage figé (15 sur 15 avant la correction).

## Complément du 22/12/2026 (v1.1.0) : clôture par une vendeuse

| Cas | Exemple | Résultat attendu | Test | Statut |
|---|---|---|---|---|
| Vendeuse | elle verrouille la journée oubliée | 200, journée `CLOSED` | `DayClosingForgottenDayIT.lock_sellerOnTheForgottenDay_closesItAndTheChecklistStopsNamingIt` | ☐ à lancer en CI |
| Livreur | verrouiller, compter, lire | 403 | `DayClosingLockIT.lock_deliveryDriver_return403AndTheDayStaysOpen`, `DayClosingCountIT.saveCounts_deliveryDriver_return403`, `DayClosingCashIT.cashAndChecklist_deliveryDriver_return403` | ☐ à lancer en CI |

## Complément du 22/12/2026 (v1.2.0) : export de la clôture et choix du jour

| Cas | Exemple | Résultat attendu | Test | Statut |
|---|---|---|---|---|
| Export Excel | 9 savons comptés sur 10 (casse), puis un mouvement après le verrouillage | 4 onglets ; attendu 10, compté 9, écart −1, « Casse » | `DayClosingExportIT.exportXlsx_closedDay_keepsTheFrozenCountWhateverMovesAfterTheLock` | ☐ à lancer en CI |
| Export PDF | journée du jour verrouillée | titre daté, auteur, stock, articles vendus, signature | `DayClosingExportIT.exportPdf_closedDay_printsCashStockAndSignature` | ☐ à lancer en CI |
| Journée encore ouverte | xlsx et PDF | 409 | `DayClosingExportIT.export_dayStillOpen_returns409` | ☐ à lancer en CI |
| Jour jamais ouvert | 02/01/2020 | 409, la date est dans le message | `DayClosingExportIT.export_dayNeverOpened_returns409NamingIt` | ☐ à lancer en CI |
| Date invalide | `?date=hier` | 400 | `DayClosingExportIT.export_dateThatIsNotADate_returns400` | ☐ à lancer en CI |
| Droits | sans jeton, puis livreur | 401, puis 403 | `DayClosingExportIT.export_withoutTokenOrAsDeliveryDriver_returns401Then403` | ☐ à lancer en CI |
| Deux tableaux dans un PDF | Boutique puis Livraison | une page, dans l'ordre | `PdfExporterTest.export_twoReports_writesTheSecondTableUnderTheFirst` | ☐ à lancer en CI |
| Boutons d'export | journée ouverte, puis verrouillée | aucun bouton, puis PDF et Excel avec la date affichée | `closing-day-tools.spec.ts` | ☐ à lancer en CI |
| Choix du jour | 08/11 jamais ouvert | message avec la date, retour à aujourd'hui possible | `day-close-forgotten.spec.ts` « should show a past day chosen by its date, then say when it was never opened » | ☐ à lancer en CI |
| Papier | A4 paysage | lisible, assez de place pour signer | — | 🧪 |

## Complément du 23/12/2026 (v1.3.0) : fond de caisse et dépense saisie à la clôture

| Cas | Exemple | Résultat attendu | Test | Statut |
|---|---|---|---|---|
| F1 · Fond repris le lendemain | 20 000 laissés à la Boutique, 10 000 vendus, 5 000 dépensés | fond du matin 20 000, attendu 25 000 ; Livraison et Salon inchangés | `DayClosingCashIT.getCash_floatLeftByTheLastClosing_startsTheNextDayInItsOwnTillOnly` | ☐ à lancer en CI |
| F2 · Fond laissé | compté 9 000, laissé 2 000, verrouillage | 2 000 gardés sur la journée close | `DayClosingCashIT.lock_floatLeft_isKeptOnTheClosedDay` | ☐ à lancer en CI |
| F3 · Bornes | laissé 1 000,01 pour 1 000 comptés ; −1 ; 3 décimales | 422, rien n'est enregistré | `DayClosingCashIT.saveCash_floatAboveTheCountedAmountOrNegative_returns422` | ☐ à lancer en CI |
| F4 · Fond seul, sans vente | 50 000 le matin, rien de compté | verrouillage refusé (422), l'emplacement est nommé | `ClosingCashFreezerTest.freeze_openingFloatNotCounted_isRefusedEvenWithoutSale` | ☐ à lancer en CI |
| F5 · Montants figés et journal | fond 50 000, ventes 200 000, dépenses 25 000, laissé 40 000 | attendu figé 225 000 ; fond du matin, dépenses et fond laissé nommés au journal | `ClosingCashFreezerTest.freeze_openingFloat_isExpectedFrozenAndNamedInTheJournal`, `DayClosingCashTest.totals_savedLine_returnsTheAmountsItWasFrozenWith` | ☐ à lancer en CI |
| F6 · Fond corrigé seul | même compté, autre fond | nouveau comptage enregistré | `DayClosingCashTest.count_sameAmountWithAnotherFloat_replacesTheFloat` | ☐ à lancer en CI |
| F7 · Écran | compté sans fond ; fond trop grand ; 485 000 − 50 000 | verrou bloqué avec la raison ; message ; « À retirer » 435 000 | `closing-cash-state.spec.ts` (3 tests ajoutés), `day-close-cash.spec.ts` « should ask for the float left… » | ☐ à lancer en CI |
| F8 · Dépense à la clôture | 15 000 Ar saisis alors que le compté est déjà tapé | dépense enregistrée, attendu relu, le montant tapé reste | `day-close-cash.spec.ts` « should record an expense from the closing and keep the typed cash » | ☐ à lancer en CI |
| F9 · Veille oubliée | la veille n'est pas clôturée | le fond vient de la dernière journée clôturée | — | ✅ main |
| F10 · Retour arrière | migration `2026_12_23-10` annulée puis rejouée sur 6 lignes | montants existants inchangés | — | ✅ main |

**Résultat de l'exécution** : tests automatiques à lancer en CI. Essai manuel du 23/12/2026 (vrai serveur, base jetable) : trois journées de suite, écran PC et téléphone, exports PDF et Excel : montants justes au journal, à l'écran et dans les fichiers.

## Complément du 24/12/2026 (v1.7.0)

- F2, F6 et F7 sont remplacés par les cas 10 à 12 de [DEP-02](../DEP-02/scenario-test.md) : plus de fond à saisir.
