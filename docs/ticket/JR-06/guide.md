# Guide d'intégration — JR-06 · Verrouillage de la clôture du jour

Statut : ✅ écrit le 12/11/2026 — tests verts en CI le 12/11/2026 (voir « Résultat de l'exécution » du scénario) · Ticket : [#93](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/93) · [description](description.md) · [scénario de test](scenario-test.md)

## En bref

`POST /api/v1/days/closing/lock` verrouille la journée du jour. Le serveur relit la réconciliation, exige que **toutes les lignes soient comptées** (JR-05) et que **chaque écart ait son motif** sur le théorique d'aujourd'hui (une vente faite après le comptage change le théorique sans toucher le comptage enregistré), remplace les lignes de `day_closing_counts` dont le théorique a bougé (la clôture est figée sur ces lignes), passe la journée à `CLOSED` et écrit une ligne de journal qui nomme les écarts. Ensuite plus aucune vente, annulation, avoir, livraison réussie ni comptage n'est accepté pour cette date (409) ; la lecture reste possible. L'écran `/day/close` appelle ce verrouillage et affiche le message de confirmation.

## Contrat exposé

### Endpoints backend

| Méthode | URL | Permission (`@HasPermission`) | Entrée | Sortie (`XxxRDto`) | Erreurs |
|---|---|---|---|---|---|
| POST | `/api/v1/days/closing/lock` | `days.close` (administrateur, vendeuse) | aucune (ni corps ni paramètre : le statut ne vient jamais du client) | 200 `DayClosingRDto` (la réconciliation de la journée clôturée, `status` `CLOSED`) | 401, 403, 409 (journée non ouverte, déjà clôturée, ou clôturée par une requête simultanée), 422 (ligne non comptée, écart sans motif) |

- Contrôleur : `feature/dayclosing/controller/DayClosingController.java` (méthode `lock`, même classe que JR-04 et JR-05, un seul appel de service).
- `GET /api/v1/days/closing` et `PUT /api/v1/days/closing/counts` : inchangés ; le second répond 409 « déjà clôturée » une fois la journée close.

### Services et ports Java réutilisables

| Port | Méthode | Rôle |
|---|---|---|
| `feature.dayclosing.service.DayClosingLockService` | `DayClosingRDto lock(@Nullable LocalDate date)` | Verrouillage complet, tout ou rien (`DayClosingLockServiceImpl.lock`). |
| `feature.day.service.BusinessDayService` | `BusinessDayRDto lockOpenDay(@Nullable LocalDate date)` | **Nouveau** : journée du jour lue sous verrou en écriture jusqu'à la fin de la transaction ; 409 si non ouverte ou déjà clôturée. |
| idem | `BusinessDayRDto closeDay(@Nullable LocalDate date)` | **Nouveau** : passe la journée du jour à `CLOSED` (sous verrou) ; 409 comme ci-dessus. Ne vérifie ni ne journalise rien : c'est le travail de l'appelant. |
| idem | `BusinessDayRDto requireOpenDay()` | Inchangé (409) ; le message distingue maintenant « n'est pas ouverte » de « est déjà clôturée ». |
| `feature.day.domain.BusinessDay` | `close()` | Statut `CLOSED` (`IllegalStateException` si la journée n'est pas ouverte). |
| `feature.day.repository.BusinessDayRepository` | `findByBusinessDateForUpdate(LocalDate)` | Lecture avec `PESSIMISTIC_WRITE`. |

Déroulé de `DayClosingLockServiceImpl.lock` (une transaction) :
1. `lockOpenDay()` : verrou de la journée ; un `saveCounts` simultané (JR-05, qui prend le même verrou en premier) attend, puis reçoit 409.
2. `DayClosingService.getClosing()` : réconciliation relue, théorique d'aujourd'hui.
3. Chaque ligne est rapprochée de son comptage enregistré : ligne sans comptage → 422 (liste bornée à 10 références) ; comptage ≠ théorique d'aujourd'hui sans motif → 422.
4. Les comptages dont le théorique a changé sont remplacés (`DayClosingCount.recount`) : théorique figé, motif conservé s'il y a encore un écart, effacé sinon (contrainte `ck_day_closing_counts_reason_gap`).
5. `closeDay()`, puis une ligne de journal `UPDATE` sur `BUSINESS_DAY`, puis relecture de la réconciliation.

### Ce qui est refusé une fois la journée `CLOSED`

Vérifié dans le code existant, rien n'a été recodé :
- **Vente** (`SaleServiceImpl.record` et `createSale`, donc aussi la vente d'une livraison réussie LIV-03 et la vente au comptoir) : `BusinessDayService.requireOpenDay()` → 409.
- **Annulation de vente** (`SaleServiceImpl.cancel`), donc **avoir FAC-04** (`CreditNoteServiceImpl`) et **annulation de livraison LIV-05** (`DeliveryUndoServiceImpl`) : `requireOpenDay()` ; 409 aussi si la vente appartient à une autre journée que la journée ouverte.
- **Comptage du soir** (`DayClosingCountServiceImpl.saveCounts`) : 409 « déjà clôturée ».
- **Ouverture** : `openDay` refuse déjà une journée déjà ouverte pour la date (409), close ou non ; il n'existe pas de réouverture.

### Frontend (`features/day`)

- `data-access/day-service.ts` : `lock()` → `POST /api/v1/days/closing/lock` par la file hors ligne (`OutboxService.submit`, sans corps) ; renvoie `SubmitResult<DayClosing>` (`body` = réconciliation de la journée clôturée). `saveCounts` et `lock` partagent `toClosingResult`. L'ancienne simulation (`DayLockWDto`, `ClosingState.toRequest`) est supprimée.
- `data-access/day-models.ts` : `DayClosing.status`, `ClosingLine.saved` (le serveur a déjà un comptage pour la ligne).
- `data-access/closing-state.ts` : `unsaved` (lignes dont le comptage ou le motif affichés diffèrent de ceux enregistrés).
- `pages/day-close-page` : `canLock` = journée ouverte, aucun motif manquant, `unsaved` à 0 ; `locked` (statut `CLOSED`) désactive les saisies, cache le bouton et affiche le bandeau ; `confirmLock` appelle `lock()`, affiche le toast de confirmation ou, en erreur, une alerte `role="alert"` ; hors ligne, toast « Saisie enregistrée hors connexion ».
- Traductions (fr, mg) : `day.close.lockHint` et `day.close.lockedToast` modifiées, `day.close.lockedBannerNoTime` ajoutée.

### Données

- **Aucune migration** : le statut `CLOSED` et sa contrainte `ck_business_days_status` existent depuis JR-01 ; le verrouillage réutilise `day_closing_counts` (JR-05).
- Journal : une ligne `UPDATE` sur `BUSINESS_DAY` (id de la journée) par verrouillage réussi : « Clôture de la journée du 11/11/2026 : 12 ligne(s) comptée(s), 2 écart(s) (ART-0031 -2 LOSS, ART-0032 +1 ENTRY_ERROR) » (10 écarts nommés au plus, puis « et N autre(s) » ; libellé tronqué à 500 caractères par JNL-01). Aucune ligne pour un refus.
- Aucune nouvelle permission : `days.close` (JR-04).

## Règles métier à respecter par les autres tickets

- **Écriture datée d'une journée** : une feature qui enregistre une opération rattachée à la journée du jour appelle `BusinessDayService.requireOpenDay()` (409 si close). C'est le seul point de contrôle.
- **Écart** = `counted − theoretical`, recalculé au verrouillage sur le théorique d'aujourd'hui ; les lignes de `day_closing_counts` d'une journée `CLOSED` sont définitives (théorique figé au verrouillage).
- **Journée close** : `DayClosingService.getClosing()` et `GET /api/v1/days/live` restent lisibles ; `status` vaut `CLOSED`.
- **Pas de réouverture** : non demandée par le ticket, non livrée. Corriger une journée close passe par une contre-opération du lendemain (texte de l'écran).
- **Lendemain** : l'ouverture (JR-01 / JR-02) ne dépend pas du statut de la veille ; la reprise des quantités lit les transferts du matin de la dernière journée ouverte avant aujourd'hui, close ou non.
- **Droit** : `days.close` (administrateur et, depuis la v1.1.0, vendeuse ; migration `2026_12_22-40-changelog.sql`).

## Complément du 21/12/2026 : caisse et liste de contrôle réelles

**Décision client du 21/12/2026** : la clôture ne montre plus aucun montant inventé.

| Méthode | URL | Permission | Entrée | Sortie | Erreurs |
|---|---|---|---|---|---|
| GET | `/api/v1/days/closing/cash` | `days.close` | aucune | 200 `ClosingCashRDto` | 401, 403, 409 (journée non ouverte) |
| PUT | `/api/v1/days/closing/cash` | `days.close` | `ClosingCashWDto` : `counts` (1 à 20 : `locationId`, `counted` ≥ 0, 2 décimales) | 200 `ClosingCashRDto` | 401, 403, 404 (emplacement hors clôture), 409, 422 |
| GET | `/api/v1/days/closing/checklist` | `days.close` | aucune | 200 `ClosingChecklistRDto` | 401, 403 |

- **Espèces attendues** d'un emplacement (`sales.stock_location_id`) = ventes `CASH` et `ON_DELIVERY` du jour (`VALIDATED` ou `REVERSED`) − ventes remboursées ce jour (`reversed_on`). `otherMethods` : même calcul pour MVola, Orange Money et carte. Une vente `CANCELLED` ne compte pas. Port : `SalePaymentService.getPaymentTotals(LocalDate)`.
- **Prestations salon** : `service_records` porte un prix mais pas de moyen de paiement. Leur total (`servicesCount`, `servicesTotal`) est affiché à part, jamais ajouté aux espèces attendues.
- **Verrouillage** : 422 « Comptez les espèces avant le verrouillage : <emplacements>. » si un emplacement dont l'attendu n'est pas nul n'est pas compté. L'attendu et les autres moyens sont figés (`ClosingCashFreezer`), et une ligne de journal « Caisse de la journée du … » donne attendu, compté et écart. Un écart de caisse n'exige pas de motif.
- **Table** `day_closing_cash` (migration `2026_12_21-40`) : une ligne par journée et emplacement ; `counted_amount` vaut `NULL` si rien n'était attendu ni compté. Une journée clôturée avant cette version n'a pas de ligne : montants `null`, « — » à l'écran.
- **Écran** : champ « compté » vide tant que rien n'est enregistré ; « Enregistrer le comptage » envoie le stock puis la caisse et nomme la partie refusée (`ClosingCashState`, `DayClosePage.saveCounts`). La route n'a plus `underConstruction`, `day-fixtures.ts` est supprimé.
- **Liste de contrôle** : livraisons du jour livrées, en échec ou annulées sur le total prévu ; shootings au retour prévu dépassé (lien `/services?view=shooting`) ; tickets en attente **sur ce poste** (`HeldTicketStore.count`). Ce sont des avertissements : ils ne bloquent pas.
- **Limite** : le total des prestations n'est pas figé.
- **Tests** : une classe qui enregistre une caisse doit supprimer ses lignes de `day_closing_cash` (clé étrangère vers `business_days`).

## Complément du 22/12/2026 (v1.1.0) : journée oubliée et course vente / verrouillage

- **Dépenses internes** ([DEP-01](../DEP-01/guide.md)) : les dépenses en espèces du jour sont déduites des espèces attendues (`ClosingCashLineRDto.cashExpenses`, colonne `day_closing_cash.expenses_amount`) et nommées dans la ligne de journal de la caisse.
- **Journée oubliée** : passé minuit, une journée restée ouverte ne pouvait plus être clôturée. Les routes `/closing`, `/closing/salon`, `/closing/counts`, `/closing/cash`, `/closing/checklist` et `/closing/lock` acceptent maintenant `?date=AAAA-MM-JJ` ; sans date, c'est aujourd'hui (rien ne change pour les appels existants). Date jamais ouverte ou future : 409 ; date illisible : 400.
- **Signalement** : `ClosingChecklistRDto.forgottenDate` porte la plus ancienne journée passée encore ouverte (`BusinessDayService.findForgottenDate`), `null` sinon. L'écran affiche un avis avec le bouton « Clôturer cette journée » (`components/closing-day-notice`, `DayClosePage.showDay`), y compris quand la journée d'aujourd'hui n'est pas ouverte.
- **Règles inchangées** : l'ouverture n'est pas bloquée par une veille non clôturée ; une journée close ne se rouvre pas. Le théorique et la caisse d'une journée oubliée ne contiennent que ses propres mouvements : il faut compter ce qu'il restait ce soir-là.
- **Course vente / verrouillage** : `requireOpenDay()` lit la journée sous verrou partagé (`BusinessDayRepository.findByBusinessDateForShare`). Les ventes ne s'attendent pas entre elles ; le verrouillage attend la fin des ventes en cours, et une vente arrivée pendant le verrouillage attend puis reçoit 409. `requireOpenDay()` s'appelle donc dans une transaction d'écriture.
- **Correction du stock** : depuis [JR-08](../JR-08/guide.md), le verrouillage du jour donne au stock la quantité comptée. Une journée oubliée ne le corrige pas.

## Fichiers concernés

**Backend** (`valimbavaka-core/src/main/java/org/vvs/valimbavaka/feature/`)
- `dayclosing/controller/DayClosingController.java` ; `dayclosing/service/DayClosingLockService.java` ; `dayclosing/service/impl/DayClosingLockServiceImpl.java` ; `dayclosing/service/impl/DayClosingCountServiceImpl.java` (prend le verrou de la journée avant de lire)
- `day/domain/BusinessDay.java` (`close`) ; `day/repository/BusinessDayRepository.java` ; `day/service/BusinessDayService.java` ; `day/service/impl/BusinessDayServiceImpl.java`

**Frontend** (`valimbavaka-ui/src/app/`)
- `features/day/data-access/day-models.ts`, `day-service.ts`, `closing-state.ts` ; `features/day/pages/day-close-page/` (`.ts`, `.html`) ; `public/i18n/fr.json`, `mg.json`

**Tests**
- Backend : `feature/dayclosing/controller/DayClosingLockIT.java`, `feature/dayclosing/service/impl/DayClosingLockServiceImplTest.java`, `feature/day/service/impl/BusinessDayServiceImplTest.java`, `DayClosingCountServiceImplTest.java` (constructeur)
- Frontend : `features/day/pages/day-close-page/day-close-lock.spec.ts`, `features/day/data-access/day-service.spec.ts`

## Dépendances

**Ce ticket s'appuie sur** :
- [JR-05](../JR-05/guide.md) : comptages et motifs (`day_closing_counts`, `DayClosingCountRepository`) ; [JR-04](../JR-04/guide.md) : réconciliation, permission `days.close` ; [JR-01](../JR-01/guide.md) / [JR-02](../JR-02/description.md) : journée, statuts, ouverture du lendemain ; [JNL-01](../JNL-01/guide.md) : journal ; [SYS-07](../SYS-07/guide.md) : file hors ligne.

**Ces tickets s'appuient sur lui** :
- aucun ; [SRV-04](../SRV-04/description.md) (consommation salon dans la clôture) n'est pas livré ici.

## Comment l'utiliser depuis un autre ticket

```java
businessDayService.requireOpenDay();   // 409 si la journée du jour est close ou absente : à appeler avant d'écrire
```

```ts
this.dayService.lock(); // Observable<SubmitResult<DayClosing>> : body.status === 'CLOSED'
```

## Points d'attention

- **Hypothèse (verrouillage = comptage complet)** : le critère parle d'un message de confirmation et de l'écart consigné ; le ticket n'en dit pas plus. Le verrouillage exige que toutes les lignes de la réconciliation soient comptées et motivées, comme le laissait entendre JR-05. À valider par le PO.
- **Hypothèse (« écart consigné au journal »)** : une seule ligne de journal par verrouillage, avec les écarts nommés (référence, quantité signée, motif), plutôt qu'une ligne par écart. Les motifs y apparaissent par leur code (`LOSS`, `BREAKAGE`…).
- **Hypothèse (comptage à enregistrer avant)** : l'écran envoie le verrouillage seulement quand le comptage affiché est celui enregistré (`unsaved` à 0) ; il ne l'enregistre pas à la place de l'administrateur.
- **Hypothèse (pas de réouverture)** : aucune route ne rouvre une journée close ; non demandé.
- **Trous non comblés** (comblés depuis par [JR-10](../JR-10/description.md), règle par opération) : seules les écritures qui passent par `requireOpenDay()` sont refusées après le verrouillage (vente, annulation, avoir, annulation de livraison, livraison réussie, comptage). Les écritures non rattachées à une journée ne le sont pas : sortie shooting et son retour (SHO), prestation salon (SRV-02), transfert (TRF), réception, production, inventaire. Les refuser toucherait à des gestes physiques (un retour de shooting ne se refuse pas) et à plusieurs tickets ; à décider avec le PO (un garde « jamais sur une journée close » dans la sortie shooting et la prestation salon serait peu coûteux).
- **Course vente / verrouillage** : fermée le 22/12/2026, voir le complément ci-dessus.
- **Caisse et liste de contrôle** : réelles depuis le 21/12/2026, voir le complément ci-dessus. Consommation salon dans la clôture : SRV-04.
- **Traduction malgache** : les trois textes ajoutés en `mg.json` sont à faire relire.
- **Base de test partagée** : `DayClosingLockIT` clôture la journée du jour ; elle la remet à `OPEN` et supprime les lignes de comptage après chaque test. Toute nouvelle classe qui clôture la journée doit faire de même.
- La recette manuelle 🧪 reste à passer (six étapes, voir le scénario).

## Complément du 22/12/2026 (v1.2.0) : export de la clôture et choix du jour

| Méthode | URL | Permission | Sortie | Erreurs |
|---|---|---|---|---|
| GET | `/api/v1/days/closing/export?date=` | `days.close` | 200 xlsx `cloture-AAAA-MM-JJ.xlsx` : Clôture, Caisse, Stock, Articles vendus | 400, 401, 403 (livreur), 409 (journée non clôturée) |
| GET | `/api/v1/days/closing/export/pdf?date=` | `days.close` | 200 PDF, mêmes chiffres, avec une ligne à signer | idem |

- `date` absente = aujourd'hui à Madagascar. Seule une journée **clôturée** s'exporte : avant, les chiffres sont provisoires.
- `ClosingExportReader` lit les quantités et la caisse **figées par le verrouillage** (`day_closing_counts`,
  `day_closing_cash`). L'écran, lui, recalcule le théorique depuis le registre : un mouvement de stock fait après le
  verrouillage peut donc y apparaître, pas dans le fichier. Les articles vendus viennent de `SaleDaySummaryService` (VTE-07).
- `BusinessDayService.findClosure(date)` : heure et auteur du verrouillage.
- `PdfExporter.export(out, reports…)` (SYS-01) : plusieurs tableaux dans un même PDF, l'un sous l'autre.
- Écran : `components/closing-day-tools` (jour, puis « PDF » et « Excel » quand la journée est verrouillée). Changer de
  jour perd un comptage saisi mais non enregistré.

## Complément du 23/12/2026 (v1.3.0) : fond de caisse

- **Règle** : espèces attendues = fond du matin + ventes − dépenses en espèces. Le fond du matin est le « fond laissé » de
  la dernière journée **clôturée**, emplacement par emplacement (`ClosingCashReader`,
  `BusinessDayService.findLastClosedDayBefore`). Il ne se saisit pas le matin.
- **API** : `ClosingCashCountWDto.floatLeft` (facultatif, entre 0 et le compté, sinon 422) ; `ClosingCashLineRDto` porte
  `openingFloat` et `floatLeft`. Absent, rien n'est repris le lendemain ; l'écran, lui, l'exige dès que des espèces sont
  comptées (0 si tout est retiré).
- **Table** : `day_closing_cash.opening_float_amount` (figé au verrouillage) et `float_left_amount`, migration
  `2026_12_23-10`.
- **Écran** : `components/closing-cash-card` (fond, « À retirer de la caisse ») et `components/closing-expense-dialog`, qui
  réutilise le formulaire de [DEP-01](../DEP-01/guide.md). Le bouton « Saisir une dépense » demande `expenses.create` et
  n'apparaît pas sur une journée passée : une dépense va toujours sur la journée du jour.
- **Limites** : le premier soir après l'installation, la monnaie déjà en caisse apparaît en écart positif (aucun fond
  connu), une seule fois. Si la veille est clôturée après la journée du jour, le fond de celle-ci ne change plus.

## Complément du 23/12/2026 (v1.4.0) : net du jour

- Sous la caisse et dans les fichiers PDF et Excel : ventes du jour, dépenses internes et net ([VTE-10](../VTE-10/guide.md)).
  Le calcul des espèces attendues ne change pas.

## Complément du 24/12/2026 (v1.7.0) : le compté reste dans la caisse

- Le « fond laissé » et « À retirer de la caisse » du 23/12 disparaissent : tout ce qui est compté devient le fond du
  lendemain. L'argent pris par le chef est un décaissement, voir [DEP-02](../DEP-02/guide.md).
