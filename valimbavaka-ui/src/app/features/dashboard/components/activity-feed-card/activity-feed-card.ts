import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ArrowRight, IconNode, Scissors, ShoppingCart, Truck } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { Icon } from '../../../../shared/components/icon/icon';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { RelativeTimePipe } from '../../../../shared/pipes/relative-time-pipe';
import { DayFeedType, DayLiveRDto } from '../../../day/data-access/day-live-models';

const ICONS: Record<DayFeedType, IconNode> = {
  SALE: ShoppingCart,
  DELIVERY: Truck,
  SERVICE: Scissors,
};
const MINUTE_MS = 60_000;

/** Activité récente : dernières ventes, livraisons et prestations du jour, lues sur le suivi du jour (JR-03). */
@Component({
  selector: 'vvs-activity-feed-card',
  imports: [RouterLink, TranslatePipe, AriaryPipe, RelativeTimePipe, Icon, ListState],
  templateUrl: './activity-feed-card.html',
  styleUrl: './activity-feed-card.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ActivityFeedCard {
  protected readonly icons = { ArrowRight };
  /** Absent tant que la lecture charge. */
  readonly live = input<DayLiveRDto>();
  readonly failed = input(false);
  readonly limit = input<number>();
  readonly retry = output();

  /** Ancienneté comptée à l'heure du serveur, pas à celle du poste. */
  protected readonly items = computed(() => {
    const live = this.live();
    if (!live) {
      return [];
    }
    const now = Date.parse(live.generatedAt);
    return live.feed.slice(0, this.limit() ?? live.feed.length).map((item) => ({
      ...item,
      icon: ICONS[item.type],
      context: [item.label, item.actorName].filter((part) => !!part).join(' · '),
      minutesAgo: Math.max(0, Math.round((now - Date.parse(item.occurredAt)) / MINUTE_MS)),
    }));
  });
}
