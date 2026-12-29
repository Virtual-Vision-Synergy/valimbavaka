import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  Injector,
  afterNextRender,
  computed,
  inject,
  signal,
} from '@angular/core';
import { HttpResponse } from '@angular/common/http';
import { rxResource, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { ArrowLeftRight, Download, FilePlus, FileText, Truck, Undo2 } from 'lucide';
import { Observable, finalize, of } from 'rxjs';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthStore } from '../../../../core/auth/auth-store';
import { errorMessage, statusOf } from '../../../../core/http/problem-detail';
import { ChipOption, FilterChips } from '../../../../shared/components/filter-chips/filter-chips';
import { Icon } from '../../../../shared/components/icon/icon';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { PageHeader } from '../../../../shared/components/page-header/page-header';
import { RangeTag } from '../../../../shared/components/range-tag/range-tag';
import { StockGauge } from '../../../../shared/components/stock-gauge/stock-gauge';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { downloadFile, filenameOf } from '../../../../shared/data-access/download-file';
import {
  ExportFormat,
  ExportService,
  exportFailure,
} from '../../../../shared/data-access/export-service';
import { STOCK_LOCATIONS } from '../../../../shared/models/stock-location';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { LocationCards } from '../../components/location-cards/location-cards';
import { RESTOCK_TITLE_ID, RestockDraft } from '../../components/restock-draft/restock-draft';
import { ThresholdAlerts } from '../../components/threshold-alerts/threshold-alerts';
import {
  LocationFilter,
  StockLevel,
  levelAt,
  quantityAt,
  segmentsOf,
  thresholdAt,
  urgencyAt,
} from '../../data-access/stock-levels';
import { RestockOrderRDto } from '../../data-access/stock-models';
import { StockService } from '../../data-access/stock-service';
import { DecimalPipe } from '../../../../shared/pipes/decimal-pipe';
import { loadedValue } from '../../../../shared/utils/loaded-value';
import { Pagination } from '../../../../shared/components/pagination/pagination';
import { pageSlice } from '../../../../shared/utils/page-slice';

/** Lignes de l'état du stock : routes jumelles `/export` et `/export/pdf` (SYS-01). */
const EXPORTABLE_STOCKS = '/api/v1/stocks/exportable';

type LevelFilter = 'ALL' | Exclude<StockLevel, 'OK'>;

