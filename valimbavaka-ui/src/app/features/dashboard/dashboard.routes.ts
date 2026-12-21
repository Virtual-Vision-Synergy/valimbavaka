import { Routes } from '@angular/router';

/** Tableau de bord : cockpit de l'administrateur, raccourcis et suivi de la vendeuse. */
export const DASHBOARD_ROUTES: Routes = [
  {
    path: '',
    title: 'dashboard.title',
    loadComponent: () =>
      import('./pages/dashboard-page/dashboard-page').then((m) => m.DashboardPage),
  },
];
