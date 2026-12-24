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

/** Un article de 10 unités à l'entrepôt au coût de 1 000 Ar : 10 000 Ar si la valeur est calculée localement. */
const STOCK = {
  articleId: 'art-1',
  code: 'ART-0031',
  name: 'Savon noir 100 g',
  rangeId: null,
  unit: 'PIECE',
  threshold: 40,
  cost: 1000,
  total: 10,
  locations: [{ locationId: 'l1', code: 'WAREHOUSE', label: 'Entrepôt', quantity: 10 }],
};

/** Alerte de seuil telle que calculée par le serveur (STK-04). */
const ALERT = {
  articleId: 'art-1',
  code: 'ART-0031',
  name: 'Savon noir 100 g',
  unit: 'PIECE',
  quantity: 12.5,
  threshold: 40,
  shortage: 27.5,
  suggestedQuantity: 30,
  supplierId: null,
  supplierName: null,
  leadTimeDays: null,
  expectedDeliveryDate: null,
};

/** Tout le stock vu par le serveur, articles hors de la page compris. */
const VALUATION = {
  quantity: 1250,
  value: 3_840_000,
  unvaluedQuantity: 12,
  locations: [
    {
      locationId: 'l1',
      code: 'WAREHOUSE',
      label: 'Entrepôt',
      quantity: 1250,
      value: 3_840_000,
      unvaluedQuantity: 12,
    },
  ],
};

