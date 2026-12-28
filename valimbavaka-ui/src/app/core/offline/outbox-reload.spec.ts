import { provideHttpClient, withInterceptors } from '@angular/common/http';
import {
  HttpTestingController,
  TestRequest,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { AuthStore } from '../auth/auth-store';
import { buildUser } from '../auth/auth-testing';
import { errorInterceptor } from '../http/error-interceptor';
import { ConnectivityService } from './connectivity-service';
import { OutboxService } from './outbox-service';
import { OutboxStorage } from './outbox-storage';

const SALES = '/api/v1/sales';
const REFUSED = { status: 422, statusText: 'x' };

/** VTE-16 : la page est rechargée pendant un envoi, la saisie ne doit être ni perdue ni enregistrée deux fois. */
describe('OutboxService when the page is reloaded while sending', () => {
  let sut: OutboxService;
  let storage: OutboxStorage;
  let httpMock: HttpTestingController;

  const openPage = (): void => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
        { provide: ConnectivityService, useValue: { isOnline: signal(true).asReadonly() } },
      ],
    });
    TestBed.inject(AuthStore).signIn('jeton-a', buildUser('SELLER'));
    storage = TestBed.inject(OutboxStorage);
    sut = TestBed.inject(OutboxService);
    httpMock = TestBed.inject(HttpTestingController);
  };

  /** Envoie une vente dont la réponse n'arrive jamais, puis rouvre la page avec ce que le poste avait gardé. */
  const reloadWhileSending = async (): Promise<TestRequest> => {
    sut.submit('POST', SALES, { lines: [] }).subscribe();
    const lost = httpMock.expectOne(SALES);
    const kept = await storage.list();
    openPage();
    await Promise.all(kept.map((entry) => storage.put(entry)));
    return lost;
  };

  const keyOf = (request: TestRequest): string | null =>
    request.request.headers.get('Idempotency-Key');

  beforeEach(openPage);

  afterEach(() => httpMock.verify());

  it('should keep the entry on the device while it is sent, without showing it as waiting', async () => {
    sut.submit('POST', SALES, {}).subscribe();
    const request = httpMock.expectOne(SALES);

    expect(await storage.list()).toMatchObject([{ url: SALES, sending: true }]);
    expect(sut.pendingCount()).toBe(0);

    request.flush({});
    await vi.waitFor(async () => expect(await storage.list()).toEqual([]));
    expect(sut.recovered()).toBeNull();
  });

  it('should keep nothing once the server refused the entry', async () => {
    const refused = vi.fn();
    sut.submit('POST', SALES, {}).subscribe({ error: refused });

    httpMock.expectOne(SALES).flush({ status: 422 }, REFUSED);

    expect(refused).toHaveBeenCalledTimes(1);
    await vi.waitFor(async () => expect(await storage.list()).toEqual([]));
  });

  it('should send the same entry again with the same key after a reload, and tell it was recorded', async () => {
    const lost = await reloadWhileSending();

    const flushing = sut.flush();
    const again = await vi.waitFor(() => httpMock.expectOne(SALES));
    expect(sut.pending()).toMatchObject([{ url: SALES, sending: true }]);
    again.flush({ number: 'VTE-0037' });
    await flushing;

    expect(keyOf(again)).toBe(keyOf(lost));
    await vi.waitFor(() =>
      expect(sut.recovered()).toEqual({ url: SALES, body: { number: 'VTE-0037' } }),
    );
    expect(await storage.list()).toEqual([]);

    sut.forgetRecovered();
    expect(sut.recovered()).toBeNull();
  });

  it.each([
    ['another amount', { total: 10000 }, { displayed: 8000, recorded: 10000 }],
    ['the amount paid', { total: 8000.4 }, null],
    ['no amount', { number: 'VTE-0039' }, null],
  ])('should tell or not when the sale comes back with %s (VTE-18)', async (_, answer, gap) => {
    sut.submit('POST', SALES, {}, { amount: 8000 }).subscribe();
    httpMock.expectOne(SALES).error(new ProgressEvent('error'), { status: 0 });
    await vi.waitFor(() => expect(sut.pendingCount()).toBe(1));

    const flushing = sut.sendNow();
    (await vi.waitFor(() => httpMock.expectOne(SALES))).flush(answer);
    await flushing;

    await vi.waitFor(() => expect(sut.pendingCount()).toBe(0));
    expect(sut.lastGap()).toEqual(gap);
  });

  it('should leave the entry to the person when the server refuses it after a reload', async () => {
    await reloadWhileSending();

    const flushing = sut.flush();
    const again = await vi.waitFor(() => httpMock.expectOne(SALES));
    again.flush({ status: 422, detail: 'Stock insuffisant' }, REFUSED);
    await flushing;

    await vi.waitFor(() => expect(sut.failed()).toMatchObject([{ url: SALES }]));
    expect(sut.recovered()).toBeNull();
  });

  it('should send the entry again with the same key when the screen stops waiting for the answer', async () => {
    const sending = sut.submit('POST', SALES, {}).subscribe();
    const first = httpMock.expectOne(SALES);

    sending.unsubscribe();
    const again = await vi.waitFor(() => httpMock.expectOne(SALES));
    again.flush({});
    await vi.waitFor(() => expect(sut.pendingCount()).toBe(0));

    expect(keyOf(again)).toBe(keyOf(first));
  });

  it('should still send when the device cannot keep the entry', async () => {
    vi.spyOn(storage, 'put').mockRejectedValue(new Error('stockage plein'));
    const recorded = vi.fn();

    sut.submit('POST', SALES, {}).subscribe(recorded);
    httpMock.expectOne(SALES).flush({ number: 'VTE-0038' });

    expect(recorded).toHaveBeenCalledWith({ queued: false, body: { number: 'VTE-0038' } });
    await vi.waitFor(() => expect(sut.pendingCount()).toBe(0));
  });
});
