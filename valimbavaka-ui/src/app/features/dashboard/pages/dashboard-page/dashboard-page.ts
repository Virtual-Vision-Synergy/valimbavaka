import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  linkedSignal,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { Router, RouterLink } from '@angular/router';
import { Lock } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthStore } from '../../../../core/auth/auth-store';
import { HasPermissionDirective } from '../../../../core/auth/has-permission-directive';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { PageHeader } from '../../../../shared/components/page-header/page-header';
import { Stepper } from '../../../../shared/components/stepper/stepper';
import { TabItem, Tabs } from '../../../../shared/components/tabs/tabs';
import { ActivityFeedCard } from '../../components/activity-feed-card/activity-feed-card';
import { DashboardHero } from '../../components/dashboard-hero/dashboard-hero';
import { DashboardKpis } from '../../components/dashboard-kpis/dashboard-kpis';
import { MyCommissionCard } from '../../components/my-commission-card/my-commission-card';
import { RevenueChartCard } from '../../components/revenue-chart-card/revenue-chart-card';
import { RevenueSplitCard } from '../../components/revenue-split-card/revenue-split-card';
import { StockAlertsCard } from '../../components/stock-alerts-card/stock-alerts-card';
import { TopArticlesCard } from '../../components/top-articles-card/top-articles-card';
import { DashboardService } from '../../data-access/dashboard-service';
import { daySteps } from '../../data-access/day-steps';
import { monthKey } from '../../../commissions/data-access/commission-months';
import { CommissionService } from '../../../commissions/data-access/commission-service';
import { DayLiveService } from '../../../day/data-access/day-live-service';
import { localIsoDate } from '../../../sales/data-access/sales-mapping';
import { businessDate } from '../../../../shared/models/iso-day';
import { StockService } from '../../../stocks/data-access/stock-service';
import { Icon } from '../../../../shared/components/icon/icon';

export type DashboardTab = 'overview' | 'analysis';

const TABS: readonly TabItem<DashboardTab>[] = [
  { id: 'overview', labelKey: 'dashboard.tab.overview' },
  { id: 'analysis', labelKey: 'dashboard.tab.analysis' },
];

/**
 * Tableau de bord. Administrateur (`reports.read`) : cockpit du jour (DSH-01 à DSH-04), un appel par bloc (4
 * indicateurs, cadre de la journée et du mois, CA sur 7 jours, répartition du CA, activité du jour, alertes de stock),
 * donc un bloc en échec n'empêche pas les autres. Vendeuse : raccourcis, suivi de sa commission et alertes de stock.
 */