/** STK-03 : cartes d'emplacement avec la quantité totale et la valeur en ariary de tout le stock. */
describe('StockPage', () => {
  let httpMock: HttpTestingController;
  let fixture: ComponentFixture<StockPage>;
  let element: HTMLElement;

  const open = async (
    role: 'ADMIN' | 'SELLER',
    alerts: unknown[] = [],
    stocks: unknown[] = [STOCK],
  ): Promise<void> => {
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
    httpMock.expectOne((req) => req.url === '/api/v1/stocks').flush(page(stocks));
    httpMock.expectOne((req) => req.url === '/api/v1/product-ranges').flush(page([]));
    httpMock.expectOne((req) => req.url === '/api/v1/stocks/alerts').flush(page(alerts));
  };

  const settle = async (): Promise<void> => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  const card = (label: string): string =>
    Array.from(element.querySelectorAll<HTMLButtonElement>('vvs-location-cards button'))
      .find((button) => button.querySelector('.label')?.textContent?.trim() === label)
      ?.textContent?.replace(/\s+/g, ' ')
      .trim() ?? '';

  afterEach(() => httpMock.verify());

  it('affiche pour l’administrateur la quantité et la valeur de tout le stock calculées par le serveur', async () => {
    await open('ADMIN');
    httpMock.expectOne('/api/v1/stocks/valuation').flush(VALUATION);
    await settle();

    const warehouse = card('Entrepôt');
    expect(warehouse).toMatch(/1\s250 unités/);
    expect(warehouse).toContain('Valeur 3,84 M Ar');
    expect(warehouse).toContain("dont 12 sans coût d'achat");
    expect(card('Tous')).toContain('Valeur 3,84 M Ar');
  });

  it('découpe la liste, les compteurs restant sur tout le stock ; un filtre rouvre la page 1 (SYS-15)', async () => {
    const stocks = Array.from({ length: 23 }, (_, index) => ({
      ...STOCK,
      articleId: `art-${index}`,
      total: index < 21 ? 10 : 90,
      locations: [{ ...STOCK.locations[0], quantity: index < 21 ? 10 : 90 }],
    }));
    await open('SELLER', [], stocks);
    await settle();
    const rows = (): number => element.querySelectorAll('tbody tr').length;
    const range = (): string | undefined => element.querySelector('.range')?.textContent?.trim();
    const chip = (label: string): HTMLButtonElement | undefined =>
      Array.from(element.querySelectorAll<HTMLButtonElement>('vvs-filter-chips button')).find(
        (button) => button.textContent?.includes(label),
      );
    expect(rows()).toBe(20);
    expect(range()).toBe('1–20 sur 23');
    expect(chip('Tous')?.textContent).toContain('23');

    element.querySelector<HTMLButtonElement>('[aria-label="Page suivante"]')?.click();
    await settle();
    expect(rows()).toBe(3);

    chip('Sous le seuil')?.click();
    await settle();
    expect(range()).toBe('1–20 sur 21');
  });

  it('garde le calcul sur les articles chargés si la valorisation échoue', async () => {
    await open('ADMIN');
    httpMock
      .expectOne('/api/v1/stocks/valuation')
      .flush(null, { status: 500, statusText: 'Server Error' });
    await settle();

    expect(card('Entrepôt')).toMatch(/10 unités/);
    expect(card('Entrepôt')).toMatch(/Valeur 10\s000 Ar/);
  });

  it('affiche les articles sous le seuil avec stock, seuil, manque et quantité suggérée (STK-04)', async () => {
    await open('SELLER', [ALERT]);
    await settle();

    const row = Array.from(element.querySelectorAll('vvs-threshold-alerts tbody td'))
      .map((cell) => cell.textContent?.trim())
      .join(' | ');
    expect(element.querySelector('vvs-threshold-alerts h2')?.textContent).toContain('1 article');
    expect(row).toContain('Savon noir 100 g');
    expect(row).toContain('12,5 | 40 | 27,5 | 30');
  });

  it("n'affiche pas le bloc d'alertes quand aucun article n'est sous son seuil", async () => {
    await open('SELLER');
    await settle();

    expect(element.querySelector('vvs-threshold-alerts')).toBeNull();
  });

  it('affiche au survol de la jauge le détail chiffré par emplacement (STK-02)', async () => {
    await open('SELLER');
    await settle();

    const gauge = element.querySelector('tbody vvs-stock-gauge .track') as HTMLElement;
    gauge.dispatchEvent(new MouseEvent('mouseenter'));
    await settle();

    const detail = Array.from(gauge.querySelectorAll('.tip-row')).map((row) =>
      Array.from(row.children)
        .map((cell) => cell.textContent?.trim() ?? '')
        .filter((text) => text !== '')
        .join(' '),
    );
    expect(gauge.querySelector('[role="tooltip"]')?.classList).toContain('open');
    expect(detail).toEqual([
      'Entrepôt 10 100 %',
      'Boutique 0 0 %',
      'Livraison 0 0 %',
      'Salon 0 0 %',
      'Total 10',
    ]);
  });

  it('revient à la jauge simple quand un seul emplacement est choisi (STK-02)', async () => {
    await open('SELLER');
    await settle();

    Array.from(element.querySelectorAll<HTMLButtonElement>('vvs-location-cards button'))
      .find((button) => button.querySelector('.label')?.textContent?.trim() === 'Entrepôt')
      ?.click();
    await settle();

    expect(element.querySelector('tbody vvs-stock-gauge [role="tooltip"]')).toBeNull();
    expect(element.querySelector('tbody vvs-stock-gauge')?.getAttribute('aria-hidden')).toBe(
      'true',
    );
  });

  it('ne montre ni valeur ni coût à une vendeuse, mais garde les quantités', async () => {
    await open('SELLER');
    await settle();

    expect(card('Entrepôt')).toContain('10');
    expect(element.textContent).not.toContain('Valeur');
    expect(element.querySelector('.c-value')).toBeNull();
  });

  it('ne demande pas la valorisation pour une vendeuse (permission stocks.value)', async () => {
    await open('SELLER');
    await settle();

    httpMock.expectNone('/api/v1/stocks/valuation');
    expect(card('Entrepôt')).toMatch(/10 unités/);
    expect(card('Entrepôt')).not.toContain('sans coût');
  });

  const startButton = (): HTMLButtonElement | undefined =>
    Array.from(element.querySelectorAll<HTMLButtonElement>('vvs-page-header button')).find(
      (button) => button.textContent?.trim() === 'Bon de réapprovisionnement',
    );

  /** Administrateur : ouvre le brouillon depuis l'en-tête (STK-05). */
  const openDraft = async (): Promise<void> => {
    await open('ADMIN', [ALERT]);
    httpMock.expectOne('/api/v1/stocks/valuation').flush(VALUATION);
    await settle();
    startButton()?.click();
    await settle();
  };

  const validateDraft = async (): Promise<void> => {
    await openDraft();
    element.querySelectorAll<HTMLButtonElement>('vvs-restock-draft .actions button')[1].click();
  };

  it('amène le brouillon à l’écran dès son ouverture (STK-05)', async () => {
    await openDraft();

    expect(document.activeElement?.id).toBe('restock-title');
  });

  it('génère le bon à partir des articles sous le seuil et confirme sa référence (STK-05)', async () => {
    await validateDraft();

    const request = httpMock.expectOne('/api/v1/stocks/restock-orders');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ articleIds: ['art-1'] });
    request.flush({
      id: 'ro-1',
      reference: 'BR-000012',
      status: 'PENDING',
      createdAt: '2026-11-08T07:00:00Z',
      lines: [{ ...ALERT, lineNumber: 1, articleCode: 'ART-0031', quantity: 30 }],
    });
    await settle();

    expect(TestBed.inject(ToastService).toasts()).toContainEqual(
      expect.objectContaining({
        messageKey: 'stocks.restock.generated',
        params: { reference: 'BR-000012', count: 1 },
      }),
    );
    expect(element.querySelector('vvs-restock-draft')).toBeNull();
  });

  it('garde le brouillon et signale le refus quand plus aucun article n’est sous le seuil (409)', async () => {
    await validateDraft();

    httpMock
      .expectOne('/api/v1/stocks/restock-orders')
      .flush({ status: 409, code: 'CONFLICT' }, { status: 409, statusText: 'Conflict' });
    await settle();

    expect(TestBed.inject(ToastService).toasts()).toContainEqual(
      expect.objectContaining({ messageKey: 'stocks.restock.failed', tone: 'danger' }),
    );
    expect(element.querySelector('vvs-restock-draft')).not.toBeNull();
  });

  const linkTo = (route: string): Element | null => element.querySelector(`a[href="${route}"]`);

  it('propose à la vendeuse la réception et le transfert, mais pas le retour de stock (administrateur)', async () => {
    await open('SELLER');
    await settle();

    expect(linkTo('/stocks/receipt')).not.toBeNull();
    expect(linkTo('/transfers/new')).not.toBeNull();
    expect(linkTo('/transfers/return')).toBeNull();
  });

  it('laisse le transfert de l’administrateur sur l’écran Transferts', async () => {
    await open('ADMIN');
    httpMock.expectOne('/api/v1/stocks/valuation').flush(VALUATION);
    await settle();

    expect(linkTo('/stocks/receipt')).not.toBeNull();
    expect(linkTo('/transfers/new')).toBeNull();
  });

  it('ne propose pas le bon de réapprovisionnement à une vendeuse (permission stocks.restock)', async () => {
    await open('SELLER', [ALERT]);
    await settle();

    expect(startButton()).toBeUndefined();
  });
});
