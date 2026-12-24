import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthStore } from '../../../core/auth/auth-store';
import { buildUser } from '../../../core/auth/auth-testing';
import { ArticleWDto } from './article-models';
import { ArticleService } from './article-service';

const ARTICLES_URL = '/api/v1/articles';
const EMPTY_PAGE = { items: [], page: 1, pageSize: 20, totalCount: 0, totalPages: 0 };

const body: ArticleWDto = {
  name: 'Savon noir 100 g',
  barcode: null,
  type: 'FINISHED',
  rangeId: '0195f0a0-0000-7000-8000-0000000000a1',
  unit: 'PIECE',
  cost: 3120.5,
  price: 8500,
  threshold: 40,
  supplierId: null,
};

describe('ArticleService', () => {
  let service: ArticleService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(AuthStore).signIn('jeton', buildUser('ADMIN')); // les écritures passent par la file hors ligne
    service = TestBed.inject(ArticleService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it("télécharge l'export en xlsx avec les critères de la liste et sans pagination", () => {
    service
      .exportList({ search: 'savon', type: 'FINISHED', rangeId: 'g1', active: false })
      .subscribe();

    const request = httpMock.expectOne((req) => req.url === `${ARTICLES_URL}/exportable/export`);
    expect(request.request.method).toBe('GET');
    expect(request.request.responseType).toBe('blob');
    expect(request.request.params.get('search')).toBe('savon');
    expect(request.request.params.get('type')).toBe('FINISHED');
    expect(request.request.params.get('rangeId')).toBe('g1');
    expect(request.request.params.get('active')).toBe('false');
    expect(request.request.params.has('page')).toBe(false);
    request.flush(new Blob());
  });

  it("limite l'export aux articles choisis", () => {
    service.exportList({ ids: ['a1', 'a2'] }).subscribe();

    const request = httpMock.expectOne((req) => req.url === `${ARTICLES_URL}/exportable/export`);
    expect(request.request.params.get('ids')).toBe('a1,a2');
    request.flush(new Blob());
  });

  it("n'envoie à l'export que les critères choisis", () => {
    service.exportList({ search: '' }).subscribe();

    const request = httpMock.expectOne((req) => req.url === `${ARTICLES_URL}/exportable/export`);
    expect(request.request.params.keys()).toEqual([]);
    request.flush(new Blob());
  });

  it('demande au serveur les entrants de production (MP et SF) avec la recherche', () => {
    service.listForProduction('INPUT', { page: 1, size: 20, search: 'huile' }).subscribe();

    const request = httpMock.expectOne((req) => req.url === `${ARTICLES_URL}/production`);
    expect(request.request.method).toBe('GET');
    expect(request.request.params.get('usage')).toBe('INPUT');
    expect(request.request.params.get('search')).toBe('huile');
    expect(request.request.params.has('type')).toBe(false);
    request.flush(EMPTY_PAGE);
  });

  it('demande au serveur les sortants de production (produits finis)', () => {
    let totalCount = -1;
    service
      .listForProduction('OUTPUT', { page: 1, size: 20 })
      .subscribe((page) => (totalCount = page.totalCount));

    const request = httpMock.expectOne((req) => req.url === `${ARTICLES_URL}/production`);
    expect(request.request.params.get('usage')).toBe('OUTPUT');
    request.flush(EMPTY_PAGE);
    expect(totalCount).toBe(0);
  });

  it('envoie la pagination de la liste, sans critère vide', () => {
    service.list({ page: 2, size: 20, search: '' }).subscribe();

    const request = httpMock.expectOne((req) => req.url === ARTICLES_URL);
    expect(request.request.params.get('page')).toBe('2');
    expect(request.request.params.get('size')).toBe('20');
    expect(request.request.params.has('search')).toBe(false);
    expect(request.request.params.has('type')).toBe(false);
    expect(request.request.params.has('active')).toBe(false);
    request.flush({ ...EMPTY_PAGE, page: 2 });
  });

  it('envoie la recherche, le type, la gamme, le fournisseur et le statut choisis', () => {
    service
      .list({
        page: 1,
        size: 100,
        search: 'savon',
        type: 'RAW_MATERIAL',
        rangeId: 'range-1',
        supplierId: 'supplier-1',
        active: false,
      })
      .subscribe();

    const request = httpMock.expectOne((req) => req.url === ARTICLES_URL);
    expect(request.request.params.get('search')).toBe('savon');
    expect(request.request.params.get('type')).toBe('RAW_MATERIAL');
    expect(request.request.params.get('rangeId')).toBe('range-1');
    expect(request.request.params.get('supplierId')).toBe('supplier-1');
    expect(request.request.params.get('active')).toBe('false');
    request.flush(EMPTY_PAGE);
  });

  it('lit une fiche par son identifiant', () => {
    service.getById('abc').subscribe();

    const request = httpMock.expectOne(`${ARTICLES_URL}/abc`);
    expect(request.request.method).toBe('GET');
    request.flush({});
  });

  it('crée une fiche avec POST', () => {
    service.create(body).subscribe();

    const request = httpMock.expectOne(ARTICLES_URL);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual(body);
    request.flush({});
  });

  it('modifie une fiche avec PUT en renvoyant la version lue', () => {
    service.update('abc', { ...body, version: 3 }).subscribe();

    const request = httpMock.expectOne(`${ARTICLES_URL}/abc`);
    expect(request.request.method).toBe('PUT');
    expect(request.request.body).toMatchObject({ version: 3 });
    request.flush({});
  });

  it('désactive une fiche via PATCH /status, sans suppression', () => {
    service.setActive('abc', false).subscribe();

    const request = httpMock.expectOne(`${ARTICLES_URL}/abc/status`);
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ active: false });
    request.flush({});
  });

  it('change le coût d’achat seul par PATCH /cost', () => {
    service.changeCost('abc', 3200).subscribe();

    const request = httpMock.expectOne(`${ARTICLES_URL}/abc/cost`);
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ cost: 3200 });
    request.flush({});
  });

  it("lit la page demandée des mouvements d'un article (SYS-15)", () => {
    service.movements('art-1', { page: 2, size: 50 }).subscribe();

    const request = httpMock.expectOne((req) => req.url === `${ARTICLES_URL}/art-1/movements`);
    expect(request.request.params.get('page')).toBe('2');
    expect(request.request.params.get('size')).toBe('50');
    request.flush(EMPTY_PAGE);
  });

  it("envoie le fichier d'import en multipart avec le mode de conflit, sans passer par la file", () => {
    const file = new File(['name;type;unit;threshold\n'], 'articles.csv', { type: 'text/csv' });

    service.importFile(file, 'SKIP').subscribe();

    const request = httpMock.expectOne(`${ARTICLES_URL}/import?onConflict=SKIP`);
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toBeInstanceOf(FormData);
    expect((request.request.body as FormData).get('file')).toBeInstanceOf(File);
    request.flush({});
  });

  it('limite le rejeu en mode écrasement aux lignes en conflit demandées', () => {
    const file = new File(['x'], 'articles.csv', { type: 'text/csv' });

    service.importFile(file, 'OVERWRITE', [2, 5]).subscribe();

    const request = httpMock.expectOne(`${ARTICLES_URL}/import?onConflict=OVERWRITE&onlyRows=2,5`);
    expect(request.request.method).toBe('POST');
    request.flush({});
  });
});