@Component({
  selector: 'vvs-dashboard-page',
  imports: [
    RouterLink,
    TranslatePipe,
    HasPermissionDirective,
    PageHeader,
    ListState,
    Tabs,
    Stepper,
    DashboardHero,
    DashboardKpis,
    MyCommissionCard,
    RevenueChartCard,
    RevenueSplitCard,
    StockAlertsCard,
    ActivityFeedCard,
    TopArticlesCard,
    Icon,
  ],
  templateUrl: './dashboard-page.html',
  styleUrl: './dashboard-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DashboardPage {
  protected readonly icons = { Lock };
  private readonly router = inject(Router);
  private readonly authStore = inject(AuthStore);
  private readonly dashboardService = inject(DashboardService);
  private readonly stockService = inject(StockService);
  private readonly dayLiveService = inject(DayLiveService);
  private readonly commissionService = inject(CommissionService);

  /** Paramètre `?tab=` (lien partageable vers un onglet). */
  readonly tab = input<string>();

  protected readonly tabs = TABS;
  protected readonly selectedTab = linkedSignal<DashboardTab>(() =>
    this.tab() === 'analysis' ? 'analysis' : 'overview',
  );
  /** Les indicateurs du jour sont ceux de l'administrateur : le serveur refuse les autres rôles (403). */
  protected readonly canSeeCockpit = computed(() => this.authStore.hasPermission('reports.read'));
  protected readonly dashboard = rxResource({
    params: () => (this.canSeeCockpit() ? true : undefined),
    stream: () => this.dashboardService.get(),
  });
  protected readonly dashboardValue = computed(() =>
    this.dashboard.hasValue() ? this.dashboard.value() : undefined,
  );
  protected readonly dashboardFailed = computed(() => this.dashboard.status() === 'error');
  /** État de la journée et résultats du mois, lus à part des indicateurs. */
  protected readonly overview = rxResource({
    params: () => (this.canSeeCockpit() ? true : undefined),
    stream: () => this.dashboardService.overview(),
  });
  protected readonly overviewValue = computed(() =>
    this.overview.hasValue() ? this.overview.value() : undefined,
  );
  protected readonly overviewFailed = computed(() => this.overview.status() === 'error');
  /** Activité du jour : même flux que « Suivi de la journée » (JR-03). */
  protected readonly live = rxResource({
    params: () => (this.canSeeCockpit() ? true : undefined),
    stream: () => this.dayLiveService.live(),
  });
  protected readonly liveValue = computed(() =>
    this.live.hasValue() ? this.live.value() : undefined,
  );
  protected readonly liveFailed = computed(() => this.live.status() === 'error');
  /** CA des 7 derniers jours (DSH-02), lu à part de l'agrégat : un échec n'empêche pas le reste de s'afficher. */
  protected readonly revenueTrend = rxResource({
    params: () => (this.canSeeCockpit() ? true : undefined),
    stream: () => this.dashboardService.revenueTrend(),
  });
  protected readonly revenueTrendValue = computed(() =>
    this.revenueTrend.hasValue() ? this.revenueTrend.value() : undefined,
  );
  protected readonly revenueTrendFailed = computed(() => this.revenueTrend.status() === 'error');
  /** Répartition du CA du jour (DSH-04), lue à part de l'agrégat : un échec n'empêche pas le reste de s'afficher. */
  protected readonly revenueSplit = rxResource({
    params: () => (this.canSeeCockpit() ? true : undefined),
    stream: () => this.dashboardService.revenueSplit(),
  });
  protected readonly revenueSplitValue = computed(() =>
    this.revenueSplit.hasValue() ? this.revenueSplit.value() : undefined,
  );
  protected readonly revenueSplitFailed = computed(() => this.revenueSplit.status() === 'error');
  /** Commission du mois de la vendeuse ; l'administrateur n'en a pas, il a l'écran des commissions. */
  protected readonly canSeeCommission = computed(
    () => !this.canSeeCockpit() && this.authStore.hasPermission('commissions.read'),
  );
  protected readonly commission = rxResource({
    params: () => (this.canSeeCommission() ? monthKey(businessDate(), 0) : undefined),
    stream: ({ params }) => this.commissionService.followUp(params),
  });
  protected readonly commissionValue = computed(() =>
    this.commission.hasValue() ? this.commission.value() : undefined,
  );
  protected readonly commissionFailed = computed(() => this.commission.status() === 'error');
  /** Date de la journée du serveur, celle du poste tant qu'elle n'est pas lue. */
  protected readonly date = computed(
    () => this.overviewValue()?.businessDate ?? localIsoDate(businessDate()),
  );
  protected readonly firstName = computed(() => this.authStore.currentUser()?.firstName ?? '');
  /** Alertes de stock (DSH-03) : réservées à `stocks.read`, sinon aucun appel (le livreur n'y a pas droit). */
  protected readonly canSeeStockAlerts = computed(() =>
    this.authStore.hasPermission('stocks.read'),
  );
  /**
   * Articles sous leur seuil (STK-04), lus à part de l'agrégat du cockpit (DSH-01) : un échec n'empêche pas
   * le reste du cockpit de s'afficher. `params` indéfini = ressource au repos, aucune requête.
   */
  protected readonly stockAlerts = rxResource({
    params: () => (this.canSeeStockAlerts() ? true : undefined),
    stream: () => this.stockService.alerts(),
  });
  protected readonly stockAlertsPage = computed(() =>
    this.stockAlerts.hasValue() ? this.stockAlerts.value() : undefined,
  );
  protected readonly stockAlertsFailed = computed(() => this.stockAlerts.status() === 'error');
  /** Étapes de la journée : attendent l'état de la journée et les compteurs du jour. */
  protected readonly steps = computed(() => {
    const day = this.overviewValue()?.day;
    const live = this.dashboardValue();
    return day && live ? daySteps(day, live) : undefined;
  });
  protected readonly stepsFailed = computed(() => this.overviewFailed() || this.dashboardFailed());

  /** Relit seulement ce qui a échoué. */
  protected retrySteps(): void {
    if (this.overviewFailed()) {
      this.overview.reload();
    }
    if (this.dashboardFailed()) {
      this.dashboard.reload();
    }
  }

  protected selectTab(tab: DashboardTab): void {
    this.selectedTab.set(tab);
    void this.router.navigate([], {
      queryParams: { tab },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }
}
