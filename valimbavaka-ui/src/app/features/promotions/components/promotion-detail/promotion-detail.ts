import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  linkedSignal,
  output,
  signal,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { AuthStore } from '../../../../core/auth/auth-store';
import { errorMessage } from '../../../../core/http/problem-detail';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { StatusBadge } from '../../../../shared/components/status-badge/status-badge';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { ShortDatePipe } from '../../../../shared/pipes/short-date-pipe';
import {
  PROMOTION_STATUS_TONES,
  channelLabels,
  discountLabel,
  rangeLabels,
} from '../../data-access/promotion-labels';
import { PromotionReferences } from '../../data-access/promotion-models';
import { PromotionService } from '../../data-access/promotion-service';

/**
 * Fiche détaillée d'une promotion (PRO-04) : relue sur le serveur à l'ouverture, avec son statut du jour,
 * sa remise, son périmètre, ses canaux, sa période, son code et ses utilisations. L'administrateur peut l'arrêter.
 */
@Component({
  selector: 'vvs-promotion-detail',
  imports: [TranslatePipe, ShortDatePipe, ListState, StatusBadge],
  templateUrl: './promotion-detail.html',
  styleUrl: './promotion-detail.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PromotionDetail {
  private readonly promotionService = inject(PromotionService);
  private readonly toast = inject(ToastService);

  readonly promotionId = input.required<string>();
  /** Gammes et canaux du référentiel, pour afficher des libellés plutôt que des identifiants. */
  readonly references = input.required<PromotionReferences>();

  /** La promotion vient d'être arrêtée : la liste est à relire. */
  readonly stopped = output();

  protected readonly canStop = inject(AuthStore).hasPermission('promotions.create');
  /** Confirmation demandée ; oubliée quand une autre fiche s'ouvre. */
  protected readonly confirming = linkedSignal({
    source: this.promotionId,
    computation: () => false,
  });
  protected readonly stopping = signal(false);
  protected readonly tones = PROMOTION_STATUS_TONES;
  protected readonly promotion = rxResource({
    params: () => this.promotionId(),
    stream: ({ params }) => this.promotionService.getById(params),
  });
  /** `value()` lève une exception tant que la ressource est en erreur : toujours passer par `hasValue()`. */
  private readonly loaded = computed(() =>
    this.promotion.hasValue() ? this.promotion.value() : undefined,
  );
  private readonly targetedArticles = rxResource({
    params: () => {
      const promotion = this.loaded();
      return promotion?.scope === 'ARTICLES' ? promotion.targetIds : undefined;
    },
    stream: ({ params }) => this.promotionService.articleNames(params),
  });
  /** Vide tant que les noms ne sont pas lus, ou s'ils n'ont pas pu l'être : le nombre reste affiché. */
  protected readonly articleNames = computed(() =>
    this.targetedArticles.hasValue() ? this.targetedArticles.value() : [],
  );
  protected readonly badge = computed(() => {
    const promotion = this.loaded();
    return promotion ? discountLabel(promotion.kind, promotion.value) : '';
  });
  protected readonly channels = computed(() => {
    const promotion = this.loaded();
    return promotion ? channelLabels(promotion, this.references()) : [];
  });
  protected readonly ranges = computed(() => {
    const promotion = this.loaded();
    return promotion ? rangeLabels(promotion, this.references()) : [];
  });

  protected stop(name: string): void {
    this.stopping.set(true);
    this.promotionService
      .stop(this.promotionId())
      .pipe(finalize(() => this.stopping.set(false)))
      .subscribe({
        next: (result) => {
          this.confirming.set(false);
          if (!result.body) {
            this.toast.show('common.queuedSaved', {}, 'info');
            return;
          }
          this.toast.show('promotions.stop.done', { name });
          this.promotion.reload();
          this.stopped.emit();
        },
        error: (error: unknown) =>
          this.toast.show('promotions.stop.failed', { reason: errorMessage(error) }, 'danger'),
      });
  }
}
