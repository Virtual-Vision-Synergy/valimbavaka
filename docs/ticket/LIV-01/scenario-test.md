# Scénarios de test — LIV-01 · Création d'une commande à livrer

Statut : ✅ tests automatiques exécutés (CI verte), recette 🧪 à passer · Ticket : [#46](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/46) · [description](description.md) · [guide](guide.md)

Convention (VVS V2.1) : tests backend `methode_scenario_resultatAttendu`, SUT nommé `sut`, Arrange / Act / Assert, Testcontainers PostgreSQL ; tests frontend Vitest sur le comportement visible.

> **Décision PO du 07/11/2026** (question « une commande livrée devient-elle une vente avec facture ? ») : oui. Une commande livrée devient une vente (canal livraison) avec sa facture, au moment où la livraison est marquée livrée ([LIV-03](../LIV-03/description.md)). LIV-01 crée seulement la commande à livrer ; le contrat que LIV-03 suivra est décrit dans le [guide](guide.md#contrat-pour-liv-03--commande-livrée--vente--facture).

## Pré-requis

| Élément | Valeur |
|---|---|
| Rôles utilisés | administrateur (`admin.test@valimbavaka.mg`) ; vendeuse (`deliveries.create`, `deliveries.read`) ; livreur « Tojo Nirina » (`deliveries.read` seulement) |
| Données de départ | article fini actif « Article-… » créé par `POST /api/v1/articles`, prix 8 500 Ar (`StockApiTestSupport.createArticle`) ; un livreur actif créé par test (`DeliveryApiTestSupport.createDriver`) ; jour de tournée = demain à Antananarivo |
| Tickets à avoir déployés avant | ART-01 (articles), AUTH-03 (utilisateurs et rôles), JNL-01 (journal), JNL-02 (`OperationRepository`), SYS-07 (file hors ligne et `Idempotency-Key`). STK-01 n'est pas utilisé : la création ne bouge pas le stock (voir guide) |
| Migration | `2026_11_08-64-changelog.sql` : séquence `delivery_order_number_seq`, tables `delivery_orders` et `delivery_order_lines`, permission `deliveries.create` (administrateur, vendeuse), `deliveries.read` donnée en plus à la vendeuse |

## Scénarios issus des critères d'acceptation

### Critère 1 — La commande créée est ajoutée à la tournée du livreur assigné

La tournée d'un livreur est l'ensemble de ses commandes d'un jour (`driverId` + `scheduledDate`), dans l'ordre de `stopNumber`.

| Cas | Exemple | Résultat attendu | Test | Statut |
|---|---|---|---|---|
| 1 · Création par la vendeuse | vendeuse ; client « Rakoto Be », 034 12 345 67, « Lot II J 45, rue Pasteur », Ivandry ; livreur Tojo ; demain ; 2 articles à 8 500 Ar | 201, `Location`, numéro `LIV-0001`…, statut `TO_PREPARE`, arrêt 1, prix unitaire 8 500, montant 17 000, `createdBy` = la vendeuse ; `GET /api/v1/deliveries?driverId=…&date=…&sortBy=stopNumber` la renvoie | `DeliveryOrderIT.createOrder_bySeller_returns201ToPrepareAndAddsItToTheRoundOfTheDriver` | ✅ auto |
| 1b · Ajout en fin de tournée | 2ᵉ commande pour le même livreur et le même jour, puis une 3ᵉ le surlendemain | arrêt 2 ; arrêt 1 pour l'autre jour (autre tournée) | `DeliveryOrderIT.createOrder_secondOrderOfTheSameRound_isAppendedAtTheNextStop` | ✅ auto |
| 1c · Service : verrou puis position | création pour Tojo le 2026-11-09, séquence 42, prochain arrêt 3 | verrou `delivery-round:<driverId>:2026-11-09` pris **avant** la lecture du prochain arrêt ; enregistrée `LIV-0042`, arrêt 3, `TO_PREPARE` | `DeliveryOrderServiceImplTest.createOrder_validRequest_appendsTheOrderToTheRoundOfItsDriverAndTracesIt`, `DeliveryOrderServiceImplTest.createOrder_validRequest_locksTheRoundBeforeReadingTheNextStop` | ✅ auto |
| 1d · Entité | 2 × 8 500 et 0,333 × 1 000 | statut `TO_PREPARE`, montant 17 333,00 (ligne 2 arrondie à 333,00) ; lignes en lecture seule | `DeliveryOrderTest.create_twoLines_startsToPrepareWithTheAmountToCollect`, `DeliveryOrderTest.getLines_afterCreation_isReadOnly` | ✅ auto |
| 1e · Prix lus sur l'article | ligne « Savon noir » ×2, client « &nbsp;&nbsp;Rakoto Be », quartier « &nbsp;Ivandry&nbsp; », note « &nbsp;&nbsp; » | prix unitaire 8 500 copié de la fiche ; espaces retirés ; note vide → `null` | `DeliveryOrderPolicyTest.check_validRequest_stripsTheCustomerAndPricesTheLinesFromTheArticle` | ✅ auto |
| 1f · Écran de création | vendeuse : `/deliveries/new`, « 2,5 » savons, livreur Tojo N. | `POST` avec `quantity` 2.5, `district` `null`, jour = aujourd'hui ; toast « Commande LIV-0042 ajoutée à la tournée (arrêt 3). », retour à `/deliveries` | `delivery-order-page.spec.ts` (« crée la commande, annonce son arrêt… ») | ✅ auto |
| 1g · Listes de l'écran | ouverture de `/deliveries/new` | livreurs actifs (« Tojo N. »), seulement les produits finis actifs (`type=FINISHED&active=true`), jour par défaut = aujourd'hui à Antananarivo ; montant estimé 17 000 Ar pour 2 savons | `delivery-order-page.spec.ts` (« propose les livreurs actifs… », « affiche le montant estimé… ») | ✅ auto |
| 1h · Tableau du jour | `GET /api/v1/deliveries?date=<aujourd'hui>&size=100&sortBy=stopNumber&sortDirection=ASC` + `GET /api/v1/deliveries/drivers` | une tournée par livreur ayant des commandes (« Tojo N. »), une carte par commande à son arrêt, commandes annulées écartées | `delivery-service.spec.ts` (« lit les commandes du jour… »), `delivery-mapping.spec.ts` (« fait une carte par commande… », « écarte les commandes annulées… ») | ✅ auto |
| 1i · Statuts et transitions pour LIV-02 à LIV-05 | table de transitions | autorisées : `TO_PREPARE` → `ON_ROUND` / `DELIVERED` / `FAILED` / `CANCELLED`, `ON_ROUND` → `DELIVERED` / `FAILED` ; `DELIVERED`, `FAILED`, `CANCELLED` finaux ; refus 409 « La livraison ne peut pas passer de « livrée » à « en échec ». » | `DeliveryStatusTest.canMoveTo_allowedTransition_returnsTrue`, `DeliveryStatusTest.canMoveTo_forbiddenTransition_returnsFalse`, `DeliveryStatusTest.isFinal_finalStatus_leavesToNoOtherStatus`, `DeliveryStatusTest.ensureCanMoveTo_deliveredToFailed_throwsConflictWithFrenchLabels`, `DeliveryOrderTest.moveTo_allowedTransition_changesTheStatus`, `DeliveryOrderTest.moveTo_fromFinalStatus_throwsConflictAndKeepsTheStatus` | ✅ auto |

## Sécurité et erreurs

Endpoints : `POST /api/v1/deliveries`, `GET /api/v1/deliveries`, `GET /api/v1/deliveries/{id}`, `GET /api/v1/deliveries/drivers`.

| Cas | Exemple | Résultat attendu | Test | Statut |
|---|---|---|---|---|
| Sans jeton | création valide sans `Authorization` | 401 `UNAUTHENTICATED` | `DeliveryOrderIT.createOrder_withoutToken_returns401` | ✅ auto |
| Mauvais rôle (création) | jeton livreur | 403 `FORBIDDEN` | `DeliveryOrderIT.createOrder_withDeliveryDriverRole_returns403` | ✅ auto |
| Mauvais rôle (livreurs) | jeton livreur sur `/drivers` | 403 | `DeliveryOrderIT.getDrivers_withDeliveryDriverRole_returns403` | ✅ auto |
| Mass assignment | `"id"` forcé, `"number":"LIV-9999"`, `"status":"DELIVERED"`, `"stopNumber":99`, `"amount":1`, ligne `"unitPrice":1` | ignorés : autre id, numéro du serveur, `TO_PREPARE`, arrêt 1, prix 8 500, montant 8 500 | `DeliveryOrderIT.createOrder_massAssignmentOfServerFields_isIgnored` | ✅ auto |
| Livreur inactif ou pas livreur | `driverId` = compte administrateur | 422 `VALIDATION_FAILED` | `DeliveryOrderIT.createOrder_assignedToAnAdministrator_returns422`, `DeliveryOrderPolicyTest.check_driverInactiveOrNotADriver_throwsBusinessException` | ✅ auto |
| Jour passé | hier | 422 « La date de livraison ne peut pas être dans le passé. » | `DeliveryOrderIT.createOrder_yesterday_returns422`, `DeliveryOrderPolicyTest.check_yesterday_throwsBusinessException` | ✅ auto |
| Champ obligatoire vide | nom du client « &nbsp;&nbsp;&nbsp; » | 422 | `DeliveryOrderIT.createOrder_blankCustomerName_returns422` | ✅ auto |
| Téléphone invalide | « appelez-moi » | 422 | `DeliveryOrderIT.createOrder_invalidPhone_returns422` | ✅ auto |
| Article inconnu | `articleId` aléatoire | 404 `NOT_FOUND`, aucune commande écrite pour ce livreur | `DeliveryOrderIT.createOrder_unknownArticle_returns404AndWritesNothing`, `DeliveryOrderPolicyTest.check_unknownArticle_propagatesNotFound` | ✅ auto |
| Article non vendable | matière première ; produit fini désactivé | 422 « L'article ART-0031 n'est pas un produit fini actif… » | `DeliveryOrderPolicyTest.check_rawMaterial_throwsBusinessException`, `DeliveryOrderPolicyTest.check_inactiveFinishedProduct_throwsBusinessException` | ✅ auto |
| Commande inconnue | `GET /api/v1/deliveries/<uuid aléatoire>` | 404 `NOT_FOUND` | `DeliveryOrderIT.getOrder_unknownId_returns404`, `DeliveryOrderServiceImplTest.getOrder_unknownId_throwsNotFound` | ✅ auto |
| Cloisonnement livreur (lecture) | Tojo lit sa commande puis celle d'un autre livreur | 200 puis 404 | `DeliveryOrderIT.getOrder_driverReadingHisOwnOrAnotherDriversOrder_returns200Or404`, `DeliveryOrderServiceImplTest.getOrder_driverReadingAnotherDriversOrder_throwsNotFound`, `DeliveryOrderServiceImplTest.getOrder_sellerReadingAnyOrder_returnsIt` | ✅ auto |
| Cloisonnement livreur (liste) | Tojo demande `?driverId=<autre livreur>` | seulement ses propres commandes | `DeliveryOrderIT.getOrders_driverAskingForAnotherRound_onlyGetsHisOwnOrders`, `DeliveryOrderServiceImplTest.getOrders_driverAskingForAnotherDriver_isLimitedToHisOwnOrders` | ✅ auto |
| Filtres administrateur / vendeuse | vendeuse, `?status=TO_PREPARE` ; administrateur, livreur + jour + statut, tri `stopNumber` | 200 ; filtres transmis tels quels, tri en liste blanche | `DeliveryOrderIT.getOrders_withSellerRoleAndStatusFilter_returns200`, `DeliveryOrderServiceImplTest.getOrders_administratorWithFilters_passesThemUnchanged` | ✅ auto |
| Liste des livreurs | vendeuse, `/drivers?size=100` | contient le livreur créé, sans email | `DeliveryOrderIT.getDrivers_bySeller_listsTheActiveDriversWithoutEmail`, `UserServiceImplTest.isActiveDriver_activeDeliveryDriver_returnsTrue` | ✅ auto |
| Journal | commande de 1,5 article à 8 500 | une ligne `CREATE` / `DELIVERY_ORDER` : « Création de la commande à livrer LIV-… : 1 article(s), 12750.00 Ar, tournée du … (arrêt 1) » (sans nom ni téléphone du client) | `DeliveryOrderIT.createOrder_validOrder_isTracedInTheJournal`, `DeliveryOrderServiceImplTest.createOrder_validRequest_appendsTheOrderToTheRoundOfItsDriverAndTracesIt` | ✅ auto |
| Refus métier avant écriture | règle violée | ni `save` ni ligne de journal | `DeliveryOrderServiceImplTest.createOrder_rejectedByThePolicy_writesNothing` | ✅ auto |
| Permissions de la vendeuse | `GET /api/v1/auth/me` vendeuse | contient `deliveries.create` (et `deliveries.read`), pas `journal.read` ni `users.read` | `AuthSecurityIT.me_withSellerToken_returnsOnlyTheSellerPermissions` (modifié) ; front : `menu.spec.ts` (le menu « Livraisons » apparaît pour la vendeuse) | ✅ auto |

## Cas limites

| Cas | Exemple | Résultat attendu | Test | Statut |
|---|---|---|---|---|
| Aujourd'hui à Antananarivo | 2026-11-08 22:30 UTC = 2026-11-09 01:30 à Antananarivo, livraison le 2026-11-09 | acceptée (jour métier d'Antananarivo, pas UTC) | `DeliveryOrderPolicyTest.check_todayInAntananarivoWhileStillYesterdayInUtc_isAccepted` ; front : `delivery-mapping.spec.ts` (« donne le jour d'Antananarivo… ») | ✅ auto |
| Aucune ligne | `"lines":[]` | 422 | `DeliveryOrderIT.createOrder_noLine_returns422` | ✅ auto |
| Nombre de lignes | 101 lignes (maximum 100) | 422 | `DeliveryOrderIT.createOrder_101Lines_returns422` | ✅ auto |
| Quantité nulle | `0` | 422 | `DeliveryOrderIT.createOrder_zeroQuantity_returns422` | ✅ auto |
| Décimales | `1.5` accepté (montant 12 750,00) ; saisie « 2,5 » à l'écran envoyée `2.5` | 201 | `DeliveryOrderIT.createOrder_validOrder_isTracedInTheJournal`, `delivery-order-page.spec.ts` (« crée la commande… ») | ✅ auto |
| Doublon d'article | Savon 1 puis Savon 2 | 422 « Un article ne peut figurer qu'une fois dans une commande. » | `DeliveryOrderIT.createOrder_sameArticleTwice_returns422`, `DeliveryOrderPolicyTest.check_sameArticleTwice_throwsBusinessException` | ✅ auto |
| `size` = 101 | `GET /api/v1/deliveries?size=101` | 422 | `DeliveryOrderIT.getOrders_sizeAbove100_returns422` | ✅ auto |
| Deux vendeuses en même temps | 4 créations simultanées pour le même livreur et le même jour | 4 arrêts distincts 1, 2, 3, 4 (verrou transactionnel par tournée) | `DeliveryRoundIT.createOrder_fourOrdersOfTheSameRoundAtTheSameTime_getDistinctStops` | ✅ auto |
| Rejeu hors ligne | même `Idempotency-Key` envoyée deux fois | 2ᵉ réponse identique (`Idempotency-Replayed: true`), une seule commande | `DeliveryRoundIT.createOrder_replayedWithSameIdempotencyKey_createsOneOrder` | ✅ auto |
| Saisie mise en file | réseau coupé | toast « Saisie enregistrée hors connexion… » (`common.queuedSaved`) ; service : `POST /api/v1/deliveries` via `OutboxService.submit` | `delivery-order-page.spec.ts` (« annonce une commande mise en file… »), `delivery-service.spec.ts` (« envoie la commande par la file hors ligne… ») | ✅ auto |
| Formulaire invalide | livreur vide, téléphone « appelez-moi », jour 2020-01-01 | rien n'est envoyé, messages sous les champs | `delivery-order-page.spec.ts` (« refuse un formulaire sans livreur… ») | ✅ auto |
| Refus serveur affiché | 422 « Le livreur choisi est inconnu, désactivé… » | message dans l'alerte, saisie conservée, on reste sur la page | `delivery-order-page.spec.ts` (« affiche le refus du serveur… ») | ✅ auto |
| Livreur désactivé depuis | commande d'un livreur qui n'est plus actif | la tournée reste affichée sous « — » | `delivery-mapping.spec.ts` (« écarte les commandes annulées et garde la tournée… ») | ✅ auto |
| Nom du livreur sans nom de famille | « Lova » + nom vide | « Lova » (pas d'initiale) | `delivery-mapping.spec.ts` (« nomme le livreur… ») | ✅ auto |
| Accessibilité du tableau | `/deliveries` branché sur l'API (pages vides) | aucune violation axe | `demo-pages.a11y.spec.ts` (« deliveries ») | ✅ auto |
| Prix modifié après la commande | prix de l'article changé après la création | le montant à encaisser ne change pas (prix copié dans la ligne) | — (structure : `DeliveryOrderLine.unitPrice` non modifiable) | 🔍 code |
| Stock disponible | commande d'un article sans stock | acceptée : la création ne réserve ni ne bouge le stock (voir guide, Points d'attention) | — | ⏭ hors périmètre (LIV-03 / LIV-04, JR-01) |

## Tests existants

**Backend** (`valimbavaka-core/src/test/java/org/vvs/valimbavaka/feature/`)
- `delivery/domain/DeliveryStatusTest.java`, `delivery/domain/DeliveryOrderTest.java`
- `delivery/service/impl/DeliveryOrderPolicyTest.java`, `delivery/service/impl/DeliveryOrderServiceImplTest.java`
- `delivery/controller/DeliveryOrderIT.java`, `delivery/controller/DeliveryRoundIT.java` (socle : `delivery/controller/DeliveryApiTestSupport.java`, qui étend `stock/controller/StockApiTestSupport.java`)
- `user/service/impl/UserServiceImplTest.java` (ajout : `isActiveDriver_activeDeliveryDriver_returnsTrue`)
- `auth/controller/AuthSecurityIT.java` (modifié : la vendeuse a désormais `deliveries.create` et `deliveries.read`)
- `ArchitectureTest` (existant) couvre la nouvelle feature : contrôleur mince, `@HasPermission`, DTO `record`, `DeliveryOrderRepository` sans `delete`.

**Frontend** (`valimbavaka-ui/src/app/`)
- `features/deliveries/data-access/delivery-mapping.spec.ts`, `features/deliveries/data-access/delivery-service.spec.ts`
- `features/deliveries/pages/delivery-order-page/delivery-order-page.spec.ts`
- `core/layout/menu.spec.ts` (modifié), `features/demo-pages.a11y.spec.ts` (existant, page `deliveries`)

## Recette manuelle (🧪)

| Cas | Exemple | Résultat attendu | Statut |
|---|---|---|---|
| Parcours vendeuse | vendeuse, `/deliveries` → « Nouvelle commande » → client, adresse, livreur Tojo, aujourd'hui, 2 savons | toast « Commande LIV-… ajoutée à la tournée (arrêt n). », la carte apparaît dans la colonne « À préparer » avec « Arrêt n/x », filtre « Tojo N. » | 🧪 |
| Ordre de la tournée | 3 commandes pour Tojo aujourd'hui | arrêts 1, 2, 3 dans l'ordre de saisie | 🧪 |
| Commande pour demain | jour de livraison = demain | acceptée ; elle n'apparaît pas sur le tableau du jour (le tableau montre aujourd'hui) | 🧪 |
| Livreur | se connecter en livreur | arrive sur `/round` (maquette LIV-02) ; `/deliveries/new` le renvoie vers l'accueil | 🧪 |
| Hors ligne | couper le réseau, créer une commande, rétablir | message de mise en file, puis une seule commande créée | 🧪 |
| Mobile | écran ≤ 640 px | les champs s'empilent, bouton « Retirer » accessible | 🧪 |

## Ajouts du 21/12/2026

| Cas | Exemple | Résultat attendu | Test auto | Statut |
|---|---|---|---|---|
| Demi-pièce | 1,5 savon | 422 nommant l'article | `DeliveryOrderPolicyTest.check_halfAPiece_throwsBusinessExceptionNamingTheArticle` | ✅ auto |

## Promotions sur les commandes à livrer (22/12/2026)

| Cas | Exemple | Résultat attendu | Test auto | Statut |
|---|---|---|---|---|
| Remise par article | 2 savons à 8 500 Ar, −1 000 Ar par article sur Livraison | montant 15 000 Ar, remise 2 000 Ar | `DeliveryPromotionIT.createOrder_itemAmountPromotionOnDelivery_takesItOffEachUnit` | ☐ à lancer en CI |
| Promotion d'un autre canal | promotion Boutique seulement | montant 17 000 Ar, remise 0 | `DeliveryPromotionIT.createOrder_promotionOfTheStoreOnly_givesNoDiscount` | ☐ à lancer en CI |
| Calcul par la règle de la caisse | canal Livraison, gamme de l'article transmise | remise et parts reprises | `DeliveryDiscountsTest.of_promotionOfTheDeliveryChannel_keepsItsDiscountAndShares` | ☐ à lancer en CI |
| Canal Livraison absent | aucun canal de code `DELIVERY` | aucune remise, commande acceptée | `DeliveryDiscountsTest.of_deliveryChannelMissing_givesNoDiscount` | ☐ à lancer en CI |
| Remise calculée sur les lignes au prix de la fiche | 2 articles à 30 000 Ar | remise de la promotion dans la commande | `DeliveryOrderPolicyTest.check_promotionOfTheDay_agreesItsDiscountOnThePricedLines` | ☐ à lancer en CI |
| Part par ligne | 10 000 Ar sur un article sur deux | montant 58 500 Ar, part gardée sur la ligne | `DeliveryOrderTest.create_promotionOnOneArticle_takesTheDiscountOffTheAmountAndKeepsItsShare` | ☐ à lancer en CI |
| Remise au-dessus du prix | 9 000 Ar sur 8 500 Ar | remise 8 500 Ar, montant 0 | `DeliveryOrderTest.create_discountAboveThePrice_isCappedSoTheAmountIsZero` | ☐ à lancer en CI |
| Sans promotion | commande simple | remise 0, pas de promotion | `DeliveryOrderTest.create_noPromotion_hasNoDiscount` | ☐ à lancer en CI |
| Estimation du formulaire | 2 savons, −1 000 Ar par article | 15 000 Ar, remise 2 000 Ar affichée | `delivery-order-page.spec.ts` « déduit de l’estimation la promotion du canal Livraison, une fois par pièce » | ☐ à lancer en CI |
| Article hors promotion | promotion sur un autre article | 17 000 Ar, aucune ligne de remise | `delivery-order-page.spec.ts` « n’affiche aucune remise quand la promotion n’atteint pas l’article choisi » | ☐ à lancer en CI |
| Promotions du canal | promotions Livraison et Boutique | seule celle de Livraison est gardée | `delivery-service.spec.ts` « ne garde que les promotions ouvertes au canal Livraison (GET /api/v1/sales/form) » | ☐ à lancer en CI |
| Meilleure remise | deux promotions, puis aucune, puis aucune ligne | la plus grande, sans cumul ; 0 ; 0 | `pos-pricing.spec.ts` « donne la plus grande remise sans cumul, ou 0 sans promotion (commande à livrer) » | ☐ à lancer en CI |
| Parcours réel | commande de 2 ampoules, promo −5 000 Ar | l'estimation, le détail et la tournée du livreur montrent le même montant net | — | 🧪 |

## Résultat de l'exécution

- Date : 2026-11-08, CI GitHub Actions sur `feature/LIV-01-creation-commande-a-livrer` (commit `fd2846a`) : workflows « CI » (backend `mvn verify` avec Testcontainers, frontend `ng test`) et « Convention VVS » (Spotless, Checkstyle, Prettier, ESLint, commits et migrations, gitleaks), tous deux verts.
- Backend : 400 tests unitaires et 390 d'intégration, 0 échec ; dont LIV-01 : `DeliveryStatusTest` 18, `DeliveryOrderTest` 4, `DeliveryOrderPolicyTest` 8, `DeliveryOrderServiceImplTest` 8, `DeliveryOrderIT` 22, `DeliveryRoundIT` 2, `UserServiceImplTest` 28 (1 ajouté), `AuthSecurityIT` 16 (1 modifié).
- Frontend : 67 fichiers, 399 tests, 0 échec ; dont `delivery-order-page.spec.ts` 6, `delivery-mapping.spec.ts` 4, `delivery-service.spec.ts` 2, `menu.spec.ts` 4 et `main-layout.spec.ts` 7 (1 modifié chacun : la vendeuse voit « Livraisons »), `demo-pages.a11y.spec.ts` 8 (page `deliveries` branchée sur l'API).
- Premier passage : 1 test d'intégration en échec (500 « could not determine data type of parameter » sur le filtre de jour `:scheduledDate is null` en PostgreSQL, corrigé par `coalesce` dans `DeliveryOrderRepository.search`), 1 test front à adapter (`main-layout.spec.ts`, la vendeuse a désormais le menu « Livraisons ») et formatage Spotless ; corrigés (`fix(delivery)`, `style(delivery)`).
- Anomalies ouvertes : aucune.
- Étapes 🧪 restantes : 6.
- Ajouts du 21/12/2026 : tests écrits, exécutés en CI le 21/12/2026 : tout est vert (PR #256).

- Promotions du 22/12/2026 : tests écrits, à lancer en CI ; une étape 🧪 de plus.
