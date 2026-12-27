import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import {
  Observable,
  catchError,
  defer,
  finalize,
  map,
  of,
  shareReplay,
  switchMap,
  tap,
  throwError,
  timeout,
} from 'rxjs';
import { AuthRDto, LoginWDto, PasswordChangeWDto } from './auth-models';
import { AuthStore } from './auth-store';
import { PendingLogout } from './pending-logout';

export const AUTH_URL_PREFIX = '/api/v1/auth';
/** Au-delà, l'écran se ferme sans attendre le serveur ; la déconnexion est refaite plus tard (AUTH-06). */
const LOGOUT_TIMEOUT_MS = 5_000;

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
  private readonly pendingLogout = inject(PendingLogout);
  private inflightRefresh: Observable<AuthRDto> | null = null;

  /** Attend la déconnexion encore en cours : sa réponse effacerait le cookie de la nouvelle session (AUTH-06). */
  login(credentials: LoginWDto): Observable<AuthRDto> {
    return defer(() => this.inflightRefresh ?? of(null)).pipe(
      catchError(() => of(null)),
      switchMap(() => this.loginRequest(credentials)),
    );
  }

  /**
   * Un seul refresh à la fois : les appels simultanés partagent la même requête (rotation du cookie). Une
   * déconnexion restée sans réponse passe d'abord : la session se ferme au lieu de se rouvrir (AUTH-06).
   */
  refresh(expectedUserId?: string): Observable<AuthRDto> {
    this.inflightRefresh ??= (
      this.pendingLogout.isSet() ? this.finishLogout() : this.refreshRequest(expectedUserId)
    ).pipe(
      finalize(() => (this.inflightRefresh = null)),
      shareReplay({ bufferSize: 1, refCount: false }),
    );
    return this.inflightRefresh;
  }

  /** Restaure la session depuis le cookie de refresh (rechargement de page) ; false si absente, expirée ou quittée. */
  restoreSession(): Observable<boolean> {
    if (this.authStore.isAuthenticated()) {
      return of(true);
    }
    if (this.pendingLogout.isSet()) {
      this.refresh().subscribe({ error: () => undefined });
      return of(false);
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

  /** Ferme toujours la session sur l'appareil ; sans réponse du serveur, l'appel est refait plus tard (AUTH-06). */
  logout(): Observable<void> {
    const userId = this.authStore.currentUser()?.id ?? null;
    return this.closeServerSession().pipe(
      catchError(() => of(undefined)),
      finalize(() => {
        if ((this.authStore.currentUser()?.id ?? null) === userId) {
          this.authStore.signOut();
        }
      }),
    );
  }

  private loginRequest(credentials: LoginWDto): Observable<AuthRDto> {
    return this.http.post<AuthRDto>(`${AUTH_URL_PREFIX}/login`, credentials).pipe(
      tap((response) => {
        this.pendingLogout.forget();
        this.authStore.signIn(response.accessToken, response.user);
      }),
    );
  }

  private closeServerSession(): Observable<void> {
    return defer(() => {
      this.pendingLogout.remember();
      return this.http.post<void>(`${AUTH_URL_PREFIX}/logout`, null).pipe(
        timeout(LOGOUT_TIMEOUT_MS),
        tap(() => this.pendingLogout.forget()),
      );
    });
  }

  private finishLogout(): Observable<never> {
    return this.closeServerSession().pipe(
      switchMap(() => throwError(() => new Error('La session a été fermée.'))),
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
    );
  }
}
