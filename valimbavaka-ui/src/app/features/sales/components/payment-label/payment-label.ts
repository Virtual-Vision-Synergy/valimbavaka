import { ChangeDetectionStrategy, Component, booleanAttribute, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { SalePaymentRDto } from '../../../../shared/models/commerce';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';

/** Règlement d'une vente (VTE-05) : « Espèces », ou « Espèces + MVola » ; `detailed` ajoute les montants partagés. */
@Component({
  selector: 'vvs-payment-label',
  imports: [TranslatePipe, AriaryPipe],
  template: `@for (part of payments(); track part.paymentMethod) {
    @if (!$first) {
      +
    }
    {{ 'sales.payment.' + part.paymentMethod | translate }}
    @if (detailed() && payments().length > 1) {
      {{ part.amount | ariary }}
    }
  }`,
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PaymentLabel {
  readonly payments = input.required<readonly SalePaymentRDto[]>();
  readonly detailed = input(false, { transform: booleanAttribute });
}
