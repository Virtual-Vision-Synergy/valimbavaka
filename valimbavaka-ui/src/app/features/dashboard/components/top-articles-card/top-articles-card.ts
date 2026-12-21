import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { AvatarInitials } from '../../../../shared/components/avatar-initials/avatar-initials';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { DashboardOverviewRDto } from '../../data-access/dashboard-models';

const QUANTITY = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 3 });

/** Classements du mois : meilleurs articles (CA net) et résultats des vendeuses, avec leur objectif s'il existe. */
@Component({
  selector: 'vvs-top-articles-card',
  imports: [TranslatePipe, AvatarInitials, ListState, AriaryPipe],
  templateUrl: './top-articles-card.html',
  styleUrl: './top-articles-card.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class TopArticlesCard {
  /** Absent tant que la lecture charge. */
  readonly overview = input<DashboardOverviewRDto>();
  readonly failed = input(false);
  readonly retry = output();

  protected readonly articles = computed(() => {
    const articles = this.overview()?.topArticles ?? [];
    const best = Math.max(...articles.map((article) => article.revenue), 1);
    return articles.map((article) => ({
      ...article,
      count: QUANTITY.format(article.quantity),
      share: Math.max(0, (article.revenue / best) * 100),
    }));
  });
  protected readonly sellers = computed(() =>
    (this.overview()?.sellers ?? []).map((seller) => {
      const progress = seller.target
        ? Math.max(0, Math.round((seller.revenue / seller.target) * 100))
        : null;
      return { ...seller, progress, fill: Math.min(100, progress ?? 0) };
    }),
  );
}
