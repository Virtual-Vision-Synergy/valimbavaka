import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  afterNextRender,
  computed,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize, forkJoin } from 'rxjs';
import { errorMessage } from '../../../../core/http/problem-detail';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { ArticleService } from '../../../article/data-access/article-service';
import { SupplierReceiptLineRDto, SupplierReceiptRDto } from '../../data-access/stock-models';

/** Lignes reçues dont le coût n'est pas celui de la fiche article (ou dont la fiche n'a pas de coût). */
export function costChanges(receipt: SupplierReceiptRDto): readonly SupplierReceiptLineRDto[] {
  return receipt.lines.filter((line) => line.quantity > 0 && line.unitCost !== line.articleCost);
}

/**
 * Proposition de reporter les coûts d'une réception sur les fiches articles (STK-07), réservée à l'administrateur :
 * le parent ne l'affiche qu'avec `stocks.cost`. Rien ne change sans son accord ; chaque article se décoche.
 */
@Component({
  selector: 'vvs-article-cost-offer',
  imports: [TranslatePipe, AriaryPipe],
  templateUrl: './article-cost-offer.html',
  styleUrl: './article-cost-offer.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ArticleCostOffer {
  readonly receipt = input.required<SupplierReceiptRDto>();
  /** Fiches mises à jour, ou proposition refusée. */
  readonly done = output();

  private readonly articles = inject(ArticleService);
  private readonly toast = inject(ToastService);
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  protected readonly lines = computed(() => costChanges(this.receipt()));
  protected readonly saving = signal(false);
  private readonly refused = signal<readonly string[]>([]);
  protected readonly accepted = computed(() =>
    this.lines().filter((line) => !this.refused().includes(line.articleId)),
  );

  constructor() {
    afterNextRender(() => {
      const element = this.dialog().nativeElement;
      if (typeof element.showModal === 'function') {
        element.showModal();
      } else {
        element.setAttribute('open', '');
      }
    });
  }

  protected toggle(articleId: string, checked: boolean): void {
    this.refused.update((ids) =>
      checked ? ids.filter((id) => id !== articleId) : [...ids, articleId],
    );
  }

  protected apply(): void {
    if (this.saving() || !this.accepted().length) {
      return;
    }
    this.saving.set(true);
    forkJoin(this.accepted().map((line) => this.articles.changeCost(line.articleId, line.unitCost)))
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (results) => {
          if (results.some((result) => result.queued)) {
            this.toast.show('common.queuedSaved', {}, 'info');
          } else {
            this.toast.show('stocks.costOffer.saved', { count: results.length });
          }
          this.done.emit();
        },
        error: (error: unknown) =>
          this.toast.show('stocks.costOffer.failed', { reason: errorMessage(error) }, 'danger'),
      });
  }
}
