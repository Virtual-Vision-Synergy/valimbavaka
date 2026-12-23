import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthStore } from '../../../core/auth/auth-store';
import { buildUser } from '../../../core/auth/auth-testing';
import { SupplierService } from './supplier-service';

describe('SupplierService', () => {
  let service: SupplierService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(AuthStore).signIn('jeton', buildUser('ADMIN')); // les écritures passent par la file hors ligne
    service = TestBed.inject(SupplierService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => httpMock.verify());

  it('envoie la pagination de la liste', () => {
    service.list({ page: 2, size: 20 }).subscribe();

    const request = httpMock.expectOne((req) => req.url === '/api/v1/suppliers');
    expect(request.request.params.get('page')).toBe('2');
    expect(request.request.params.get('size')).toBe('20');
    request.flush({ items: [], page: 2, pageSize: 20, totalCount: 0, totalPages: 0 });
  });

  it('envoie le type et la recherche choisis', () => {
    service.list({ page: 1, size: 20, type: 'FOREIGN', search: 'Rasoa' }).subscribe();

    const request = httpMock.expectOne((req) => req.url === '/api/v1/suppliers');
    expect(request.request.params.get('type')).toBe('FOREIGN');
    expect(request.request.params.get('search')).toBe('Rasoa');
    request.flush({ items: [], page: 1, pageSize: 20, totalCount: 0, totalPages: 0 });
  });

  it("n'envoie ni type ni recherche quand ils sont vides", () => {
    service.list({ page: 1, size: 20, search: '' }).subscribe();

    const request = httpMock.expectOne((req) => req.url === '/api/v1/suppliers');
    expect(request.request.params.has('type')).toBe(false);
    expect(request.request.params.has('search')).toBe(false);
    request.flush({ items: [], page: 1, pageSize: 20, totalCount: 0, totalPages: 0 });
  });

  it('lit seulement les noms des fournisseurs actifs pour une réception', () => {
    let names: readonly string[] = [];
    service.activeNames().subscribe((items) => (names = items.map((item) => item.name)));

    const request = httpMock.expectOne((req) => req.url === '/api/v1/suppliers/names');
    expect(request.request.params.get('size')).toBe('100');
    request.flush({
      items: [{ id: 'ravo', name: 'Huiles Ravo' }],
      page: 1,
      pageSize: 100,
      totalCount: 1,
      totalPages: 1,
    });
    expect(names).toEqual(['Huiles Ravo']);
  });

  it('désactive un fournisseur via PATCH /status, sans suppression', () => {
    service.setActive('42', false).subscribe();

    const request = httpMock.expectOne('/api/v1/suppliers/42/status');
    expect(request.request.method).toBe('PATCH');
    expect(request.request.body).toEqual({ active: false });
    request.flush({});
  });
});
