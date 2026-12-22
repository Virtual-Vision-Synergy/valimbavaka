import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { NgOptimizedImage } from '@angular/common';
import { PaymentLabel } from '../payment-label/payment-label';
import { TranslatePipe } from '@ngx-translate/core';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { InvoiceView } from '../../data-access/sales-models';
import { DecimalPipe } from '../../../../shared/pipes/decimal-pipe';

/**
 * Facture au format papier (FAC-01) : toujours sur fond blanc, y compris en thème sombre,
 * pour que l'écran montre exactement ce qui sera imprimé ou envoyé.
 */
@Component({
  selector: 'vvs-invoice-document',
  imports: [PaymentLabel, DecimalPipe, NgOptimizedImage, TranslatePipe, AriaryPipe],
  templateUrl: './invoice-document.html',
  styleUrl: './invoice-document.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class InvoiceDocument {
  readonly invoice = input.required<InvoiceView>();
}
