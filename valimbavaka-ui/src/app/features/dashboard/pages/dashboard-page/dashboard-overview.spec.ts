import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { DayLiveRDto } from '../../../day/data-access/day-live-models';
import { DASHBOARD_TEST_VIEW, OVERVIEW_TEST_VIEW } from '../../data-access/dashboard-testing';
import { DashboardPage } from './dashboard-page';

const OVERVIEW_URL = '/api/v1/dashboard/overview';
const LIVE_URL = '/api/v1/days/live';

/** Suivi du jour (JR-03) : une vente 2 min avant la lecture, une livraison en échec. */
const LIVE: DayLiveRDto = {
  businessDate: '2026-11-11',
  status: 'OPEN',
  generatedAt: '2026-11-11T10:05:00Z',
  sales: { revenue: 54_000, count: 1, channels: [] },
  deliveries: { total: 1, toPrepare: 0, onRound: 0, delivered: 0, failed: 1, cancelled: 0 },
  services: { count: 0, revenue: 0 },
  feed: [
    {
      type: 'SALE',
      id: 's-1',
      reference: 'VTE-02451',
      label: 'Boutique',
      amount: 54_000,
      status: 'VALIDATED',
      actorName: 'Miora Andrianina',
      occurredAt: '2026-11-11T10:03:00Z',
      late: false,
    },
    {
      type: 'DELIVERY',
      id: 'd-1',
      reference: 'LIV-00315',
      label: 'Mme Rasoa',
      amount: 18_000,
      status: 'FAILED',
      actorName: null,
      occurredAt: '2026-11-11T09:05:00Z',
      late: false,
    },
  ],
};

/** DSH-01 : journée, mois et activité réels du cockpit, un appel par bloc. */
describe('DashboardPage — journée et mois', () => {
  let httpMock: HttpTestingController;
  let fixture: ComponentFixture<DashboardPage>;
  let element: HTMLElement;

  const open = async (): Promise<void> => {
    await TestBed.configureTestingModule({
      imports: [DashboardPage],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        provideTestTranslations(),
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser('ADMIN'));
    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(DashboardPage);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  };

  /** Répond à chaque bloc du cockpit ; `null` = panne de ce bloc (503). */
  const answer = (overrides: Readonly<Record<string, object | null>> = {}): void => {
    const answers: Readonly<Record<string, object | null>> = {
      '/api/v1/dashboard': DASHBOARD_TEST_VIEW,
      '/api/v1/stocks/alerts': { items: [], page: 1, pageSize: 100, totalCount: 0, totalPages: 1 },
      [OVERVIEW_URL]: OVERVIEW_TEST_VIEW,
      [LIVE_URL]: LIVE,
      ...overrides,
    };
    for (const [url, body] of Object.entries(answers)) {
      const failure = { status: 503, statusText: 'Service Unavailable' };
      httpMock.expectOne((req) => req.url === url).flush(body, body ? {} : failure);
    }
  };

  /** Texte d'un élément, espaces insécables et retours à la ligne ramenés à une espace. */
  const text = (node: Element | null | undefined): string =>
    (node?.textContent ?? '').replace(/[\s\u202f\u00a0]+/g, ' ').trim();

  const render = async (): Promise<void> => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  afterEach(() => httpMock.verify());

  it('affiche l’ouverture réelle, l’avancement du mois et les étapes de la journée', async () => {
    await open();
    answer();
    await render();

    const hero = text(element.querySelector('vvs-dashboard-hero'));
    expect(hero).toContain('Journée ouverte à 07:42 par Hanta Rabe');
    expect(hero).toContain('67 %');
    expect(hero).toMatch(/Bonjour|Bon après-midi|Bonsoir/);
    const steps = text(element.querySelector('vvs-stepper'));
    expect(steps).toContain('Ouverte à 07:42');
    expect(steps).toContain('9 / 14 livrées');
    expect(steps).toContain('À faire en fin de journée');
    expect(text(element)).not.toContain('En construction');
  });

  it('invite à saisir un objectif, sans barre, quand aucune vendeuse n’en a', async () => {
    await open();
    answer({
      [OVERVIEW_URL]: {
        ...OVERVIEW_TEST_VIEW,
        day: { status: null, openedAt: null, openedByName: null, closedAt: null },
        month: { revenue: -4_000, target: null, achieved: null },
      },
    });
    await render();

    const hero = element.querySelector('vvs-dashboard-hero');
    expect(hero?.querySelector('[role="progressbar"]')).toBeNull();
    expect(text(hero)).toContain("La journée n'est pas encore ouverte.");
    expect(text(hero)).toContain("Aucun objectif mensuel n'est défini");
    expect(hero?.querySelector('.goal a')?.getAttribute('href')).toBe('/users');
  });

  it('montre l’activité réelle du jour, avec son ancienneté à l’heure du serveur', async () => {
    await open();
    answer();
    await render();

    const events = Array.from(element.querySelectorAll('vvs-activity-feed-card .event')).map(text);
    expect(events).toHaveLength(2);
    expect(events[0]).toContain('Vente VTE-02451 · 54 000 Ar');
    expect(events[0]).toContain('2 min');
    expect(events[0]).toContain('Boutique · Miora Andrianina');
    expect(events[1]).toContain('Livraison LIV-00315');
    expect(events[1]).toContain('En échec');
  });

  it('garde les indicateurs et l’activité quand l’état de la journée échoue, puis le relit', async () => {
    await open();
    answer({ [OVERVIEW_URL]: null });
    await render();

    expect(element.querySelector('vvs-dashboard-kpis')).not.toBeNull();
    expect(element.querySelectorAll('vvs-activity-feed-card .event')).toHaveLength(2);
    expect(element.querySelector('.steps-card [role="alert"]')).not.toBeNull();

    element.querySelector<HTMLButtonElement>('vvs-dashboard-hero [role="alert"] button')?.click();
    TestBed.tick();
    httpMock.expectOne((req) => req.url === OVERVIEW_URL).flush(OVERVIEW_TEST_VIEW);
    await render();

    expect(text(element.querySelector('vvs-dashboard-hero'))).toContain('07:42');
    expect(element.querySelector('vvs-stepper')).not.toBeNull();
  });

  it('garde le cockpit quand l’activité échoue', async () => {
    await open();
    answer({ [LIVE_URL]: null });
    await render();

    expect(element.querySelector('vvs-activity-feed-card [role="alert"]')).not.toBeNull();
    expect(element.querySelector('vvs-stepper')).not.toBeNull();
    expect(element.querySelector('vvs-dashboard-kpis')).not.toBeNull();
  });
});
