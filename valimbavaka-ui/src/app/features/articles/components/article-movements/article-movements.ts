import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  linkedSignal,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { TranslatePipe } from '@ngx-translate/core';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { Pagination } from '../../../../shared/components/pagination/pagination';
import { DecimalPipe } from '../../../../shared/pipes/decimal-pipe';
import { loadedValue } from '../../../../shared/utils/loaded-value';
import { rememberedPageSize } from '../../../../shared/utils/page-size';
import { ArticleService } from '../../../article/data-access/article-service';
import { SheetLocation } from '../../data-access/article-sheet';

/** Journal d'un article (ART-06) : tous ses mouvements de stock, du plus récent au plus ancien, page par page. */
@Component({
  selector: 'vvs-article-movements',
  imports: [DatePipe, DecimalPipe, TranslatePipe, ListState, Pagination],
  templateUrl: './article-movements.html',
  styleUrl: './article-movements.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ArticleMovements {
  private readonly articleService = inject(ArticleService);

  readonly articleId = input.required<string>();
  /** Emplacements actifs de la fiche : un mouvement ne porte que l'identifiant du sien. */
  readonly locations = input.required<readonly SheetLocation[]>();

  protected readonly page = linkedSignal({ source: this.articleId, computation: () => 1 });
  protected readonly pageSize = rememberedPageSize('article-movements', 10);
  protected readonly movements = rxResource({
    params: () => ({ id: this.articleId(), page: this.page(), size: this.pageSize() }),
    stream: ({ params: { id, ...query } }) => this.articleService.movements(id, query),
  });
  protected readonly loadedMovements = computed(() => loadedValue(this.movements));
  protected readonly labels = computed(
    () => new Map(this.locations().map((location) => [location.id, location.label])),
  );
}
