import { Routes } from '@angular/router';
import { permissionGuard } from '../../core/auth/permission-guard';

/**
 * Transferts de stock : historique et bons (`transfers.read`), transfert manuel (`transfers.create`)
 * que la vendeuse saisit sans accès à l'historique, et retour de stock (`transfers.return`, TRF-03), administrateur.
 */
export const TRANSFERS_ROUTES: Routes = [
  {
    path: '',
    title: 'transfers.title',
    canActivate: [permissionGuard('transfers.read')],
    loadComponent: () =>
      import('./pages/transfer-list-page/transfer-list-page').then((m) => m.TransferListPage),
  },
  {
    path: 'new',
    title: 'transfers.create.title',
    canActivate: [permissionGuard('transfers.create')],
    data: { kind: 'MANUAL' },
    loadComponent: () =>
      import('./pages/transfer-form-page/transfer-form-page').then((m) => m.TransferFormPage),
  },
  {
    path: 'return',
    title: 'transfers.return.title',
    canActivate: [permissionGuard('transfers.return')],
    loadComponent: () =>
      import('./pages/transfer-form-page/transfer-form-page').then((m) => m.TransferFormPage),
  },
];
