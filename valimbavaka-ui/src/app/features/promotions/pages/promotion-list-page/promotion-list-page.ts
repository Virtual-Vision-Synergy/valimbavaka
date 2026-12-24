import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  linkedSignal,
  signal,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { AuthStore } from '../../../../core/auth/auth-store';
import { ApiError, errorMessage } from '../../../../core/http/problem-detail';
import { ChipOption, FilterChips } from '../../../../shared/components/filter-chips/filter-chips';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { PageHeader } from '../../../../shared/components/page-header/page-header';
import { Pagination } from '../../../../shared/components/pagination/pagination';
import { SidePanel, isPanelDocked } from '../../../../shared/components/side-panel/side-panel';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { PromotionCard } from '../../components/promotion-card/promotion-card';
import { PromotionDetail } from '../../components/promotion-detail/promotion-detail';
import { PromotionForm } from '../../components/promotion-form/promotion-form';
import {
  PROMOTION_STATUSES,
  PromotionDraft,
  PromotionStatus,
} from '../../data-access/promotion-models';
import { toCardView } from '../../data-access/promotion-request';
import { PromotionService } from '../../data-access/promotion-service';
import { loadedValue } from '../../../../shared/utils/loaded-value';
import { CARD_PAGE_SIZES, rememberedPageSize } from '../../../../shared/utils/page-size';

/** Motif du refus : les messages par champ du serveur s'il y en a, plus précis que le message général. */
function refusalReason(error: unknown): string {
  return error instanceof ApiError && error.fieldErrors.length
    ? error.fieldErrors.map(({ message }) => message).join(' ')
    : errorMessage(error);
}

const STATUS_OPTIONS: readonly ChipOption<PromotionStatus | 'ALL'>[] = [
  { value: 'ALL', labelKey: 'promotions.filter.ALL' },
  ...PROMOTION_STATUSES.map((value) => ({ value, labelKey: `promotions.filter.${value}` })),
];

/**
 * Promotions (PRO-01, PRO-04) : liste paginée et filtrée par statut côté serveur, fiche détaillée au clic
 * sur une carte, formulaire de création à droite pour qui peut créer (`promotions.create`).
 */
@Component({
  selector: 'vvs-promotion-list-page',
  imports: [
    TranslatePipe,
    PageHeader,
    ListState,
    FilterChips,
    Pagination,
    SidePanel,
    PromotionCard,
    PromotionDetail,
    PromotionForm,
  ],
  templateUrl: './promotion-list-page.html',
  styleUrl: './promotion-list-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PromotionListPage {
  private readonly promotionService = inject(PromotionService);
  private readonly toast = inject(ToastService);

  protected readonly canCreate = inject(AuthStore).hasPermission('promotions.create');
  /** Ancré (très grand écran), le panneau prend la place du formulaire ; sinon c'est un tiroir. */
  protected readonly docked = isPanelDocked();
  protected readonly pageSize = rememberedPageSize('promotions', 12, CARD_PAGE_SIZES);
  protected readonly cardSizes = CARD_PAGE_SIZES;
  protected readonly statusOptions = STATUS_OPTIONS;
  protected readonly context = rxResource({ stream: () => this.promotionService.context() });
  protected readonly loadedContext = computed(() => loadedValue(this.context));
  protected readonly status = signal<PromotionStatus | 'ALL'>('ALL');
  protected readonly page = linkedSignal({ source: this.status, computation: () => 1 });
  protected readonly formKey = signal(0);
  /** Création en cours : un second envoi est ignoré. */
  protected readonly saving = signal(false);
  protected readonly selectedId = signal<string | null>(null);

  /** Un nouveau filtre ou une nouvelle page annule la requête précédente. */
  protected readonly promotions = rxResource({
    params: () => ({ page: this.page(), size: this.pageSize(), status: this.status() }),
    stream: ({ params }) =>
      this.promotionService.list({
        page: params.page,
        size: params.size,
        status: params.status === 'ALL' ? undefined : params.status,
      }),
  });
  /** `value()` lève une exception tant que la ressource est en erreur : toujours passer par `hasValue()`. */
  protected readonly items = computed(() =>
    this.promotions.hasValue()
      ? this.promotions.value().items.map((promotion) => ({
          promotion: toCardView(promotion),
          status: promotion.status,
        }))
      : [],
  );
  protected readonly selectedName = computed(
    () =>
      this.items().find((item) => item.promotion.id === this.selectedId())?.promotion.name ?? '',
  );

  /** Le serveur décide (422, 409) ; hors connexion, la saisie part en file et sera rejouée. */
  protected create(draft: PromotionDraft): void {
    const refs = this.loadedContext();
    if (!refs || this.saving()) {
      return;
    }
    this.saving.set(true);
    const request = this.promotionService.create(draft, refs);
    request.pipe(finalize(() => this.saving.set(false))).subscribe({
      next: (result) => {
        this.formKey.update((key) => key + 1);
        if (result.queued || !result.body) {
          this.toast.show('common.queuedSaved', {}, 'info');
          return;
        }
        this.toast.show('promotions.scheduledToast', { name: result.body.name });
        this.promotions.reload();
      },
      error: (error: unknown) =>
        this.toast.show('promotions.createFailed', { reason: refusalReason(error) }, 'danger'),
    });
  }
}
