import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { errorMessage } from '../../../../core/http/problem-detail';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { ArticleService } from '../../../article/data-access/article-service';
import { LotCostRDto } from '../../data-access/production-models';

/**
 * Coût à proposer pour la fiche du produit, en ariary entiers ; null s'il n'y a rien à proposer : lot non terminé,
 * lot suivi d'un plus récent, coût non calculable, ou fiche déjà à ce coût.
 */
export function offeredCost(lot: LotCostRDto): number | null {
  if (lot.status !== 'VALIDATED' || !lot.latest || lot.unitCost === null) {
    return null;
  }
  const cost = Math.round(lot.unitCost);
  return lot.articleCost !== null && Math.round(lot.articleCost) === cost ? null : cost;
}

/**
 * Proposition de reporter le coût de revient d'un lot sur la fiche du produit (PRD-06), réservée à l'administrateur :
 * le parent ne l'affiche qu'avec `articles.update`. Rien ne change sans son accord.
 */
@Component({
  selector: 'vvs-lot-cost-offer',
  imports: [TranslatePipe, AriaryPipe],
  templateUrl: './lot-cost-offer.html',
  styleUrl: './lot-cost-offer.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class LotCostOffer {
  private readonly articles = inject(ArticleService);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);

  readonly lot = input.required<LotCostRDto>();
  /** Fiche mise à jour, ou mise à jour en attente du réseau. */
  readonly done = output();

  protected readonly cost = computed(() => offeredCost(this.lot()));
  protected readonly saving = signal(false);

  protected apply(cost: number): void {
    const { articleId, articleName } = this.lot();
    this.saving.set(true);
    this.articles
      .changeCost(articleId, cost)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.saving.set(false)),
      )
      .subscribe({
        next: ({ queued }) => {
          if (queued) {
            this.toast.show('common.queuedSaved', {}, 'info');
          } else {
            this.toast.show('production.costOffer.saved', { name: articleName });
          }
          this.done.emit();
        },
        error: (error: unknown) =>
          this.toast.show('production.costOffer.failed', { reason: errorMessage(error) }, 'danger'),
      });
  }
}
