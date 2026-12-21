import { TestBed } from '@angular/core/testing';
import {
  ActivatedRouteSnapshot,
  CanActivateFn,
  Router,
  RouterStateSnapshot,
  UrlTree,
} from '@angular/router';
import { AuthStore } from '../auth/auth-store';
import { buildUser } from '../auth/auth-testing';
import { fieldProfileGuard, homeGuard } from './home-guard';

describe('home guards', () => {
  const run = (guard: CanActivateFn, role: string): unknown => {
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    return TestBed.runInInjectionContext(() =>
      guard({} as ActivatedRouteSnapshot, {} as RouterStateSnapshot),
    );
  };

  const urlOf = (result: unknown): string => TestBed.inject(Router).serializeUrl(result as UrlTree);

  it('fieldProfileGuard should send a delivery driver to his round', () => {
    expect(urlOf(run(fieldProfileGuard, 'DELIVERY_DRIVER'))).toBe('/round');
  });

  it('fieldProfileGuard should let the seller and the administrator follow the deliveries', () => {
    expect(run(fieldProfileGuard, 'SELLER')).toBe(true);
    expect(run(fieldProfileGuard, 'ADMIN')).toBe(true);
  });

  it('homeGuard should open the round for a driver and the first module for the others', () => {
    expect(urlOf(run(homeGuard, 'DELIVERY_DRIVER'))).toBe('/round');
    expect(urlOf(run(homeGuard, 'ADMIN'))).not.toBe('/round');
  });
});
