import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthStore } from '../../../core/auth/auth-store';
import { buildUser } from '../../../core/auth/auth-testing';
import { SubmitResult } from '../../../core/offline/outbox-models';
import { PageResponse } from '../../../shared/models/page-response';
import { LocationTotals } from './stock-mapping';
import {
  RestockOrderRDto,
  StockAlertRDto,
  StockRowRDto,
  SupplierReceiptRDto,
  SupplierReceiptWDto,
} from './stock-models';
import { StockService } from './stock-service';

const page = (items: unknown[]) => ({
  items,
  page: 1,
  pageSize: 100,
  totalCount: items.length,
  totalPages: 1,
});

describe('StockService', () => {
  let service: StockService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(StockService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('lit les stocks du serveur, triés par nom, en lecture seule', () => {
    let rows: readonly StockRowRDto[] = [];
    service.list().subscribe((value) => (rows = value));

    const stocks = httpMock.expectOne((req) => req.url === '/api/v1/stocks');
    expect(stocks.request.method).toBe('GET');
    expect(stocks.request.params.get('size')).toBe('100');
    expect(stocks.request.params.get('sortBy')).toBe('name');
    stocks.flush(
      page([
        {
          articleId: 'art-1',
          code: 'ART-0031',
          name: 'Savon noir 100 g',
          rangeId: 'range-1',
          unit: 'PIECE',
          threshold: 40,
          cost: null,
          total: 12,
          locations: [{ locationId: 'l1', code: 'STORE', label: 'Boutique', quantity: 12 }],
        },
      ]),
    );
    httpMock
      .expectOne((req) => req.url === '/api/v1/product-ranges')
      .flush(page([{ id: 'range-1', code: 'ZEZIKA', label: 'Zezika' }]));

    expect(rows).toHaveLength(1);
    expect(rows[0].quantities.SHOP).toBe(12);
    expect(rows[0].range).toBe('ZEZIKA');
  });

  it('lit la valorisation par emplacement du serveur (STK-03)', () => {
    let totals: LocationTotals | undefined;
    service.valuation().subscribe((value) => (totals = value));

    const request = httpMock.expectOne('/api/v1/stocks/valuation');
    expect(request.request.method).toBe('GET');
    request.flush({
      quantity: 4,
      value: 12482,
      unvaluedQuantity: 0,
      locations: [
        {
          locationId: 'l2',
          code: 'STORE',
          label: 'Boutique',
          quantity: 4,
          value: 12482,
          unvaluedQuantity: 0,
        },
      ],
    });

    expect(totals?.SHOP).toEqual({ units: 4, value: 12482, unvaluedUnits: 0 });
    expect(totals?.ALL.value).toBe(12482);
  });

  it('lit toutes les alertes de seuil, page après page, sans tri imposé (STK-04, SYS-15)', () => {
    let alerts: PageResponse<StockAlertRDto> | undefined;
    service.alerts().subscribe((value) => (alerts = value));

    const request = httpMock.expectOne((req) => req.url === '/api/v1/stocks/alerts');
    expect(request.request.method).toBe('GET');
    expect(request.request.params.get('page')).toBe('1');
    expect(request.request.params.get('size')).toBe('100');
    expect(request.request.params.has('sortBy')).toBe(false);
    request.flush({
      ...page([
        {
          articleId: 'art-1',
          code: 'ART-0031',
          name: 'Savon noir 100 g',
          unit: 'PIECE',
          quantity: 0,
          threshold: 15,
          shortage: 15,
          suggestedQuantity: 20,
          supplierId: 'sup-1',
          supplierName: 'Provence Essences',
          leadTimeDays: 30,
          expectedDeliveryDate: '2026-12-03',
        },
      ]),
      totalCount: 101,
      totalPages: 2,
    });
    expect(alerts).toBeUndefined();
    const next = httpMock.expectOne((req) => req.url === '/api/v1/stocks/alerts');
    expect(next.request.params.get('page')).toBe('2');
    next.flush({ ...page([{ articleId: 'art-101' }]), page: 2, totalCount: 101, totalPages: 2 });

    expect(alerts?.items[0].shortage).toBe(15);
    expect(alerts?.items[0].leadTimeDays).toBe(30);
    expect(alerts?.items[0].suggestedQuantity).toBe(20);
    expect(alerts?.items.map((alert) => alert.articleId)).toEqual(['art-1', 'art-101']);
  });

  it('renvoie une liste vide quand aucun article n’est actif', () => {
    let rows: readonly StockRowRDto[] | undefined;
    service.list().subscribe((value) => (rows = value));

    httpMock.expectOne((req) => req.url === '/api/v1/stocks').flush(page([]));
    httpMock.expectOne((req) => req.url === '/api/v1/product-ranges').flush(page([]));

    expect(rows).toEqual([]);
  });

  it('génère un bon de réapprovisionnement par la file hors ligne, avec une clé d’idempotence (STK-05)', () => {
    TestBed.inject(AuthStore).signIn('jeton', buildUser('ADMIN'));
    let result: SubmitResult<RestockOrderRDto> | undefined;
    service.generateRestockOrder(['art-1', 'art-2']).subscribe((value) => (result = value));

    const request = httpMock.expectOne('/api/v1/stocks/restock-orders');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ articleIds: ['art-1', 'art-2'] });
    expect(request.request.headers.get('Idempotency-Key')).toMatch(/^[0-9a-f-]{36}$/);
    request.flush({
      id: 'ro-1',
      reference: 'BR-000001',
      status: 'PENDING',
      createdAt: '',
      lines: [],
    });

    expect(result?.queued).toBe(false);
    expect(result?.body?.reference).toBe('BR-000001');
  });

  it('ne propose que les bons de réapprovisionnement encore en attente de livraison (STK-06)', () => {
    let orders: readonly RestockOrderRDto[] = [];
    service.pendingRestockOrders().subscribe((value) => (orders = value));

    const request = httpMock.expectOne((req) => req.url === '/api/v1/stocks/restock-orders');
    expect(request.request.params.get('size')).toBe('100');
    request.flush(
      page([
        { id: 'ro-1', reference: 'BR-000001', status: 'RECEIVED', createdAt: '', lines: [] },
        { id: 'ro-2', reference: 'BR-000002', status: 'PENDING', createdAt: '', lines: [] },
      ]),
    );

    expect(orders.map((order) => order.reference)).toEqual(['BR-000002']);
  });

  it('enregistre une réception fournisseur par la file hors ligne, avec une clé d’idempotence (STK-06)', () => {
    TestBed.inject(AuthStore).signIn('jeton', buildUser('ADMIN'));
    const body: SupplierReceiptWDto = {
      supplierId: 'sup-1',
      locationId: 'loc-1',
      restockOrderId: null,
      lines: [{ articleId: 'art-1', quantity: 12, unitCost: 3000 }],
      note: null,
    };
    let result: SubmitResult<SupplierReceiptRDto> | undefined;
    service.recordReceipt(body).subscribe((value) => (result = value));

    const request = httpMock.expectOne('/api/v1/stocks/receipts');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(body);
    expect(request.request.headers.get('Idempotency-Key')).toMatch(/^[0-9a-f-]{36}$/);
    request.flush({ id: 'rec-1', number: 'REC-000001', status: 'VALIDATED', lines: [] });

    expect(result?.queued).toBe(false);
    expect(result?.body?.number).toBe('REC-000001');
  });

  it('corrige une ligne de réception par POST avec une clé d’idempotence', () => {
    TestBed.inject(AuthStore).signIn('jeton', buildUser('ADMIN'));
    const body = {
      articleId: 'soap',
      quantity: 10,
      unitCost: 3000,
      locationId: 'store',
      reason: 'Erreur',
    };
    service.correctReceipt('r1', body).subscribe();

    const request = httpMock.expectOne('/api/v1/stocks/receipts/r1/corrections');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(body);
    expect(request.request.headers.has('Idempotency-Key')).toBe(true);
    request.flush({});
  });
});
