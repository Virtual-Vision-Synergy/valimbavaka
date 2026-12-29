import { ChangeDetectionStrategy, Component, computed, input, model, output } from '@angular/core';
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

/** Dépenses en cours de lecture, ou dont la lecture a échoué. */
export type ExpensesUnread = 'LOADING' | 'FAILED';

/** Les deux moyens de tous les jours : toujours affichés, même à zéro. */
const EVERYDAY: readonly PaymentMethod[] = ['CASH', 'MVOLA'];

/**
 * Argent du jour par moyen de paiement (VTE-13) : ce qui a été encaissé, prestations du salon ajoutées et
 * remboursements retirés, comme à la clôture. Toucher un moyen ne garde que ses ventes dans la liste. Le total encaissé
 * vient en premier ; les espèces se lisent avant et après les dépenses payées en espèces (VTE-15). Le net du jour ferme
 * la rangée : ce qu'il reste des ventes une fois les retours remboursés et les dépenses internes (DEP-01) payées.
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
  /** Part de ces dépenses payée en espèces : la seule qui sort de la caisse. */
  readonly cashExpenses = input<number>();

  /** Dépenses qui devraient être retirées mais manquent : un net sans elles serait trop haut (VTE-17). */
  readonly expensesUnread = input<ExpensesUnread>();
  readonly expensesRetry = output();

  /** Sans les dépenses du jour (canal ou vendeuse choisis), ce n'est que le net des ventes affichées. */
  protected readonly netKey = computed(() =>
    this.expenses() === undefined && !this.expensesUnread()
      ? 'sales.dayPayments.salesNet'
      : 'sales.dayPayments.net',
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

  protected readonly total = computed(() =>
    this.totals().payments.reduce((sum, payment) => sum + payment.net, 0),
  );

  /** Avec un canal ou une vendeuse choisis, le serveur ne compte pas les prestations dans ce total. */
  protected readonly allNoteKey = computed(() =>
    this.totals().payments.some((payment) => payment.services)
      ? 'sales.dayPayments.allNoteServices'
      : 'sales.dayPayments.allNote',
  );

  /** « Espèces » seul prêterait à confusion à côté des espèces après dépenses. */
  protected nameKey(method: PaymentMethod): string {
    return method === 'CASH' && this.cashExpenses() !== undefined
      ? 'sales.dayPayments.cashBefore'
      : `sales.payment.${method}`;
  }

  /** Au centime près : une soustraction de décimaux ne doit pas laisser de reste. */
  protected minus(amount: number, spent = 0): number {
    return Math.round((amount - spent) * 100) / 100;
  }

  protected toggle(method: PaymentMethod): void {
    this.value.set(this.value() === method ? 'ALL' : method);
  }
}

function nothing(paymentMethod: PaymentMethod): DayPaymentRDto {
  return { paymentMethod, salesCount: 0, sold: 0, refunded: 0, services: 0, net: 0 };
}
