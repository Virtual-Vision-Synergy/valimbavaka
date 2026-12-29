import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { AuthStore } from '../../auth/auth-store';
import { buildUser } from '../../auth/auth-testing';
import { NotificationService } from './notification-service';

const ALERTS_URL = '/api/v1/stocks/alerts';
const DELIVERIES_URL = '/api/v1/deliveries';
const GAPS_URL = '/api/v1/days/closing/gaps';
const WITHDRAWALS_URL = '/api/v1/withdrawals';
const BACKUP_URL = '/api/v1/backups/status';
const DAY_URL = '/api/v1/days/status';
const FIVE_MINUTES = 5 * 60_000;

const page = <T>(...items: T[]) => ({
  items,
  page: 1,
  pageSize: 100,
  totalCount: items.length,
  totalPages: 1,
});
const alert = (articleId: string, quantity: number) => ({ articleId, name: articleId, quantity });
const FAILED = {
  id: 'commande-1',
  number: 'LIV-0315',
  customerName: 'Soa',
  updatedAt: '2026-12-21T08:46:00Z',
};
const PREVIOUS_DAY_OPEN = {
  businessDate: '2026-12-21',
  previousDay: '2026-12-20',
  previousDayStatus: 'OPEN',
  status: 'OPEN',
};

const DAY_UP_TO_DATE = {
  businessDate: '2026-12-21',
  previousDay: null,
  previousDayStatus: null,
  status: 'OPEN',
};

