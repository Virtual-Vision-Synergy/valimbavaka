import { DatePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  signal,
} from '@angular/core';
import { rxResource, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FileSpreadsheet, FileText } from 'lucide';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { DateInput } from '../../../../shared/components/date-input/date-input';
import { Icon } from '../../../../shared/components/icon/icon';
import { KpiCard, KpiTrend } from '../../../../shared/components/kpi-card/kpi-card';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { PageHeader } from '../../../../shared/components/page-header/page-header';
import {
  SegmentedControl,
  SegmentOption,
} from '../../../../shared/components/segmented-control/segmented-control';
import { ExportFormat } from '../../../../shared/data-access/export-service';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { RangeDonut } from '../../components/range-donut/range-donut';
import { RevenueTrendChart } from '../../components/revenue-trend-chart/revenue-trend-chart';
import { ReferentialService } from '../../../referential/data-access/referential-service';
import { localIsoDate } from '../../../sales/data-access/sales-mapping';
import { businessDate } from '../../../../shared/models/iso-day';
import { ReportGranularity, ReportQuery, ReportRDto } from '../../data-access/report-models';
import { ReportService } from '../../data-access/report-service';
import { loadedValue } from '../../../../shared/utils/loaded-value';

const QUANTITY = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 3 });

const PERIODS: readonly SegmentOption<ReportGranularity>[] = [
  { value: 'DAY', labelKey: 'reports.period.DAY' },
  { value: 'MONTH', labelKey: 'reports.period.MONTH' },
  { value: 'YEAR', labelKey: 'reports.period.YEAR' },
];

/** Filtres du rapport : `''` = pas de restriction (tous les canaux, toutes les gammes). */
interface ReportFilter {
  readonly granularity: ReportGranularity;
  readonly date: string;
  readonly salesChannelId: string;
  readonly rangeId: string;
}

const initialFilter = (): ReportFilter => ({
  granularity: 'MONTH',
  date: localIsoDate(businessDate()),
  salesChannelId: '',
  rangeId: '',
});

/**
 * Rapports (RPT-01 à RPT-06). La synthèse (CA, ventes, panier moyen), sa comparaison à la période précédente, la
 * courbe d'évolution du CA, la répartition par gamme, le classement des articles les plus vendus et les filtres
 * période, canal et gamme sont branchés sur l'API (RPT-01 à RPT-05) ; les boutons PDF et XLSX téléchargent le
 * rapport affiché, avec les mêmes critères (RPT-06).
 */
@Component({
  selector: 'vvs-reports-page',
  imports: [
    DatePipe,
    TranslatePipe,
    AriaryPipe,
    Icon,
    KpiCard,
    ListState,
    PageHeader,
    SegmentedControl,
    RangeDonut,
    RevenueTrendChart,
    DateInput,
  ],
  templateUrl: './reports-page.html',
  styleUrl: './reports-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ReportsPage {
  /** Dates du rapport au format français, `01/12/2026`. */
  protected readonly dateFormat = 'dd/MM/yyyy';
  private readonly reportService = inject(ReportService);
  private readonly referentialService = inject(ReferentialService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly translate = inject(TranslateService);

  protected readonly icons = { FileText, FileSpreadsheet };
  protected readonly periods = PERIODS;
  protected readonly today = localIsoDate(businessDate());
  protected readonly filter = signal<ReportFilter>(initialFilter());
  protected readonly isExporting = signal(false);
  protected readonly granularity = computed(() => this.filter().granularity);
  protected readonly channels = rxResource({
    stream: () => this.referentialService.listSalesChannels(),
  });
  protected readonly loadedChannels = computed(() => loadedValue(this.channels));
  protected readonly ranges = rxResource({
    stream: () => this.referentialService.listProductRanges(),
  });
  protected readonly loadedRanges = computed(() => loadedValue(this.ranges));
  protected readonly summary = rxResource({
    params: () => toQuery(this.filter()),
    stream: ({ params }) => this.reportService.get(params),
  });
  protected readonly loadedSummary = computed(() => loadedValue(this.summary));
  protected readonly dirty = computed(() => {
    const { salesChannelId, rangeId } = this.filter();
    return salesChannelId !== '' || rangeId !== '';
  });

  protected setGranularity(granularity: ReportGranularity): void {
    this.filter.update((current) => ({ ...current, granularity }));
  }

  protected setDate(date: string): void {
    this.filter.update((current) => ({ ...current, date: date || this.today }));
  }

  protected setFilter(key: 'salesChannelId' | 'rangeId', value: string): void {
    this.filter.update((current) => ({ ...current, [key]: value }));
  }

  protected reset(): void {
    this.filter.update((current) => ({ ...current, salesChannelId: '', rangeId: '' }));
  }

  /**
   * Télécharge le rapport affiché (période, date, canal et gamme courants) ; le service d'export confirme la
   * génération du fichier, ou signale l'échec, par une notification.
   */
  protected exportAs(format: ExportFormat): void {
    this.isExporting.set(true);
    this.reportService
      .export(toQuery(this.filter()), format)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isExporting.set(false)),
      )
      .subscribe({ error: () => undefined });
  }

  /** Badge de variation en % ; `null` = pas de période précédente à comparer (pas de pourcentage). */
  protected trend(variation: number | null): KpiTrend {
    if (variation === null) {
      return { tone: 'muted', label: this.translate.instant('reports.variation.none') };
    }
    const magnitude = Math.abs(variation).toFixed(1).replace('.', ',');
    if (variation === 0) {
      return { tone: 'muted', label: `${magnitude} %` };
    }
    const sign = variation > 0 ? '+' : '−';
    return { tone: variation > 0 ? 'success' : 'danger', label: `${sign}${magnitude} %` };
  }

  /** Au moins une gamme a un montant, même si les avoirs ramènent leur total à 0 ou en dessous. */
  protected hasRanges(report: ReportRDto): boolean {
    return report.ranges.items.some((range) => range.revenue !== 0);
  }

  /** Quantité vendue : séparateur français, jusqu'à 3 décimales (les articles se vendent aussi au poids). */
  protected quantity(value: number): string {
    return QUANTITY.format(value);
  }

  /** Part du CA en %, une décimale fixe (« 9,1 % »). */
  protected percent(value: number): string {
    return `${value.toFixed(1).replace('.', ',')} %`;
  }
}

function toQuery(filter: ReportFilter): ReportQuery {
  return {
    granularity: filter.granularity,
    date: filter.date,
    salesChannelId: filter.salesChannelId,
    rangeId: filter.rangeId,
  };
}
