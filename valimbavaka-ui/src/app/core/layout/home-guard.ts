import { inject } from '@angular/core';
import { CanActivateFn, Router } from '@angular/router';
import { AuthStore } from '../auth/auth-store';
import { visibleSections } from './menu';

/** Profil terrain (livreur) : des livraisons sans les ventes ; son espace est la tournée mobile. */
export function isFieldProfile(authStore: AuthStore): boolean {
  return authStore.hasPermission('deliveries.read') && !authStore.hasPermission('sales.read');
}

/**
 * Suivi des livraisons (`/deliveries`) : écran de l'administrateur et de la vendeuse. Un livreur qui l'ouvre par son
 * adresse est renvoyé vers sa tournée ; les droits du serveur ne changent pas.
 */
export const fieldProfileGuard: CanActivateFn = () =>
  !isFieldProfile(inject(AuthStore)) || inject(Router).createUrlTree(['/round']);

/**
 * Accueil : un profil terrain (livraisons sans vente) ouvre sa tournée mobile ; les autres, le
 * premier module autorisé du menu (le tableau de bord pour les rôles actuels).
 */
export const homeGuard: CanActivateFn = () => {
  const authStore = inject(AuthStore);
  const router = inject(Router);
  if (isFieldProfile(authStore)) {
    return router.createUrlTree(['/round']);
  }
  const firstItem = visibleSections((permission) => authStore.hasPermission(permission))[0]
    ?.items[0];
  return router.createUrlTree([firstItem?.route ?? '/no-access']);
};
