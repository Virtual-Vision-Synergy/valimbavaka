# Scénarios de test — PRO-01 · Création d'une promotion

Statut : ✅ tests automatiques verts en CI (07/11/2026), recette passée le 22/12/2026 · Ticket : [#58](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/58) · [description](description.md) · [guide](guide.md)

Légende de la colonne « Statut » : ✅ auto = test automatique vert · ✅ base = vérifié en base après migrations · 🔍 code = vérifié par lecture du code (aucun test) · ❌ écart = comportement différent de l'attendu · ⏭ hors périmètre = renvoyé à un autre ticket · 🧪 recette = à faire à la main. Détail : [CONSIGNE.md](../CONSIGNE.md#4-remplir-le-scénario-de-test).

Classes de test :
- `PromotionRulesTest` = `valimbavaka-core/src/test/java/org/vvs/valimbavaka/feature/promotion/service/impl/PromotionRulesTest.java`
- `PromotionServiceImplTest` = `valimbavaka-core/src/test/java/org/vvs/valimbavaka/feature/promotion/service/impl/PromotionServiceImplTest.java`
- `PromotionSecurityIT` = `valimbavaka-core/src/test/java/org/vvs/valimbavaka/feature/promotion/controller/PromotionSecurityIT.java`
- `promotion-request.spec.ts`, `promotion-service.spec.ts` = `valimbavaka-ui/src/app/features/promotions/data-access/`

## Pré-requis

| Élément | Valeur |
|---|---|
| Rôle(s) utilisé(s) | `ADMIN` (création et lecture), `SELLER` (lecture seule, création refusée), `DELIVERY_DRIVER` (aucun accès) |
| Données de départ | référentiels SYS-05 : gammes `BOTANIKA`, `ZEZIKA`, `SOLIKA` ; canaux `BOUTIQUE`, `FACEBOOK`, `TELEPHONE`, `LIVRAISON` ; un produit fini actif pour le périmètre `ARTICLES` |
| Migration | `2026_11_08-60-changelog.sql` (tables `promotions`, `promotion_channels`, `promotion_targets`, permission `promotions.create`) |
| Tickets à avoir déployés avant | ART-01, JNL-01, SYS-05 (tous dans `develop`) |

## Scénarios issus des critères d'acceptation

| # | Cas | Exemple | Résultat attendu | Test | Statut |
|---|---|---|---|---|---|
| 1 | Le formulaire couvre l'ensemble des champs et enregistre la promotion | admin : « Octobre rose », `PERCENT` 15, gamme Botanika, du jour J à J+30, canal Boutique | 201, `Location`, `scope` `RANGES`, `targetIds` = [gamme], `channelIds` = [canal], `usageCount` 0, `status` `ACTIVE` | `PromotionSecurityIT.createPromotion_byAdmin_returns201WithStatusAndTracesInJournal` | ✅ auto |
| 1b | Saisie normalisée avant enregistrement | nom `"  Octobre rose "`, description `" "`, code `" rose15 "`, canal en double | nom `Octobre rose`, description `null`, code `ROSE15`, un seul canal, compteur 0, ligne de journal `CREATE` | `PromotionServiceImplTest.createPromotion_validRequest_savesNormalizedPromotionAndTracesInJournal` | ✅ auto |
| 1c | Promotion automatique (sans code) | code `"  "` | code `null`, aucune recherche de doublon de code | `PromotionServiceImplTest.createPromotion_withoutCode_savesAutomaticPromotionWithoutCodeLookup` | ✅ auto |
| 1d | Statut déduit des dates (jour ouvré à Antananarivo) | horloge 2026-11-07T22:00Z (= 8 nov. 01:00 à Tana), début le 9 nov. | `SCHEDULED` | `PromotionServiceImplTest.getPromotionById_periodStartingTomorrow_mapsScheduledStatus` | ✅ auto |
| 1e | Formulaire → `PromotionWDto` | gamme `BOTANIKA`, canaux Boutique + Téléphone | `scope` `RANGES`, `targetIds` `['range-botanika']`, `channelIds` des codes `BOUTIQUE` et `TELEPHONE` | `promotion-request.spec.ts` « cible la gamme choisie et traduit les canaux… » | ✅ auto |
| 1f | Tout le catalogue | portée `ALL` | `scope` `ALL`, `targetIds` vide | `promotion-request.spec.ts` « n'envoie aucune cible pour tout le catalogue » | ✅ auto |
| 1g | Envoi par la file hors ligne | en ligne | `POST /api/v1/promotions` avec `Idempotency-Key` UUID ; `queued` faux, `body` = promotion | `promotion-service.spec.ts` « crée la promotion par POST avec une clé d'idempotence… » | ✅ auto |
| 1h | Carte affichée après création | `usageCount` 0, `usageLimit` 100 | carte « 0 / 100 », remise accordée « — » | `promotion-request.spec.ts` « affiche le compteur et la limite… » | ✅ auto |

## Sécurité et erreurs

| Cas | Exemple | Résultat attendu | Test | Statut |
|---|---|---|---|---|
| Sans jeton | `POST /api/v1/promotions` sans `Authorization` | 401 `UNAUTHENTICATED` | `PromotionSecurityIT.createPromotion_withoutToken_returns401` | ✅ auto |
| Mauvais rôle (création) | jeton vendeuse | 403 `FORBIDDEN` | `PromotionSecurityIT.createPromotion_bySeller_returns403` | ✅ auto |
| Mauvais rôle (lecture) | jeton livreur, `GET /{id}` | 403 | `PromotionSecurityIT.getPromotionById_byDeliveryDriver_returns403` | ✅ auto |
| Lecture par la vendeuse | promotion créée par l'admin | 200, même `id` | `PromotionSecurityIT.getPromotionById_bySeller_returnsTheCreatedPromotion` | ✅ auto |
| Mass assignment | `"id"`, `"status":"ENDED"`, `"usageCount":99` dans le corps | ignorés : nouvel `id`, compteur 0 | `PromotionSecurityIT.createPromotion_massAssignmentOfIdStatusAndUsageCount_isIgnored` | ✅ auto |
| Données invalides (format) | nom `"  "`, `channelIds` vide | 422 `VALIDATION_FAILED` | `PromotionSecurityIT.createPromotion_missingNameAndNoChannel_returns422` | ✅ auto |
| Données invalides (règle) | `PERCENT` 100.01 | 422 `VALIDATION_FAILED` | `PromotionSecurityIT.createPromotion_percentAbove100_returns422`, `PromotionRulesTest.check_percentAbove100_throwsBusinessException` | ✅ auto |
| Ressource introuvable | `GET /api/v1/promotions/{uuid inconnu}` | 404 `NOT_FOUND` | `PromotionSecurityIT.getPromotionById_unknownId_returns404`, `PromotionServiceImplTest.getPromotionById_unknownId_throwsNotFound` | ✅ auto |
| Doublon | code `AB12CD34EF56` existant, renvoyé en minuscules | 409 `CONFLICT` | `PromotionSecurityIT.createPromotion_codeAlreadyUsedWithOtherCase_returns409`, `PromotionServiceImplTest.createPromotion_codeAlreadyUsed_throwsConflictWithoutSaving` | ✅ auto |
| Journal | création | ligne `CREATE`, `resourceType` `PROMOTION` | `PromotionSecurityIT.createPromotion_byAdmin_returns201WithStatusAndTracesInJournal` | ✅ auto |

## Cas limites

| Cas | Exemple | Résultat attendu | Test | Statut |
|---|---|---|---|---|
| Pourcentage au maximum | `PERCENT` 100, fin aujourd'hui | accepté | `PromotionRulesTest.check_percentOf100OnWholeCatalogueEndingToday_passes` | ✅ auto |
| Pourcentage maximum + 0.01 | `PERCENT` 100.01 | 422 | `PromotionRulesTest.check_percentAbove100_throwsBusinessException` | ✅ auto |
| Valeur nulle ou négative | `value` 0 ou -5 | 422 (`@DecimalMin` exclusif) | 🔍 `PromotionWDto` (pas de test dédié) | 🔍 code |
| « X achetés » hors bornes | `BUY_X` 2.5, 1, 101 | 422 « entre 2 et 100 » | `PromotionRulesTest.check_buyXNotWholeOrBelow2OrAbove100_throwsBusinessException` | ✅ auto |
| « X achetés » avec zéros | `BUY_X` 3.00 | accepté | `PromotionRulesTest.check_buyX3WithTrailingZeros_passes` | ✅ auto |
| Fin avant début | du J+10 au J+9 | 422, aucun référentiel interrogé | `PromotionRulesTest.check_endBeforeStart_throwsBusinessException` | ✅ auto |
| Période déjà terminée | du J-10 à J-1 | 422 « déjà terminée » | `PromotionRulesTest.check_periodAlreadyOverYesterday_throwsBusinessException` | ✅ auto |
| Minuit à Antananarivo | 22:00 UTC = 01:00 le lendemain à Tana | le jour métier est celui de Tana | `PromotionServiceImplTest.createPromotion_validRequest_savesNormalizedPromotionAndTracesInJournal` (vérifie `check(…, 2026-11-08)`) | ✅ auto |
| Canal désactivé ou inconnu | `channelIds` = [uuid inconnu] | 422 | `PromotionRulesTest.check_inactiveChannel_throwsBusinessException` | ✅ auto |
| Tout le catalogue avec des cibles | `ALL` + 1 gamme | 422 | `PromotionRulesTest.check_wholeCatalogueWithTargets_throwsBusinessException` | ✅ auto |
| Gammes sans cible | `RANGES`, `targetIds` vide | 422 | `PromotionRulesTest.check_rangesWithoutTarget_throwsBusinessException` | ✅ auto |
| Gamme inconnue | `RANGES` + uuid inconnu | 422 | `PromotionRulesTest.check_unknownRange_throwsBusinessException` | ✅ auto |
| Article vendu actif | `ARTICLES` + produit fini actif | accepté | `PromotionRulesTest.check_activeFinishedArticle_passes` | ✅ auto |
| Article non vendable | matière première, produit fini désactivé, uuid inconnu | 422 « Article introuvable, désactivé ou non vendu » | `PromotionRulesTest.check_rawMaterialInactiveOrUnknownArticle_throwsBusinessException` | ✅ auto |
| Liste de cibles au maximum + 1 | 101 `targetIds` | 422 (`@Size(max = 100)`) | 🔍 `PromotionWDto` (pas de test dédié) | 🔍 code |
| Gamme absente du référentiel côté écran | portée `SOLIKA` désactivée | aucune cible envoyée, le serveur répond 422 | `promotion-request.spec.ts` « n'envoie pas de cible inconnue… » | ✅ auto |
| Deux admins, même code au même instant | deux `POST` avec `ROSE15` | un 201, un 409 (index unique `uq_promotions_code`, violation traduite en 409 par `GlobalExceptionHandler`) | 🔍 migration + `GlobalExceptionHandler` (pas de test de concurrence) | 🔍 code |
| Hors ligne | réseau coupé à l'envoi | saisie en file, toast `common.queuedSaved`, rejouée avec la même `Idempotency-Key` (SYS-07) | ✅ recette | ✅ recette |

## Tests existants

- Backend : `PromotionRulesTest` (12 tests), `PromotionServiceImplTest` (5 tests), `PromotionSecurityIT` (10 tests).
- Frontend : `promotion-request.spec.ts` (4 tests), `promotion-service.spec.ts` (1 test).
- `ArticleService.getArticlesByIds` (livré par TRF-04, réutilisé ici) n'a pas de test direct : il est simulé dans `PromotionRulesTest` (voir Anomalies).

## Recette manuelle (🧪)

| # | Étape | Résultat attendu | Statut |
|---|---|---|---|
| R1 | Admin → Promotions → formulaire « Nouvelle promotion » : nom, Pourcentage 15, gamme Botanika, dates, Boutique + Facebook, Programmer | toast « Promotion « … » enregistrée », carte en tête de liste avec son statut | ✅ recette |
| R2 | Même saisie avec un code déjà pris | toast « Promotion non enregistrée : Ce code promo est déjà utilisé… », formulaire conservé | ✅ recette |
| R3 | Pourcentage 120 | message du formulaire ; si forcé, 422 affiché en toast | ✅ recette |
| R4 | Couper le réseau (DevTools hors ligne), programmer une promotion, rétablir le réseau | toast « Saisie enregistrée hors connexion », puis synchronisation ; promotion visible dans le journal | ✅ recette |
| R5 | Vendeuse : ouvrir Promotions et tenter de programmer | la page s'ouvre ; l'envoi est refusé (403) | ✅ recette |

## Ajouts du 21/12/2026

| Cas | Exemple | Résultat attendu | Test auto | Statut |
|---|---|---|---|---|
| Nombres réels | 1 produit fini et 1 matière première de plus | total +1 | `ArticleRangeIT.getSellableCounts_afterOneMoreProductAndOneRawMaterial_countsOnlyTheProduct`, `ArticleRangeServiceImplTest.getSellableCounts_productsWithAndWithoutRange_countsAllInTheTotal` | ✅ auto |
| Choix du périmètre | 7 produits, dont 3 Zezika | « Tout le catalogue (7 articles) », « Gamme Zezika (3 articles) » | `promotion-list-page.spec.ts` « propose les gammes du référentiel… », `promotion-request.spec.ts` › `toScopes` | ✅ auto |
| Canaux | Boutique et Téléphone cochés | les deux identifiants sont envoyés | `promotion-request.spec.ts` « cible la gamme choisie et traduit les canaux… » | ✅ auto |

## Correctif du 22/12/2026 : erreurs à l'envoi du formulaire

Constaté au lancement (v1.0.1) : l'envoi échouait parfois. Le formulaire laissait partir des saisies que le serveur refuse (422), bloquait d'autres saisies sans message, et un double clic envoyait deux créations (409 avec un code, doublon sans code). La liste « S'applique à » affichait `promotions.scope.range` : même cause que le [correctif i18n de DSH-01](../DSH-01/scenario-test.md).

| Cas | Exemple | Résultat attendu | Test | Statut |
|---|---|---|---|---|
| Double envoi | « Programmer » deux fois de suite | un seul `POST`, bouton désactivé pendant l'envoi | `promotion-list-page.spec.ts` « n’envoie qu’une création quand on valide deux fois de suite » | ☐ à lancer en CI |
| Valeur refusée | Pourcentage 0 et 120 ; Montant 0 et 15.555 ; X achetés 1 et 2.5 | message sous la valeur, aucun `POST` | `promotion-list-page.spec.ts` « explique et n’envoie pas la valeur refusée : … » | ☐ à lancer en CI |
| Nom, période, limite | nom `"   "`, du 01/01/2020 au 31/01/2020, limite 1.5 | un message par champ, aucun `POST` | `promotion-list-page.spec.ts` « explique et n’envoie pas un nom vide, une fin passée ou une limite décimale » | ☐ à lancer en CI |
| Refus du serveur | 422 avec messages par champ | le toast donne ces messages, pas le message général | — | 🧪 |
| Choix du périmètre | poste déjà ouvert sur la v1.0.1, puis mis à jour | « Tout le catalogue », « Gamme Botanika »…, sélection possible | — | 🧪 |

## Ajout du 22/12/2026 : promotion sur des articles précis

Le serveur acceptait déjà le périmètre `ARTICLES` (`PromotionRulesTest.check_activeFinishedArticle_passes`) ; l'écran le propose maintenant.

| Cas | Exemple | Résultat attendu | Test | Statut |
|---|---|---|---|---|
| Choix proposé | gammes du référentiel | « Articles précis » après les gammes | `promotion-list-page.spec.ts` « propose les gammes du référentiel… » | ☐ à lancer en CI |
| Création | « Articles précis », Tonic Zezika 120 ml coché | produits finis actifs seulement ; `scope` `ARTICLES`, `targetIds` = [article] | `promotion-list-page.spec.ts` « crée une promotion sur les articles cochés, et en exige au moins un » ; `promotion-request.spec.ts` « cible les articles choisis » | ☐ à lancer en CI |
| Aucun article | rien de coché | « Choisissez au moins un article. », aucun `POST` | même test de `promotion-list-page.spec.ts` | ☐ à lancer en CI |
| Fiche | 2 articles ciblés | nombre et noms des articles | `promotion-detail.spec.ts` « nomme les articles ciblés » | ☐ à lancer en CI |
| Recherche | cocher Solika, chercher « shampoo », Entrée | Solika reste choisi, le formulaire n'est pas envoyé | — | 🧪 |
| Caisse | 15 % sur Solika 50 ml ; panier Solika + Tonic | seule la ligne Solika est remisée | — | 🧪 |

## Ajout du 22/12/2026 : montant par commande ou par article

`AMOUNT` retire le montant une fois par commande ; `ITEM_AMOUNT` le retire sur chaque unité des articles visés. Migration : `2026_12_22-10-changelog.sql`.

| Cas | Exemple | Résultat attendu | Test | Statut |
|---|---|---|---|---|
| Par article, serveur | 5 000 Ar ; articles à 8 500 : 1, 2, 2.5 et 0.5 unités | 5 000, 10 000, 10 000, 0 (unités entières) | `PromotionPricingTest.discountOf_itemAmount_isTakenOffEachWholeUnitAndCappedAtTheLine` | ☐ à lancer en CI |
| Borne et arrondi | 9 000 Ar sur 2 × 8 500 ; 0.5 Ar sur 3 | 17 000 (net jamais négatif) ; 2 | même test | ☐ à lancer en CI |
| Part par ligne | 2 savons visés à 60 000, 1 huile non visée | 10 000 sur le savon, rien sur l'huile | `PromotionPricingTest.sharesOf_itemAmountOnSeveralLines_givesEachTargetedArticleItsOwnDiscount` | ☐ à lancer en CI |
| Par article, caisse | mêmes exemples | mêmes montants que le serveur | `pos-pricing.spec.ts` « retire un montant sur chaque unité entière des articles visés, borné à la ligne (ITEM_AMOUNT) » | ☐ à lancer en CI |
| Formulaire | Montant 5 000, « Par commande » puis « Par article » | `kind` `AMOUNT` puis `ITEM_AMOUNT` | `promotion-list-page.spec.ts` « envoie un montant retiré « … » avec le type … » | ☐ à lancer en CI |
| Vente réelle | 5 000 Ar par article, 2 Ampoules à 60 000 | remise 10 000, à payer 110 000, même total sur la facture | — | 🧪 |

## Ajout du 23/12/2026 (v1.3.2) : arrêter une promotion

| Cas | Exemple | Résultat attendu | Test | Statut |
|---|---|---|---|---|
| Arrêt par l'administrateur | −50 % saisi au lieu de −5 % | `ENDED` aussitôt, absente des promotions actives, journal | `PromotionServiceImplTest.stopPromotion_active_endsItAtOnceAndTracesJournal`, `PromotionSecurityIT.stopPromotion_byAdmin_leavesTheActiveListAndCannotStopTwice` | ☐ |
| Déjà terminée | second arrêt | 409 | `PromotionServiceImplTest.stopPromotion_alreadyStopped_throwsConflict` | ☐ |
| Sans jeton, vendeuse | — | 401, 403 ; bouton absent | `PromotionSecurityIT.stopPromotion_byAdmin_leavesTheActiveListAndCannotStopTwice`, `promotion-detail.spec.ts` « ne propose pas l’arrêt à la vendeuse » | ☐ |
| Écran | arrêt confirmé | message, fiche et liste relues | `promotion-detail.spec.ts` « arrête la promotion après confirmation, puis relit la fiche » | ☐ |

## Résultat de l'exécution

- Date : 07/11/2026, CI GitHub sur `feature/PRO-01-creation-promotion` (commit 965dc7f) : tous les contrôles verts (Spotless, Checkstyle, Spring Boot, Angular, Prettier/ESLint, gitleaks, CodeQL, Qodana).
- Backend : 287 tests unitaires + 252 tests d'intégration, 0 échec ; dont `PromotionRulesTest` 12, `PromotionServiceImplTest` 5, `PromotionSecurityIT` 10.
- Frontend : 288 tests (53 fichiers), 0 échec ; dont `promotion-request.spec.ts` 4, `promotion-service.spec.ts` 1, contrôle axe de la page promotions (`demo-pages.a11y.spec.ts`).
- Corrections apportées pour passer la CI : formatage Spotless (`PromotionWDto`, `PromotionSecurityIT`) ; la vendeuse de test de `PromotionSecurityIT` reçoit un canal de vente et un taux de commission (exigés pour une vendeuse) ; `demo-pages.a11y.spec.ts` répond aux appels API des pages déjà branchées (référentiels) au lieu d'attendre indéfiniment.
- Environnement : CI GitHub (`mvn -B -ntp verify`, `npx ng test --watch=false`).
- Anomalies ouvertes :
  1. (faible) `ArticleService.getArticlesByIds` sans test d'intégration propre — à ajouter dans `ArticleRepositoryIT` ou lors de PRO-02.
  2. (faible) Bornes `value` ≤ 0 et 101 cibles vérifiées par lecture de `PromotionWDto` seulement.
  3. (faible) Concurrence sur le code : couverte par l'index unique, pas par un test.
- Étapes 🧪 restantes : 0, voir « Recette du 22/12/2026 » ; 5 à passer pour le correctif et les ajouts du 22/12/2026 (tests écrits, à lancer en CI).
- Ajouts du 21/12/2026 : tests écrits, exécutés en CI le 21/12/2026 : tout est vert (PR #256).

## Recette du 22/12/2026

Rejouée dans l’application (navigateur Chromium piloté, base neuve, journée simulée du [scénario complet](../../recette/journee-complete.md)).

| Cas | Constat | Statut |
|---|---|---|
| Gammes du formulaire | nombre réel d’articles par gamme | ✅ recette |
| R1, 15 % sur une gamme, deux canaux | enregistrée | ✅ recette |
| R2, code déjà pris | message clair, formulaire conservé | ✅ recette |
| R3, 120 % | rien n’est envoyé | ✅ recette |
| R4, hors ligne | en file, puis créée une seule fois, visible au journal | ✅ recette |
| R5, vendeuse | page ouverte, création refusée (403) | ✅ recette |

Aucune étape restante.
