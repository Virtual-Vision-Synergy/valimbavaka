import { Routes } from '@angular/router';
import { permissionGuard } from '../../core/auth/permission-guard';

/**
 * Journée de vente : ouverture (répartition du matin, JR-01, `days.open`), suivi en direct (JR-03, `reports.read`),
 * clôture (JR-04 à JR-06, `days.close`) et écarts à vérifier (JR-09, `days.review-gaps`). Les permissions sont posées
 * page par page.
 */
export const DAY_ROUTES: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'open' },
  {
    path: 'open',
    title: 'menu.item.dayOpen',
    canActivate: [permissionGuard('days.open')],
    loadComponent: () => import('./pages/day-open-page/day-open-page').then((m) => m.DayOpenPage),
  },
  {
    path: 'live',
    title: 'menu.item.dayLive',
    canActivate: [permissionGuard('reports.read')],
    loadComponent: () => import('./pages/day-live-page/day-live-page').then((m) => m.DayLivePage),
  },
  {
    path: 'close',
    title: 'menu.item.dayClose',
    canActivate: [permissionGuard('days.close')],
    loadComponent: () =>
      import('./pages/day-close-page/day-close-page').then((m) => m.DayClosePage),
  },
  {
    path: 'gaps',
    title: 'menu.item.dayGaps',
    canActivate: [permissionGuard('days.review-gaps')],
    loadComponent: () =>
      import('./pages/closing-gaps-page/closing-gaps-page').then((m) => m.ClosingGapsPage),
  },
];
