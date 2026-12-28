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
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { Archive, ArchiveRestore } from 'lucide';
import { finalize } from 'rxjs';
import { errorMessage } from '../../../../core/http/problem-detail';
import { ConfirmDialog } from '../../../../shared/components/confirm-dialog/confirm-dialog';
import { Icon } from '../../../../shared/components/icon/icon';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { formatDecimal } from '../../../../shared/pipes/decimal-pipe';
import { ArticleService } from '../../../article/data-access/article-service';
import { ArticleSheet } from '../../data-access/article-sheet';

/**
 * Archive un article qu'on ne vend plus, ou le réactive (ART-09), après confirmation. Rien n'est supprimé : le stock
 * restant, les ventes et les mouvements sont gardés.
 */
@Component({
  selector: 'vvs-article-archive',
  imports: [TranslatePipe, Icon, ConfirmDialog],
  templateUrl: './article-archive.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ArticleArchive {
  private readonly articleService = inject(ArticleService);
  private readonly translate = inject(TranslateService);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);

  readonly article = input.required<ArticleSheet>();
  /** Statut changé sur le serveur : la fiche est à relire. */
  readonly changed = output();

  protected readonly icons = { Archive, ArchiveRestore };
  protected readonly asking = signal(false);
  protected readonly saving = signal(false);
  protected readonly action = computed(() => (this.article().active ? 'archive' : 'restore'));

  /** Un article qui a encore du stock s'archive, mais le dialogue dit ce que devient ce stock. */
  protected message(): string {
    const { active, name, total, unit } = this.article();
    const key = active && total !== 0 ? 'archiveWithStock' : this.action();
    return this.translate.instant(`articles.archive.${key}Message`, {
      name,
      quantity: formatDecimal(total),
      unit: this.translate.instant(`articles.detail.unit.${unit}`),
    }) as string;
  }

  protected confirm(): void {
    const { id, name, active } = this.article();
    this.asking.set(false);
    this.saving.set(true);
    this.articleService
      .setActive(id, !active)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.saving.set(false)),
      )
      .subscribe({
        next: ({ queued }) => {
          if (queued) {
            this.toast.show('common.queuedSaved', {}, 'info');
            return;
          }
          this.toast.show(`articles.archive.${active ? 'archived' : 'restored'}`, { name });
          this.changed.emit();
        },
        error: (error: unknown) =>
          this.toast.show('articles.archive.failed', { reason: errorMessage(error) }, 'danger'),
      });
  }
}
