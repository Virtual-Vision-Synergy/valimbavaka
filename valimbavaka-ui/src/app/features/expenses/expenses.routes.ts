import { Routes } from '@angular/router';

/** Dépenses internes (DEP-01) : saisie, liste et totaux d'une période. */
export const EXPENSES_ROUTES: Routes = [
  {
    path: '',
    title: 'expenses.title',
    loadComponent: () => import('./pages/expenses-page/expenses-page').then((m) => m.ExpensesPage),
  },
];
