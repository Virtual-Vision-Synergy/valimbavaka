import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  Injector,
  afterNextRender,
  computed,
  inject,
  input,
  linkedSignal,
  signal,
  viewChild,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { Router, RouterLink } from '@angular/router';
import { ArrowLeft, ChartColumn, Download, Plus, Receipt } from 'lucide';
import { PaymentLabel } from '../../components/payment-label/payment-label';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthStore } from '../../../../core/auth/auth-store';
import { ExpenseService } from '../../../expenses/data-access/expense-service';
import { ReferentialService } from '../../../referential/data-access/referential-service';
import { DateInput } from '../../../../shared/components/date-input/date-input';
import { ChipOption, FilterChips } from '../../../../shared/components/filter-chips/filter-chips';
import { Icon } from '../../../../shared/components/icon/icon';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { PageHeader } from '../../../../shared/components/page-header/page-header';
import { Pagination } from '../../../../shared/components/pagination/pagination';
import { StatusBadge } from '../../../../shared/components/status-badge/status-badge';
import { Tone } from '../../../../shared/models/tone';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import {
  DayPayments,
  ExpensesUnread,
  PaymentChoice,
} from '../../components/day-payments/day-payments';
import { InvoicePanel } from '../../components/invoice-panel/invoice-panel';
import { SaleDetailPanel } from '../../components/sale-detail-panel/sale-detail-panel';
import { SoldArticles } from '../../components/sold-articles/sold-articles';
import { SalesBookExport } from '../../components/sales-book-export/sales-book-export';
import { localIsoDate, toSaleRow } from '../../data-access/sales-mapping';
import { businessDate } from '../../../../shared/models/iso-day';
import {
  DayPaymentsRDto,
  SaleDayQuery,
  SaleDaySummaryRDto,
  SaleStatus,
} from '../../data-access/sales-models';
import { SalesService } from '../../data-access/sales-service';
import { loadedValue } from '../../../../shared/utils/loaded-value';
import { rememberedPageSize } from '../../../../shared/utils/page-size';

const ALL_CHANNELS = 'ALL';
const ALL_SELLERS = 'ALL';
const MINE = 'ME';

/** Tonalité du badge d'une vente annulée ou contre-passée (une vente validée n'en affiche pas). */
const STATUS_TONES: Readonly<Record<SaleStatus, Tone>> = {
  VALIDATED: 'success',
  CANCELLED: 'muted',
  REVERSED: 'danger',
};

/**
 * Ventes du jour (VTE-07) : articles vendus, argent par moyen de paiement (VTE-13), puis liste paginée par le
 * serveur, filtrées par jour, canal et vendeuse (« Moi » pour une vendeuse), puis détail (VTE-09) et facture de la
 * vente sélectionnée. Tout le monde voit toutes les ventes.
 */