/** Stocks par emplacement (STK-01 à STK-06) : projection du journal, alertes et réappro. */
@Component({
  selector: 'vvs-stock-page',
  imports: [
    DecimalPipe,
    RouterLink,
    TranslatePipe,
    AriaryPipe,
    Icon,
    PageHeader,
    ListState,
    Pagination,
    FilterChips,
    RangeTag,
    StockGauge,
    LocationCards,
    RestockDraft,
    ThresholdAlerts,
  ],
  templateUrl: './stock-page.html',
  styleUrl: './stock-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class StockPage {
  private readonly stockService = inject(StockService);
  private readonly authStore = inject(AuthStore);
  private readonly toast = inject(ToastService);
  private readonly exportService = inject(ExportService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly injector = inject(Injector);

  protected readonly icons = { ArrowLeftRight, Download, FilePlus, FileText, Truck, Undo2 };
  /** Retour de stock (TRF-03) : administrateur seulement (VTE-10). */
  /** Valeur au coût d'achat : administrateur seulement ; le serveur n'envoie pas le coût aux autres rôles. */
  protected readonly canSeeCost = this.authStore.hasPermission('stocks.value');
  protected readonly canRecordReturn = this.authStore.hasPermission('transfers.return');
  /** Transfert (TRF-03) : la vendeuse n'a pas l'écran Transferts, elle le saisit depuis les stocks. */
  protected readonly canTransfer =
    this.authStore.hasPermission('transfers.create') &&
    !this.authStore.hasPermission('transfers.read');
  /** Réception d'une livraison fournisseur (STK-06) : administrateur et vendeuse. */
  protected readonly canReceive = this.authStore.hasPermission('stocks.receive');
  protected readonly locations = STOCK_LOCATIONS;
  protected readonly stock = rxResource({ stream: () => this.stockService.list() });
  protected readonly loadedStock = computed(() => loadedValue(this.stock));
  /** Valorisation de tout le stock par emplacement (STK-03) : administrateur seulement. */
  protected readonly valuation = rxResource({
    stream: () => (this.canSeeCost ? this.stockService.valuation() : of(null)),
  });
  protected readonly totals = computed(() =>
    this.valuation.hasValue() ? this.valuation.value() : null,
  );
  /** Articles sous leur seuil (STK-04) : calculés par le serveur sur tout le stock, pas sur la page chargée. */
  protected readonly alerts = rxResource({ stream: () => this.stockService.alerts() });
  /** `value()` lève une exception tant que la ressource est en erreur : toujours passer par `hasValue()`. */
  protected readonly alertItems = computed(() =>
    this.alerts.hasValue() ? this.alerts.value().items : [],
  );
  protected readonly location = signal<LocationFilter>('ALL');
  protected readonly level = signal<LevelFilter>('ALL');
  protected readonly selection = signal<ReadonlySet<string>>(new Set());

  protected readonly rows = computed(() => {
    const location = this.location();
    return (this.loadedStock() ?? []).map((row) => ({
      ...row,
      quantity: quantityAt(row, location),
      threshold: thresholdAt(row, location),
      level: levelAt(row, location),
      urgency: urgencyAt(row, location),
      value: quantityAt(row, 'ALL') * row.unitCost,
      /** Répartition par emplacement, seulement sur la vue « Tous » (STK-02). */
      segments: location === 'ALL' ? segmentsOf(row) : [],
    }));
  });
  protected readonly visibleRows = computed(() => {
    const level = this.level();
    return this.rows()
      .filter((row) => level === 'ALL' || row.level === level)
      .sort((a, b) => a.urgency - b.urgency);
  });
  /** Les compteurs restent sur tout le stock ; seul l'affichage est découpé (SYS-15). */
  protected readonly slice = pageSlice('stocks', 20, this.visibleRows, () =>
    [this.location(), this.level()].join(),
  );
  protected readonly levelOptions = computed<readonly ChipOption<LevelFilter>[]>(() => {
    const rows = this.rows();
    return [
      { value: 'ALL', labelKey: 'stocks.level.ALL', count: rows.length },
      {
        value: 'LOW',
        labelKey: 'stocks.level.LOW',
        count: rows.filter((row) => row.level === 'LOW').length,
      },
      {
        value: 'OUT',
        labelKey: 'stocks.level.OUT',
        count: rows.filter((row) => row.level === 'OUT').length,
      },
    ];
  });
  /** Bon de réappro (STK-05) : réservé à `stocks.restock` (administrateur), le serveur décide. */
  protected readonly canRestock = computed(() => this.authStore.hasPermission('stocks.restock'));
  protected readonly generating = signal(false);
  /** Lignes du brouillon : alertes du serveur parmi les articles cochés ; un article au-dessus du seuil n'y est pas. */
  protected readonly selectedAlerts = computed(() =>
    this.alertItems().filter((alert) => this.selection().has(alert.articleId)),
  );
  /** Dernier bon généré depuis cet écran, proposé en PDF. */
  protected readonly lastOrder = signal<RestockOrderRDto | null>(null);
  protected readonly exporting = signal(false);

  protected toggle(id: string): void {
    this.selection.update((current) => {
      const next = new Set(current);
      if (!next.delete(id)) {
        next.add(id);
      }
      return next;
    });
  }

  /**
   * Bon de réappro : par défaut, tous les articles sous leur seuil selon le serveur (STK-04). Un message dit
   * pourquoi rien ne s'ouvre quand il n'y a rien à commander ou que les alertes n'ont pas été lues.
   */
  protected startRestock(): void {
    if (!this.alerts.hasValue()) {
      this.toast.show('stocks.restock.alertsUnavailable', {}, 'warning');
      return;
    }
    if (!this.alertItems().length) {
      this.toast.show('stocks.restock.nothing', {}, 'info');
      return;
    }
    this.selection.set(new Set(this.alertItems().map((alert) => alert.articleId)));
    afterNextRender(() => this.showDraft(), { injector: this.injector });
  }

  /** Le brouillon suit tout le tableau : on l'amène à l'écran, sinon le bouton semble ne rien faire. */
  private showDraft(): void {
    const title = document.getElementById(RESTOCK_TITLE_ID);
    title?.focus({ preventScroll: true });
    title?.scrollIntoView?.({ block: 'start' });
  }

  /** État de tout le stock en PDF ou Excel ; le service confirme ou signale l'échec. */
  protected exportStocks(format: ExportFormat): void {
    this.exporting.set(true);
    this.exportService
      .download(EXPORTABLE_STOCKS, format)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.exporting.set(false)),
      )
      .subscribe({ error: () => undefined });
  }

  /** PDF du brouillon affiché : aucun bon n'est créé. */
  protected exportDraft(): void {
    const ids = this.selectedAlerts().map((alert) => alert.articleId);
    this.save(this.stockService.restockDraftPdf(ids), 'brouillon.pdf');
  }

  protected exportOrder(order: RestockOrderRDto): void {
    this.save(this.stockService.restockOrderPdf(order.id), `${order.reference}.pdf`);
  }

  /** Le serveur génère le bon à partir des articles encore sous le seuil et confirme sa référence (STK-05). */
  protected validateRestock(): void {
    const ids = this.selectedAlerts().map((alert) => alert.articleId);
    this.generating.set(true);
    this.stockService
      .generateRestockOrder(ids)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.generating.set(false)),
      )
      .subscribe({
        next: (result) => {
          if (result.body) {
            const { reference, lines } = result.body;
            this.toast.show('stocks.restock.generated', { reference, count: lines.length });
            this.lastOrder.set(result.body);
          } else {
            this.toast.show('common.queuedSaved', {}, 'info');
          }
          this.selection.set(new Set());
        },
        error: (error: unknown) =>
          this.toast.show('stocks.restock.failed', { message: errorMessage(error) }, 'danger'),
      });
  }

  private save(file: Observable<HttpResponse<Blob>>, fallbackName: string): void {
    this.exporting.set(true);
    file
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.exporting.set(false)),
      )
      .subscribe({
        next: (response) => {
          downloadFile(response, fallbackName);
          this.toast.show('export.done', { filename: filenameOf(response, fallbackName) });
        },
        error: (error: unknown) => {
          const failure =
            statusOf(error) === 409
              ? { messageKey: 'stocks.restock.nothing', params: {} }
              : exportFailure(error);
          this.toast.show(failure.messageKey, failure.params, 'danger');
        },
      });
  }
}
