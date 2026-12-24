# Guide d'intégration — DSH-05 · Tableau de bord sur une période

Statut : code écrit, tests ☐ à lancer en CI · Ticket : [#289](https://github.com/Virtual-Vision-Synergy/valimbavaka/issues/289) · [description](description.md) · [scénario de test](scenario-test.md)

## En bref

L'onglet « Analyse par période » de `/dashboard` lit les jours choisis en un seul appel : chiffres comparés à la période
d'avant, courbe, répartition, meilleurs articles et vendeuses. La vue d'ensemble n'a pas changé.

## Contrat exposé

### Endpoint backend

| Méthode | URL | Permission | Entrée | Sortie | Erreurs |
|---|---|---|---|---|---|
| GET | `/api/v1/dashboard/period` | `reports.read` (ADMIN) | `from`, `to` (AAAA-MM-JJ, bornes comprises) ; sans aucune date : les 7 derniers jours | `DashboardPeriodRDto` | 400 date illisible, 401, 403, 422 une seule date, période à l'envers ou de plus de 366 jours |

`DashboardPeriodRDto` : `from`, `to`, `previousFrom`, `previousTo`, `kpis` (`revenue`, `expenses`, `net`, `salesCount`,
`averageBasket`, chacun `value`, `previousValue`, `changePercent` nul si l'ancien chiffre est à 0 ou négatif), `points[]`
(un par jour), `byRange[]`, `byChannel[]`, `topArticles[]` (5 au plus), `sellers[]`. Listes bornées, non paginées.

`GET /api/v1/dashboard`, `/overview`, `/revenue-trend` et `/revenue-split` gardent leur contrat. L'écran n'appelle plus
les deux derniers.

### Java réutilisable

- `DashboardPeriodService#getPeriod` : contrôle la période et assemble les lectures ; aucun calcul de CA propre.
- `ReportPeriod#between` : suite libre de jours. `ReportPeriod#previous` recule d'autant de jours (inchangé pour un jour
  seul, un mois ou une année).
- `RevenueSplitService#getRanges` et `#getChannels` : répartition d'une période quelconque.
- `DashboardRankings` (interne à `dashboard`) : meilleurs articles et vendeuses, partagé avec `/overview`.

### Frontend

- Adresse : `/dashboard?tab=analysis&from=AAAA-MM-JJ&to=AAAA-MM-JJ` ; dates absentes ou inexistantes : 7 derniers jours.
- `PeriodAnalysis` (`components/period-analysis`) : dates, raccourcis, lecture ; `PeriodKpis` : les chiffres.
- `dashboard-period.ts` : raccourcis et contrôles, à l'heure de Madagascar.
- `RevenueChartCard`, `RevenueSplitCard`, `TopArticlesCard` reçoivent les données de la période, plus d'état de lecture.
- `vvs-bar-chart` : `dense` (barres serrées, valeur dans l'infobulle) et `ChartBar.axisLabel` (libellé court).
- `vvs-kpi-card` : à partir d'un million, la valeur est écrite plus petit pour tenir dans la carte.
- Retirés : `DashboardService.revenueTrend()` et `revenueSplit()`, `revenue-split-models.ts`.

### Données

Aucune migration, aucune écriture, rien au journal.

## Règles métier

- CA de [RPT-01](../RPT-01/guide.md) : avoir au jour du retour, vente annulée exclue ; un jour ou une période peut être
  négatif. Net = CA moins les dépenses validées (DEP-01).
- La période d'avant a toujours la même longueur : « Ce mois » au 24/12 se compare aux 24 jours avant le 01/12, pas au
  mois de novembre.
- Courbe : une barre par jour jusqu'à 62 jours, puis une par mois ; absente pour un seul jour.

## Points d'attention

- L'infobulle de la courbe ne donne plus le nombre de ventes du jour : la série de RPT-03 n'a que le CA.
- L'objectif d'une vendeuse est celui de sa fiche aujourd'hui, même pour un mois passé : l'historique n'est pas gardé.
- Un raccourci écrit ses dates dans l'adresse : un favori garde ces dates, il ne glisse pas avec les jours.
