import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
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
  cost: null,
  total: 10,
  locations: [{ locationId: 'l1', code: 'WAREHOUSE', label: 'Entrepôt', quantity: 10 }],
};

/** Ruptures : comptées là où l'article est gardé, et toujours en tête de la liste. */
describe('StockPage — ruptures', () => {
  let httpMock: HttpTestingController;
  let fixture: ComponentFixture<StockPage>;
  let element: HTMLElement;

  const settle = async (): Promise<void> => {
    await fixture.whenStable();
    fixture.detectChanges();
  };

  const open = async (stocks: unknown[], ranges: unknown[] = []): Promise<void> => {
    await TestBed.configureTestingModule({
      imports: [StockPage],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        provideTestTranslations(),
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser('SELLER'));
    httpMock = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(StockPage);
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    httpMock.expectOne((req) => req.url === '/api/v1/stocks').flush(page(stocks));
    httpMock.expectOne((req) => req.url === '/api/v1/product-ranges').flush(page(ranges));
    httpMock.expectOne((req) => req.url === '/api/v1/stocks/alerts').flush(page([]));
    await settle();
  };

  const card = (label: string): string =>
    Array.from(element.querySelectorAll<HTMLButtonElement>('vvs-location-cards button'))
      .find((button) => button.querySelector('.label')?.textContent?.trim() === label)
      ?.textContent?.replace(/\s+/g, ' ')
      .trim() ?? '';

  afterEach(() => httpMock.verify());

  it('ne compte une rupture à Livraison que pour un article déjà gardé là, sans changer la Boutique', async () => {
    const at = (code: string, moved: boolean) => ({
      locationId: code,
      code,
      label: code,
      quantity: 0,
      moved,
    });
    const sellable = { ...STOCK, rangeId: 'range-1', total: 0 };
    await open(
      [
        { ...sellable, locations: [at('STORE', false), at('DELIVERY', false)] },
        { ...sellable, articleId: 'art-2', locations: [at('STORE', true), at('DELIVERY', true)] },
      ],
      [{ id: 'range-1', code: 'BOTANIKA', label: 'Botanika' }],
    );

    expect(card('Livraison')).toContain('1 rupture');
    expect(card('Boutique')).toContain('2 ruptures');
  });

  it('met les articles en rupture en tête, même avec un seuil à zéro', async () => {
    const stockOf = (articleId: string, quantity: number, threshold: number) => ({
      ...STOCK,
      articleId,
      name: articleId,
      threshold,
      total: quantity,
      locations: [{ ...STOCK.locations[0], quantity }],
    });
    await open([stockOf('plein', 90, 40), stockOf('bas', 1, 40), stockOf('sans-seuil', 0, 0)]);

    const names = Array.from(element.querySelectorAll('tbody .cell-title')).map((item) =>
      item.textContent?.trim(),
    );
    expect(names).toEqual(['sans-seuil', 'bas', 'plein']);
  });
});
