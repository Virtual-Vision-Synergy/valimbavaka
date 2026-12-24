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
import { Download } from 'lucide';
import { finalize } from 'rxjs';
import { AuthStore } from '../../../../core/auth/auth-store';
import { onBackOnline } from '../../../../core/offline/back-online';
import { DateInput } from '../../../../shared/components/date-input/date-input';
import { ChipOption, FilterChips } from '../../../../shared/components/filter-chips/filter-chips';
import { Icon } from '../../../../shared/components/icon/icon';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { PageHeader } from '../../../../shared/components/page-header/page-header';
import { Pagination } from '../../../../shared/components/pagination/pagination';
import { StatusBadge } from '../../../../shared/components/status-badge/status-badge';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { ExportFormat } from '../../../../shared/data-access/export-service';
import { businessToday } from '../../../../shared/models/iso-day';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { ShortDatePipe } from '../../../../shared/pipes/short-date-pipe';
import { loadedValue } from '../../../../shared/utils/loaded-value';
import { ReferentialService } from '../../../referential/data-access/referential-service';
import { ExpenseCancelDialog } from '../../components/expense-cancel-dialog/expense-cancel-dialog';
import { ExpenseForm } from '../../components/expense-form/expense-form';
import {
  EXPENSE_CATEGORIES,
  EXPENSE_MAX_DAYS,
  ExpenseCategory,
  ExpenseFilter,
  ExpenseRDto,
} from '../../data-access/expense-models';
import { ExpenseService } from '../../data-access/expense-service';
import { rememberedPageSize } from '../../../../shared/utils/page-size';

const DAY_MS = 24 * 60 * 60 * 1000;
const ALL_CATEGORIES = 'ALL';

/** Points de vente comptés à la clôture, la boutique d'abord ; l'entrepôt n'a pas de caisse. */
const TILL_CODES: readonly string[] = ['STORE', 'DELIVERY', 'TRADE_SHOW'];

/**
 * Dépenses internes (DEP-01) : saisie sur la journée du jour, liste paginée par le serveur, totaux par catégorie et
 * export de la période (aujourd'hui par défaut). Une dépense en espèces est déduite de la caisse à la clôture.
 */
@Component({
  selector: 'vvs-expenses-page',
  imports: [
    TranslatePipe,
    AriaryPipe,
    ShortDatePipe,
    Icon,
    FilterChips,
    ListState,
    PageHeader,
    Pagination,
    StatusBadge,
    ExpenseForm,
    ExpenseCancelDialog,
    DateInput,
  ],
  templateUrl: './expenses-page.html',
  styleUrl: './expenses-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ExpensesPage {
  private readonly expenseService = inject(ExpenseService);
  private readonly referentialService = inject(ReferentialService);
  private readonly auth = inject(AuthStore);
  private readonly toast = inject(ToastService);

  protected readonly canCreate = this.auth.hasPermission('expenses.create');
  protected readonly canCancel = this.auth.hasPermission('expenses.cancel');
  protected readonly icons = { Download };
  protected readonly pageSize = rememberedPageSize('expenses', 10);
  protected readonly from = signal(businessToday());
  protected readonly to = signal(businessToday());
  protected readonly category = signal<ExpenseCategory | typeof ALL_CATEGORIES>(ALL_CATEGORIES);
  protected readonly page = linkedSignal({
    source: () => [this.from(), this.to(), this.category()],
    computation: () => 1,
  });
  protected readonly categoryOptions: readonly ChipOption<
    ExpenseCategory | typeof ALL_CATEGORIES
  >[] = [
    { value: ALL_CATEGORIES, labelKey: 'expenses.allCategories' },
    ...[...EXPENSE_CATEGORIES, 'WITHDRAWAL' as const].map((value) => ({
      value,
      labelKey: `expenses.category.${value}`,
    })),
  ];
  /** Une période vide, à l'envers ou trop longue n'est pas envoyée : le serveur la refuserait. */
  protected readonly invalidPeriod = computed(() => {
    const days = (Date.parse(this.to()) - Date.parse(this.from())) / DAY_MS;
    return !(days >= 0 && days < EXPENSE_MAX_DAYS);
  });
  private readonly filter = computed<ExpenseFilter | undefined>(() => {
    const category = this.category();
    return this.invalidPeriod()
      ? undefined
      : {
          from: this.from(),
          to: this.to(),
          category: category === ALL_CATEGORIES ? undefined : category,
        };
  });

  protected readonly expenses = rxResource({
    params: () => {
      const filter = this.filter();
      return filter ? { page: this.page(), size: this.pageSize(), ...filter } : undefined;
    },
    stream: ({ params }) => this.expenseService.list(params),
  });
  protected readonly loadedExpenses = computed(() => loadedValue(this.expenses));
  protected readonly summary = rxResource({
    params: () => (this.invalidPeriod() ? undefined : { from: this.from(), to: this.to() }),
    stream: ({ params }) => this.expenseService.summary(params),
  });
  protected readonly loadedSummary = computed(() => loadedValue(this.summary));
  protected readonly locations = rxResource({
    stream: () => this.referentialService.listStockLocations(),
  });
  protected readonly tills = computed(() =>
    (loadedValue(this.locations) ?? [])
      .filter((location) => TILL_CODES.includes(location.code))
      .sort((a, b) => TILL_CODES.indexOf(a.code) - TILL_CODES.indexOf(b.code)),
  );

  protected readonly toCancel = signal<ExpenseRDto | null>(null);
  protected readonly exporting = signal(false);

  constructor() {
    // Ouverte pendant une coupure, la page n'a rien pu lire : tout est relu au retour du réseau.
    onBackOnline(() => {
      this.locations.reload();
      this.reload();
    });
  }

  protected showToday(): void {
    this.from.set(businessToday());
    this.to.set(businessToday());
  }

  protected showMonth(): void {
    this.from.set(`${businessToday().slice(0, 8)}01`);
    this.to.set(businessToday());
  }

  protected reload(): void {
    this.expenses.reload();
    this.summary.reload();
  }

  protected onCancelled(expense: ExpenseRDto): void {
    this.toCancel.set(null);
    this.toast.show('expenses.cancel.done', { number: expense.number });
    this.reload();
  }

  protected export(format: ExportFormat): void {
    const filter = this.filter();
    if (!filter || this.exporting()) {
      return;
    }
    this.exporting.set(true);
    this.expenseService
      .export(format, filter)
      .pipe(finalize(() => this.exporting.set(false)))
      .subscribe({ error: () => undefined }); // toast d'échec déjà affiché par le service
  }
}
