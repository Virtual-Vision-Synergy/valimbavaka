import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { LanguageService } from '../../../../core/i18n/language-service';
import { formatAriary } from '../../../../shared/pipes/ariary-pipe';
import { ReportGranularity, ReportTrendPointRDto } from '../../data-access/report-models';
import { formatDay } from '../../../../shared/utils/format-date';

/** Hauteur de repère « jolie » au-dessus du maximum (pas de 500 k, 1 M, 5 M…). */
function niceMax(value: number): number {
  const step = 10 ** Math.floor(Math.log10(Math.max(value, 1)));
  return Math.ceil(value / step) * step;
}

/** Une barre de la courbe : libellé court sous la barre, libellé complet pour le tableau, jour courant. */
interface ChartBar {
  readonly key: string;
  readonly short: string;
  readonly long: string;
  readonly revenue: number;
  readonly today: boolean;
}

/**
 * Courbe du chiffre d'affaires de la période (RPT-03) : une barre par jour (jour ou mois) ou par mois (année), les
 * jours sans vente valent 0 et un jour où les avoirs dépassent les ventes descend sous la ligne de 0. Décoratif pour
 * les lecteurs d'écran, qui lisent le tableau de données équivalent (WCAG 1.1.1) ; défilement horizontal sur mobile.
 */
@Component({
  selector: 'vvs-revenue-trend-chart',
  imports: [TranslatePipe],
  templateUrl: './revenue-trend-chart.html',
  styleUrl: './revenue-trend-chart.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RevenueTrendChart {
  private readonly language = inject(LanguageService);

  readonly caption = input.required<string>();
  readonly points = input.required<readonly ReportTrendPointRDto[]>();
  readonly granularity = input.required<ReportGranularity>();
  /** Aujourd'hui (`yyyy-MM-dd`) : met en valeur le jour (ou le mois) en cours. */
  readonly today = input.required<string>();
  readonly revenueLabel = input.required<string>();

  protected readonly bars = computed<readonly ChartBar[]>(() => {
    const yearly = this.granularity() === 'YEAR';
    const current = yearly ? this.today().slice(0, 7) : this.today();
    const locale = this.language.current();
    const short = new Intl.DateTimeFormat(locale, { month: 'short', timeZone: 'UTC' });
    const long = new Intl.DateTimeFormat(locale, {
      month: 'long',
      year: 'numeric',
      timeZone: 'UTC',
    });
    return this.points().map((point) => {
      const date = new Date(`${point.date}T00:00:00Z`);
      return {
        key: point.date,
        short: yearly ? short.format(date) : String(date.getUTCDate()),
        long: yearly ? long.format(date) : formatDay(point.date),
        revenue: point.revenue,
        today: (yearly ? point.date.slice(0, 7) : point.date) === current,
      };
    });
  });
  /** Échelle : de 0 au plus haut jour, ou sous 0 quand les avoirs d'un jour dépassent ses ventes. */
  private readonly scale = computed(() => {
    const revenues = this.points().map((point) => point.revenue);
    const highest = Math.max(...revenues, 0);
    const lowest = Math.min(...revenues, 0);
    const min = lowest < 0 ? -niceMax(-lowest) : 0;
    return { min, max: highest > 0 || min === 0 ? niceMax(Math.max(highest, 1)) : 0 };
  });
  protected readonly ticks = computed(() => {
    const { min, max } = this.scale();
    const values =
      min < 0 ? [min, 0, max / 2, max] : [0, 0.25, 0.5, 0.75, 1].map((ratio) => max * ratio);
    return [...new Set(values)].map((value) => ({
      value,
      bottom: this.height(value - min),
      label: value === 0 ? '0' : formatAriary(value, 'compact'),
    }));
  });

  /** Hauteur d'un montant (sans son signe) en % du graphique. */
  protected height(amount: number): number {
    const { min, max } = this.scale();
    return (Math.abs(amount) / (max - min)) * 100;
  }

  /** Bas de la barre en % : la ligne de 0, ou le montant lui-même s'il est négatif. */
  protected bottom(revenue: number): number {
    return this.height(Math.min(revenue, 0) - this.scale().min);
  }

  protected format(value: number): string {
    return formatAriary(Math.round(value));
  }
}
