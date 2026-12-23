/** Statut de la journée du jour ; `null` tant qu'elle n'est pas ouverte (JR-01). */
export type BusinessDayStatus = 'OPEN' | 'CLOSED';

/** Chiffre d'affaires du jour et de la veille ; `changePercent` est `null` si la veille est à 0 ou négative. */
export interface RevenueKpiRDto {
  readonly amount: number;
  readonly previousAmount: number;
  readonly changePercent: number | null;
  /** Dépenses internes du jour (DEP-01) et ce qu'il reste du chiffre d'affaires une fois payées. */
  readonly expenses: number;
  readonly net: number;
}

/** Un canal de vente (VTE-08) : chiffre d'affaires, ventes validées et part du total en pourcent. */
export interface ChannelSalesRDto {
  readonly salesChannelId: string;
  /** `null` pour un canal désactivé depuis. */
  readonly salesChannelLabel: string | null;
  readonly revenue: number;
  readonly salesCount: number;
  readonly revenueSharePercent: number;
}

export interface SalesKpiRDto {
  readonly count: number;
  readonly previousCount: number;
  readonly averageBasket: number;
  readonly channels: readonly ChannelSalesRDto[];
}

/** Commandes du jour ; `total` ne compte pas les annulées (`cancelled`). */
export interface DeliveryKpiRDto {
  readonly total: number;
  readonly delivered: number;
  readonly onRound: number;
  readonly toPrepare: number;
  readonly failed: number;
  readonly cancelled: number;
}

/** Écart de la réconciliation de clôture : somme signée des unités et nombre d'articles concernés. */
export interface StockGapKpiRDto {
  readonly units: number;
  readonly articles: number;
}

/** Un jour du graphique du CA (DSH-02) : CA net, 0 sans vente, négatif si les avoirs l'emportent. */
export interface RevenueTrendPointRDto {
  /** Date ISO (yyyy-MM-dd). */
  readonly date: string;
  readonly revenue: number;
  readonly salesCount: number;
}

/** CA des 7 derniers jours lu sur `GET /api/v1/dashboard/revenue-trend` : un point par jour, le plus ancien d'abord. */
export interface RevenueTrendRDto {
  readonly from: string;
  readonly to: string;
  readonly points: readonly RevenueTrendPointRDto[];
}

/**
 * Les 4 indicateurs du cockpit (DSH-01), lus sur `GET /api/v1/dashboard` (administrateur). `stockGap` est `null` tant
 * que la journée n'est pas ouverte. Les alertes de stock (DSH-03) sont lues à part sur `GET /api/v1/stocks/alerts`.
 */
export interface DashboardRDto {
  readonly businessDate: string;
  readonly status: BusinessDayStatus | null;
  /** Instant ISO de la lecture (heure du serveur). */
  readonly generatedAt: string;
  readonly revenue: RevenueKpiRDto;
  readonly sales: SalesKpiRDto;
  readonly deliveries: DeliveryKpiRDto;
  readonly stockGap: StockGapKpiRDto | null;
}

/** État réel de la journée du jour ; tout est nul tant qu'elle n'est pas ouverte, `closedAt` tant qu'elle l'est. */
export interface DayProgressRDto {
  readonly status: BusinessDayStatus | null;
  /** Instants ISO. */
  readonly openedAt: string | null;
  readonly openedByName: string | null;
  readonly closedAt: string | null;
}

/** CA net du mois et somme des objectifs des vendeuses actives ; `target` est nul si aucune n'en a. */
export interface MonthGoalRDto {
  readonly revenue: number;
  readonly target: number | null;
}

export interface TopArticleRDto {
  readonly articleId: string;
  readonly code: string;
  readonly name: string;
  readonly quantity: number;
  readonly revenue: number;
}

/** Résultat d'une vendeuse sur le mois ; `target` est nul sans objectif sur sa fiche. */
export interface SellerPerformanceRDto {
  readonly sellerId: string;
  readonly name: string;
  readonly revenue: number;
  readonly salesCount: number;
  readonly target: number | null;
}

/** Cadre du cockpit (DSH-01), lu sur `GET /api/v1/dashboard/overview` à part des 4 indicateurs. */
export interface DashboardOverviewRDto {
  readonly businessDate: string;
  readonly generatedAt: string;
  readonly day: DayProgressRDto;
  readonly month: MonthGoalRDto;
  readonly topArticles: readonly TopArticleRDto[];
  readonly sellers: readonly SellerPerformanceRDto[];
}
