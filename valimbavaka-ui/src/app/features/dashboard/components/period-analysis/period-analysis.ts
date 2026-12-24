import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  linkedSignal,
  output,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { TranslatePipe } from '@ngx-translate/core';
import { DateInput } from '../../../../shared/components/date-input/date-input';
import { ChipOption, FilterChips } from '../../../../shared/components/filter-chips/filter-chips';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { businessToday } from '../../../../shared/models/iso-day';
import { formatDay } from '../../../../shared/utils/format-date';
import { loadedValue } from '../../../../shared/utils/loaded-value';
import {
  DashboardPeriod,
  PERIOD_SHORTCUTS,
  PeriodShortcut,
  periodProblem,
  readPeriod,
  shortcutPeriod,
} from '../../data-access/dashboard-period';
import { DashboardService } from '../../data-access/dashboard-service';
import { PeriodKpis } from '../period-kpis/period-kpis';
import { RevenueChartCard } from '../revenue-chart-card/revenue-chart-card';
import { RevenueSplitCard } from '../revenue-split-card/revenue-split-card';
import { TopArticlesCard } from '../top-articles-card/top-articles-card';

/** `custom` : dates saisies à la main, aucun raccourci allumé. */
type ShortcutChoice = PeriodShortcut | 'custom';

const SHORTCUTS: readonly ChipOption<ShortcutChoice>[] = PERIOD_SHORTCUTS.map((value) => ({
  value,
  labelKey: `dashboard.period.${value}`,
}));

function samePeriod(a: DashboardPeriod | undefined, b: DashboardPeriod | undefined): boolean {
  return a?.from === b?.from && a?.to === b?.to;
}

/**
 * Analyse des jours choisis (DSH-05) : dates ou raccourci, puis chiffres comparés à la période d'avant, courbe,
 * répartition et classements, lus en un seul appel. Une période refusée par le serveur (à l'envers, trop longue) n'est
 * pas envoyée. La période vit dans l'adresse de la page, qui la reçoit par `periodChange`.
 */
@Component({
  selector: 'vvs-period-analysis',
  imports: [
    TranslatePipe,
    DateInput,
    FilterChips,
    ListState,
    PeriodKpis,
    RevenueChartCard,
    RevenueSplitCard,
    TopArticlesCard,
  ],
  templateUrl: './period-analysis.html',
  styleUrl: './period-analysis.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PeriodAnalysis {
  private readonly dashboardService = inject(DashboardService);

  /** Dates de l'adresse (`?from=&to=`) ; absentes ou illisibles : les 7 derniers jours. */
  readonly from = input<string>();
  readonly to = input<string>();
  readonly periodChange = output<DashboardPeriod>();

  protected readonly shortcuts = SHORTCUTS;
  protected readonly period = linkedSignal(() => readPeriod(this.from(), this.to()));
  protected readonly problem = computed(() => periodProblem(this.period()));
  /** Relu à chaque changement de période : la page peut rester ouverte après minuit. */
  protected readonly today = computed(() => {
    this.period();
    return businessToday();
  });
  protected readonly shortcut = computed<ShortcutChoice>(
    () =>
      PERIOD_SHORTCUTS.find((shortcut) =>
        samePeriod(shortcutPeriod(shortcut, this.today()), this.period()),
      ) ?? 'custom',
  );

  private readonly requested = computed(() => (this.problem() ? undefined : this.period()), {
    equal: samePeriod,
  });
  protected readonly analysis = rxResource({
    params: () => this.requested(),
    stream: ({ params }) => this.dashboardService.period(params),
  });
  protected readonly data = computed(() => loadedValue(this.analysis));
  protected readonly failed = computed(() => this.analysis.status() === 'error');
  /** Dates comparées, une seule pour une période d'un jour. */
  protected readonly comparison = computed(() => {
    const data = this.data();
    if (!data) {
      return undefined;
    }
    const params = { from: formatDay(data.previousFrom), to: formatDay(data.previousTo) };
    const key = params.from === params.to ? 'compareDay' : 'compare';
    return { key: `dashboard.period.${key}`, params };
  });

  protected chooseShortcut(shortcut: ShortcutChoice): void {
    if (shortcut !== 'custom') {
      this.choose(shortcutPeriod(shortcut));
    }
  }

  protected choose(change: Partial<DashboardPeriod>): void {
    const period = { ...this.period(), ...change };
    this.period.set(period);
    if (!periodProblem(period)) {
      this.periodChange.emit(period);
    }
  }
}
