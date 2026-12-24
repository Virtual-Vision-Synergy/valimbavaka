import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  afterNextRender,
  input,
  output,
  viewChild,
} from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import {
  DELIVERY_PAYMENTS,
  DeliveryPayment,
  DeliveryRDto,
} from '../../data-access/delivery-models';
import { openDialog } from '../../data-access/open-dialog';

/**
 * « Comment le client a-t-il payé ? » (LIV-09) : un seul geste marque la commande livrée. Le parent l'affiche avec
 * `@if` : la feuille s'ouvre à la création ; Échap ou « Retour » la ferme sans rien enregistrer.
 */
@Component({
  selector: 'vvs-delivery-payment-sheet',
  imports: [TranslatePipe, AriaryPipe],
  templateUrl: './delivery-payment-sheet.html',
  styleUrl: './delivery-payment-sheet.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DeliveryPaymentSheet {
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  readonly delivery = input.required<DeliveryRDto>();
  readonly chosen = output<DeliveryPayment>();
  readonly dismissed = output();

  protected readonly payments = DELIVERY_PAYMENTS;

  constructor() {
    afterNextRender(() => openDialog(this.dialog().nativeElement));
  }
}
