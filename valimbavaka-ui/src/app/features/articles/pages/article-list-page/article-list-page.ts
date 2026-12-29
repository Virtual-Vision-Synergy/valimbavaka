import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  linkedSignal,
  signal,
} from '@angular/core';
import { rxResource, toObservable, toSignal } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { Download, Plus, Upload } from 'lucide';
import { HasPermissionDirective } from '../../../../core/auth/has-permission-directive';
import { TranslatePipe } from '@ngx-translate/core';
import { debounceTime, distinctUntilChanged, finalize } from 'rxjs';
import { ArticleThumb } from '../../../../shared/components/article-thumb/article-thumb';
import { ChipOption, FilterChips } from '../../../../shared/components/filter-chips/filter-chips';
import { Icon } from '../../../../shared/components/icon/icon';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { PageHeader } from '../../../../shared/components/page-header/page-header';
import { Pagination } from '../../../../shared/components/pagination/pagination';
import { RangeTag } from '../../../../shared/components/range-tag/range-tag';
import { SearchField } from '../../../../shared/components/search-field/search-field';
import { StatusBadge } from '../../../../shared/components/status-badge/status-badge';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { downloadFile } from '../../../../shared/data-access/download-file';
import { exportFailure } from '../../../../shared/data-access/export-service';
import { ProductRange } from '../../../../shared/models/tone';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { ReferentialService } from '../../../referential/data-access/referential-service';
import { errorMessage } from '../../../../core/http/problem-detail';
import {
  ArticleImportRDto,
  ArticleType,
  ImportConflictMode,
} from '../../../article/data-access/article-models';
import { ArticleImportReport } from '../../components/article-import-report/article-import-report';
import { ArticleSelectionBar } from '../../components/article-selection-bar/article-selection-bar';
import { ArticleImportStore } from '../../data-access/article-import-store';
import { ArticleService } from '../../../article/data-access/article-service';
import { rememberedPageSize } from '../../../../shared/utils/page-size';

type RangeFilter = string;
type TypeFilter = 'ALL' | ArticleType;
type StatusFilter = 'ACTIVE' | 'ARCHIVED' | 'ALL';

const SEARCH_DEBOUNCE_MS = 300;
const EXPORT_FILENAME = 'articles.xlsx';
const ALL_RANGES: ChipOption<RangeFilter> = { value: 'ALL', labelKey: 'articles.filter.allRanges' };
const STATUSES: readonly StatusFilter[] = ['ACTIVE', 'ARCHIVED', 'ALL'];
const TYPES: readonly TypeFilter[] = ['ALL', 'FINISHED', 'SEMI_FINISHED', 'RAW_MATERIAL'];
const RANGE_CODES: readonly string[] = ['BOTANIKA', 'ZEZIKA', 'SOLIKA'];

