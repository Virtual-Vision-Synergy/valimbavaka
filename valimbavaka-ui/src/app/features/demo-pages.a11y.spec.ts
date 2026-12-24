import { Type } from '@angular/core';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import axe from 'axe-core';
import { AuthStore } from '../core/auth/auth-store';
import { buildUser } from '../core/auth/auth-testing';
import { provideTestTranslations } from '../core/i18n/i18n-testing';
import { DEMO_LATENCY_MS } from '../shared/data-access/demo';
import {
  DASHBOARD_TEST_VIEW,
  OVERVIEW_TEST_VIEW,
  REVENUE_TREND_TEST_VIEW,
} from './dashboard/data-access/dashboard-testing';
import { REVENUE_SPLIT_TEST_VIEW } from './dashboard/data-access/revenue-split-testing';

/** Pages alimentées par des données de démonstration : chacune se charge puis ne doit violer aucune règle axe. */
const PAGES: readonly (readonly [string, () => Promise<Type<unknown>>])[] = [
  [
    'dashboard',
    () => import('./dashboard/pages/dashboard-page/dashboard-page').then((m) => m.DashboardPage),
  ],
  [
    'commissions',
    () =>
      import('./commissions/pages/commissions-page/commissions-page').then(
        (m) => m.CommissionsPage,
      ),
  ],
  [
    'services',
    () => import('./services/pages/services-page/services-page').then((m) => m.ServicesPage),
  ],
  ['reports', () => import('./reports/pages/reports-page/reports-page').then((m) => m.ReportsPage)],
  [
    'production',
    () =>
      import('./production/pages/production-page/production-page').then((m) => m.ProductionPage),
  ],
  [
    'promotions',
    () =>
      import('./promotions/pages/promotion-list-page/promotion-list-page').then(
        (m) => m.PromotionListPage,
      ),
  ],
  [
    'deliveries',
    () =>
      import('./deliveries/pages/deliveries-page/deliveries-page').then((m) => m.DeliveriesPage),
  ],
];

const settle = (): Promise<void> =>
  new Promise((resolve) => setTimeout(resolve, DEMO_LATENCY_MS + 100));

/** Réponses du tableau de bord, un appel par bloc. */
const DASHBOARD_ANSWERS: Readonly<Record<string, object>> = {
  '/api/v1/dashboard': DASHBOARD_TEST_VIEW,
  '/api/v1/dashboard/overview': OVERVIEW_TEST_VIEW,
  '/api/v1/dashboard/revenue-trend': REVENUE_TREND_TEST_VIEW,
  '/api/v1/dashboard/revenue-split': REVENUE_SPLIT_TEST_VIEW,
  '/api/v1/days/live': { generatedAt: '2026-11-11T10:05:00Z', feed: [] },
};

/** Pages déjà branchées sur l'API (référentiels…) : chaque appel reçoit une page vide pour que la page se charge. */
const answerApiCalls = async (): Promise<void> => {
  await new Promise((resolve) => setTimeout(resolve));
  for (const request of TestBed.inject(HttpTestingController).match(() => true)) {
    request.flush(
      request.request.url in DASHBOARD_ANSWERS
        ? DASHBOARD_ANSWERS[request.request.url]
        : request.request.url === '/api/v1/reports'
          ? {
              granularity: 'MONTH',
              sales: { revenue: 0, salesCount: 0, averageBasket: 0 },
              comparison: {
                from: '2026-10-01',
                to: '2026-10-31',
                sales: { revenue: 0, salesCount: 0, averageBasket: 0 },
                variation: { revenue: null, salesCount: null, averageBasket: null },
              },
              trend: [
                { date: '2026-11-01', revenue: 0 },
                { date: '2026-11-02', revenue: 8500 },
              ],
              ranges: { revenue: 0, items: [] },
              ranking: { size: 10, revenue: 0, items: [] },
            }
          : { ranges: [], items: [], page: 1, pageSize: 10, totalCount: 0, totalPages: 0 },
    );
  }
};

describe('Demo pages accessibility', () => {
  it.each(PAGES)(
    '%s should have no detectable accessibility violation',
    async (_name, load) => {
      const component = await load();
      await TestBed.configureTestingModule({
        imports: [component],
        providers: [
          provideHttpClient(),
          provideHttpClientTesting(),
          provideRouter([]),
          provideTestTranslations(),
        ],
      }).compileComponents();
      TestBed.inject(AuthStore).signIn('jeton', buildUser('ADMIN'));
      const fixture = TestBed.createComponent(component);
      // Une réponse peut en demander une autre : la page n'est stable qu'une fois toutes données.
      await answerApiCalls();
      await settle();
      await answerApiCalls();
      await settle();
      await answerApiCalls();
      await fixture.whenStable();
      const host = fixture.nativeElement as HTMLElement;
      document.body.appendChild(host);

      const results = await axe.run(host, {
        runOnly: ['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'],
        rules: { 'color-contrast': { enabled: false }, region: { enabled: false } },
      });

      expect(
        results.violations.map((violation) => `${violation.id}: ${violation.nodes[0]?.html}`),
      ).toEqual([]);
      host.remove();
    },
    20_000,
  );
});
