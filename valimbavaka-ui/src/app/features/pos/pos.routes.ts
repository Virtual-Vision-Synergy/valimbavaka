import { Routes } from '@angular/router';

/** Poste de caisse (VTE-02 à VTE-06), branché sur l'API des ventes ; tickets en attente gardés sur le poste. */
export const POS_ROUTES: Routes = [
  {
    path: '',
    title: 'pos.title',
    loadComponent: () => import('./pages/pos-page/pos-page').then((m) => m.PosPage),
  },
];
