import { Routes } from '@angular/router';

/**
 * Promotions : liste, fiche et création branchées sur l'API (PRO-01, PRO-04) ; la caisse les applique (PRO-02).
 */
export const PROMOTIONS_ROUTES: Routes = [
  {
    path: '',
    title: 'promotions.title',
    loadComponent: () =>
      import('./pages/promotion-list-page/promotion-list-page').then((m) => m.PromotionListPage),
  },
];
