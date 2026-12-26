import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  afterNextRender,
  computed,
  effect,
  inject,
  Injector,
  signal,
  viewChild,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { Router } from '@angular/router';
import { Lock, LockKeyhole } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { Observable, catchError, concat, finalize, map, of, toArray } from 'rxjs';
import { AuthStore } from '../../../../core/auth/auth-store';
import { errorMessage, statusOf } from '../../../../core/http/problem-detail';
import { SubmitResult } from '../../../../core/offline/outbox-models';
import { OutboxStore } from '../../../../core/offline/outbox-store';
import { LanguageService } from '../../../../core/i18n/language-service';
import { ChipOption, FilterChips } from '../../../../shared/components/filter-chips/filter-chips';
import { Icon } from '../../../../shared/components/icon/icon';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { PageHeader } from '../../../../shared/components/page-header/page-header';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { HeldTicketStore } from '../../../../shared/data-access/held-ticket-store';
import {
  ChecklistAction,
  ClosingChecklist,
} from '../../components/closing-checklist/closing-checklist';
import {
  ClosingCountTable,
  ClosingView,
} from '../../components/closing-count-table/closing-count-table';
import { ClosingCashCard } from '../../components/closing-cash-card/closing-cash-card';
import { ClosingDayNotice } from '../../components/closing-day-notice/closing-day-notice';
import { ClosingDayTools } from '../../components/closing-day-tools/closing-day-tools';
import { ClosingCashRDto } from '../../data-access/closing-cash-models';
import { ClosingCashState } from '../../data-access/closing-cash-state';
import { SaveOutcome, SavePart } from '../../data-access/closing-save';
import { closingHint } from '../../data-access/closing-hint';
import { ClosingState } from '../../data-access/closing-state';
import {
  DayClosing,
  DISPATCH_DESTINATIONS,
  DispatchDestination,
} from '../../data-access/day-models';
import { dayLabel } from '../../data-access/day-label';
import { DayService } from '../../data-access/day-service';

/**
 * Clôture de journée (JR-04 à JR-06, JR-09) : comptage par emplacement, écarts expliqués, espèces comptées, puis
 * verrouillage quand le stock et la caisse affichés sont ceux que le serveur a enregistrés. Chaque enregistrement
 * porte la date de la journée affichée : envoyé le lendemain après une coupure, il reste sur sa journée.
 */
