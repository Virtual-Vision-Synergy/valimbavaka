import { inject } from '@angular/core';
import { CanActivateFn, Router, UrlTree } from '@angular/router';
import { map } from 'rxjs';
import { AuthService } from './auth-service';
import { AuthStore } from './auth-store';

/**
 * Bloque l'accès direct par URL à un module hors des permissions du rôle (UX seulement :
 * le backend refuse de toute façon avec 403, §10.4). Renvoie vers l'accueil du rôle.
 *
 * Les guards d'une même route s'exécutent en parallèle : au rechargement de la page, les permissions ne sont connues
 * qu'une fois la session restaurée. Le guard l'attend donc lui-même ; l'appel de refresh est partagé avec `authGuard`
 * (`AuthService.refresh`).
 */
export function permissionGuard(permission: string): CanActivateFn {
  return () => {
    const authStore = inject(AuthStore);
    const router = inject(Router);
    const decide = (): boolean | UrlTree =>
      authStore.hasPermission(permission) || router.createUrlTree(['/']);
    if (authStore.isAuthenticated()) {
      return decide();
    }
    return inject(AuthService)
      .restoreSession()
      .pipe(map((restored) => (restored ? decide() : router.createUrlTree(['/login']))));
  };
}
