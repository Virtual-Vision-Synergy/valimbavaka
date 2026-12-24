import { ChangeDetectionStrategy, Component, computed, input, model } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { PaymentMethod } from '../../../../shared/models/commerce';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { DayPaymentRDto, DayPaymentsRDto } from '../../data-access/sales-models';

/** Choix de la liste des ventes : un moyen de paiement, ou tous. */
export type PaymentChoice = PaymentMethod | 'ALL';

/**
 * Argent du jour par moyen de paiement (VTE-13) : ce qui a été encaissé, prestations du salon ajoutées et
 * remboursements retirés, comme à la clôture. Toucher un moyen ne garde que ses ventes dans la liste.
 */
@Component({
  selector: 'vvs-day-payments',
  imports: [TranslatePipe, AriaryPipe],
  templateUrl: './day-payments.html',
  styleUrl: './day-payments.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DayPayments {
  readonly totals = input.required<DayPaymentsRDto>();
  readonly value = model.required<PaymentChoice>();

  /** Le moyen choisi reste affiché, à zéro, quand un autre filtre ne lui laisse aucune vente. */
  protected readonly payments = computed<readonly DayPaymentRDto[]>(() => {
    const { payments } = this.totals();
    const chosen = this.value();
    if (chosen === 'ALL' || payments.some((payment) => payment.paymentMethod === chosen)) {
      return payments;
    }
    return [
      ...payments,
      { paymentMethod: chosen, salesCount: 0, sold: 0, refunded: 0, services: 0, net: 0 },
    ];
  });

  /** Inconnu tant que les espèces sont masquées : il les donnerait par soustraction. */
  protected readonly total = computed(() =>
    this.totals().cashHidden
      ? null
      : this.totals().payments.reduce((sum, payment) => sum + (payment.net ?? 0), 0),
  );

  protected toggle(method: PaymentMethod): void {
    this.value.set(this.value() === method ? 'ALL' : method);
  }
}
