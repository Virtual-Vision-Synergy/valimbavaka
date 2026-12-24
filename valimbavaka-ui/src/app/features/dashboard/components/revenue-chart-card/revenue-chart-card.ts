import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { LanguageService } from '../../../../core/i18n/language-service';
import { BarChart, ChartBar, ChartTick } from '../../../../shared/components/bar-chart/bar-chart';
import { AriaryPipe, formatAriary } from '../../../../shared/pipes/ariary-pipe';
import { formatDay, formatWeekday } from '../../../../shared/utils/format-date';
import { ReportTrendPointRDto } from '../../../reports/data-access/report-models';

/** Nombre de graduations visé sur l'axe vertical. */
const TARGET_TICKS = 4;
const NICE_STEPS = [1, 2, 5, 10];

/** Pas « rond » (1, 2 ou 5 × une puissance de dix) donnant environ 4 graduations ; 0,5 M quand tout est à 0. */
function tickStep(max: number): number {
  if (max <= 0) {
    return 500_000;
  }
  const raw = max / TARGET_TICKS;
  const magnitude = 10 ** Math.floor(Math.log10(raw));
  return (NICE_STEPS.find((factor) => factor * magnitude >= raw) ?? 10) * magnitude;
}

/** Montant court : « 1,28 M » dès un million, « 640 k » en dessous, « 0 » pour un jour sans vente. */
function shortAmount(amount: number): string {
  if (amount === 0) {
    return '0';
  }
  return formatAriary(amount, Math.abs(amount) >= 1_000_000 ? 'compact' : 'kilo');
}

/** Au-delà d'une semaine, les barres se serrent : la valeur passe dans l'infobulle, une date sur quelques-unes. */
const WIDE_BARS = 7;
/** Au-delà de deux mois, une barre par mois. */
const MAX_DAILY_BARS = 62;

/** Jours consécutifs réunis sous une barre : un jour, ou la partie d'un mois comprise dans la période. */
interface Bucket {
  readonly from: string;
  readonly to: string;
  readonly revenue: number;
}

function byMonth(points: readonly ReportTrendPointRDto[]): Bucket[] {
  const months = new Map<string, Bucket>();
  for (const { date, revenue } of points) {
    const month = date.slice(0, 7);
    const known = months.get(month);
    months.set(month, {
      from: known?.from ?? date,
      to: date,
      revenue: (known?.revenue ?? 0) + revenue,
    });
  }
  return [...months.values()];
}

/**
 * Chiffre d'affaires de la période (DSH-05) : une barre par jour, ou par mois au-delà de deux mois ; aujourd'hui est
 * mis en avant et la valeur exacte est dans l'infobulle au survol.
 */
@Component({
  selector: 'vvs-revenue-chart-card',
  imports: [TranslatePipe, BarChart, AriaryPipe],
  templateUrl: './revenue-chart-card.html',
  styleUrl: './revenue-chart-card.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RevenueChartCard {
  private readonly language = inject(LanguageService);
  private readonly translate = inject(TranslateService);

  /** Un point par jour de la période, le plus ancien d'abord. */
  readonly points = input.required<readonly ReportTrendPointRDto[]>();
  /** Jour de la boutique (AAAA-MM-JJ). */
  readonly today = input.required<string>();

  protected readonly monthly = computed(() => this.points().length > MAX_DAILY_BARS);
  protected readonly total = computed(() =>
    this.points().reduce((sum, point) => sum + point.revenue, 0),
  );
  protected readonly average = computed(() =>
    Math.round(this.total() / Math.max(this.points().length, 1)),
  );
  private readonly buckets = computed<Bucket[]>(() =>
    this.monthly()
      ? byMonth(this.points())
      : this.points().map(({ date, revenue }) => ({ from: date, to: date, revenue })),
  );
  protected readonly dense = computed(() => this.buckets().length > WIDE_BARS);
  protected readonly showsToday = computed(
    () => !this.monthly() && this.points().some((point) => point.date === this.today()),
  );
  protected readonly bars = computed<ChartBar[]>(() => {
    const buckets = this.buckets();
    const step = Math.ceil(buckets.length / WIDE_BARS);
    return buckets.map((bucket, index) => ({
      label: this.monthly() ? formatDay(bucket.from).slice(3) : formatDay(bucket.from),
      axisLabel: (buckets.length - 1 - index) % step === 0 ? this.axisLabel(bucket) : '',
      value: bucket.revenue,
      display: shortAmount(bucket.revenue),
      highlight: this.showsToday() && bucket.from === this.today(),
      tooltip: this.tooltip(bucket),
    }));
  });
  protected readonly ticks = computed<ChartTick[]>(() => {
    const revenues = this.buckets().map((bucket) => bucket.revenue);
    const highest = Math.max(...revenues, 0);
    // Un jour dont les avoirs dépassent les ventes descend sous 0.
    const deepest = Math.max(...revenues.map((revenue) => -revenue), 0);
    const step = tickStep(Math.max(highest, deepest));
    const below = Math.ceil(deepest / step);
    const above = Math.ceil(highest / step) || (below ? 0 : 1);
    return Array.from({ length: above + below + 1 }, (_, i) => (above - i) * step).map((value) => ({
      value,
      label: shortAmount(value),
    }));
  });

  /** « 10/11 » sous un jour, « 11/2026 » sous un mois. */
  private axisLabel(bucket: Bucket): string {
    const day = formatDay(bucket.from);
    return this.monthly() ? day.slice(3) : day.slice(0, 5);
  }

  private tooltip(bucket: Bucket): string {
    const amount = formatAriary(bucket.revenue);
    return this.monthly()
      ? this.translate.instant('dashboard.chart.tooltipMonth', {
          from: formatDay(bucket.from),
          to: formatDay(bucket.to),
          amount,
        })
      : this.translate.instant('dashboard.chart.tooltip', {
          date: formatWeekday(bucket.from, this.language.current()),
          amount,
        });
  }
}
