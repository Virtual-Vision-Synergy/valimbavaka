import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { KpiCard, KpiTrend } from '../../../../shared/components/kpi-card/kpi-card';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { signed } from '../../../../shared/utils/signed-number';
import { PeriodKpiRDto, PeriodKpisRDto } from '../../data-access/dashboard-period-models';

/** Évolution d'un chiffre ; `rising` = tonalité d'une hausse. Rien si l'ancien chiffre ne se compare pas. */
function trend(kpi: PeriodKpiRDto, rising: 'success' | 'danger'): KpiTrend | undefined {
  if (!kpi.changePercent) {
    return undefined;
  }
  const falling = rising === 'success' ? 'danger' : 'success';
  return {
    tone: kpi.changePercent > 0 ? rising : falling,
    label: `${signed(kpi.changePercent)} %`,
  };
}

/** Chiffres de la période (DSH-05) : chiffre d'affaires, dépenses, net, ventes et panier moyen, comparés à l'avant. */
@Component({
  selector: 'vvs-period-kpis',
  imports: [TranslatePipe, KpiCard, AriaryPipe],
  templateUrl: './period-kpis.html',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PeriodKpis {
  readonly kpis = input.required<PeriodKpisRDto>();

  /** Les trois montants ; une hausse des dépenses n'est pas une bonne nouvelle. */
  protected readonly amounts = computed(() => {
    const { revenue, expenses, net } = this.kpis();
    return [
      { labelKey: 'dashboard.kpi.revenue', kpi: revenue, trend: trend(revenue, 'success') },
      { labelKey: 'dashboard.period.expenses', kpi: expenses, trend: trend(expenses, 'danger') },
      { labelKey: 'dashboard.period.net', kpi: net, trend: trend(net, 'success') },
    ];
  });
  protected readonly salesTrend = computed(() => trend(this.kpis().salesCount, 'success'));
}
