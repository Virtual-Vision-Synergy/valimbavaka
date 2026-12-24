import { ReportTrendPointRDto } from '../../reports/data-access/report-models';
import { SellerPerformanceRDto, TopArticleRDto } from './dashboard-models';

/**
 * Une gamme de la répartition du CA (DSH-04) : CA net de ses articles et part du CA de toutes les gammes.
 * `rangeId` et `code` sont nuls pour les articles sans gamme.
 */
export interface RangeShareRDto {
  readonly rangeId: string | null;
  /** Code stable de la gamme (`BOTANIKA`, `ZEZIKA`, `SOLIKA`…) : sert à la couleur. */
  readonly code: string | null;
  readonly label: string;
  readonly revenue: number;
  /** Pourcentage à une décimale ; les parts d'un axe font 100,0 au total (0,0 sans CA). */
  readonly sharePercent: number;
}

/** Un canal de la répartition du CA (DSH-04) : CA net et part du CA de tous les canaux. */
export interface ChannelShareRDto {
  readonly salesChannelId: string;
  /** `null` pour un canal désactivé depuis. */
  readonly label: string | null;
  readonly revenue: number;
  readonly sharePercent: number;
}

/** Un chiffre de la période et celui de la période d'avant ; `changePercent` est nul si l'ancien est à 0 ou négatif. */
export interface PeriodKpiRDto {
  readonly value: number;
  readonly previousValue: number;
  readonly changePercent: number | null;
}

/** `net` : chiffre d'affaires restant une fois les dépenses internes payées (DEP-01). */
export interface PeriodKpisRDto {
  readonly revenue: PeriodKpiRDto;
  readonly expenses: PeriodKpiRDto;
  readonly net: PeriodKpiRDto;
  readonly salesCount: PeriodKpiRDto;
  readonly averageBasket: PeriodKpiRDto;
}

/**
 * Tableau de bord d'une période (DSH-05), lu sur `GET /api/v1/dashboard/period` (administrateur) : dates ISO, bornes
 * comprises, comparées à autant de jours juste avant ; `points` a un jour par entrée, à 0 sans vente.
 */
export interface DashboardPeriodRDto {
  readonly from: string;
  readonly to: string;
  readonly previousFrom: string;
  readonly previousTo: string;
  readonly kpis: PeriodKpisRDto;
  readonly points: readonly ReportTrendPointRDto[];
  readonly byRange: readonly RangeShareRDto[];
  readonly byChannel: readonly ChannelShareRDto[];
  readonly topArticles: readonly TopArticleRDto[];
  /** L'objectif mensuel n'est donné que si la période est le mois en cours ou un mois entier. */
  readonly sellers: readonly SellerPerformanceRDto[];
}
