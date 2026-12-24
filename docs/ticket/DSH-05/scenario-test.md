# Scénario de test — DSH-05 · Tableau de bord sur une période

Statut : tests automatiques écrits, ☐ à lancer en CI · [description](description.md) · [guide](guide.md)

Légende : ☐ = test écrit, pas encore exécuté · 🧪 = à faire à la main.

## Pré-requis

- `ADMIN` ; `SELLER` et `DELIVERY_DRIVER` pour les refus.
- Journée ouverte, un savon à 8 500 Ar en stock, une vendeuse. `DashboardPeriodIT` déplace ses ventes en 1971 pour avoir
  des chiffres exacts.

## Critères d'acceptation

| # | Cas | Exemple | Résultat attendu | Test | Statut |
|---|---|---|---|---|---|
| 1 | Raccourcis | le 24/12/2026 | aujourd'hui, 23/12, 18/12 → 24/12, 01/12 → 24/12, 01/11 → 30/11 | `dashboard-period.spec.ts` « calcule le raccourci … » | ☐ |
| 1b | Changement d'année, février bissextile | 01/01/2027, 31/03/2028 | hier = 31/12/2026 ; mois dernier finit le 29/02/2028 | `dashboard-period.spec.ts` « traverse l’année et le mois de février bissextile » | ☐ |
| 1c | Date saisie | « Du » 01/11/2026 | relecture depuis le 01/11 | `period-analysis.spec.ts` « relit la période quand une date saisie JJ/MM/AAAA change » | ☐ |
| 1d | Raccourci cliqué | « Mois dernier » | relecture et période annoncée | `period-analysis.spec.ts` « relit et annonce la période d’un raccourci » | ☐ |
| 2 | Chiffres comparés | 3 jours : 25 500 Ar en 2 ventes, 5 500 de dépenses ; avant : 8 500 et 1 000 | CA +200 %, net 20 000 (+166,7 %), panier 12 750 ; vente du 4ᵉ jour avant ignorée | `DashboardPeriodIT.getPeriod_threeDays_comparesTheFiguresWithTheThreeDaysBefore` | ☐ |
| 2b | Mêmes règles, unitaire | 300 000 contre 200 000 | +50 % ; dépenses parties de 0 : pas de pourcentage | `DashboardPeriodServiceImplTest.getPeriod_salesAndExpenses_comparesEachFigureWithAsManyDaysBefore` | ☐ |
| 2c | Période d'avant | 03/03 → 09/03/2026 | 24/02 → 02/03/2026 | `ReportPeriodTest.previous_freeRunOfDays_isAsManyDaysJustBeforeEvenAcrossAMonth` | ☐ |
| 2d | Écran | 1 284 000 contre 1 142 500 | « +12,4 % », « Avant : 1 142 500 Ar », dates comparées en JJ/MM/AAAA | `period-analysis.spec.ts` « compare chaque chiffre à la période d’avant et donne ses dates » | ☐ |
| 3 | Courbe, répartition, classements | 17 000, 0, 8 500 | 3 points, gamme et boutique à 25 500, 1 article, vendeuse à 2 ventes | `DashboardPeriodIT.getPeriod_threeDays_givesTheCurveTheSplitAndTheRankingsOfThePeriod` | ☐ |
| 3b | Barres d'une semaine | 7 jours | date et montant exacts dans l'infobulle | `period-analysis.spec.ts` « dessine une barre par jour … » | ☐ |
| 3c | Longue période | 31 jours ; 70 jours | barres serrées avec 7 dates ; une barre par mois | `period-analysis.spec.ts` « serre les barres d’un mois … », « réunit les jours par mois au-delà de 62 jours » | ☐ |
| 3d | Parts et classements à l'écran | 3 gammes, 3 canaux, 2 vendeuses | valeur et part ; objectif seulement s'il est donné | `period-analysis.spec.ts` « montre la part … », « classe les articles et les vendeuses … » | ☐ |
| 3e | Objectif mensuel | mois entier, mois en cours, 3 jours, 2 mois | donné pour les deux premiers seulement | `DashboardPeriodServiceImplTest.getPeriod_wholeMonthOrCurrentMonthToDate_keepsTheMonthlyTarget`, `…getPeriod_daysOfAMonth_leavesTheMonthlyTargetOfTheSellersOut`, `…getPeriod_fromTheFirstOfAnEarlierMonthToToday_leavesTheMonthlyTargetOut` | ☐ |
| 4 | Adresse lue | `?from=2026-11-05&to=2026-11-11` | mêmes dates dans la requête, lue à l'ouverture de l'onglet seulement | `dashboard-page.spec.ts` « lit la période seulement à l’ouverture de l’analyse … » | ☐ |
| 4b | Adresse écrite | « Aujourd'hui » | `from` et `to` ajoutés, onglet gardé | `dashboard-page.spec.ts` « écrit dans l’adresse la période choisie … » | ☐ |
| 5 | Période refusée | à l'envers, 367 jours, une seule date | 422 `VALIDATION_FAILED` ; à l'écran, raison affichée et rien d'envoyé | `DashboardPeriodIT.getPeriod_unusablePeriod_returns422`, `period-analysis.spec.ts` « n’envoie pas une période à l’envers … » | ☐ |
| 6 | Vue d'ensemble inchangée | ouverture de `/dashboard` | cockpit du jour, aucun appel à `/period` | `dashboard-page.spec.ts`, `dashboard-overview.spec.ts` | ☐ |

