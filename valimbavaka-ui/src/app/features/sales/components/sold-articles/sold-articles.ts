import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { DecimalPipe } from '../../../../shared/pipes/decimal-pipe';
import { isPhone } from '../../../../shared/utils/is-phone';
import { SaleDaySummaryRDto } from '../../data-access/sales-models';

/**
 * Tout ce qui a été vendu dans la journée, article par article (VTE-07), et à part ce qui est revenu de ventes d'un
 * autre jour (VTE-12) ; chaque bloc se replie. Sur un téléphone il part replié : la liste des ventes suit aussitôt.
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
  /** Le total donnerait les espèces par soustraction tant que la caisse se compte à l'aveugle (JR-09). */
  readonly amountHidden = input(false);

  protected readonly roomy = !isPhone();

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
