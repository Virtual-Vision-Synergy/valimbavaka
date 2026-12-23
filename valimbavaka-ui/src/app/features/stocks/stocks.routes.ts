import { Routes } from '@angular/router';
import { permissionGuard } from '../../core/auth/permission-guard';

/**
 * Stocks par emplacement (STK-01), bons de réapprovisionnement (STK-05) et état du stock en PDF ou Excel.
 * Réception d'une livraison fournisseur avec `stocks.receive` : administrateur et vendeuse (STK-06).
 */
export const STOCKS_ROUTES: Routes = [
  {
    path: '',
    title: 'stocks.title',
    loadComponent: () => import('./pages/stock-page/stock-page').then((m) => m.StockPage),
  },
  {
    path: 'receipt',
    title: 'stocks.receipt.title',
    canActivate: [permissionGuard('stocks.receive')],
    loadComponent: () =>
      import('./pages/supplier-receipt-page/supplier-receipt-page').then(
        (m) => m.SupplierReceiptPage,
      ),
  },
];
