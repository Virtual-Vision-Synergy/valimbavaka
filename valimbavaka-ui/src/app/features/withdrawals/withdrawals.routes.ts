import { Routes } from '@angular/router';

/** Décaissements (DEP-02) : saisie, liste et total d'une période. */
export const WITHDRAWALS_ROUTES: Routes = [
  {
    path: '',
    title: 'withdrawals.title',
    loadComponent: () =>
      import('./pages/withdrawals-page/withdrawals-page').then((m) => m.WithdrawalsPage),
  },
];
