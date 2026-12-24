import { HttpParams } from '@angular/common/http';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  input,
  linkedSignal,
  signal,
} from '@angular/core';
import { rxResource, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { Download } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { AuthStore } from '../../../../core/auth/auth-store';
import { LanguageService } from '../../../../core/i18n/language-service';
import { Icon } from '../../../../shared/components/icon/icon';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { PageHeader } from '../../../../shared/components/page-header/page-header';
import { Pagination } from '../../../../shared/components/pagination/pagination';
import { StatusBadge } from '../../../../shared/components/status-badge/status-badge';
import { ExportFormat, ExportService } from '../../../../shared/data-access/export-service';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { ShortDatePipe } from '../../../../shared/pipes/short-date-pipe';
import { Tone } from '../../../../shared/models/tone';
import { CommissionStatus } from '../../data-access/commission-models';
import { daysLeftInMonth, monthKey, monthRange } from '../../data-access/commission-months';
import { businessDate } from '../../../../shared/models/iso-day';
import { CommissionService } from '../../data-access/commission-service';
import { DecimalPipe } from '../../../../shared/pipes/decimal-pipe';
import { loadedValue } from '../../../../shared/utils/loaded-value';
import { rememberedPageSize } from '../../../../shared/utils/page-size';

/** Circonférence du cercle de progression (rayon 52). */
const RING_CIRCUMFERENCE = 2 * Math.PI * 52;
const MONTH_COUNT = 12;
const ROUND_TO = 1000;
/** Vendeuses proposées à l'administrateur en une page : le maximum accepté par l'API. */
const SELLER_PAGE_SIZE = 100;

const STATUS_TONES: Readonly<Record<CommissionStatus, Tone>> = {
  CALCULATED: 'warning',
  VALIDATED: 'success',
  CANCELLED: 'muted',
};

/**
 * Mes commissions (COM-04) : commission du mois, avancement vers l'objectif mensuel de la fiche utilisateur et détail
 * par vente. Une vendeuse voit les siennes (le serveur impose son identifiant) ; l'administrateur choisit une des
 * vendeuses commissionnées du mois (`?sellerId=`, aussi rempli depuis « Commissions calculées »).
 * COM-05 : le relevé du mois s'exporte (Excel, PDF), sans les commissions annulées.
 */
@Component({
  selector: 'vvs-commissions-page',
  imports: [
    DecimalPipe,
    TranslatePipe,
    AriaryPipe,
    ShortDatePipe,
    Icon,
    ListState,
    PageHeader,
    Pagination,
    StatusBadge,
  ],
  templateUrl: './commissions-page.html',
  styleUrl: './commissions-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CommissionsPage {
  private readonly commissionService = inject(CommissionService);
  private readonly exportService = inject(ExportService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly language = inject(LanguageService);
  private readonly router = inject(Router);
  protected readonly isAdministrator = inject(AuthStore).hasPermission('commissions.read-all');

  /** Paramètres d'URL (liaison des entrées du routeur) : vendeuse et mois choisis par l'administrateur. */
  readonly sellerId = input<string | undefined>();
  readonly month = input<string | undefined>();

  protected readonly icons = { Download };
  protected readonly tones = STATUS_TONES;
  protected readonly circumference = RING_CIRCUMFERENCE;
  protected readonly pageSize = rememberedPageSize('commission-lines', 20);
  protected readonly page = signal(1);
  protected readonly isExporting = signal(false);
  private readonly chosenMonth = signal<string | null>(null);
  protected readonly selectedMonth = computed(
    () => this.chosenMonth() ?? this.month() ?? monthKey(businessDate(), 0),
  );
  /** Vendeuses qui ont une commission sur le mois affiché ; demandées par l'administrateur seulement. */
  protected readonly sellers = rxResource({
    params: () => (this.isAdministrator ? monthRange(this.selectedMonth()) : undefined),
    stream: ({ params }) =>
      this.commissionService.sellers({ page: 1, size: SELLER_PAGE_SIZE }, params.from, params.to),
  });

  /** Sans vendeuse dans l'URL, la page s'ouvre sur la première du mois, et la garde quand le mois change. */
  private readonly firstSeller = linkedSignal<string | undefined, string | undefined>({
    source: () => loadedValue(this.sellers)?.items[0]?.sellerId,
    computation: (first, previous) => previous?.value ?? first,
  });
  protected readonly shownSeller = computed(() => this.sellerId() ?? this.firstSeller());
  /** Aucune vendeuse à montrer (liste en cours ou vide) ; pour une vendeuse, le serveur impose la sienne. */
  protected readonly needsSeller = computed(() => this.isAdministrator && !this.shownSeller());

  protected readonly followUp = rxResource({
    params: () =>
      this.needsSeller()
        ? undefined
        : { month: this.selectedMonth(), sellerId: this.requestedSeller() },
    stream: ({ params }) => this.commissionService.followUp(params.month, params.sellerId),
  });
  protected readonly loadedFollowUp = computed(() => loadedValue(this.followUp));
  protected readonly lines = rxResource({
    params: () =>
      this.needsSeller()
        ? undefined
        : {
            month: this.selectedMonth(),
            sellerId: this.requestedSeller(),
            page: this.page(),
            size: this.pageSize(),
          },
    stream: ({ params }) =>
      this.commissionService.followUpLines(
        { page: params.page, size: params.size },
        params.month,
        params.sellerId,
      ),
  });
  protected readonly loadedLines = computed(() => loadedValue(this.lines));

  protected readonly months = computed(() => {
    const today = businessDate();
    const values = Array.from({ length: MONTH_COUNT }, (_, index) => monthKey(today, -index));
    const chosen = this.selectedMonth();
    return (values.includes(chosen) ? values : [chosen, ...values]).map((value) => ({
      value,
      label: this.monthLabel(value),
    }));
  });
  /** La vendeuse affichée reste proposée même sans commission ce mois-ci. */
  protected readonly sellerOptions = computed(() => {
    const listed = this.sellers.hasValue() ? this.sellers.value().items : [];
    const options = listed.map(({ sellerId, sellerName }) => ({ sellerId, sellerName }));
    const shown = this.followUp.hasValue() ? this.loadedFollowUp() : undefined;
    return !shown || options.some((option) => option.sellerId === shown.sellerId)
      ? options
      : [{ sellerId: shown.sellerId, sellerName: shown.sellerName }, ...options];
  });
  /** Part de l'objectif atteinte, en pourcentage entier ; peut dépasser 100. */
  protected readonly percent = computed(() => {
    const value = this.loadedFollowUp()?.targetProgressPercent;
    return value === null || value === undefined ? null : Math.round(value);
  });
  protected readonly ringPercent = computed(() => Math.min(100, this.percent() ?? 0));
  protected readonly remaining = computed(() => {
    const data = this.loadedFollowUp();
    const days = daysLeftInMonth(this.selectedMonth(), businessDate());
    if (!data || data.monthlyTarget === null || days === 0) {
      return null;
    }
    const left = Math.max(0, data.monthlyTarget - data.revenue);
    return left === 0
      ? null
      : { left, days, perDay: Math.round(left / days / ROUND_TO) * ROUND_TO };
  });

  protected selectMonth(value: string): void {
    this.chosenMonth.set(value);
    this.page.set(1);
  }

  /** La vendeuse et le mois restent dans l'URL : le suivi se partage et le retour arrière fonctionne. */
  protected selectSeller(sellerId: string): void {
    this.page.set(1);
    void this.router.navigate(['/commissions'], {
      queryParams: { sellerId, month: this.selectedMonth() },
    });
  }

  /**
   * Télécharge le relevé du mois affiché (COM-05) : le serveur impose la vendeuse connectée, l'administrateur désigne
   * la sienne. Le service d'export confirme la génération du fichier (ou l'échec) par une notification.
   */
  protected exportStatement(format: ExportFormat): void {
    let params = new HttpParams().set('month', this.selectedMonth());
    const sellerId = this.requestedSeller();
    if (sellerId) {
      params = params.set('sellerId', sellerId);
    }
    this.isExporting.set(true);
    this.exportService
      .download('/api/v1/commissions/follow-up/statement', format, params)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isExporting.set(false)),
      )
      .subscribe({ error: () => undefined });
  }

  protected monthLabel(value: string): string {
    const label = new Intl.DateTimeFormat(this.language.current(), {
      month: 'long',
      year: 'numeric',
    }).format(new Date(`${value}-01T12:00:00`));
    return label.charAt(0).toUpperCase() + label.slice(1);
  }

  /** Une vendeuse n'envoie jamais de vendeuse : le serveur impose la sienne. */
  private requestedSeller(): string | undefined {
    return this.isAdministrator ? this.shownSeller() : undefined;
  }
}
