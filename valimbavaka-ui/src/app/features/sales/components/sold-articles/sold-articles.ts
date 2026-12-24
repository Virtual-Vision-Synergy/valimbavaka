import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { DecimalPipe } from '../../../../shared/pipes/decimal-pipe';
import { SaleDaySummaryRDto } from '../../data-access/sales-models';

/**
 * Tout ce qui a été vendu dans la journée, article par article (VTE-07), et à part ce qui est revenu de ventes d'un
 * autre jour (VTE-12) ; chaque bloc se replie. Avec les dépenses internes du jour (DEP-01), il montre aussi ce qu'il
 * reste des ventes une fois les retours remboursés et les dépenses payées.
 */
@Component({
  selector: 'vvs-sold-articles',
  imports: [TranslatePipe, AriaryPipe, DecimalPipe],
  templateUrl: './sold-articles.html',
  styleUrl: './sold-articles.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SoldArticles {
  readonly summary = input.required<SaleDaySummaryRDto>();
  /** Dépenses du jour ; absentes si elles ne se comparent pas aux ventes affichées (canal ou vendeuse choisis). */
  readonly expenses = input<number>();

  /** Au centime près : une soustraction de décimaux ne doit pas laisser de reste. */
  protected readonly net = computed(
    () => Math.round((this.summary().netAmount - (this.expenses() ?? 0)) * 100) / 100,
  );

  /** Les retours n'apparaissent que les jours où il y en a. */
  protected readonly blocks = computed(() => {
    const day = this.summary();
    const sold = {
      key: 'sold',
      articles: day.articles,
      quantity: day.quantity,
      amount: day.amount,
    };
    const returned = {
      key: 'returned',
      articles: day.returnedArticles,
      quantity: day.returnedQuantity,
      amount: day.returnedAmount,
    };
    return returned.articles.length ? [sold, returned] : [sold];
  });
}
