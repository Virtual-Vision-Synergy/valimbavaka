import { DOCUMENT } from '@angular/common';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { NavigationError } from '@angular/router';
import { vi } from 'vitest';
import { ToastService } from '../../shared/components/toast/toast-service';
import { MissingPageService } from './missing-page-service';

const MISSING = new TypeError(
  'Failed to fetch dynamically imported module: https://boutique.exemple/chunk-ABC.js',
);

/** Onglet resté ouvert pendant une mise à jour : la page demandée est rechargée au lieu de ne rien faire. */
describe('MissingPageService', () => {
  const assign = vi.fn();
  const storage = new Map<string, string>();
  let sut: MissingPageService;
  let httpMock: HttpTestingController;
  let show: ReturnType<typeof vi.spyOn>;

  beforeEach(() => {
    assign.mockReset();
    storage.clear();
    const view = {
      location: { assign },
      sessionStorage: {
        getItem: (key: string) => storage.get(key) ?? null,
        setItem: (key: string, value: string) => storage.set(key, value),
      },
    };
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        // Le vrai document, sauf sa fenêtre : `location.assign` ne se remplace pas dans jsdom.
        {
          provide: DOCUMENT,
          useValue: new Proxy(document, {
            get: (target, key) => {
              const value: unknown = key === 'defaultView' ? view : Reflect.get(target, key);
              return typeof value === 'function' ? value.bind(target) : value;
            },
          }),
        },
      ],
    });
    sut = TestBed.inject(MissingPageService);
    httpMock = TestBed.inject(HttpTestingController);
    show = vi.spyOn(TestBed.inject(ToastService), 'show');
  });

  afterEach(() => httpMock.verify());

  const fail = (error: unknown): void => sut.handle(new NavigationError(1, '/inventory', error));

  it('recharge l’application sur la page demandée quand son fichier a été remplacé', () => {
    fail(MISSING);
    httpMock.expectOne('/index.html').flush('<html></html>');

    expect(assign).toHaveBeenCalledWith('/inventory');
    expect(show).not.toHaveBeenCalled();
  });

  it('explique l’échec sans recharger quand le serveur ne répond pas', () => {
    fail(MISSING);
    httpMock.expectOne('/index.html').error(new ProgressEvent('error'));

    expect(assign).not.toHaveBeenCalled();
    expect(show).toHaveBeenCalledWith('common.pageNotLoaded', {}, 'warning');
  });

  it('ne recharge pas en boucle quand la page échoue encore juste après', () => {
    fail(MISSING);
    httpMock.expectOne('/index.html').flush('<html></html>');
    fail(MISSING);

    expect(assign).toHaveBeenCalledTimes(1);
    expect(show).toHaveBeenCalledTimes(1);
  });

  it('laisse les autres erreurs de navigation', () => {
    fail(new Error('autre'));

    expect(assign).not.toHaveBeenCalled();
    expect(show).not.toHaveBeenCalled();
  });
});
