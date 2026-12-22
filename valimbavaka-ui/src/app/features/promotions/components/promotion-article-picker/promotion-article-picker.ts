import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  model,
  signal,
} from '@angular/core';
import { rxResource, toObservable, toSignal } from '@angular/core/rxjs-interop';
import { TranslatePipe } from '@ngx-translate/core';
import { X } from 'lucide';
import { debounceTime, distinctUntilChanged } from 'rxjs';
import { Icon } from '../../../../shared/components/icon/icon';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { SearchField } from '../../../../shared/components/search-field/search-field';
import { MAX_PROMOTION_ARTICLES, PromotionArticle } from '../../data-access/promotion-models';
import { PromotionService } from '../../data-access/promotion-service';

const SEARCH_DEBOUNCE_MS = 300;

/**
 * Choix des articles d'une promotion (PRO-01) : produits finis actifs cherchés sur le serveur, cases à cocher ;
 * les articles choisis restent affichés quand la recherche change.
 */
@Component({
  selector: 'vvs-promotion-article-picker',
  imports: [TranslatePipe, Icon, ListState, SearchField],
  templateUrl: './promotion-article-picker.html',
  styleUrl: './promotion-article-picker.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PromotionArticlePicker {
  private readonly promotionService = inject(PromotionService);

  readonly selected = model.required<readonly PromotionArticle[]>();
  /** Affiche le message « choisissez au moins un article ». */
  readonly invalid = input(false);

  protected readonly icons = { X };
  protected readonly search = signal('');
  private readonly debouncedSearch = toSignal(
    toObservable(this.search).pipe(debounceTime(SEARCH_DEBOUNCE_MS), distinctUntilChanged()),
    { initialValue: '' },
  );
  protected readonly results = rxResource({
    params: () => ({ search: this.debouncedSearch().trim() }),
    stream: ({ params }) => this.promotionService.searchArticles(params.search),
  });
  /** `value()` lève une exception tant que la ressource est en erreur : toujours passer par `hasValue()`. */
  protected readonly articles = computed(() =>
    this.results.hasValue() ? this.results.value().items : [],
  );
  protected readonly hasMore = computed(
    () => this.results.hasValue() && this.results.value().totalCount > this.articles().length,
  );
  protected readonly full = computed(() => this.selected().length >= MAX_PROMOTION_ARTICLES);
  private readonly selectedIds = computed(() => new Set(this.selected().map(({ id }) => id)));

  protected isSelected(id: string): boolean {
    return this.selectedIds().has(id);
  }

  protected toggle({ id, name }: PromotionArticle): void {
    if (this.isSelected(id)) {
      this.selected.update((articles) => articles.filter((article) => article.id !== id));
    } else if (!this.full()) {
      this.selected.update((articles) => [...articles, { id, name }]);
    }
  }
}
