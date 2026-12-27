import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { AuthRDto } from './auth-models';
import { AuthService } from './auth-service';
import { AuthStore } from './auth-store';
import { buildUser } from './auth-testing';
import { PendingLogout } from './pending-logout';

describe('AuthService', () => {
  let sut: AuthService;
  let http: HttpTestingController;

  const response = (role: 'ADMIN' | 'SELLER'): AuthRDto => ({
    accessToken: 'jeton',
    tokenType: 'Bearer',
    expiresIn: 900,
    user: buildUser(role),
  });

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    sut = TestBed.inject(AuthService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    http.verify();
    TestBed.inject(PendingLogout).forget();
  });

  it('should store the session in memory after a successful login', () => {
    sut.login({ email: 'a@b.mg', password: 'x' }).subscribe();

    http.expectOne('/api/v1/auth/login').flush(response('SELLER'));

    expect(TestBed.inject(AuthStore).currentUser()?.role).toBe('SELLER');
  });

  it('should send a single refresh request for simultaneous callers', () => {
    sut.refresh().subscribe();
    sut.refresh().subscribe();

    http.expectOne('/api/v1/auth/refresh').flush(response('ADMIN'));
  });

  it('should report no session when the refresh cookie is rejected', () => {
    let restored: boolean | undefined;
    sut.restoreSession().subscribe((value) => (restored = value));

    http
      .expectOne('/api/v1/auth/refresh')
      .flush({ title: 'UNAUTHENTICATED' }, { status: 401, statusText: 'Unauthorized' });

    expect(restored).toBe(false);
  });

  it('should renew the session after changing the password so the role permissions come back', () => {
    TestBed.inject(AuthStore).signIn('provisoire', {
      ...buildUser('ADMIN'),
      permissions: [],
      passwordChangeRequired: true,
    });
    const body = { currentPassword: 'provisoire-long', newPassword: 'nouveau-mot-de-passe' };

    sut.changePassword(body).subscribe();
    const change = http.expectOne('/api/v1/auth/password');
    expect(change.request.body).toEqual(body);
    change.flush(null, { status: 204, statusText: 'No Content' });
    http.expectOne('/api/v1/auth/refresh').flush(response('ADMIN'));

    const user = TestBed.inject(AuthStore).currentUser();
    expect(user?.passwordChangeRequired).toBe(false);
    expect(user?.permissions).toContain('users.read');
  });

  it('should clear the session on logout even if the server call fails', () => {
    TestBed.inject(AuthStore).signIn('jeton', buildUser('ADMIN'));
    sut.logout().subscribe();

    http.expectOne('/api/v1/auth/logout').error(new ProgressEvent('error'));

    expect(TestBed.inject(AuthStore).isAuthenticated()).toBe(false);
  });

  describe('logout without network (AUTH-06)', () => {
    const restore = () => {
      const result: { restored?: boolean } = {};
      sut.restoreSession().subscribe((value) => (result.restored = value));
      return result;
    };

    beforeEach(() => {
      TestBed.inject(AuthStore).signIn('jeton', buildUser('SELLER'));
      sut.logout().subscribe();
      http.expectOne('/api/v1/auth/logout').error(new ProgressEvent('error'));
    });

    it('should close the session instead of reopening it once the network is back', () => {
      const result = restore();

      http.expectNone('/api/v1/auth/refresh');
      http.expectOne('/api/v1/auth/logout').flush(null, { status: 204, statusText: 'No Content' });

      expect(result.restored).toBe(false);
      expect(TestBed.inject(PendingLogout).isSet()).toBe(false);
    });

    it('should stay signed out while the server does not answer', () => {
      const result = restore();
      http.expectOne('/api/v1/auth/logout').error(new ProgressEvent('error'));

      expect(result.restored).toBe(false);
      expect(TestBed.inject(PendingLogout).isSet()).toBe(true);
    });

    it('should close the previous session before the next person signs in', () => {
      restore();
      const closing = http.expectOne('/api/v1/auth/logout');
      sut.login({ email: 'a@b.mg', password: 'x' }).subscribe();
      http.expectNone('/api/v1/auth/login');

      closing.flush(null, { status: 204, statusText: 'No Content' });
      http.expectOne('/api/v1/auth/login').flush(response('ADMIN'));

      expect(TestBed.inject(AuthStore).currentUser()?.role).toBe('ADMIN');
    });

    it('should let the next person sign in and keep their own session', () => {
      sut.login({ email: 'a@b.mg', password: 'x' }).subscribe();
      http.expectOne('/api/v1/auth/login').flush(response('ADMIN'));
      sut.refresh().subscribe();
      http.expectOne('/api/v1/auth/refresh').flush(response('ADMIN'));

      expect(TestBed.inject(AuthStore).currentUser()?.role).toBe('ADMIN');
    });
  });

  it('should not wait for a silent server to leave the screen', () => {
    vi.useFakeTimers();
    TestBed.inject(AuthStore).signIn('jeton', buildUser('SELLER'));
    let isDone = false;
    sut.logout().subscribe({ complete: () => (isDone = true) });
    const request = http.expectOne('/api/v1/auth/logout');

    vi.advanceTimersByTime(5_000);
    vi.useRealTimers();

    expect(isDone).toBe(true);
    expect(request.cancelled).toBe(true);
    expect(TestBed.inject(AuthStore).isAuthenticated()).toBe(false);
    expect(TestBed.inject(PendingLogout).isSet()).toBe(true);
  });

  it('should forget the pending logout as soon as the server confirms it', () => {
    TestBed.inject(AuthStore).signIn('jeton', buildUser('SELLER'));
    sut.logout().subscribe();
    http.expectOne('/api/v1/auth/logout').flush(null, { status: 204, statusText: 'No Content' });

    expect(TestBed.inject(PendingLogout).isSet()).toBe(false);
  });
});
