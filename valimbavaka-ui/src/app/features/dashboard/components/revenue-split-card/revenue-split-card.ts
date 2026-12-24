import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { DashboardPeriodRDto } from '../../data-access/dashboard-period-models';

/** Parts affichées avec une décimale et la virgule française (« 43,8 »). */
const PERCENT = new Intl.NumberFormat('fr-FR', {
  minimumFractionDigits: 1,
  maximumFractionDigits: 1,
});

/** Nombre de couleurs de canal de la charte ; au-delà, elles se répètent. */
const CHANNEL_SLOTS = 4;

/**
 * Répartition du chiffre d'affaires de la période par gamme puis par canal (DSH-04, DSH-05) : chaque ligne montre sa
 * valeur et sa part relative. Sans chiffre d'affaires, un état vide remplace les barres.
 */
@Component({
  selector: 'vvs-revenue-split-card',
  imports: [TranslatePipe, AriaryPipe, ListState],
  templateUrl: './revenue-split-card.html',
  styleUrl: './revenue-split-card.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RevenueSplitCard {
  readonly data = input.required<DashboardPeriodRDto>();

  protected readonly ranges = computed(() =>
    this.data().byRange.map((range) => ({
      ...range,
      percent: PERCENT.format(range.sharePercent),
    })),
  );
  protected readonly channels = computed(() =>
    this.data().byChannel.map((channel, index) => ({
      ...channel,
      slot: index % CHANNEL_SLOTS,
      percent: PERCENT.format(channel.sharePercent),
    })),
  );
  /** Aucun chiffre d'affaires sur la période, ni par gamme ni par canal. */
  protected readonly empty = computed(
    () =>
      this.ranges().every((range) => range.revenue === 0) &&
      this.channels().every((channel) => channel.revenue === 0),
  );
}
