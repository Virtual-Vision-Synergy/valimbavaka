import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  Injector,
  afterNextRender,
  computed,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { HasPermissionDirective } from '../../../../core/auth/has-permission-directive';
import { errorMessage } from '../../../../core/http/problem-detail';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { downloadFile } from '../../../../shared/data-access/download-file';
import { exportFailure } from '../../../../shared/data-access/export-service';
import { ArticleService } from '../../../article/data-access/article-service';
import { ProductRangeRDto } from '../../../referential/data-access/referential-models';
import { RangeChangeDialog } from '../range-change-dialog/range-change-dialog';

/** Même borne que le serveur, pour l'export d'une sélection comme pour le changement de gamme. */
const MAX_SELECTION = 100;

/** Actions sur les articles cochés de la liste : export de la sélection (ART-08) et changement de gamme (ART-05). */
@Component({
  selector: 'vvs-article-selection-bar',
  imports: [TranslatePipe, HasPermissionDirective, RangeChangeDialog],
  templateUrl: './article-selection-bar.html',
  styleUrl: './article-selection-bar.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ArticleSelectionBar {
  private readonly articleService = inject(ArticleService);
  private readonly toast = inject(ToastService);
  private readonly injector = inject(Injector);

  readonly selection = input.required<ReadonlySet<string>>();
  readonly ranges = input.required<readonly ProductRangeRDto[]>();
  readonly cleared = output();
  /** La gamme a changé côté serveur (ou partira de la file hors ligne) : la liste est à relire. */
  readonly changed = output();

  protected readonly max = MAX_SELECTION;
  protected readonly busy = signal(false);
  protected readonly choosing = signal(false);
  protected readonly tooMany = computed(() => this.selection().size > MAX_SELECTION);
  private readonly rangeButton = viewChild<ElementRef<HTMLButtonElement>>('rangeButton');

  protected exportSelection(): void {
    this.busy.set(true);
    this.articleService
      .exportList({ ids: [...this.selection()] })
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: (response) => downloadFile(response, 'articles.xlsx'),
        error: (error: unknown) => {
          const failure = exportFailure(error);
          this.toast.show(failure.messageKey, failure.params, 'danger');
        },
      });
  }

  /** Tout ou rien : un refus (matière première, article inconnu…) ne modifie aucun article. */
  protected changeRange(rangeId: string): void {
    this.busy.set(true);
    this.articleService
      .changeRange({ articleIds: [...this.selection()], rangeId })
      .pipe(finalize(() => this.busy.set(false)))
      .subscribe({
        next: ({ body }) => {
          this.closeDialog();
          if (body) {
            this.toast.show('articles.rangeChange.done', { ...body });
          } else {
            this.toast.show('common.queuedSaved', {}, 'info');
          }
          this.changed.emit();
        },
        error: (error: unknown) => {
          this.closeDialog();
          const reason = errorMessage(error);
          this.toast.show('articles.rangeChange.failed', { reason }, 'danger');
        },
      });
  }

  protected closeDialog(): void {
    this.choosing.set(false);
    // Après le rendu : le bouton n'est plus désactivé et la fenêtre modale est retirée.
    afterNextRender(() => this.rangeButton()?.nativeElement.focus(), { injector: this.injector });
  }
}
