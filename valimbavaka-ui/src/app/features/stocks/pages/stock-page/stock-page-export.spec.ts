import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { StockPage } from './stock-page';

const page = (items: unknown[]) => ({
  items,
  page: 1,
  pageSize: 100,
  totalCount: items.length,
  totalPages: 1,
});

const STOCK = {
  articleId: 'art-1',
  code: 'ART-0031',
  name: 'Savon noir 100 g',
  rangeId: null,
  unit: 'PIECE',
  threshold: 40,
  cost: 1000,
  total: 10,
  locations: [],
};

const ALERT = {
  articleId: 'art-1',
  code: 'ART-0031',
  name: 'Savon noir 100 g',
  unit: 'PIECE',
  quantity: 10,
  threshold: 40,
  shortage: 30,
  suggestedQuantity: 30,
  supplierId: null,
  supplierName: null,
  leadTimeDays: null,
  expectedDeliveryDate: null,
};

const VALUATION = { quantity: 10, value: 10_000, unvaluedQuantity: 0, locations: [] };

/** Exports de l'écran des stocks et messages quand il n'y a rien à commander (STK-05). */
describe('StockPage - exports', () => {
  let httpMock: HttpTestingController;
  let fixture: ComponentFixture<StockPage>;
  let element: HTMLElement;
  /** Noms des fichiers proposés au navigateur. */
  let downloaded: string[];
  let anchorClick: ReturnType<typeof vi.spyOn>;

  const open = async (role: 'ADMIN' | 'SELLER', alerts: unknown[] = []): Promise<void> => {
    await TestBed.configureTestingModule({
      imports: [StockPage],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        provideTestTranslations(),
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(StockPage);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    httpMock.expectOne((req) => req.url === '/api/v1/stocks').flush(page([STOCK]));
    httpMock.expectOne((req) => req.url === '/api/v1/product-ranges').flush(page([]));
    httpMock.expectOne((req) => req.url === '/api/v1/stocks/alerts').flush(page(alerts));
  };

  const settle = async (): Promise<void> => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  beforeEach(() => {
    downloaded = [];
    URL.createObjectURL = vi.fn(() => 'blob:stocks');
    URL.revokeObjectURL = vi.fn();
    anchorClick = vi.spyOn(HTMLAnchorElement.prototype, 'click').mockImplementation(function (
      this: HTMLAnchorElement,
    ) {
      downloaded.push(this.download);
    });
  });

  afterEach(() => {
    httpMock.verify();
    anchorClick.mockRestore();
  });

  const button = (label: string): HTMLButtonElement | undefined =>
    Array.from(element.querySelectorAll<HTMLButtonElement>('button')).find(
      (item) => (item.getAttribute('aria-label') ?? item.textContent?.trim()) === label,
    );

  const openAsAdmin = async (alerts: unknown[]): Promise<void> => {
    await open('ADMIN', alerts);
    httpMock.expectOne('/api/v1/stocks/valuation').flush(VALUATION);
    await settle();
  };

  it('exporte le brouillon affiché en PDF sans créer le bon (STK-05)', async () => {
    await openAsAdmin([ALERT]);
    button('Bon de réapprovisionnement')?.click();
    await settle();

    button('Exporter PDF')?.click();
    const request = httpMock.expectOne('/api/v1/stocks/restock-orders/draft/pdf');
    expect(request.request.body).toEqual({ articleIds: ['art-1'] });
    request.flush(new Blob(['%PDF']));
    await settle();

    httpMock.expectNone('/api/v1/stocks/restock-orders');
    expect(TestBed.inject(ToastService).toasts()).toContainEqual(
      expect.objectContaining({ messageKey: 'export.done' }),
    );
    expect(element.querySelector('vvs-restock-draft')).not.toBeNull();
  });

  it('dit pourquoi rien ne s’ouvre quand aucun article n’est sous son seuil', async () => {
    await openAsAdmin([]);

    button('Bon de réapprovisionnement')?.click();
    await settle();

    expect(TestBed.inject(ToastService).toasts()).toContainEqual(
      expect.objectContaining({ messageKey: 'stocks.restock.nothing' }),
    );
  });

  it('explique qu’une sélection au-dessus du seuil ne donne rien à commander', async () => {
    await openAsAdmin([]);

    element.querySelector<HTMLInputElement>('tbody input[type="checkbox"]')?.click();
    await settle();

    expect(element.querySelector('.notice')?.textContent).toContain('au-dessus de leur seuil');
    expect(element.querySelector('vvs-restock-draft')).toBeNull();
  });

  it('propose le PDF du bon qui vient d’être généré', async () => {
    await openAsAdmin([ALERT]);
    button('Bon de réapprovisionnement')?.click();
    await settle();
    button('Valider le bon')?.click();
    httpMock.expectOne('/api/v1/stocks/restock-orders').flush({
      id: 'ro-1',
      reference: 'BR-000012',
      status: 'PENDING',
      createdAt: '2026-12-21T07:00:00Z',
      lines: [],
    });
    await settle();

    button('Télécharger le bon (PDF)')?.click();
    httpMock.expectOne('/api/v1/stocks/restock-orders/ro-1/pdf').flush(new Blob(['%PDF']));

    expect(downloaded).toEqual(['BR-000012.pdf']);
  });

  it.each([
    ['État du stock (PDF)', '/api/v1/stocks/exportable/export/pdf'],
    ['État du stock (Excel)', '/api/v1/stocks/exportable/export'],
  ])('« %s » télécharge l’état du stock, vendeuse comprise', async (label, url) => {
    await open('SELLER');
    await settle();

    button(label)?.click();

    httpMock.expectOne(url).flush(new Blob(['fichier']));
    expect(TestBed.inject(ToastService).toasts()).toContainEqual(
      expect.objectContaining({ messageKey: 'export.done' }),
    );
  });

  it('garde la page utilisable quand la lecture des alertes échoue', async () => {
    await openAsAdmin([]);
    fixture.componentInstance['alerts'].reload();
    TestBed.tick();
    httpMock
      .expectOne((req) => req.url === '/api/v1/stocks/alerts')
      .flush(null, { status: 500, statusText: 'Server Error' });
    await settle();

    button('Bon de réapprovisionnement')?.click();

    expect(element.querySelector('table')).not.toBeNull();
    expect(TestBed.inject(ToastService).toasts()).toContainEqual(
      expect.objectContaining({ messageKey: 'stocks.restock.alertsUnavailable' }),
    );
  });
});
