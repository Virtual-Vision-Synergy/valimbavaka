import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { StockAlertRDto } from '../../data-access/stock-models';
import { DecimalPipe } from '../../../../shared/pipes/decimal-pipe';

/**
 * Articles sous leur seuil minimum (STK-04) : stock actuel, seuil, manque et quantité suggérée, tels que
 * calculés par le serveur, avec le fournisseur, son délai et la date de livraison prévue (FRS-04).
 * `total` peut dépasser le nombre de lignes reçues (une page de 100).
 */
@Component({
  selector: 'vvs-threshold-alerts',
  imports: [DecimalPipe, DatePipe, TranslatePipe],
  templateUrl: './threshold-alerts.html',
  styleUrl: './threshold-alerts.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ThresholdAlerts {
  readonly alerts = input.required<readonly StockAlertRDto[]>();
  readonly total = input.required<number>();
}
