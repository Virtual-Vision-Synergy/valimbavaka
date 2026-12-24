import { ChangeDetectionStrategy, Component, computed, input, model } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { PaymentMethod } from '../../../../shared/models/commerce';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import {
  DayPaymentRDto,
  DayPaymentsRDto,
  SaleDaySummaryRDto,
} from '../../data-access/sales-models';

/** Choix de la liste des ventes : un moyen de paiement, ou tous. */
export type PaymentChoice = PaymentMethod | 'ALL';

/** Les deux moyens de tous les jours : toujours affichés, même à zéro. */
const EVERYDAY: readonly PaymentMethod[] = ['CASH', 'MVOLA'];

/**
 * Argent du jour par moyen de paiement (VTE-13) : ce qui a été encaissé, prestations du salon ajoutées et
 * remboursements retirés, comme à la clôture. Toucher un moyen ne garde que ses ventes dans la liste. Le net du jour
 * se lit à côté : ce qu'il reste des ventes une fois les retours remboursés et les dépenses internes (DEP-01) payées.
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
  readonly summary = input<SaleDaySummaryRDto>();
  /** Dépenses du jour ; absentes si elles ne se comparent pas aux ventes affichées (canal ou vendeuse choisis). */
  readonly expenses = input<number>();

  /** Au centime près : une soustraction de décimaux ne doit pas laisser de reste. */
  protected readonly net = computed(
    () => Math.round(((this.summary()?.netAmount ?? 0) - (this.expenses() ?? 0)) * 100) / 100,
  );

  /** Espèces et MVola d'abord ; le moyen choisi reste affiché, à zéro, quand un autre filtre ne lui laisse rien. */
  protected readonly payments = computed<readonly DayPaymentRDto[]>(() => {
    const { payments } = this.totals();
    const chosen = this.value();
    const wanted = new Set<PaymentMethod>([
      ...EVERYDAY,
      ...payments.map((payment) => payment.paymentMethod),
      ...(chosen === 'ALL' ? [] : [chosen]),
    ]);
    return [...wanted].map(
      (method) => payments.find((payment) => payment.paymentMethod === method) ?? nothing(method),
    );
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

function nothing(paymentMethod: PaymentMethod): DayPaymentRDto {
  return { paymentMethod, salesCount: 0, sold: 0, refunded: 0, services: 0, net: 0 };
}
