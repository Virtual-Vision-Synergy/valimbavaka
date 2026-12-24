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
import { ClosingCashCard } from '../../components/closing-cash-card/closing-cash-card';
import { ClosingDayNotice } from '../../components/closing-day-notice/closing-day-notice';
import { ClosingDayTools } from '../../components/closing-day-tools/closing-day-tools';
import { ClosingCashRDto } from '../../data-access/closing-cash-models';
import { ClosingCashState } from '../../data-access/closing-cash-state';
import { SaveOutcome, SavePart } from '../../data-access/closing-save';
import { ClosingState } from '../../data-access/closing-state';
import {
  DayClosing,
  DISCREPANCY_REASONS,
  DISPATCH_DESTINATIONS,
  DispatchDestination,
} from '../../data-access/day-models';
import { dayLabel } from '../../data-access/day-label';
import { DayService } from '../../data-access/day-service';
import { DecimalPipe } from '../../../../shared/pipes/decimal-pipe';

/**
 * Clôture de journée (JR-04 à JR-06) : réconciliation par emplacement, motifs d'écart, espèces comptées, puis
 * verrouillage quand le stock et la caisse affichés sont ceux que le serveur a enregistrés.
 */
@Component({
  selector: 'vvs-day-close-page',
  imports: [
    DecimalPipe,
    TranslatePipe,
    Icon,
    PageHeader,
    ListState,
    FilterChips,
    ClosingCashCard,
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
  protected readonly reasons = DISCREPANCY_REASONS;
  /** Journée passée affichée (oubliée ou à revoir) ; `null` pour celle d'aujourd'hui. */
  protected readonly day = signal<string | null>(null);
  private readonly mayRecordExpenses = inject(AuthStore).hasPermission('expenses.create');
  /** Une dépense s'enregistre sur la journée du jour : jamais depuis la clôture d'une journée passée. */
  protected readonly canSpend = computed(() => this.mayRecordExpenses && this.day() === null);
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
  /** Le serveur refuse la réconciliation (409) tant que la journée du jour n'est pas ouverte (JR-01). */
  protected readonly notOpened = computed(() => statusOf(this.closing.error()) === 409);
  /** Réconciliation lue ; `undefined` tant qu'elle charge ou si la lecture a échoué (`value()` lève en erreur). */
  protected readonly data = computed(() =>
    this.closing.hasValue() ? this.closing.value() : undefined,
  );
  protected readonly location = signal<DispatchDestination>('SHOP');
  protected readonly onlyGaps = signal(false);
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
      count: this.state.rows().filter((row) => row.location === value && row.gap !== 0).length,
    })),
  );
  protected readonly locationRows = computed(() =>
    this.state.rows().filter((row) => row.location === this.location()),
  );
  protected readonly visibleRows = computed(() =>
    this.locationRows().filter((row) => !this.onlyGaps() || row.gap !== 0),
  );
  protected readonly cleanCount = computed(
    () => this.locationRows().filter((row) => row.gap === 0).length,
  );
  protected readonly cashRow = computed(() =>
    this.cashState.rows().find((row) => row.location === this.location()),
  );
  /**
   * Verrouillage possible : chaque écart a son motif et le comptage affiché est celui que le serveur a enregistré
   * (il le relit), stock et caisse. La liste de contrôle avertit sans bloquer.
   */
  protected readonly canLock = computed(
    () =>
      !!this.data() &&
      !this.locked() &&
      !this.locking() &&
      this.unrecorded() + this.state.missingReasons() + this.state.unsaved() === 0 &&
      this.cashState.ready(),
  );
  /** Comptage enregistrable : un motif pour chaque écart et des montants lisibles (le serveur le vérifie aussi). */
  protected readonly canSave = computed(
    () =>
      !this.saving() &&
      !this.locked() &&
      (this.state.rows().length > 0 || this.cashState.toRequest() !== null) &&
      this.state.missingReasons() === 0 &&
      !this.cashState.hasInvalid(),
  );
  /** Ce qui reste à faire avant d'enregistrer ou de verrouiller. */
  protected readonly countHint = computed(() => {
    if (this.state.missingReasons()) {
      return { key: 'day.close.count.missing', params: { count: this.state.missingReasons() } };
    }
    if (this.cashState.hasInvalid()) {
      return { key: 'day.close.count.invalidCash', params: {} };
    }
    const pending = this.cashState.pending();
    return pending
      ? {
          key: `day.close.count.missing${pending.part}`,
          params: { locations: pending.locations },
        }
      : { key: 'day.close.count.ready', params: {} };
  });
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
    this.onlyGaps.set(false);
  }

  protected onChecklist(action: ChecklistAction): void {
    if (action === 'shootings') {
      void this.router.navigate(['/services'], { queryParams: { view: 'shooting' } });
    } else if (action === 'showCash') {
      this.showMissingCash();
    } else {
      this.showMissingReason();
    }
  }

  private showMissingReason(): void {
    const missing = this.state.rows().find((row) => row.gap !== 0 && !row.reason);
    if (missing) {
      this.location.set(missing.location);
      this.onlyGaps.set(true);
      this.focus(`[id="reason-${missing.key}"]`);
    }
  }

  private showMissingCash(): void {
    const missing = this.cashState.missing().at(0);
    if (missing) {
      this.location.set(missing.location);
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
    if (!this.canSave()) {
      return;
    }
    this.saving.set(true);
    this.saveReport.set([]);
    const cashRequest = this.cashState.toRequest();
    const parts: Observable<SaveOutcome>[] = [];
    if (this.state.rows().length) {
      const stock = this.dayService.saveCounts(this.state.toCountsRequest(), this.day());
      parts.push(this.savePart('stock', stock, (body: DayClosing) => this.closing.set(body)));
    }
    if (cashRequest) {
      const cash = this.dayService.saveCash(cashRequest, this.day());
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
    const pending = this.cashState.pending();
    if (pending) {
      const { part, locations } = pending;
      this.toast.show(`day.close.count.saved${part}Missing`, { locations }, 'info');
      return;
    }
    this.toast.show('day.close.count.saved', { count: this.state.rows().length });
  }

  protected openLock(): void {
    this.lockDialog()?.nativeElement.showModal();
  }

  protected closeLock(): void {
    this.lockDialog()?.nativeElement.close();
  }

  /** Verrouille la journée : le serveur relit stock et caisse et refuse (422) un comptage incomplet ou sans motif. */
  protected confirmLock(): void {
    if (!this.canLock()) {
      return;
    }
    this.locking.set(true);
    this.lockError.set(null);
    this.dayService.lock(this.day()).subscribe({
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
