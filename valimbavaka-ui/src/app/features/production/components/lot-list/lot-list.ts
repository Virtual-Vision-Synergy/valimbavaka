import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  input,
  linkedSignal,
  signal,
} from '@angular/core';
import { rxResource, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { AuthStore } from '../../../../core/auth/auth-store';
import { errorMessage } from '../../../../core/http/problem-detail';
import { ConfirmDialog } from '../../../../shared/components/confirm-dialog/confirm-dialog';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { Pagination } from '../../../../shared/components/pagination/pagination';
import { StatusBadge } from '../../../../shared/components/status-badge/status-badge';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { DecimalPipe } from '../../../../shared/pipes/decimal-pipe';
import { ShortDatePipe } from '../../../../shared/pipes/short-date-pipe';
import { loadedValue } from '../../../../shared/utils/loaded-value';
import { rememberedPageSize } from '../../../../shared/utils/page-size';
import { LotCostOffer, offeredCost } from '../lot-cost-offer/lot-cost-offer';
import { LOT_STATUS_TONES } from '../../data-access/lot-tones';
import { toLotStatus } from '../../data-access/production-mapping';
import {
  LotCostRDto,
  LotRDto,
  LotStatus,
  OperatorOption,
  ProducibleArticleRDto,
  ProductionBatchRDto,
} from '../../data-access/production-models';
import { ProductionService } from '../../data-access/production-service';

/** Lots de production, le plus récent d'abord, page par page (SYS-15) ; leur statut avance d'ici (PRD-03). */
@Component({
  selector: 'vvs-lot-list',
  imports: [
    ConfirmDialog,
    DecimalPipe,
    RouterLink,
    TranslatePipe,
    ShortDatePipe,
    ListState,
    LotCostOffer,
    Pagination,
    StatusBadge,
  ],
  templateUrl: './lot-list.html',
  styleUrl: './lot-list.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class LotList {
  private readonly productionService = inject(ProductionService);
  private readonly toast = inject(ToastService);
  private readonly authStore = inject(AuthStore);
  private readonly destroyRef = inject(DestroyRef);

  /** Produits et personnes de l'écran : un lot du serveur ne porte que leurs identifiants. */
  readonly products = input.required<readonly ProducibleArticleRDto[]>();
  readonly operators = input.required<readonly OperatorOption[]>();

  protected readonly lotTones = LOT_STATUS_TONES;
  protected readonly page = signal(1);
  protected readonly pageSize = rememberedPageSize('production-lots', 10);
  protected readonly lots = rxResource({
    params: () => ({
      query: { page: this.page(), size: this.pageSize() },
      products: this.products(),
      operators: this.operators(),
    }),
    stream: ({ params }) =>
      this.productionService.lots(params.query, params.products, params.operators),
  });
  protected readonly loadedLots = computed(() => loadedValue(this.lots));
  /** Statuts changés depuis l'écran (PRD-03), sans recharger la liste ; une page relue porte déjà les siens. */
  private readonly statuses = linkedSignal<unknown, Readonly<Record<string, LotStatus>>>({
    source: this.loadedLots,
    computation: () => ({}),
  });
  /** Lot dont le changement de statut est en cours d'envoi : ses boutons sont désactivés. */
  protected readonly changing = signal<string | null>(null);
  /** Lot dont la fin attend une confirmation : le stock bouge et le coût se fige, sans retour possible. */
  protected readonly finishing = signal<LotRDto | null>(null);
  /** Lot terminé dont le coût n'est pas celui de la fiche du produit. */
  protected readonly offered = signal<LotCostRDto | null>(null);
  protected readonly rows = computed(() => {
    const statuses = this.statuses();
    return (this.loadedLots()?.items ?? []).map((lot) => {
      const status = statuses[lot.id];
      return status ? { ...lot, status } : lot;
    });
  });
  /** Valider mouvemente le stock (PRD-02) : réservé à `production.complete` ; le serveur décide. */
  protected readonly canComplete = computed(() =>
    this.authStore.hasPermission('production.complete'),
  );
  /** Démarrer un lot planifié (PRD-03) : `production.update` ; le serveur décide. */
  protected readonly canStart = computed(() => this.authStore.hasPermission('production.update'));

  /** Un lot vient d'être créé : il est en tête de la première page. */
  showNewest(): void {
    if (this.page() === 1) {
      this.lots.reload();
    } else {
      this.page.set(1);
    }
  }

  /** Lot terminé à l'instant : son coût est proposé pour la fiche s'il est différent (PRD-06). */
  offerCost(lotId: string): void {
    this.offered.set(null);
    if (!this.authStore.hasPermission('articles.update')) {
      return;
    }
    this.productionService
      .cost(lotId)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (lot) => this.offered.set(offeredCost(lot) === null ? null : lot),
        // Le lot est bien terminé : la proposition reste visible sur sa page.
        error: () => this.offered.set(null),
      });
  }

  protected finish(lot: LotRDto): void {
    this.finishing.set(null);
    this.advance(lot, 'finish');
  }

  /** Fait avancer le statut d'un lot (PRD-03) : planifié → en cours, ou → terminé (stock mouvementé, PRD-02). */
  protected advance(lot: LotRDto, step: 'start' | 'finish'): void {
    const request =
      step === 'start'
        ? this.productionService.startLot(lot.id)
        : this.productionService.completeLot(lot.id);
    this.changing.set(lot.id);
    request
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.changing.set(null)),
      )
      .subscribe({
        next: ({ body }) => this.onAdvanced(lot, body),
        error: (error: unknown) =>
          this.toast.show(
            'production.statusError',
            { number: lot.number, message: errorMessage(error) },
            'danger',
          ),
      });
  }

  /** Sans réponse, la saisie attend le réseau : le statut affiché ne change qu'avec la réponse du serveur. */
  private onAdvanced(lot: LotRDto, batch: ProductionBatchRDto | undefined): void {
    if (!batch) {
      this.toast.show('common.queuedSaved', {}, 'info');
      return;
    }
    const status = toLotStatus(batch.status);
    this.statuses.update((all) => ({ ...all, [lot.id]: status }));
    this.toast.show(
      status === 'VALIDATED' ? 'production.validatedToast' : 'production.startedToast',
      { number: lot.number },
      'success',
    );
    if (status === 'VALIDATED') {
      this.offerCost(lot.id);
    }
  }
}
