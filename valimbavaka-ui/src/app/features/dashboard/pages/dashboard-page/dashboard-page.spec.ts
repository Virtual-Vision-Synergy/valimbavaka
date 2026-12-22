import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import {
  DASHBOARD_TEST_VIEW,
  FOLLOW_UP_TEST_VIEW,
  OVERVIEW_TEST_VIEW,
  REVENUE_TREND_TEST_VIEW,
} from '../../data-access/dashboard-testing';
import {
  REVENUE_SPLIT_EMPTY_TEST_VIEW,
  REVENUE_SPLIT_TEST_VIEW,
} from '../../data-access/revenue-split-testing';
import { DashboardPage } from './dashboard-page';

const ALERTS_URL = '/api/v1/stocks/alerts';
const DASHBOARD_URL = '/api/v1/dashboard';
const SPLIT_URL = '/api/v1/dashboard/revenue-split';
const TREND_URL = '/api/v1/dashboard/revenue-trend';
const OVERVIEW_URL = '/api/v1/dashboard/overview';
const LIVE_URL = '/api/v1/days/live';
const COMMISSION_URL = '/api/v1/commissions/follow-up';

/** Suivi du jour sans opération : le flux est vérifié dans `dashboard-overview.spec.ts`. */
const LIVE = { generatedAt: '2026-11-11T10:05:00Z', feed: [] };

/** Alerte de seuil telle que calculée par le serveur (STK-04). */
const ALERT = {
  articleId: '7f1c2a9e-0000-4000-8000-000000000031',
  code: 'ART-0031',
  name: 'Savon noir 100 g',
  unit: 'PIECE',
  quantity: 0,
  threshold: 40,
  shortage: 40,
  suggestedQuantity: 40,
  supplierId: null,
  supplierName: null,
  leadTimeDays: null,
  expectedDeliveryDate: null,
};

const page = (items: unknown[]) => ({
  items,
  page: 1,
  pageSize: 100,
  totalCount: items.length,
  totalPages: 1,
});

/**
 * DSH-01 : les 4 indicateurs viennent de l'API du cockpit, pour l'administrateur seul. DSH-03 : les alertes de seuil
 * viennent de l'API des stocks, indépendamment de l'agrégat du cockpit.
 */