@Component({
  selector: 'vvs-sales-page',
  imports: [
    DayPayments,
    PaymentLabel,
    RouterLink,
    TranslatePipe,
    AriaryPipe,
    Icon,
    PageHeader,
    FilterChips,
    ListState,
    Pagination,
    StatusBadge,
    InvoicePanel,
    SaleDetailPanel,
    SalesBookExport,
    SoldArticles,
    DateInput,
  ],
  templateUrl: './sales-page.html',
  styleUrl: './sales-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SalesPage {
  private readonly salesService = inject(SalesService);
  private readonly referentialService = inject(ReferentialService);
  private readonly router = inject(Router);
  private readonly auth = inject(AuthStore);
  private readonly expenseService = inject(ExpenseService);
  private readonly injector = inject(Injector);
  private readonly list = viewChild<ElementRef<HTMLElement>>('list');
  private readonly side = viewChild<ElementRef<HTMLElement>>('side');
  private readonly canReadExpenses = this.auth.hasPermission('expenses.read');
  protected readonly canSeeChannels = this.auth.hasPermission('reports.read');
  /** Le livre des ventes est réservé à l'administrateur (`invoices.export`) ; le serveur décide. */
  protected readonly canExportBook = this.auth.hasPermission('invoices.export');
  protected readonly bookOpen = signal(false);

  /** Paramètre `?sale=` : lien partageable vers la facture d'une vente de la page. */
  readonly sale = input<string>();

  protected readonly icons = { ArrowLeft, ChartColumn, Download, Plus, Receipt };
  protected readonly tones = STATUS_TONES;
  protected readonly pageSize = rememberedPageSize('sales', 10);
  protected readonly date = signal(localIsoDate(businessDate()));
  protected readonly channel = signal(ALL_CHANNELS);
  /** Toutes, moi, ou l'identifiant d'une vendeuse du jour affiché. */
  protected readonly seller = signal(ALL_SELLERS);
  /** Ne garde que les ventes payées avec ce moyen, même en partie ; les totaux du jour ne changent pas. */
  protected readonly payment = signal<PaymentChoice>('ALL');
  protected readonly page = linkedSignal({
    source: () => [this.date(), this.channel(), this.seller(), this.payment()],
    computation: () => 1,
  });

  private readonly channels = rxResource({
    stream: () => this.referentialService.listSalesChannels(),
  });
  private readonly loadedChannels = computed(() => loadedValue(this.channels));
  protected readonly channelOptions = computed<readonly ChipOption<string>[]>(() => [
    { value: ALL_CHANNELS, labelKey: 'sales.channel.ALL' },
    ...(this.loadedChannels() ?? []).map((channel) => ({
      value: channel.id,
      label: channel.label,
    })),
  ]);

  private readonly filters = computed<SaleDayQuery>(() => ({
    date: this.date(),
    salesChannelId: this.channel() === ALL_CHANNELS ? undefined : this.channel(),
    sellerId: this.sellerId(),
  }));
  protected readonly sales = rxResource({
    params: () => {
      const chosen = this.payment();
      const paymentMethod = chosen === 'ALL' ? undefined : chosen;
      return { page: this.page(), size: this.pageSize(), ...this.filters(), paymentMethod };
    },
    stream: ({ params }) => this.salesService.list(params),
  });
  protected readonly summary = rxResource({
    params: () => this.filters(),
    stream: ({ params }) => this.salesService.daySummary(params),
  });
  /** Gardé pendant une relecture : la liste des vendeuses ne disparaît pas quand on change de filtre. */
  protected readonly loadedSummary = linkedSignal<
    SaleDaySummaryRDto | undefined,
    SaleDaySummaryRDto | undefined
  >({
    source: () => loadedValue(this.summary),
    computation: (current, previous) => current ?? previous?.value,
  });
  protected readonly payments = rxResource({
    params: () => this.filters(),
    stream: ({ params }) => this.salesService.dayPayments(params),
  });
  protected readonly loadedPayments = linkedSignal<
    DayPaymentsRDto | undefined,
    DayPaymentsRDto | undefined
  >({
    source: () => loadedValue(this.payments),
    computation: (current, previous) => current ?? previous?.value,
  });
  /** Dépenses internes du jour (DEP-01) : lues seulement quand toutes les ventes du jour sont affichées. */
  protected readonly expenses = rxResource({
    params: () => {
      const date = this.date();
      const { salesChannelId, sellerId } = this.filters();
      const comparable = this.canReadExpenses && !salesChannelId && !sellerId;
      return comparable ? { from: date, to: date } : undefined;
    },
    stream: ({ params }) => this.expenseService.summary(params),
  });
  protected readonly dayExpenses = computed(() => loadedValue(this.expenses));
  /** Dépenses attendues mais pas encore là, ou pas lues : le net du jour ne s'affiche pas sans elles (VTE-17). */
  protected readonly expensesUnread = computed<ExpensesUnread | undefined>(() => {
    if (this.expenses.error()) {
      return 'FAILED';
    }
    return this.expenses.isLoading() ? 'LOADING' : undefined;
  });
  protected readonly isSeller = this.auth.currentUser()?.role === 'SELLER';
  /** Les autres vendeuses ayant vendu ce jour-là ; « Moi » a son propre choix. */
  protected readonly otherSellers = computed(() =>
    (this.loadedSummary()?.sellers ?? []).filter(
      (seller) => !this.isSeller || seller.id !== this.auth.currentUser()?.id,
    ),
  );
  protected readonly loadedSales = computed(() => loadedValue(this.sales));
  protected readonly rows = computed(() => (this.loadedSales()?.items ?? []).map(toSaleRow));
  protected readonly selected = linkedSignal(() => this.sale() ?? null);
  protected readonly selectedSale = computed(() =>
    this.loadedSales()?.items.find((sale) => sale.number === this.selected()),
  );

  protected onDateChange(date: string): void {
    this.date.set(date);
    this.payment.set('ALL');
    // Une vendeuse choisie n'a pas forcément vendu l'autre jour : on repart de toutes les ventes.
    if (this.seller() !== MINE) {
      this.seller.set(ALL_SELLERS);
    }
  }

  protected onSellerChange(event: Event): void {
    this.seller.set((event.target as HTMLSelectElement).value);
  }

  /** Après un avoir : la vente, les articles vendus et leurs totaux ont changé. */
  protected onCredited(): void {
    this.sales.reload();
    this.summary.reload();
    this.payments.reload();
  }

  private sellerId(): string | undefined {
    if (this.seller() === MINE) {
      return this.auth.currentUser()?.id;
    }
    return this.seller() === ALL_SELLERS ? undefined : this.seller();
  }

  protected select(number: string): void {
    this.selected.set(number);
    void this.router.navigate([], {
      queryParams: { sale: number },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
    afterNextRender(() => this.showSide(), { injector: this.injector });
  }

  /** Sans ce saut, toucher une vente sur un téléphone ne montrerait rien : la facture est sous la liste. */
  private showSide(): void {
    const list = this.list()?.nativeElement;
    const side = this.side()?.nativeElement;
    if (list && side && side.getBoundingClientRect().top >= list.getBoundingClientRect().bottom) {
      side.scrollIntoView?.({ block: 'start' });
    }
  }

  /** Remet la vente quittée sous les yeux, sa ligne reste choisie. */
  protected backToList(): void {
    const row = this.list()?.nativeElement.querySelector<HTMLElement>('[aria-pressed="true"]');
    row?.scrollIntoView?.({ block: 'center' });
    row?.focus({ preventScroll: true });
  }

  protected toggleBook(): void {
    this.bookOpen.update((open) => !open);
  }
}
