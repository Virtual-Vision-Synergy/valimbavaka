import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, catchError, finalize, map, of, shareReplay, switchMap, tap } from 'rxjs';
import { AuthRDto, LoginWDto, PasswordChangeWDto } from './auth-models';
import { AuthStore } from './auth-store';

export const AUTH_URL_PREFIX = '/api/v1/auth';

/** Routes qui lisent le cookie de session ou les identifiants, jamais le jeton d'accès. */
const SESSION_URLS: readonly string[] = ['login', 'refresh', 'logout'].map(
  (route) => `${AUTH_URL_PREFIX}/${route}`,
);

export function isSessionUrl(url: string): boolean {
  return SESSION_URLS.includes(url);
}

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly authStore = inject(AuthStore);
  private inflightRefresh: Observable<AuthRDto> | null = null;

  login(credentials: LoginWDto): Observable<AuthRDto> {
    return this.http
      .post<AuthRDto>(`${AUTH_URL_PREFIX}/login`, credentials)
      .pipe(tap((response) => this.authStore.signIn(response.accessToken, response.user)));
  }

  /** Un seul refresh à la fois : les appels simultanés partagent la même requête (rotation du cookie). */
  refresh(expectedUserId?: string): Observable<AuthRDto> {
    this.inflightRefresh ??= this.refreshRequest(expectedUserId);
    return this.inflightRefresh;
  }

  /** Restaure la session depuis le cookie de refresh (rechargement de page) ; false si absente ou expirée. */
  restoreSession(): Observable<boolean> {
    if (this.authStore.isAuthenticated()) {
      return of(true);
    }
    return this.refresh().pipe(
      map(() => true),
      catchError(() => of(false)),
    );
  }

  /**
   * Change le mot de passe du compte connecté, puis renouvelle la session : le nouveau jeton porte de nouveau les
   * permissions du rôle (le serveur n'en accorde aucune tant que le mot de passe provisoire n'est pas changé).
   */
  changePassword(body: PasswordChangeWDto): Observable<AuthRDto> {
    const userId = this.authStore.currentUser()?.id;
    return this.http
      .post<void>(`${AUTH_URL_PREFIX}/password`, body)
      .pipe(switchMap(() => this.refresh(userId)));
  }

  logout(): Observable<void> {
    const userId = this.authStore.currentUser()?.id ?? null;
    return this.http.post<void>(`${AUTH_URL_PREFIX}/logout`, null).pipe(
      catchError(() => of(undefined)),
      finalize(() => {
        if ((this.authStore.currentUser()?.id ?? null) === userId) {
          this.authStore.signOut();
        }
      }),
    );
  }

  private refreshRequest(expectedUserId?: string): Observable<AuthRDto> {
    const sessionRevision = this.authStore.sessionRevision();
    return this.http.post<AuthRDto>(`${AUTH_URL_PREFIX}/refresh`, null).pipe(
      tap((response) => {
        const sameSession = this.authStore.sessionRevision() === sessionRevision;
        const sameUser =
          expectedUserId === undefined ||
          (this.authStore.currentUser()?.id === expectedUserId &&
            response.user.id === expectedUserId);
        if (!sameSession || !sameUser) {
          throw new Error('La session a changé pendant son renouvellement.');
        }
        this.authStore.signIn(response.accessToken, response.user);
      }),
      finalize(() => (this.inflightRefresh = null)),
      shareReplay({ bufferSize: 1, refCount: false }),
    );
  }
}
