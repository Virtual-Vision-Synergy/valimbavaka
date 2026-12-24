import { ChangeDetectionStrategy, Component, booleanAttribute, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { SalePaymentRDto } from '../../../../shared/models/commerce';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';

/**
 * Règlement d'une vente (VTE-05) : « Espèces », ou « Espèces + MVola ». `detailed` ajoute le montant de chaque moyen
 * (VTE-13), `stacked` met un moyen par ligne au lieu du « + ».
 */
@Component({
  selector: 'vvs-payment-label',
  imports: [TranslatePipe, AriaryPipe],
  template: `@for (part of payments(); track part.paymentMethod) {
    @if (!$first && !stacked()) {
      +
    }
    <span class="part">
      {{ 'sales.payment.' + part.paymentMethod | translate }}
      @if (detailed()) {
        <span class="num paid">{{ part.amount | ariary }}</span>
      }
    </span>
  }`,
  styles: `
    .paid {
      font-weight: 600;
      white-space: nowrap;
    }
    :host(.stacked) .part {
      display: flex;
      flex-wrap: var(--payment-wrap, wrap);
      justify-content: var(--payment-align, space-between);
      column-gap: var(--space-2);
    }
  `,
  host: { '[class.stacked]': 'stacked()' },
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PaymentLabel {
  readonly payments = input.required<readonly SalePaymentRDto[]>();
  readonly detailed = input(false, { transform: booleanAttribute });
  readonly stacked = input(false, { transform: booleanAttribute });
}
