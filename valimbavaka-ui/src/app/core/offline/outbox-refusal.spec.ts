import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { AuthStore } from '../auth/auth-store';
import { buildUser } from '../auth/auth-testing';
import { errorInterceptor } from '../http/error-interceptor';
import { ConnectivityService } from './connectivity-service';
import { OutboxService } from './outbox-service';
import { SubmitResult } from './outbox-models';
import { OutboxStorage } from './outbox-storage';
import { OutboxStore } from './outbox-store';

const TRACE = '/api/v1/sync/discards';

/** SYS-17 : ce qu'il advient d'une saisie que le serveur n'enregistre pas. */
describe('OutboxService when the server does not record an entry', () => {
  const online = signal(true);
  let sut: OutboxService;
  let httpMock: HttpTestingController;
  let authStore: AuthStore;

  beforeEach(() => {
    online.set(true);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        { provide: ConnectivityService, useValue: { isOnline: online.asReadonly() } },
      ],
    });
    authStore = TestBed.inject(AuthStore);
    authStore.signIn('jeton-a', buildUser('SELLER'));
    sut = TestBed.inject(OutboxService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
    vi.useRealTimers();
  });

  const submit = (url: string): Promise<SubmitResult> =>
    new Promise((resolve, reject) =>
      sut.submit('POST', url, { name: url }).subscribe({ next: resolve, error: reject }),
    );

  const answer = async (url: string, status: number): Promise<void> => {
    const request = await vi.waitFor(() => httpMock.expectOne(url));
    request.flush({ status, detail: 'refus' }, { status, statusText: 'x' });
  };

  it('should hand over an entry that makes the server fail five times and let the next one pass', async () => {
    vi.useFakeTimers();
    online.set(false);
    await submit('/api/v1/first');
    await submit('/api/v1/second');
    online.set(true);
    const flushing = sut.flush();

    for (const delayMs of [0, 1_000, 2_000, 4_000, 8_000]) {
      await vi.advanceTimersByTimeAsync(delayMs);
      httpMock
        .expectOne('/api/v1/first')
        .flush({ status: 500, code: 'INTERNAL_ERROR' }, { status: 500, statusText: 'x' });
      await vi.advanceTimersByTimeAsync(0);
    }
    httpMock.expectOne('/api/v1/second').flush({});
    await vi.advanceTimersByTimeAsync(0);
    await flushing;

    expect(sut.failed()).toMatchObject([{ url: '/api/v1/first', serverErrors: 5 }]);
    expect(sut.lastRefusal()).toMatchObject({ url: '/api/v1/first' });
    expect(sut.pendingCount()).toBe(0);
  });

  it('should put back in the queue an entry that an older version had given up after an outage', async () => {
    await TestBed.inject(OutboxStorage).put({
      id: 'ancienne',
      ownerId: buildUser('SELLER').id,
      method: 'POST',
      url: '/api/v1/sales',
      body: {},
      createdAt: 1,
      attempts: 5,
      status: 'FAILED',
      networkFailure: true,
    });

    const flushing = sut.flush();
    await answer('/api/v1/sales', 200);
    await flushing;

    expect(sut.failedCount()).toBe(0);
    expect(sut.pendingCount()).toBe(0);
  });

  it('should send the entry time on a replay only, and the agreement once a late entry is accepted', async () => {
    const direct = submit('/api/v1/sales');
    const directRequest = httpMock.expectOne('/api/v1/sales');
    expect(directRequest.request.headers.has('X-Entered-At')).toBe(false);
    directRequest.flush({});
    await direct;

    online.set(false);
    await submit('/api/v1/sales');
    const enteredAt = new Date(sut.pending()[0].createdAt).toISOString();
    online.set(true);
    const flushing = sut.flush();
    const replay = await vi.waitFor(() => httpMock.expectOne('/api/v1/sales'));
    expect(replay.request.headers.get('X-Entered-At')).toBe(enteredAt);
    expect(replay.request.headers.has('X-Late-Entry')).toBe(false);
    replay.flush(
      { status: 409, code: 'LATE_ENTRY', detail: 'autre journée' },
      { status: 409, statusText: 'x' },
    );
    await flushing;
    expect(sut.failed()).toMatchObject([{ errorCode: 'LATE_ENTRY' }]);

    const accepting = sut.retry(sut.failed()[0].id, true);
    const accepted = await vi.waitFor(() => httpMock.expectOne('/api/v1/sales'));
    expect(accepted.request.headers.get('X-Entered-At')).toBe(enteredAt);
    expect(accepted.request.headers.get('X-Late-Entry')).toBe('accepted');
    accepted.flush({});
    await accepting;
    expect(sut.failedCount()).toBe(0);
  });

  it('should try at once on demand', async () => {
    vi.useFakeTimers();
    const result = submit('/api/v1/sales');
    httpMock.expectOne('/api/v1/sales').error(new ProgressEvent('error'));
    await result;
    await vi.advanceTimersByTimeAsync(0);
    httpMock.expectNone('/api/v1/sales');

    void sut.sendNow();
    await vi.advanceTimersByTimeAsync(0);

    httpMock.expectOne('/api/v1/sales').flush({});
    await vi.advanceTimersByTimeAsync(0);
    expect(sut.pendingCount()).toBe(0);
  });

  it('should leave a trace for the journal when an entry is discarded, and none for the trace itself', async () => {
    online.set(false);
    await submit('/api/v1/sales');
    online.set(true);
    const flushing = sut.flush();
    await answer('/api/v1/sales', 422);
    await flushing;
    const [refused] = sut.failed();

    await sut.discard(refused.id, 'Vente : 2 × Savon');
    const trace = await vi.waitFor(() => httpMock.expectOne(TRACE));
    expect(trace.request.body).toEqual({
      entryKey: refused.id,
      enteredAt: new Date(refused.createdAt).toISOString(),
      summary: 'Vente : 2 × Savon',
      enteredBy: refused.ownerName,
    });
    trace.flush({ status: 422 }, { status: 422, statusText: 'x' });
    await vi.waitFor(() => expect(sut.failed()).toMatchObject([{ url: TRACE }]));

    await sut.discard(sut.failed()[0].id, 'Trace');
    httpMock.expectNone(TRACE);
    expect(sut.failedCount()).toBe(0);
  });

  it('should show the entries of another account and let only an administrator discard them', async () => {
    online.set(false);
    await submit('/api/v1/sales');
    const other = { ...buildUser('SELLER'), id: '0195f0a0-0000-7000-8000-000000000003' };
    authStore.signIn('jeton-c', other);
    const [entry] = sut.fromOthers();

    await sut.discard(entry.id, 'Vente');
    expect(sut.fromOthers()).toHaveLength(1);
    expect(TestBed.inject(OutboxStore).unrecordedCount()).toBe(1);

    authStore.signIn('jeton-b', {
      ...buildUser('ADMIN'),
      id: '0195f0a0-0000-7000-8000-000000000002',
    });
    await sut.discard(entry.id, 'Vente');
    expect(sut.fromOthers()).toHaveLength(0);
    expect(sut.pending()).toMatchObject([{ url: TRACE }]);
    expect(TestBed.inject(OutboxStore).unrecordedCount()).toBe(0);
  });
});