@Component({
  selector: 'vvs-day-close-page',
  imports: [
    TranslatePipe,
    Icon,
    PageHeader,
    ListState,
    FilterChips,
    ClosingCashCard,
    ClosingCountTable,
    ClosingChecklist,
    ClosingDayNotice,
    ClosingDayTools,
  ],
  templateUrl: './day-close-page.html',
  styleUrl: './day-close-page.css',
  providers: [ClosingState, ClosingCashState],
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DayClosePage {
  private readonly dayService = inject(DayService);
  private readonly toast = inject(ToastService);
  private readonly language = inject(LanguageService);
  private readonly injector = inject(Injector);
  private readonly router = inject(Router);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly lockDialog = viewChild<ElementRef<HTMLDialogElement>>('lockDialog');

  protected readonly state = inject(ClosingState);
  protected readonly cashState = inject(ClosingCashState);
  /** Tickets mis en attente à la caisse de ce poste : les autres postes gardent les leurs. */
  protected readonly heldTickets = inject(HeldTicketStore).count;
  private readonly unrecorded = inject(OutboxStore).unrecordedCount;
  protected readonly icons = { Lock, LockKeyhole };
  /** Journée passée affichée (oubliée ou à revoir) ; `null` pour celle d'aujourd'hui. */
  protected readonly day = signal<string | null>(null);
  private readonly auth = inject(AuthStore);
  private readonly mayRecordExpenses = this.auth.hasPermission('expenses.create');
  /** Une dépense s'enregistre sur la journée du jour : jamais depuis la clôture d'une journée passée. */
  private readonly mayWithdraw = this.auth.hasPermission('withdrawals.create');
  /** Une vendeuse prépare (DEP-04) ; la clôture d'une journée oubliée le permet aussi. */
  protected readonly canPrepare = this.auth.hasPermission('withdrawals.prepare');
  protected readonly canSpend = computed(() => this.mayRecordExpenses && this.day() === null);
  protected readonly canWithdraw = computed(() => this.mayWithdraw && this.day() === null);
  private readonly dayParams = computed(() => ({ date: this.day() }));
  protected readonly closing = rxResource({
    params: () => this.dayParams(),
    stream: ({ params }) => this.dayService.closing(params.date),
  });
  protected readonly cash = rxResource({
    params: () => this.dayParams(),
    stream: ({ params }) => this.dayService.cash(params.date),
  });
  protected readonly checklist = rxResource({
    params: () => this.dayParams(),
    stream: ({ params }) => this.dayService.checklist(params.date),
  });
  /** Points du serveur ; `null` tant qu'ils chargent ou si la lecture a échoué (affichés « — »). */
  protected readonly checklistData = computed(() =>
    this.checklist.hasValue() ? this.checklist.value() : null,
  );
  /** Journée plus ancienne à clôturer avant celle affichée (JR-15) : le serveur refuse aussi. */
  protected readonly blockedBy = computed(() =>
    this.locked() ? null : (this.checklistData()?.blockingDate ?? null),
  );
  protected readonly blockingDay = computed(() =>
    dayLabel(this.blockedBy(), this.language.current()),
  );
  /** Le serveur refuse la réconciliation (409) tant que la journée du jour n'est pas ouverte (JR-01). */
  protected readonly notOpened = computed(() => statusOf(this.closing.error()) === 409);
  /** Réconciliation lue ; `undefined` tant qu'elle charge ou si la lecture a échoué (`value()` lève en erreur). */
  protected readonly data = computed(() =>
    this.closing.hasValue() ? this.closing.value() : undefined,
  );
  protected readonly location = signal<DispatchDestination>('SHOP');
  protected readonly view = signal<ClosingView>('ALL');
  /** Une vente oubliée ne se saisit que sur la journée du jour, tant qu'elle est ouverte. */
  protected readonly canSell = computed(
    () => this.auth.hasPermission('sales.read') && this.day() === null && !this.locked(),
  );
  /** Heure du verrouillage fait depuis cet écran ; absente quand la journée était déjà clôturée au chargement. */
  protected readonly lockedAt = signal<string | null>(null);
  protected readonly locking = signal(false);
  protected readonly lockError = signal<string | null>(null);
  /** Journée clôturée (JR-06) : consultation seule. */
  protected readonly locked = computed(() => this.data()?.status === 'CLOSED');
  protected readonly saving = signal(false);
  /** Issue de chaque partie quand au moins une a échoué ; vide sinon. */
  protected readonly saveReport = signal<readonly SaveOutcome[]>([]);

  protected readonly locationOptions = computed<readonly ChipOption<DispatchDestination>[]>(() =>
    DISPATCH_DESTINATIONS.map((value) => ({
      value,
      labelKey: `day.destination.${value}`,
      count: this.state.blocking().filter((row) => row.location === value).length,
    })),
  );
  protected readonly cashRow = computed(() =>
    this.cashState.rows().find((row) => row.location === this.location()),
  );
  /** Caisses à compter ou à recompter. */
  protected readonly cashMissing = computed(() => this.cashState.missing().length);
  /**
   * Verrouillage possible : tout est compté, chaque écart est expliqué et l'écran montre ce que le serveur a
   * enregistré (il le relit), stock et caisse. La liste de contrôle avertit sans bloquer.
   */
  protected readonly canLock = computed(
    () =>
      !!this.data() &&
      !this.locked() &&
      !this.locking() &&
      !this.blockedBy() &&
      this.unrecorded() + this.state.blocking().length + this.state.unsaved().length === 0 &&
      this.cashState.ready(),
  );
  /** Quelque chose de nouveau et de lisible : on enregistre en plusieurs fois, au fil du comptage. */
  protected readonly canSave = computed(
    () =>
      !this.saving() &&
      !this.locked() &&
      (this.state.unsaved().length > 0 || this.cashState.toRequest() !== null) &&
      !this.state.hasInvalid() &&
      !this.cashState.hasInvalid(),
  );
  /** Ce qui reste à faire avant d'enregistrer ou de verrouiller. */
  protected readonly countHint = computed(() =>
    closingHint(this.state, this.cashState, this.blockingDay()),
  );
  protected readonly title = computed(() => dayLabel(this.data()?.date, this.language.current()));

  protected readonly dayName = computed(() => dayLabel(this.day(), this.language.current()));

  constructor() {
    effect(() => this.state.data.set(this.data()));
    effect(() => this.cashState.data.set(this.cash.hasValue() ? this.cash.value() : undefined));
  }

  /** Passe à une journée passée, ou revient à aujourd'hui (`null`) : tout est relu pour cette journée. */
  protected showDay(date: string | null): void {
    this.day.set(date);
    this.lockedAt.set(null);
    this.lockError.set(null);
    this.saveReport.set([]);
    this.view.set('ALL');
  }

  protected onChecklist(action: ChecklistAction): void {
    if (action === 'shootings') {
      void this.router.navigate(['/services'], { queryParams: { view: 'shooting' } });
    } else if (action === 'showCash') {
      this.showMissingCash();
    } else {
      this.showBlocking();
    }
  }

  /** Première ligne qui empêche le verrouillage : à expliquer si l'écart est connu, sinon à compter. */
  private showBlocking(): void {
    const row = this.state.blocking().at(0);
    if (row) {
      this.location.set(row.location);
      this.view.set(row.unexplained ? 'GAPS' : 'TO_COUNT');
      this.focus(`[id="${row.unexplained ? 'reason' : 'count'}-${row.key}"]`);
    }
  }

  private showMissingCash(): void {
    const row = this.cashState.missing().at(0);
    if (row) {
      this.location.set(row.location);
      this.focus('#cash-counted');
    }
  }

  private focus(selector: string): void {
    afterNextRender(() => this.host.nativeElement.querySelector<HTMLElement>(selector)?.focus(), {
      injector: this.injector,
    });
  }

  /**
   * Enregistre le stock puis la caisse, l'un après l'autre : ce sont deux enregistrements du serveur, l'échec de l'un
   * n'annule pas l'autre et l'écran dit lequel a échoué.
   */
  protected saveCounts(): void {
    const date = this.data()?.date;
    if (!this.canSave() || !date) {
      return;
    }
    this.saving.set(true);
    this.saveReport.set([]);
    const cashRequest = this.cashState.toRequest();
    const stockRequest = this.state.toCountsRequest();
    const parts: Observable<SaveOutcome>[] = [];
    if (stockRequest) {
      const stock = this.dayService.saveCounts(stockRequest, date);
      parts.push(
        this.savePart('stock', stock, (body: DayClosing) => {
          this.state.accepted(stockRequest);
          this.closing.set(body);
        }),
      );
    }
    if (cashRequest) {
      const cash = this.dayService.saveCash(cashRequest, date);
      parts.push(this.savePart('cash', cash, (body: ClosingCashRDto) => this.cash.set(body)));
    }
    concat(...parts)
      .pipe(
        toArray(),
        finalize(() => this.saving.set(false)),
      )
      .subscribe((outcomes) => this.saved(outcomes));
  }

  private savePart<T>(
    part: SavePart,
    request: Observable<SubmitResult<T>>,
    accept: (body: T) => void,
  ): Observable<SaveOutcome> {
    return request.pipe(
      map((result): SaveOutcome => {
        if (result.queued || !result.body) {
          return { part, status: 'queued', message: '' };
        }
        accept(result.body);
        return { part, status: 'saved', message: '' };
      }),
      catchError((error: unknown) =>
        of<SaveOutcome>({ part, status: 'failed', message: errorMessage(error) }),
      ),
    );
  }

  private saved(outcomes: readonly SaveOutcome[]): void {
    if (outcomes.some((outcome) => outcome.status === 'failed')) {
      this.saveReport.set(outcomes);
      return;
    }
    if (outcomes.some((outcome) => outcome.status === 'queued')) {
      this.toast.show('common.queuedSaved', {}, 'info');
      return;
    }
    this.toast.show('day.close.count.saved');
  }

  protected openLock(): void {
    this.lockDialog()?.nativeElement.showModal();
  }

  protected closeLock(): void {
    this.lockDialog()?.nativeElement.close();
  }

  /** Verrouille la journée : le serveur relit stock et caisse et refuse (422) un comptage incomplet ou sans motif. */
  protected confirmLock(): void {
    const date = this.data()?.date;
    if (!this.canLock() || !date) {
      return;
    }
    this.locking.set(true);
    this.lockError.set(null);
    this.dayService.lock(date).subscribe({
      next: (result) => this.lockDone(result),
      error: (error: unknown) => {
        this.locking.set(false);
        this.closeLock();
        this.lockError.set(errorMessage(error));
        // Une vente a pu arriver depuis la lecture : on montre les montants que le serveur vient de refuser.
        this.closing.reload();
        this.cash.reload();
      },
    });
  }

  private lockDone(result: SubmitResult<DayClosing>): void {
    this.locking.set(false);
    this.closeLock();
    if (result.queued || !result.body) {
      this.toast.show('common.queuedSaved', {}, 'info');
      return;
    }
    const time = new Date().toTimeString().slice(0, 5);
    this.lockedAt.set(time);
    this.closing.set(result.body);
    this.cash.reload();
    this.toast.show('day.close.lockedToast', { time });
  }
}