/** Liste des articles (ART-03, ART-05, ART-07, ART-08) : filtres, sélection groupée, pagination. */
@Component({
  selector: 'vvs-article-list-page',
  imports: [
    HasPermissionDirective,
    RouterLink,
    TranslatePipe,
    AriaryPipe,
    Icon,
    PageHeader,
    ListState,
    Pagination,
    SearchField,
    FilterChips,
    RangeTag,
    StatusBadge,
    ArticleThumb,
    ArticleImportReport,
    ArticleSelectionBar,
  ],
  templateUrl: './article-list-page.html',
  styleUrl: './article-list-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ArticleListPage {
  private readonly articleService = inject(ArticleService);
  private readonly referentialService = inject(ReferentialService);
  private readonly toast = inject(ToastService);

  protected readonly icons = { Download, Plus, Upload };
  protected readonly types = TYPES;
  protected readonly statuses = STATUSES;
  protected readonly pageSize = rememberedPageSize('articles', 10);

  /** Gammes du référentiel (SYS-05) : un échec laisse la liste utilisable, sans le filtre de gamme. */
  private readonly rangeList = rxResource({
    stream: () => this.referentialService.listProductRanges(),
  });
  protected readonly rangeItems = computed(() =>
    this.rangeList.hasValue() ? this.rangeList.value() : [],
  );
  protected readonly ranges = computed<readonly ChipOption<RangeFilter>[]>(() => [
    ALL_RANGES,
    ...this.rangeItems().map((range) => ({ value: range.id, label: range.label })),
  ]);
  private readonly rangeCodes = computed(
    () => new Map(this.rangeItems().map((range) => [range.id, range.code])),
  );

  protected readonly exporting = signal(false);
  protected readonly query = signal('');
  protected readonly range = signal<RangeFilter>('ALL');
  protected readonly type = signal<TypeFilter>('ALL');
  /** Articles archivés (ART-09) : masqués par défaut, retrouvés par ce filtre. */
  protected readonly status = signal<StatusFilter>('ACTIVE');
  private readonly active = computed(() =>
    this.status() === 'ALL' ? undefined : this.status() === 'ACTIVE',
  );
  /** Recherche envoyée au serveur : rognée et temporisée pour ne pas interroger à chaque frappe. */
  private readonly search = toSignal(
    toObservable(this.query).pipe(
      debounceTime(SEARCH_DEBOUNCE_MS),
      distinctUntilChanged((a, b) => a.trim() === b.trim()),
    ),
    { initialValue: '' },
  );
  protected readonly page = linkedSignal({
    source: () => ({
      range: this.range(),
      type: this.type(),
      active: this.active(),
      search: this.search().trim(),
    }),
    computation: () => 1,
  });

  /** Une nouvelle page ou un nouveau critère annule la requête précédente. */
  protected readonly articles = rxResource({
    params: () => ({
      page: this.page(),
      size: this.pageSize(),
      range: this.range(),
      type: this.type(),
      active: this.active(),
      search: this.search().trim(),
    }),
    stream: ({ params }) =>
      this.articleService.list({
        page: params.page,
        size: params.size,
        sortBy: 'name',
        sortDirection: 'ASC',
        search: params.search,
        type: params.type === 'ALL' ? undefined : params.type,
        rangeId: params.range === 'ALL' ? undefined : params.range,
        active: params.active,
      }),
  });
  /** `value()` lève une exception tant que la ressource est en erreur : toujours passer par `hasValue()`. */
  protected readonly rows = computed(() =>
    this.articles.hasValue() ? this.articles.value().items : [],
  );
  protected readonly total = computed(() =>
    this.articles.hasValue() ? this.articles.value().totalCount : 0,
  );

  /** Code de la gamme si c'est l'une des trois gammes à couleur, sinon null (étiquette neutre). */
  protected rangeOf(rangeId: string | null): ProductRange | null {
    const code = rangeId ? this.rangeCodes().get(rangeId) : undefined;
    return code && RANGE_CODES.includes(code) ? (code as ProductRange) : null;
  }

  protected readonly selection = signal<ReadonlySet<string>>(new Set());
  protected readonly allRowsSelected = computed(
    () => this.rows().length > 0 && this.rows().every((row) => this.selection().has(row.id)),
  );
  protected readonly someRowsSelected = computed(
    () => !this.allRowsSelected() && this.rows().some((row) => this.selection().has(row.id)),
  );

  protected toggle(id: string): void {
    this.selection.update((current) => {
      const next = new Set(current);
      if (!next.delete(id)) {
        next.add(id);
      }
      return next;
    });
  }

  protected toggleAll(): void {
    const ids = this.rows().map((row) => row.id);
    const selectAll = !this.allRowsSelected();
    this.selection.update((current) => {
      const next = new Set(current);
      ids.forEach((id) => (selectAll ? next.add(id) : next.delete(id)));
      return next;
    });
  }

  protected clearSelection(): void {
    this.selection.set(new Set());
  }

  protected selectType(value: string): void {
    this.type.set(TYPES.find((type) => type === value) ?? 'ALL');
  }

  protected selectStatus(value: string): void {
    this.status.set(STATUSES.find((status) => status === value) ?? 'ACTIVE');
  }

  /** Dernier fichier envoyé et son compte rendu (ART-07) : gardés pour rejouer les conflits en mode écrasement. */
  private importedFile: File | null = null;
  protected readonly importing = signal(false);
  protected readonly importReport = signal<ArticleImportRDto | null>(null);

  constructor() {
    // Fichier choisi depuis le formulaire « Nouvel article » : même import, même compte rendu.
    const file = inject(ArticleImportStore).take();
    if (file) {
      this.startImport(file);
    }
  }

  protected chooseFile(event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.item(0);
    input.value = '';
    if (file) {
      this.startImport(file);
    }
  }

  private startImport(file: File): void {
    this.importedFile = file;
    this.runImport(file, 'SKIP', []);
  }

  /** Rejoue uniquement les lignes en conflit, en remplaçant les articles existants. */
  protected overwriteConflicts(): void {
    const report = this.importReport();
    if (!this.importedFile || !report) {
      return;
    }
    const rows = report.rows.filter((row) => row.status === 'CONFLICT').map((row) => row.row);
    this.runImport(this.importedFile, 'OVERWRITE', rows);
  }

  protected closeImportReport(): void {
    this.importReport.set(null);
    this.importedFile = null;
  }

  private runImport(file: File, mode: ImportConflictMode, onlyRows: readonly number[]): void {
    this.importing.set(true);
    this.articleService.importFile(file, mode, onlyRows).subscribe({
      next: (report) => {
        this.importing.set(false);
        this.importReport.set(report);
        this.articles.reload();
      },
      error: (error: unknown) => {
        this.importing.set(false);
        this.toast.show('articles.importReport.failed', { reason: errorMessage(error) }, 'danger');
      },
    });
  }

  /** Télécharge le xlsx avec les critères affichés (ART-08) ; le serveur réserve l'export à l'administrateur. */
  protected exportList(): void {
    const type = this.type();
    const range = this.range();
    this.exporting.set(true);
    this.articleService
      .exportList({
        search: this.search().trim(),
        type: type === 'ALL' ? undefined : type,
        rangeId: range === 'ALL' ? undefined : range,
        active: this.active(),
      })
      .pipe(finalize(() => this.exporting.set(false)))
      .subscribe({
        next: (response) => downloadFile(response, EXPORT_FILENAME),
        error: (error: unknown) => {
          const failure = exportFailure(error);
          this.toast.show(failure.messageKey, failure.params, 'danger');
        },
      });
  }

  protected afterRangeChange(): void {
    this.clearSelection();
    this.articles.reload();
  }
}
