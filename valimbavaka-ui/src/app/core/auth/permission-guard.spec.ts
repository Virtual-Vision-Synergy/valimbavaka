import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  Router,
  RouterStateSnapshot,
  UrlTree,
  provideRouter,
} from '@angular/router';
import { vi } from 'vitest';
import { authGuard } from './auth-guard';
import { AuthStore } from './auth-store';
import { buildUser } from './auth-testing';
import { permissionGuard } from './permission-guard';

@Component({ template: '' })
class BlankPage {}

describe('permissionGuard', () => {
  const run = (permission: string) =>
    TestBed.runInInjectionContext(() =>
      permissionGuard(permission)({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot),
    );

  it('should allow a route when the role has the permission', () => {
    TestBed.inject(AuthStore).signIn('jeton', buildUser('ADMIN'));

    expect(run('users.read')).toBe(true);
  });

  it('should redirect to the home page when the role lacks the permission', () => {
    TestBed.inject(AuthStore).signIn('jeton', buildUser('SELLER'));

    const result = run('users.read');

    expect(result instanceof UrlTree).toBe(true);
    expect(TestBed.inject(Router).serializeUrl(result as UrlTree)).toBe('/');
  });

  describe('on a page reload, beside authGuard', () => {
    let http: HttpTestingController;
    let router: Router;

    /** Même montage que `/round` : les deux guards sur la même route, sans session en mémoire. */
    beforeEach(() => {
      TestBed.configureTestingModule({
        providers: [
          provideHttpClient(),
          provideHttpClientTesting(),
          provideRouter([
            {
              path: 'round',
              canActivate: [authGuard, permissionGuard('deliveries.read')],
              children: [
                { path: 'history', component: BlankPage },
                { path: '', component: BlankPage },
              ],
            },
            { path: 'login', component: BlankPage },
            { path: '', pathMatch: 'full', component: BlankPage },
          ]),
        ],
      });
      http = TestBed.inject(HttpTestingController);
      router = TestBed.inject(Router);
    });

    afterEach(() => http.verify());

    /** Attend que les guards tournent ; échoue si deux refresh partent. */
    const singleRefresh = () => vi.waitFor(() => http.expectOne('/api/v1/auth/refresh'));

    it('should stay on the page once the session is restored, with a single refresh', async () => {
      const navigation = router.navigateByUrl('/round/history');
      const refresh = await singleRefresh();

      refresh.flush({ accessToken: 'jeton', user: buildUser('DELIVERY_DRIVER') });
      await navigation;

      expect(router.url).toBe('/round/history');
    });

    it('should go to the login page when the session cannot be restored', async () => {
      const navigation = router.navigateByUrl('/round/history');
      const refresh = await singleRefresh();

      refresh.flush({}, { status: 401, statusText: 'Unauthorized' });
      await navigation;

      expect(router.url).toBe('/login');
    });
  });
});
