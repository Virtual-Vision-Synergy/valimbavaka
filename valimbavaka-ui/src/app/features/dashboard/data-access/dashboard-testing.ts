import { CommissionFollowUpRDto } from '../../commissions/data-access/commission-models';
import { DashboardOverviewRDto, DashboardRDto } from './dashboard-models';
import { DashboardPeriodRDto } from './dashboard-period-models';

/** Cockpit tel que l'API le renvoie un jour d'activité (journée ouverte, un écart de stock). Réservé aux tests. */
export const DASHBOARD_TEST_VIEW: DashboardRDto = {
  businessDate: '2026-11-11',
  status: 'OPEN',
  generatedAt: '2026-11-11T10:05:00Z',
  revenue: {
    amount: 1_284_000,
    previousAmount: 1_142_500,
    changePercent: 12.4,
    expenses: 84_000,
    net: 1_200_000,
  },
  sales: {
    count: 47,
    previousCount: 42,
    averageBasket: 27_319.15,
    channels: [
      {
        salesChannelId: '7f1c2a9e-0000-4000-8000-000000000001',
        salesChannelLabel: 'Boutique',
        revenue: 700_000,
        salesCount: 26,
        revenueSharePercent: 54.5,
      },
      {
        salesChannelId: '7f1c2a9e-0000-4000-8000-000000000002',
        salesChannelLabel: 'Facebook',
        revenue: 584_000,
        salesCount: 21,
        revenueSharePercent: 45.5,
      },
    ],
  },
  deliveries: { total: 14, delivered: 9, onRound: 2, toPrepare: 1, failed: 2, cancelled: 1 },
  stockGap: { units: -4, missing: -4, surplus: 0, articles: 3 },
};

/** Cadre du cockpit : journée ouverte à 07:42 (heure de Madagascar), une vendeuse sur deux a un objectif. Tests. */
export const OVERVIEW_TEST_VIEW: DashboardOverviewRDto = {
  businessDate: '2026-11-11',
  generatedAt: '2026-11-11T10:05:00Z',
  day: {
    status: 'OPEN',
    openedAt: '2026-11-11T04:42:00Z',
    openedByName: 'Hanta Rabe',
    closedAt: null,
  },
  month: { revenue: 21_480_000, target: 32_000_000, achieved: 21_480_000 },
  topArticles: [
    {
      articleId: 'a-0045',
      code: 'ART-0045',
      name: 'Crème hydratante aloe 50 ml',
      quantity: 12,
      revenue: 216_000,
    },
    {
      articleId: 'a-0087',
      code: 'ART-0087',
      name: 'Gommage café 200 g',
      quantity: 9,
      revenue: 162_000,
    },
  ],
  sellers: [
    {
      sellerId: 'u-1',
      name: 'Miora Andrianina',
      revenue: 325_000,
      salesCount: 21,
      target: 650_000,
      achieved: 390_000,
    },
    {
      sellerId: 'u-2',
      name: 'Fara Rakoto',
      revenue: 102_000,
      salesCount: 15,
      target: null,
      achieved: null,
    },
  ],
};

/** Semaine du 05/11/2026 au 11/11/2026 (un jour à 0, un canal désactivé depuis, une vendeuse avec objectif). Tests. */
export const PERIOD_TEST_VIEW: DashboardPeriodRDto = {
  from: '2026-11-05',
  to: '2026-11-11',
  previousFrom: '2026-10-29',
  previousTo: '2026-11-04',
  kpis: {
    revenue: { value: 1_284_000, previousValue: 1_142_500, changePercent: 12.4 },
    expenses: { value: 84_000, previousValue: 60_000, changePercent: 40 },
    net: { value: 1_200_000, previousValue: 1_082_500, changePercent: 10.9 },
    salesCount: { value: 47, previousValue: 50, changePercent: -6 },
    averageBasket: { value: 27_319.15, previousValue: 22_850, changePercent: 19.6 },
  },
  points: [
    { date: '2026-11-05', revenue: 180_000 },
    { date: '2026-11-06', revenue: 220_000 },
    { date: '2026-11-07', revenue: 360_000 },
    { date: '2026-11-08', revenue: 0 },
    { date: '2026-11-09', revenue: 140_000 },
    { date: '2026-11-10', revenue: 142_500 },
    { date: '2026-11-11', revenue: 241_500 },
  ],
  byRange: [
    { rangeId: 'r-1', code: 'ZEZIKA', label: 'Zezika', revenue: 562_000, sharePercent: 43.8 },
    { rangeId: 'r-2', code: 'SOLIKA', label: 'Solika', revenue: 436_000, sharePercent: 33.9 },
    { rangeId: 'r-3', code: 'BOTANIKA', label: 'Botanika', revenue: 286_000, sharePercent: 22.3 },
  ],
  byChannel: [
    { salesChannelId: 'c-1', label: 'Boutique', revenue: 668_000, sharePercent: 52.0 },
    { salesChannelId: 'c-2', label: 'Facebook', revenue: 398_000, sharePercent: 31.0 },
    { salesChannelId: 'c-3', label: null, revenue: 218_000, sharePercent: 17.0 },
  ],
  topArticles: OVERVIEW_TEST_VIEW.topArticles,
  sellers: OVERVIEW_TEST_VIEW.sellers,
};

/** Suivi du mois d'une vendeuse (COM-04), objectif atteint à 92 %. Tests. */
export const FOLLOW_UP_TEST_VIEW: CommissionFollowUpRDto = {
  sellerId: 'u-1',
  sellerName: 'Hanta Rasolofoson',
  month: '2026-11',
  from: '2026-11-01',
  to: '2026-11-30',
  commissionCount: 12,
  revenue: 598_000,
  commissionAmount: 29_900,
  toValidateAmount: 29_900,
  validatedAmount: 0,
  monthlyTarget: 650_000,
  targetProgressPercent: 92,
};
