import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  linkedSignal,
  signal,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { Plus } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthStore } from '../../../../core/auth/auth-store';
import { DateInput } from '../../../../shared/components/date-input/date-input';
import { ChipOption, FilterChips } from '../../../../shared/components/filter-chips/filter-chips';
import { Icon } from '../../../../shared/components/icon/icon';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { SidePanel, isPanelDocked } from '../../../../shared/components/side-panel/side-panel';
import { PageHeader } from '../../../../shared/components/page-header/page-header';
import { formatAriary } from '../../../../shared/pipes/ariary-pipe';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { DeliveryCancelDialog } from '../../components/delivery-cancel-dialog/delivery-cancel-dialog';
import { DeliveryCard } from '../../components/delivery-card/delivery-card';
import { DeliveryDetail } from '../../components/delivery-detail/delivery-detail';
import { DeliveryEditDialog } from '../../components/delivery-edit-dialog/delivery-edit-dialog';
import { businessToday } from '../../data-access/delivery-mapping';
import {
  DELIVERY_STATUSES,
  DELIVERY_STATUS_FILTERS,
  DeliveryBoardRDto,
  DeliveryOrderRDto,
  DeliveryOrderStatus,
  DeliveryStatusFilter,
} from '../../data-access/delivery-models';
import { DeliveryService } from '../../data-access/delivery-service';
import { loadedValue } from '../../../../shared/utils/loaded-value';

/**
 * Suivi des livraisons (LIV-01, LIV-06) : colonnes par statut pour un jour (aujourd'hui par défaut, un jour passé
 * donne son historique), filtres par tournée et par statut, détail avec l'historique de la commande. Tout vient de
 * l'API ; la vendeuse et l'administrateur créent une commande avec « Nouvelle commande » (LIV-01), l'administrateur
 * modifie ou annule une commande à préparer (LIV-09). Le tableau du jour garde les commandes en retard.
 */
@Component({
  selector: 'vvs-deliveries-page',
  imports: [
    RouterLink,
    TranslatePipe,
    Icon,
    PageHeader,
    ListState,
    FilterChips,
    DeliveryCard,
    DeliveryDetail,
    DeliveryEditDialog,
    DeliveryCancelDialog,
    SidePanel,
    DateInput,
  ],
  templateUrl: './deliveries-page.html',
  styleUrl: './deliveries-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DeliveriesPage {
  private readonly deliveryService = inject(DeliveryService);

  private readonly toast = inject(ToastService);

  private readonly docked = isPanelDocked();

  protected readonly icons = { Plus };
  protected readonly canCreate = inject(AuthStore).hasPermission('deliveries.create');
  /** Jour affiché (`yyyy-MM-dd`, Antananarivo). */
  protected readonly day = signal(businessToday());
  protected readonly board = rxResource({
    params: () => this.day(),
    stream: ({ params }) => this.deliveryService.board(params),
  });
  protected readonly loadedBoard = computed(() => loadedValue(this.board));
  protected readonly round = signal('ALL');
  protected readonly status = signal<DeliveryStatusFilter>('ALL');

  protected readonly roundOptions = computed<readonly ChipOption<string>[]>(() => [
    { value: 'ALL', labelKey: 'deliveries.allRounds' },
    ...(this.loadedBoard()?.rounds ?? []).map((round) => ({
      value: round.id,
      label: round.name === round.driverName ? round.name : `${round.name} · ${round.driverName}`,
    })),
  ]);
  /** Commandes de la tournée choisie, annulées comprises. */
  private readonly ofRound = computed(() => {
    const round = this.round();
    const all = this.loadedBoard()?.deliveries ?? [];
    return round === 'ALL' ? all : all.filter((delivery) => delivery.roundId === round);
  });
  protected readonly statusOptions = computed<readonly ChipOption<DeliveryStatusFilter>[]>(() =>
    DELIVERY_STATUS_FILTERS.map((status) => ({
      value: status,
      labelKey: status === 'ALL' ? 'deliveries.allStatuses' : `deliveries.status.${status}`,
      count:
        status === 'ALL'
          ? this.ofRound().filter((delivery) => delivery.status !== 'CANCELLED').length
          : this.ofRound().filter((delivery) => delivery.status === status).length,
    })),
  );
  /** Colonnes affichées : les quatre du tableau (sans les annulées), ou la seule du statut choisi. */
  protected readonly columns = computed(() => {
    const status = this.status();
    const statuses: readonly DeliveryOrderStatus[] =
      status === 'ALL' ? DELIVERY_STATUSES : [status];
    return statuses.map((column) => ({
      status: column,
      items: this.ofRound().filter((delivery) => delivery.status === column),
    }));
  });
  protected readonly summary = computed(() => {
    const all = (this.loadedBoard()?.deliveries ?? []).filter(
      (delivery) => delivery.status !== 'CANCELLED',
    );
    const collected = all
      .filter((delivery) => delivery.status === 'DELIVERED')
      .reduce((sum, delivery) => sum + delivery.amount, 0);
    return {
      count: all.length,
      rounds: this.loadedBoard()?.rounds.length ?? 0,
      collected: formatAriary(collected),
      total: formatAriary(all.reduce((sum, delivery) => sum + delivery.amount, 0)),
    };
  });
  /** Le tableau relu garde la commande ouverte ; un autre jour ouvre le premier échec (écran large). */
  protected readonly selectedId = linkedSignal<DeliveryBoardRDto | null | undefined, string | null>(
    {
      source: () => this.loadedBoard(),
      computation: (board, previous) => {
        const deliveries = board?.deliveries ?? [];
        const kept = deliveries.find((delivery) => delivery.id === previous?.value);
        const failed = this.docked && deliveries.find((delivery) => delivery.status === 'FAILED');
        return (kept ?? (failed || undefined))?.id ?? null;
      },
    },
  );
  protected readonly selected = computed(() =>
    this.loadedBoard()?.deliveries.find((delivery) => delivery.id === this.selectedId()),
  );

  /** Boîte ouverte sur la commande sélectionnée. */
  protected readonly dialog = signal<'edit' | 'cancel' | null>(null);

  protected onEdited(order: DeliveryOrderRDto): void {
    this.dialog.set(null);
    this.toast.show('deliveries.edit.done', { number: order.number, stop: order.stopNumber });
    this.board.reload();
  }

  protected onCancelled(order: DeliveryOrderRDto): void {
    this.dialog.set(null);
    this.toast.show('deliveries.cancel.done', { number: order.number });
    this.board.reload();
  }

  /** Un champ date vidé garde le jour affiché. */
  protected pickDay(value: string): void {
    if (value) {
      this.day.set(value);
    }
  }
}
