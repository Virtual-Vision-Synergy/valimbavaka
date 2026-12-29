import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { AvatarInitials } from '../../../../shared/components/avatar-initials/avatar-initials';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { DashboardPeriodRDto } from '../../data-access/dashboard-period-models';

const QUANTITY = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 3 });

/** Classements de la période : meilleurs articles (CA net), résultats des vendeuses et leur objectif s'il est donné. */
@Component({
  selector: 'vvs-top-articles-card',
  imports: [TranslatePipe, AvatarInitials, ListState, AriaryPipe],
  templateUrl: './top-articles-card.html',
  styleUrl: './top-articles-card.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class TopArticlesCard {
  readonly data = input.required<DashboardPeriodRDto>();

  protected readonly articles = computed(() => {
    const articles = this.data().topArticles;
    const best = Math.max(...articles.map((article) => article.revenue), 1);
    return articles.map((article) => ({
      ...article,
      count: QUANTITY.format(article.quantity),
      share: Math.max(0, (article.revenue / best) * 100),
    }));
  });
  protected readonly sellers = computed(() =>
    this.data().sellers.map((seller) => {
      const progress = seller.target
        ? Math.max(0, Math.round(((seller.achieved ?? 0) / seller.target) * 100))
        : null;
      return { ...seller, progress, fill: Math.min(100, progress ?? 0) };
    }),
  );
}
