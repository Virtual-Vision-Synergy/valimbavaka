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
import { expectedCashOf } from '../../../day/data-access/closing-cash-state';
import { DayService } from '../../../day/data-access/day-service';
import { ReferentialService } from '../../../referential/data-access/referential-service';
import { tillsOf } from '../../../referential/data-access/tills';
import { WithdrawalCancelDialog } from '../../components/withdrawal-cancel-dialog/withdrawal-cancel-dialog';
import { WithdrawalForm } from '../../components/withdrawal-form/withdrawal-form';
import {
  WITHDRAWAL_MAX_DAYS,
  WithdrawalFilter,
  WithdrawalRDto,
} from '../../data-access/withdrawal-models';
import { WithdrawalService } from '../../data-access/withdrawal-service';
import { rememberedPageSize } from '../../../../shared/utils/page-size';

const DAY_MS = 24 * 60 * 60 * 1000;

/**
 * Décaissements (DEP-02) : les espèces de la caisse remises au chef, à part des dépenses. Saisie sur la journée du
 * jour, liste paginée par le serveur, total et export de la période (aujourd'hui par défaut).
 */
@Component({
  selector: 'vvs-withdrawals-page',
  imports: [
    TranslatePipe,
    AriaryPipe,
    ShortDatePipe,
    Icon,
    ListState,
    PageHeader,
    Pagination,
    StatusBadge,
    WithdrawalForm,
    WithdrawalCancelDialog,
    DateInput,
  ],
  templateUrl: './withdrawals-page.html',
  styleUrl: './withdrawals-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class WithdrawalsPage {
  private readonly withdrawalService = inject(WithdrawalService);
  private readonly referentialService = inject(ReferentialService);
  private readonly dayService = inject(DayService);
  private readonly auth = inject(AuthStore);
  private readonly toast = inject(ToastService);

  protected readonly canCreate = this.auth.hasPermission('withdrawals.create');
  protected readonly canCancel = this.auth.hasPermission('withdrawals.cancel');
  protected readonly icons = { Download };
  protected readonly pageSize = rememberedPageSize('withdrawals', 10);
  protected readonly from = signal(businessToday());
  protected readonly to = signal(businessToday());
  protected readonly page = linkedSignal({
    source: () => [this.from(), this.to()],
    computation: () => 1,
  });
  /** Une période vide, à l'envers ou trop longue n'est pas envoyée : le serveur la refuserait. */
  protected readonly invalidPeriod = computed(() => {
    const days = (Date.parse(this.to()) - Date.parse(this.from())) / DAY_MS;
    return !(days >= 0 && days < WITHDRAWAL_MAX_DAYS);
  });
  private readonly filter = computed<WithdrawalFilter | undefined>(() =>
    this.invalidPeriod() ? undefined : { from: this.from(), to: this.to() },
  );

  protected readonly withdrawals = rxResource({
    params: () => {
      const filter = this.filter();
      return filter ? { page: this.page(), size: this.pageSize(), ...filter } : undefined;
    },
    stream: ({ params }) => this.withdrawalService.list(params),
  });
  protected readonly loadedWithdrawals = computed(() => loadedValue(this.withdrawals));
  protected readonly summary = rxResource({
    params: () => this.filter(),
    stream: ({ params }) => this.withdrawalService.summary(params),
  });
  protected readonly loadedSummary = computed(() => loadedValue(this.summary));
  protected readonly locations = rxResource({
    stream: () => this.referentialService.listStockLocations(),
  });
  protected readonly tills = computed(() => tillsOf(loadedValue(this.locations) ?? []));

  /** Espèces attendues par caisse, pour proposer « Tout prendre » ; inconnues si la journée n'est pas ouverte. */
  private readonly closingCash = rxResource({
    params: () => (this.canCreate && this.auth.hasPermission('days.close') ? {} : undefined),
    stream: () => this.dayService.cash(),
  });
  protected readonly cash = computed(() => expectedCashOf(loadedValue(this.closingCash)));

  protected readonly toCancel = signal<WithdrawalRDto | null>(null);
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
    this.withdrawals.reload();
    this.summary.reload();
    this.closingCash.reload();
  }

  protected onCancelled(withdrawal: WithdrawalRDto): void {
    this.toCancel.set(null);
    this.toast.show('withdrawals.cancel.done', { number: withdrawal.number });
    this.reload();
  }

  protected export(format: ExportFormat): void {
    const filter = this.filter();
    if (!filter || this.exporting()) {
      return;
    }
    this.exporting.set(true);
    this.withdrawalService
      .export(format, filter)
      .pipe(finalize(() => this.exporting.set(false)))
      .subscribe({ error: () => undefined }); // toast d'échec déjà affiché par le service
  }
}
