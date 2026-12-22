import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { COUNTER_PAYMENTS, PaymentMethod } from '../../../../shared/models/commerce';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { PosCart } from '../../data-access/pos-cart';

/** Montant maximal saisissable pour une part (garde-fou contre une frappe en rafale). */
const MAX_PART = 99_999_999;

/**
 * Paiement en plusieurs modes (VTE-05) : la vendeuse saisit les parts payées autrement, le mode choisi au-dessus
 * prend toujours le reste, donc la vente est payée en entier.
 */
@Component({
  selector: 'vvs-pos-split',
  imports: [TranslatePipe, AriaryPipe],
  templateUrl: './pos-split.html',
  styleUrl: './pos-split.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PosSplit {
  protected readonly cart = inject(PosCart);
  protected readonly others = computed(() =>
    COUNTER_PAYMENTS.filter((method) => method !== this.cart.payment()),
  );

  protected open(): void {
    this.cart.split.set({});
  }

  protected close(): void {
    this.cart.split.set(null);
  }

  /** Seuls les chiffres comptent (« 30 000 » → 30000). */
  protected type(method: PaymentMethod, value: string): void {
    const digits = value.replace(/\D/g, '');
    this.cart.setPart(method, Math.min(MAX_PART, Number(digits || '0')));
  }
}
