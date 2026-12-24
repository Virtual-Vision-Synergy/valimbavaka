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

const TRACE = '/api/v1/sync/discards';

describe('OutboxService', () => {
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

  const completeUntilEmpty = async (url: string): Promise<void> => {
    await vi.waitFor(() => {
      httpMock.match(url).forEach((request) => request.flush({}));
      expect(sut.pendingCount()).toBe(0);
    });
  };

  it('should send the request with an idempotency key when online', async () => {
    const result = submit('/api/v1/items');
    const request = httpMock.expectOne('/api/v1/items');
    request.flush({});

    expect(await result).toEqual({ queued: false, body: {} });
    expect(request.request.headers.get('Idempotency-Key')).toMatch(/^[0-9a-f-]{36}$/);
    expect(sut.pendingCount()).toBe(0);
  });

  it('should queue the request without sending it when offline', async () => {
    online.set(false);

    const result = await submit('/api/v1/items');

    expect(result).toEqual({ queued: true });
    expect(sut.pendingCount()).toBe(1);
    httpMock.expectNone('/api/v1/items');
  });

  it('should reject a submission without an authenticated account', async () => {
    authStore.signOut();

    await expect(submit('/api/v1/items')).rejects.toMatchObject({ status: 401 });
    httpMock.expectNone('/api/v1/items');
  });

  it('should retain queued requests until their creating account reconnects', async () => {
    online.set(false);
    const owner = buildUser('SELLER');
    await submit('/api/v1/items');

    authStore.signOut();
    expect(sut.pendingCount()).toBe(0);
    await new Promise((resolve) => setTimeout(resolve, 0));
    authStore.signIn('nouveau-jeton-a', owner);
    expect(sut.pendingCount()).toBe(1);
    online.set(true);

    const flushing = sut.flush();
    await completeUntilEmpty('/api/v1/items');
    await flushing;

    expect(sut.pendingCount()).toBe(0);
  });

  it('should not send one account’s queued requests while another account is connected', async () => {
    online.set(false);
    const owner = buildUser('SELLER');
    await submit('/api/v1/items');
    authStore.signIn('jeton-b', {
      ...buildUser('ADMIN'),
      id: '0195f0a0-0000-7000-8000-000000000002',
    });

    expect(sut.pendingCount()).toBe(0);
    online.set(true);
    await sut.flush();
    httpMock.expectNone('/api/v1/items');

    authStore.signIn('nouveau-jeton-a', owner);
    expect(sut.pendingCount()).toBe(1);
    const flushing = sut.flush();
    await completeUntilEmpty('/api/v1/items');
    await flushing;

    expect(sut.pendingCount()).toBe(0);
  });

  it('should queue the request when the network fails while sending', async () => {
    vi.useFakeTimers();
    const result = submit('/api/v1/items');
    const initialRequest = httpMock.expectOne('/api/v1/items');
    const idempotencyKey = initialRequest.request.headers.get('Idempotency-Key');
    initialRequest.error(new ProgressEvent('error'));

    expect(await result).toEqual({ queued: true });
    expect(sut.pendingCount()).toBe(1);
    await vi.advanceTimersByTimeAsync(0);
    await vi.advanceTimersByTimeAsync(999);
    httpMock.expectNone('/api/v1/items');
    await vi.advanceTimersByTimeAsync(1);

    const retryRequest = httpMock.expectOne('/api/v1/items');
    expect(retryRequest.request.headers.get('Idempotency-Key')).toBe(idempotencyKey);
    retryRequest.flush({});
    await vi.advanceTimersByTimeAsync(0);

    expect(sut.pendingCount()).toBe(0);
    expect(sut.failedCount()).toBe(0);
    httpMock.expectNone('/api/v1/items');
  });

  it('should queue and retry a transient server error', async () => {
    vi.useFakeTimers();
    const result = submit('/api/v1/items');
    const initialRequest = httpMock.expectOne('/api/v1/items');
    const idempotencyKey = initialRequest.request.headers.get('Idempotency-Key');
    initialRequest.flush(
      { status: 503, detail: 'indisponible' },
      { status: 503, statusText: 'Service Unavailable' },
    );

    expect(await result).toEqual({ queued: true });
    await vi.advanceTimersByTimeAsync(1_000);

    const retryRequest = httpMock.expectOne('/api/v1/items');
    expect(retryRequest.request.headers.get('Idempotency-Key')).toBe(idempotencyKey);
    retryRequest.flush({});
    await vi.advanceTimersByTimeAsync(0);

    expect(sut.pendingCount()).toBe(0);
    expect(sut.failedCount()).toBe(0);
  });

  it('should not requeue a failed request after the account queue is cleared', async () => {
    const result = submit('/api/v1/items');
    const request = httpMock.expectOne('/api/v1/items');

    await sut.clear();
    request.error(new ProgressEvent('error'));

    await expect(result).rejects.toBeTruthy();
    expect(sut.pendingCount()).toBe(0);
    httpMock.expectNone('/api/v1/items');
  });

  it('should not queue a business error and rethrow it', async () => {
    const result = submit('/api/v1/items');
    httpMock.expectOne('/api/v1/items').flush({ status: 422 }, { status: 422, statusText: 'x' });

    await expect(result).rejects.toMatchObject({ status: 422 });
    expect(sut.pendingCount()).toBe(0);
  });

  it('should replay queued requests in order once back online', async () => {
    online.set(false);
    await submit('/api/v1/first');
    await submit('/api/v1/second');
    online.set(true);

    const flushing = sut.flush();
    await answer('/api/v1/first', 200);
    await answer('/api/v1/second', 200);
    await flushing;

    expect(sut.pendingCount()).toBe(0);
    expect(sut.failedCount()).toBe(0);
  });

  it('should keep an entry pending however long the network stays down, trying every 30 seconds', async () => {
    vi.useFakeTimers();
    online.set(false);
    await submit('/api/v1/first');
    await submit('/api/v1/second');
    online.set(true);

    const flushing = sut.flush();
    await vi.advanceTimersByTimeAsync(0);
    let request = httpMock.expectOne('/api/v1/first');
    const idempotencyKey = request.request.headers.get('Idempotency-Key');

    for (const delayMs of [1_000, 2_000, 4_000, 8_000, 16_000, 30_000, 30_000, 30_000]) {
      request.error(new ProgressEvent('error'));
      await vi.advanceTimersByTimeAsync(0);
      await vi.advanceTimersByTimeAsync(delayMs - 1);
      httpMock.expectNone('/api/v1/first');
      await vi.advanceTimersByTimeAsync(1);
      request = httpMock.expectOne('/api/v1/first');
      expect(request.request.headers.get('Idempotency-Key')).toBe(idempotencyKey);
    }
    expect(sut.failedCount()).toBe(0);
    httpMock.expectNone('/api/v1/second');
    request.flush({});
    await vi.advanceTimersByTimeAsync(0);
    httpMock.expectOne('/api/v1/second').flush({});
    await vi.advanceTimersByTimeAsync(0);
    await flushing;

    expect(sut.pendingCount()).toBe(0);
  });

  it('should mark a refused request as failed without blocking the next one', async () => {
    online.set(false);
    await submit('/api/v1/first');
    await submit('/api/v1/second');
    online.set(true);

    const flushing = sut.flush();
    await answer('/api/v1/first', 422);
    await answer('/api/v1/second', 200);
    await flushing;

    expect(sut.failedCount()).toBe(1);
    expect(sut.failed()[0]).toMatchObject({ url: '/api/v1/first', attempts: 1 });
    expect(sut.pendingCount()).toBe(0);
  });

  it('should queue a new request behind older pending ones to keep the order', async () => {
    online.set(false);
    await submit('/api/v1/first');
    online.set(true);

    const result = submit('/api/v1/second');
    await answer('/api/v1/first', 200);
    await answer('/api/v1/second', 200);

    expect(await result).toEqual({ queued: true });
  });

  it('should resend a failed request on retry and drop it on discard', async () => {
    online.set(false);
    await submit('/api/v1/first');
    await submit('/api/v1/second');
    online.set(true);
    const flushing = sut.flush();
    await answer('/api/v1/first', 422);
    await answer('/api/v1/second', 422);
    await flushing;
    const [first, second] = sut.failed();

    const retrying = sut.retry(first.id);
    await answer('/api/v1/first', 200);
    await retrying;
    await sut.discard(second.id, 'Seconde');
    await answer(TRACE, 200);
    await vi.waitFor(() => expect(sut.pendingCount()).toBe(0));

    expect(sut.failedCount()).toBe(0);
    expect(sut.pendingCount()).toBe(0);
  });

  it('should list the account pending entries in queue order', async () => {
    online.set(false);
    await submit('/api/v1/first');
    await submit('/api/v1/second');

    expect(sut.pending().map((entry) => entry.url)).toEqual(['/api/v1/first', '/api/v1/second']);
    expect(sut.pendingCount()).toBe(2);
  });

  it('should keep a sale being processed by the server in the queue, not among the refusals', async () => {
    const result = submit('/api/v1/first');
    const request = httpMock.expectOne('/api/v1/first');
    online.set(false);

    request.flush(
      { status: 409, code: 'REQUEST_IN_PROGRESS', detail: 'en cours' },
      { status: 409, statusText: 'x' },
    );

    expect(await result).toEqual({ queued: true });
    expect(sut.failedCount()).toBe(0);
    expect(sut.pendingCount()).toBe(1);
  });

  it('should show a retried entry as pending at once even when offline', async () => {
    online.set(false);
    await submit('/api/v1/first');
    online.set(true);
    const flushing = sut.flush();
    await answer('/api/v1/first', 409);
    await flushing;
    const [refused] = sut.failed();
    online.set(false);

    await sut.retry(refused.id);

    expect(sut.failedCount()).toBe(0);
    expect(sut.pending()).toEqual([
      expect.objectContaining({ id: refused.id, attempts: 0, errorMessage: undefined }),
    ]);
    httpMock.expectNone('/api/v1/first');
  });

  it('should empty the queue on clear', async () => {
    online.set(false);
    await submit('/api/v1/first');

    await sut.clear();

    expect(sut.pendingCount()).toBe(0);
  });
});
