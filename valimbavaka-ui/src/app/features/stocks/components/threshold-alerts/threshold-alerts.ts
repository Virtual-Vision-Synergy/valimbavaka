import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { StockAlertRDto } from '../../data-access/stock-models';
import { DecimalPipe } from '../../../../shared/pipes/decimal-pipe';
import { Pagination } from '../../../../shared/components/pagination/pagination';
import { pageSlice } from '../../../../shared/utils/page-slice';

/**
 * Articles sous leur seuil minimum (STK-04) : stock actuel, seuil, manque et quantité suggérée, tels que
 * calculés par le serveur, avec le fournisseur, son délai et la date de livraison prévue (FRS-04).
 * Toute la liste est reçue, elle s'affiche page par page (SYS-15).
 */
@Component({
  selector: 'vvs-threshold-alerts',
  imports: [DecimalPipe, DatePipe, TranslatePipe, Pagination],
  templateUrl: './threshold-alerts.html',
  styleUrl: './threshold-alerts.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ThresholdAlerts {
  readonly alerts = input.required<readonly StockAlertRDto[]>();
  protected readonly rows = pageSlice('stock-alerts', 10, this.alerts);
}