describe('DashboardPage', () => {
  let httpMock: HttpTestingController;
  let fixture: ComponentFixture<DashboardPage>;
  let element: HTMLElement;

  const open = async (role: 'ADMIN' | 'SELLER' | 'DELIVERY_DRIVER'): Promise<void> => {
    await TestBed.configureTestingModule({
      imports: [DashboardPage],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        provideTestTranslations(),
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DashboardPage);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  };

  /** Répond à l'état de la journée et du mois, puis au suivi du jour, lus à part de l'agrégat. */
  const answerFrame = (): void => {
    httpMock.expectOne((req) => req.url === OVERVIEW_URL).flush(OVERVIEW_TEST_VIEW);
    httpMock.expectOne((req) => req.url === LIVE_URL).flush(LIVE);
  };

  /** Répond à l'agrégat du cockpit (administrateur seulement, les autres rôles ne l'appellent pas). */
  const answerDashboard = (): void => {
    httpMock.expectOne((req) => req.url === DASHBOARD_URL).flush(DASHBOARD_TEST_VIEW);
  };

  /** Répond à la répartition du CA (DSH-04), lue à part de l'agrégat, pour l'administrateur seulement. */
  const answerSplit = (view = REVENUE_SPLIT_TEST_VIEW): void => {
    httpMock.expectOne((req) => req.url === SPLIT_URL).flush(view);
  };

  /** Répond à la lecture du CA sur 7 jours (DSH-02), indépendante de l'agrégat. */
  const answerTrend = (): void => {
    httpMock.expectOne((req) => req.url === TREND_URL).flush(REVENUE_TREND_TEST_VIEW);
  };

  /** Texte d'un élément, espaces insécables et retours à la ligne ramenés à une espace. */
  const text = (node: Element | null | undefined): string =>
    (node?.textContent ?? '').replace(/[\s\u202f\u00a0]+/g, ' ').trim();

  const render = async (): Promise<void> => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  afterEach(() => httpMock.verify());

  it('lit les 100 alertes les plus urgentes et rend chaque article cliquable vers sa fiche', async () => {
    await open('ADMIN');
    answerFrame();

    answerTrend();
    answerDashboard();
    answerSplit();
    const request = httpMock.expectOne((req) => req.url === ALERTS_URL);
    expect(request.request.params.get('page')).toBe('1');
    expect(request.request.params.get('size')).toBe('100');
    request.flush(page([ALERT]));
    await render();

    const link = element.querySelector<HTMLAnchorElement>('vvs-stock-alerts-card tbody a');
    expect(link?.textContent?.trim()).toBe('Savon noir 100 g');
    expect(link?.getAttribute('href')).toBe('/articles/7f1c2a9e-0000-4000-8000-000000000031');
    expect(element.querySelector('vvs-stock-alerts-card')?.textContent).toContain('Rupture');
  });

  it('montre à la vendeuse ses raccourcis, sa commission et les alertes, sans appeler le cockpit', async () => {
    await open('SELLER');

    httpMock.expectNone((req) => req.url === DASHBOARD_URL);
    httpMock.expectNone((req) => req.url === SPLIT_URL);
    httpMock.expectNone((req) => req.url === OVERVIEW_URL);
    httpMock.expectNone((req) => req.url === LIVE_URL);
    httpMock.expectOne((req) => req.url === ALERTS_URL).flush(page([ALERT]));
    httpMock.expectOne((req) => req.url === COMMISSION_URL).flush(FOLLOW_UP_TEST_VIEW);
    await render();

    expect(element.querySelectorAll('vvs-stock-alerts-card tbody tr')).toHaveLength(1);
    expect(element.querySelector('vvs-dashboard-kpis')).toBeNull();
    expect(element.querySelector('.restricted')).toBeNull();
    const commission = text(element.querySelector('vvs-my-commission-card'));
    expect(commission).toContain('29 900 Ar');
    expect(commission).toContain('Objectif du mois : 650 000 Ar');
    const links = Array.from(element.querySelectorAll('vvs-dashboard-hero .quick a')).map((link) =>
      link.getAttribute('href'),
    );
    expect(links).toEqual(['/pos', '/deliveries', '/day/close']);
  });

  it('n’appelle aucune API et ne montre aucun indicateur au livreur', async () => {
    await open('DELIVERY_DRIVER');
    await render();

    httpMock.expectNone((req) => req.url === ALERTS_URL);
    httpMock.expectNone((req) => req.url === DASHBOARD_URL);
    httpMock.expectNone((req) => req.url === SPLIT_URL);
    httpMock.expectNone((req) => req.url === TREND_URL);
    httpMock.expectNone((req) => req.url === OVERVIEW_URL);
    httpMock.expectNone((req) => req.url === LIVE_URL);
    httpMock.expectNone((req) => req.url === COMMISSION_URL);
    expect(element.querySelector('vvs-stock-alerts-card')).toBeNull();
    expect(element.querySelector('vvs-dashboard-kpis')).toBeNull();
    expect(element.querySelector('.restricted')).not.toBeNull();
  });

  it('affiche les 4 indicateurs lus sur l’API et la date de la journée du serveur', async () => {
    await open('ADMIN');
    answerFrame();

    answerTrend();
    answerDashboard();
    answerSplit();
    httpMock.expectOne((req) => req.url === ALERTS_URL).flush(page([]));
    await render();

    expect(element.querySelectorAll('vvs-dashboard-kpis vvs-kpi-card')).toHaveLength(4);
    expect(element.querySelector('vvs-dashboard-kpis')?.textContent).toContain('9 / 14');
    expect(element.querySelector('vvs-dashboard-hero')?.textContent).toContain('11 novembre 2026');
    expect(element.querySelector('vvs-stepper')?.textContent).toContain('47 vente(s)');
  });

  it('propose de réessayer quand l’agrégat du cockpit échoue', async () => {
    await open('ADMIN');
    answerFrame();

    answerTrend();
    httpMock
      .expectOne((req) => req.url === DASHBOARD_URL)
      .flush(null, { status: 503, statusText: 'Service Unavailable' });
    answerSplit();
    httpMock.expectOne((req) => req.url === ALERTS_URL).flush(page([]));
    await render();

    expect(element.querySelector('vvs-dashboard-kpis')).toBeNull();
    expect(element.querySelector('.kpis-error [role="alert"]')).not.toBeNull();
    expect(text(element.querySelector('vvs-dashboard-hero'))).toContain('07:42');

    element.querySelector<HTMLButtonElement>('.kpis-error [role="alert"] button')?.click();
    TestBed.tick();
    answerDashboard();
    await render();

    expect(element.querySelector('vvs-dashboard-kpis')).not.toBeNull();
  });

  it('affiche une erreur dans le bloc sans bloquer le cockpit, puis recharge au réessai', async () => {
    await open('ADMIN');
    answerFrame();

    answerTrend();
    answerDashboard();
    answerSplit();
    httpMock
      .expectOne((req) => req.url === ALERTS_URL)
      .flush(null, { status: 503, statusText: 'Service Unavailable' });
    await render();

    const card = element.querySelector('vvs-stock-alerts-card');
    expect(card?.querySelector('[role="alert"]')).not.toBeNull();
    expect(element.querySelector('vvs-dashboard-kpis')).not.toBeNull();

    card?.querySelector<HTMLButtonElement>('[role="alert"] button')?.click();
    TestBed.tick();
    httpMock.expectOne((req) => req.url === ALERTS_URL).flush(page([]));
    await fixture.whenStable();
    fixture.detectChanges();

    expect(card?.textContent).toContain('Aucun article sous son seuil');
  });

  it('affiche la valeur et la part de chaque gamme et de chaque canal lues sur l’API', async () => {
    await open('ADMIN');
    answerFrame();
    fixture.componentRef.setInput('tab', 'analysis');

    answerTrend();
    answerDashboard();
    answerSplit();
    httpMock.expectOne((req) => req.url === ALERTS_URL).flush(page([]));
    await render();

    const clean = (value: string | null): string =>
      (value ?? '')
        .replace(/[\u202f\u00a0]/g, ' ')
        .replace(/\s+/g, ' ')
        .trim();
    /** Texte de chaque ligne : ses éléments de texte séparés par une espace. */
    const rows = (selector: string, parts: string): string[] =>
      Array.from(element.querySelectorAll(selector)).map((row) =>
        Array.from(row.querySelectorAll(parts))
          .map((part) => clean(part.textContent))
          .join(' '),
      );
    expect(rows('vvs-revenue-split-card .range', '.tag, .amount')).toEqual([
      'Zezika 562 000 Ar · 43,8 %',
      'Solika 436 000 Ar · 33,9 %',
      'Botanika 286 000 Ar · 22,3 %',
    ]);
    expect(rows('vvs-revenue-split-card .channels > div', 'dt, dd')).toEqual([
      'Boutique 668 k 52,0 %',
      'Facebook 398 k 31,0 %',
      'Canal désactivé 218 k 17,0 %',
    ]);
    const bar = element.querySelector<HTMLElement>('vvs-revenue-split-card .bar span');
    expect(bar?.style.width).toBe('43.8%');
  });

  it('montre un état vide, sans barre, quand aucune vente n’est validée aujourd’hui', async () => {
    await open('ADMIN');
    answerFrame();
    fixture.componentRef.setInput('tab', 'analysis');

    answerTrend();
    answerDashboard();
    answerSplit(REVENUE_SPLIT_EMPTY_TEST_VIEW);
    httpMock.expectOne((req) => req.url === ALERTS_URL).flush(page([]));
    await render();

    const card = element.querySelector('vvs-revenue-split-card');
    expect(card?.textContent).toContain('Aucune vente validée aujourd');
    expect(card?.querySelector('.range')).toBeNull();
    expect(card?.textContent).not.toContain('NaN');
  });

  it('garde le cockpit quand la répartition du CA échoue, puis la relit au réessai', async () => {
    await open('ADMIN');
    answerFrame();
    fixture.componentRef.setInput('tab', 'analysis');

    answerTrend();
    answerDashboard();
    httpMock
      .expectOne((req) => req.url === SPLIT_URL)
      .flush(null, { status: 503, statusText: 'Service Unavailable' });
    httpMock.expectOne((req) => req.url === ALERTS_URL).flush(page([]));
    await render();

    const card = element.querySelector('vvs-revenue-split-card');
    expect(card?.querySelector('[role="alert"]')).not.toBeNull();
    expect(element.querySelector('vvs-top-articles-card')).not.toBeNull();

    card?.querySelector<HTMLButtonElement>('[role="alert"] button')?.click();
    TestBed.tick();
    answerSplit();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(card?.querySelectorAll('.range')).toHaveLength(3);
  });

  it('dessine le CA des 7 derniers jours lu sur l’API, une barre et une infobulle par jour', async () => {
    await open('ADMIN');
    answerFrame();
    fixture.componentRef.setInput('tab', 'analysis');

    answerTrend();
    answerDashboard();
    answerSplit();
    httpMock.expectOne((req) => req.url === ALERTS_URL).flush(page([]));
    await render();

    const card = element.querySelector('vvs-revenue-chart-card');
    expect(card?.querySelectorAll('.column')).toHaveLength(7);
    expect(card?.querySelector('.column.highlight .label')?.textContent).toContain('Aujourd');
    const tips = Array.from(card?.querySelectorAll('.tip') ?? []).map((tip) =>
      (tip.textContent ?? '').replace(/[\u202f\u00a0]/g, ' '),
    );
    expect(tips[6]).toContain('1 284 000');
    expect(tips[6]).toContain('47 vente(s)');
    expect(tips[3]).toContain('0 Ar');
    expect(tips[3]).toContain('0 vente(s)');
  });

  it('garde les indicateurs quand le graphique du CA échoue, puis le relit au réessai', async () => {
    await open('ADMIN');
    answerFrame();
    fixture.componentRef.setInput('tab', 'analysis');

    httpMock
      .expectOne((req) => req.url === TREND_URL)
      .flush(null, { status: 503, statusText: 'Service Unavailable' });
    answerDashboard();
    answerSplit();
    httpMock.expectOne((req) => req.url === ALERTS_URL).flush(page([]));
    await render();

    const card = element.querySelector('vvs-revenue-chart-card');
    expect(card?.querySelector('[role="alert"]')).not.toBeNull();
    expect(element.querySelector('vvs-top-articles-card')).not.toBeNull();

    card?.querySelector<HTMLButtonElement>('[role="alert"] button')?.click();
    TestBed.tick();
    answerTrend();
    await fixture.whenStable();
    fixture.detectChanges();

    expect(card?.querySelectorAll('.column')).toHaveLength(7);
  });
});