## Sécurité et erreurs

| Cas | Résultat attendu | Test | Statut |
|---|---|---|---|
| Sans jeton | 401 `UNAUTHENTICATED` | `DashboardPeriodIT.getPeriod_withoutToken_returns401` | ☐ |
| Vendeuse, livreur | 403 `FORBIDDEN` | `DashboardPeriodIT.getPeriod_sellerAndDeliveryDriver_return403` | ☐ |
| Date illisible (`10/11/2026`) | 400 `MALFORMED_REQUEST` | `DashboardPeriodIT.getPeriod_unreadableDate_returns400` | ☐ |
| Date inexistante dans l'adresse (`2026-02-30`) | 7 derniers jours | `dashboard-period.spec.ts` « lit l’adresse … » | ☐ |
| Lecture en échec ou hors ligne | dates gardées, « Réessayer » relit | `period-analysis.spec.ts` « garde les dates quand la lecture échoue … » | ☐ |
| 404, 409, champ `id`/`role` | sans objet : lecture seule | — | — |

## Cas limites

| Cas | Résultat attendu | Test | Statut |
|---|---|---|---|
| Sans date | 7 derniers jours d'Antananarivo, même à 00:30 | `DashboardPeriodServiceImplTest.getPeriod_withoutDates_readsTheLastSevenDaysOfAntananarivo`, `DashboardPeriodIT.getPeriod_withoutDates_returnsTheLastSevenDays` | ☐ |
| 366 jours exactement | acceptés, 366 points | `DashboardPeriodIT.getPeriod_longestPeriod_returns366Points`, `DashboardPeriodServiceImplTest.getPeriod_longestPeriod_isAccepted` | ☐ |
| Vente retournée plus tard | retirée au jour du retour ; période négative possible | `DashboardPeriodIT.getPeriod_saleReturnedLater_isTakenOffOnTheDayOfTheReturn` | ☐ |
| Jour négatif | barre rouge sous la ligne de 0 | `period-analysis.spec.ts` « dessine sous la ligne de zéro … » | ☐ |
| Aucune vente | zéros, aucun pourcentage, états vides | `DashboardPeriodIT.getPeriod_emptyPeriod_returnsZerosAndNoPercentage`, `period-analysis.spec.ts` « montre des états vides … » | ☐ |
| Un seul jour | pas de courbe, « Comparé au 10/11/2026. » | `period-analysis.spec.ts` « n’affiche pas de courbe pour un seul jour … » | ☐ |
| Accessibilité | aucune violation axe | `demo-pages.a11y.spec.ts` (entrée `dashboard-period`) | ☐ |
| Doublon, concurrence | sans objet : lecture seule | — | — |

## Recette manuelle

| # | Étape | Attendu | Statut |
|---|---|---|---|
| R1 | Analyse, « Hier », puis page Ventes du même jour | même CA et même nombre de ventes | 🧪 |
| R2 | « Mois dernier », puis Rapports du même mois | même CA, mêmes gammes, mêmes meilleurs articles | 🧪 |
| R3 | Taper deux dates, recharger la page | mêmes dates, mêmes chiffres | 🧪 |
| R4 | Même écran sur téléphone | rien ne dépasse, courbe lisible | 🧪 |

## Résultat de l'exécution

- 24/12/2026 : code compilé (backend, tests, frontend) ; tests automatiques **non exécutés**, à lancer en CI.
- Écran relu avec des réponses d'API simulées, en 1 366 px et 390 px : semaine, mois, deux mois, année, un jour, période
  à l'envers.
