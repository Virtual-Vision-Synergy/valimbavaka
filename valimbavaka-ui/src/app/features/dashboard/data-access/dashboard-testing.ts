import { CommissionFollowUpRDto } from '../../commissions/data-access/commission-models';
import { DashboardOverviewRDto, DashboardRDto, RevenueTrendRDto } from './dashboard-models';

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
  stockGap: { units: -4, articles: 3 },
};

/** CA des 7 derniers jours tel que l'API le renvoie (mercredi 11 novembre 2026 = aujourd'hui, un jour à 0). Tests. */
export const REVENUE_TREND_TEST_VIEW: RevenueTrendRDto = {
  from: '2026-11-05',
  to: '2026-11-11',
  points: [
    { date: '2026-11-05', revenue: 980_000, salesCount: 31 },
    { date: '2026-11-06', revenue: 1_120_000, salesCount: 36 },
    { date: '2026-11-07', revenue: 1_460_000, salesCount: 44 },
    { date: '2026-11-08', revenue: 0, salesCount: 0 },
    { date: '2026-11-09', revenue: 640_000, salesCount: 20 },
    { date: '2026-11-10', revenue: 1_142_500, salesCount: 42 },
    { date: '2026-11-11', revenue: 1_284_000, salesCount: 47 },
  ],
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
  month: { revenue: 21_480_000, target: 32_000_000 },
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
    },
    { sellerId: 'u-2', name: 'Fara Rakoto', revenue: 102_000, salesCount: 15, target: null },
  ],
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