/** Notifications de la cloche : déduites des API permises au compte, jamais inventées. */
describe('NotificationService', () => {
  let httpMock: HttpTestingController;
  let authStore: AuthStore;
  let visibility: DocumentVisibilityState;

  const flush = (url: string, body: object): void =>
    httpMock.expectOne((request) => request.url === url).flush(body);
  const fail = (url: string): void =>
    httpMock
      .expectOne((request) => request.url === url)
      .flush({}, { status: 500, statusText: 'Erreur' });
  /** Réponses d'une vendeuse : journée à jour, livraisons en échec puis alertes de stock. */
  const flushSeller = (deliveries: object, alerts: object): void => {
    flush(DAY_URL, DAY_UP_TO_DATE);
    flush(DELIVERIES_URL, deliveries);
    flush(ALERTS_URL, alerts);
  };

  function start(role: 'ADMIN' | 'SELLER' | 'DELIVERY_DRIVER'): NotificationService {
    authStore.signIn('jeton', buildUser(role));
    const service = TestBed.inject(NotificationService);
    TestBed.tick();
    return service;
  }

  beforeEach(() => {
    localStorage.clear();
    vi.useFakeTimers({ now: new Date('2026-12-21T09:00:00Z') });
    visibility = 'visible';
    vi.spyOn(document, 'visibilityState', 'get').mockImplementation(() => visibility);
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    httpMock = TestBed.inject(HttpTestingController);
    authStore = TestBed.inject(AuthStore);
  });

  afterEach(() => {
    httpMock.verify();
    TestBed.resetTestingModule();
    vi.useRealTimers();
    vi.restoreAllMocks();
    localStorage.clear();
  });

  it("n'appelle rien sans session", () => {
    const service = TestBed.inject(NotificationService);
    TestBed.tick();

    expect(service.notifications()).toEqual([]);
    expect(service.unreadCount()).toBe(0);
  });

  it("charge à l'ouverture de session la journée, les échecs du jour et les alertes de stock", () => {
    const service = start('ADMIN');

    flush(BACKUP_URL, { lastBackupAt: null, backupLate: false, lastCopyAt: null, copyLate: false });
    flush(DAY_URL, PREVIOUS_DAY_OPEN);
    const gaps = httpMock.expectOne((request) => request.url === GAPS_URL);
    expect(gaps.request.params.get('status')).toBe('TO_REVIEW');
    gaps.flush({ ...page(), totalCount: 2 });
    const [prepared, done] = httpMock.match((request) => request.url === WITHDRAWALS_URL);
    expect(prepared.request.params.get('status')).toBe('PREPARED');
    expect(prepared.request.params.get('from')).toBe('2025-12-21');
    expect(done.request.params.get('status')).toBe('VALIDATED');
    expect(done.request.params.get('from')).toBe('2026-12-21');
    prepared.flush(page());
    done.flush(page());
    const deliveries = httpMock.expectOne((request) => request.url === DELIVERIES_URL);
    expect(deliveries.request.params.get('status')).toBe('FAILED');
    expect(deliveries.request.params.get('date')).toBe('2026-12-21');
    deliveries.flush(page(FAILED));
    flush(ALERTS_URL, page(alert('savon', 0), alert('huile', 3)));

    expect(service.notifications().map((item) => item.id)).toEqual([
      'day:previous:2026-12-20',
      'gap:review:2',
      'delivery:failed:commande-1',
      'stock:out:savon',
      'stock:low:1',
    ]);
    expect(service.notifications()[2].minutesAgo).toBe(14);
    expect(service.unreadCount()).toBe(5);
  });

  it("n'appelle pour un livreur que ce que ses permissions autorisent", () => {
    start('DELIVERY_DRIVER');

    httpMock.expectNone(BACKUP_URL);
    httpMock.expectNone(DAY_URL);
    httpMock.expectNone((request) => request.url === GAPS_URL);
    httpMock.expectNone((request) => request.url === ALERTS_URL);
    flush(DELIVERIES_URL, page());
  });

  it('signale à une vendeuse la veille restée ouverte : elle peut la clôturer', () => {
    const service = start('SELLER');
    flush(DAY_URL, PREVIOUS_DAY_OPEN);
    flush(DELIVERIES_URL, page());
    flush(ALERTS_URL, page());

    expect(service.notifications().map((item) => item.id)).toEqual(['day:previous:2026-12-20']);
  });

  it('garde la liste quand une lecture échoue ensuite', () => {
    const service = start('SELLER');
    flushSeller(page(FAILED), page(alert('savon', 0)));

    service.refresh();
    fail(DAY_URL);
    fail(DELIVERIES_URL);
    fail(ALERTS_URL);

    expect(service.notifications()).toHaveLength(2);
    expect(service.unavailable()).toBe(false);
  });

  it("dit que les notifications sont indisponibles quand rien n'a pu être lu", () => {
    const service = start('SELLER');
    fail(DAY_URL);
    fail(DELIVERIES_URL);
    fail(ALERTS_URL);

    expect(service.notifications()).toEqual([]);
    expect(service.unavailable()).toBe(true);
  });

  it("garde l'état « lu » par compte sur le poste", () => {
    const service = start('SELLER');
    flushSeller(page(FAILED), page());
    service.markAllAsRead();
    expect(service.unreadCount()).toBe(0);

    authStore.signIn('jeton', { ...buildUser('SELLER'), id: 'autre-compte' });
    TestBed.tick();
    flushSeller(page(FAILED), page());
    expect(service.unreadCount()).toBe(1);

    authStore.signIn('jeton', buildUser('SELLER'));
    TestBed.tick();
    flushSeller(page(FAILED), page());
    expect(service.unreadCount()).toBe(0);
  });

  it('signale de nouveau une rupture lue, réglée puis revenue', () => {
    const service = start('SELLER');
    flushSeller(page(), page(alert('savon', 0)));
    service.markAsRead('stock:out:savon');
    expect(service.unreadCount()).toBe(0);

    service.refresh();
    flushSeller(page(), page());
    service.refresh();
    flushSeller(page(), page(alert('savon', 0)));

    expect(service.unreadCount()).toBe(1);
  });

  it("recharge toutes les 5 minutes, sauf si l'onglet est caché, puis rattrape à son retour", () => {
    start('SELLER');
    flushSeller(page(), page());

    vi.advanceTimersByTime(FIVE_MINUTES);
    flushSeller(page(), page());

    visibility = 'hidden';
    vi.advanceTimersByTime(FIVE_MINUTES);
    httpMock.expectNone((request) => request.url === ALERTS_URL);

    visibility = 'visible';
    document.dispatchEvent(new Event('visibilitychange'));
    flushSeller(page(), page());
  });

  it('ne recharge pas au simple renouvellement du jeton', () => {
    start('SELLER');
    flushSeller(page(), page());

    authStore.signIn('jeton-renouvele', buildUser('SELLER'));
    TestBed.tick();

    httpMock.expectNone((request) => request.url === ALERTS_URL);
  });

  it("s'arrête et se vide à la déconnexion", () => {
    const service = start('SELLER');
    flushSeller(page(FAILED), page());

    authStore.signOut();
    TestBed.tick();
    vi.advanceTimersByTime(FIVE_MINUTES);

    expect(service.notifications()).toEqual([]);
    httpMock.expectNone((request) => request.url === ALERTS_URL);
  });
});
