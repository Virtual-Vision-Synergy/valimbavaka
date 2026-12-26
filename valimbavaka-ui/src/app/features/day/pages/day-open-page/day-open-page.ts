import { LowerCasePipe } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  computed,
  inject,
  linkedSignal,
  signal,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { CircleCheck, RotateCcw, TriangleAlert, Undo2 } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthStore } from '../../../../core/auth/auth-store';
import { errorMessage } from '../../../../core/http/problem-detail';
import { SubmitResult } from '../../../../core/offline/outbox-models';
import { LanguageService } from '../../../../core/i18n/language-service';
import { Icon } from '../../../../shared/components/icon/icon';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { PageHeader } from '../../../../shared/components/page-header/page-header';
import { StatusBadge } from '../../../../shared/components/status-badge/status-badge';
import { StepItem, Stepper } from '../../../../shared/components/stepper/stepper';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import {
  BusinessDayRDto,
  DISPATCH_DESTINATIONS,
  DayOpeningGrid,
  DispatchDestination,
  DispatchQuantities,
  DispatchVoucherRDto,
  NO_QUANTITIES,
  sumQuantities,
  toDayOpeningWDto,
  toVouchers,
} from '../../data-access/day-models';
import { DayService } from '../../data-access/day-service';
import { TransferListQuery, TransferStatus } from '../../../transfers/data-access/transfer-models';
import { TransferService } from '../../../transfers/data-access/transfer-service';
import { TRANSFER_STATUS_TONES } from '../../../transfers/data-access/transfer-tones';
import { loadedValue } from '../../../../shared/utils/loaded-value';
import { dayLabel } from '../../data-access/day-label';

type QuantityMap = Readonly<Record<string, DispatchQuantities>>;

/**
 * Une page de l'historique suffit : les bons du jour sont les transferts du matin les plus récents (un par
 * destination, soit trois aujourd'hui).
 */
export const MORNING_HISTORY_SIZE = 20;

/**
 * Répartition du matin (JR-01 à JR-03) : on sort le stock de l'entrepôt vers chaque point de vente
 * en un seul écran, au clavier (Entrée descend d'une ligne), sans jamais dépasser l'entrepôt.
 * La validation ouvre la journée : le serveur crée un bon de transfert validé par destination.
 * Le serveur donne les destinations permises : toutes pour l'administrateur, la boutique seule pour une vendeuse.
 * TRF-02 : la carte de fin relit ces bons dans l'historique des transferts (statut « Validé ») et y mène.
 */
@Component({
  selector: 'vvs-day-open-page',
  imports: [
    LowerCasePipe,
    RouterLink,
    TranslatePipe,
    Icon,
    PageHeader,
    ListState,
    StatusBadge,
    Stepper,
  ],
  templateUrl: './day-open-page.html',
  styleUrl: './day-open-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DayOpenPage {
  private readonly authStore = inject(AuthStore);
  private readonly dayService = inject(DayService);
  private readonly transferService = inject(TransferService);
  private readonly toast = inject(ToastService);
  private readonly language = inject(LanguageService);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);

  protected readonly icons = { CircleCheck, RotateCcw, TriangleAlert, Undo2 };
  protected readonly opening = rxResource({ stream: () => this.dayService.opening() });
  protected readonly loadedOpening = computed(() => loadedValue(this.opening));
  /** Veille restée ouverte (JR-15) : le matin, sa caisse n'a pas encore bougé. */
  protected readonly unclosedDay = computed(() =>
    dayLabel(this.loadedOpening()?.unclosedDay, this.language.current()),
  );
  /** Colonnes de la grille : les destinations renvoyées par le serveur pour ce compte. */
  protected readonly destinations = computed(() => {
    const ids = this.loadedOpening()?.destinationIds ?? {};
    return DISPATCH_DESTINATIONS.filter((destination) => ids[destination]);
  });
  protected readonly storeOnly = computed(
    () => this.destinations().length === 1 && this.destinations()[0] === 'SHOP',
  );
  protected readonly quantities = linkedSignal<QuantityMap>(() =>
    Object.fromEntries(
      (this.loadedOpening()?.lines ?? []).map((line) => [line.articleId, line.proposed]),
    ),
  );
  protected readonly vouchers = linkedSignal<readonly DispatchVoucherRDto[] | null>(
    () => this.loadedOpening()?.vouchers ?? null,
  );
  /** L'historique des transferts est réservé à `transfers.read` : sans ce droit, ni statut ni lien. */
  protected readonly canReadTransfers = this.authStore.hasPermission('transfers.read');
  /** Le suivi en direct (cockpit) est réservé à l'administrateur. */
  protected readonly canSeeCockpit = this.authStore.hasPermission('reports.read');
  protected readonly tones = TRANSFER_STATUS_TONES;
  /** Bons du matin tels que l'historique (TRF-01) les montre, relus dès que la journée est ouverte. */
  protected readonly morningTransfers = rxResource({
    params: (): TransferListQuery | undefined =>
      this.canReadTransfers && (this.vouchers()?.length ?? 0) > 0
        ? { page: 1, size: MORNING_HISTORY_SIZE, origin: 'MORNING' }
        : undefined,
    stream: ({ params }) => this.transferService.list(params),
  });
  private readonly loadedMorningTransfers = computed(() => loadedValue(this.morningTransfers));
  protected readonly statusByNumber = computed(
    () =>
      new Map<string, TransferStatus>(
        (this.loadedMorningTransfers()?.items ?? []).map((item) => [item.number, item.status]),
      ),
  );
  protected readonly submitting = signal(false);
  /** Ouverture en file d'attente (hors ligne) : on n'envoie pas une seconde fois. */
  protected readonly queued = signal(false);
  protected readonly errorMessage = signal<string | null>(null);

  protected readonly rows = computed(() =>
    (this.loadedOpening()?.lines ?? []).map((line) => {
      const quantities = this.quantities()[line.articleId] ?? line.proposed;
      const remaining = line.warehouse - sumQuantities(quantities);
      const level = remaining < 0 ? 'error' : remaining <= line.threshold / 4 ? 'low' : 'ok';
      return { line, quantities, remaining, level };
    }),
  );
  protected readonly conflicts = computed(() => this.rows().filter((row) => row.level === 'error'));
  protected readonly summary = computed(() =>
    this.destinations().map((destination) => ({
      destination,
      units: this.rows().reduce((sum, row) => sum + row.quantities[destination], 0),
      lines: this.rows().filter((row) => row.quantities[destination] > 0).length,
    })),
  );
  protected readonly voucherCount = computed(
    () => this.summary().filter((destination) => destination.units > 0).length,
  );
  /** Entrepôt vide : tout le stock est déjà en place, la journée s'ouvre sans transfert du matin. */
  protected readonly nothingToSend = computed(() => this.loadedOpening()?.lines.length === 0);
  protected readonly steps = computed<readonly StepItem[]>(() => {
    const done = this.vouchers() !== null;
    return [
      {
        labelKey: 'day.open.step.carryOver',
        captionKey: this.loadedOpening()?.previousDay
          ? 'day.open.step.carryOverHint'
          : 'day.open.step.carryOverNone',
        params: { day: this.weekday(this.loadedOpening()?.previousDay) },
        state: 'done',
      },
      {
        labelKey: 'day.open.step.dispatch',
        captionKey: 'day.open.step.dispatchHint',
        state: done ? 'done' : 'current',
      },
      {
        labelKey: 'day.open.step.validate',
        captionKey: 'day.open.step.validateHint',
        state: done ? 'done' : 'upcoming',
      },
    ];
  });
  protected readonly subtitle = computed(() => {
    const date = this.loadedOpening()?.date;
    const label = dayLabel(date, this.language.current());
    return label.charAt(0).toUpperCase() + label.slice(1);
  });
  protected readonly weekdayName = computed(() => this.weekday(this.loadedOpening()?.date));

  protected setQuantity(articleId: string, destination: DispatchDestination, raw: string): void {
    const value = Math.max(0, Math.floor(Number(raw) || 0));
    this.quantities.update((all) => ({
      ...all,
      [articleId]: { ...all[articleId], [destination]: value },
    }));
  }

  /** « Reprendre hier » : les quantités envoyées le dernier jour ouvré remplacent la saisie (JR-02). */
  protected useYesterday(): void {
    const lines = this.loadedOpening()?.lines ?? [];
    this.quantities.set(Object.fromEntries(lines.map((line) => [line.articleId, line.yesterday])));
  }

  protected reset(): void {
    const lines = this.loadedOpening()?.lines ?? [];
    this.quantities.set(Object.fromEntries(lines.map((line) => [line.articleId, NO_QUANTITIES])));
  }

  /** Entrée : passe à la même colonne de la ligne suivante, comme dans un tableur. */
  protected moveDown(event: Event, index: number, destination: DispatchDestination): void {
    event.preventDefault();
    this.focusCell(index + 1, destination);
  }

  protected focusRow(articleId: string): void {
    const index = this.rows().findIndex((row) => row.line.articleId === articleId);
    this.focusCell(index, 'SHOP');
  }

  protected validate(): void {
    const conflict = this.conflicts()[0];
    const opening = this.loadedOpening();
    if (conflict || !opening) {
      this.focusRow(conflict?.line.articleId ?? '');
      return;
    }
    this.submitting.set(true);
    this.errorMessage.set(null);
    const rows = this.rows().map((row) => ({
      articleId: row.line.articleId,
      quantities: row.quantities,
    }));
    this.dayService.open(toDayOpeningWDto(opening, rows)).subscribe({
      next: (result) => this.opened(result, opening),
      error: (error: unknown) => {
        this.submitting.set(false);
        this.errorMessage.set(errorMessage(error));
      },
    });
  }

  /** Bons renvoyés par le serveur ; en file d'attente, l'ouverture partira au retour du réseau. */
  private opened(result: SubmitResult<BusinessDayRDto>, opening: DayOpeningGrid): void {
    this.submitting.set(false);
    if (result.queued || !result.body) {
      this.queued.set(true);
      this.toast.show('common.queuedSaved', {}, 'info');
      return;
    }
    const vouchers = toVouchers(result.body, opening.destinationIds);
    this.vouchers.set(vouchers);
    this.toast.show(vouchers.length ? 'day.open.validated' : 'day.open.validatedEmpty', {
      count: vouchers.length,
    });
  }

  private focusCell(index: number, destination: DispatchDestination): void {
    const cell = this.host.nativeElement.querySelector<HTMLInputElement>(
      `#qty-${destination}-${index}`,
    );
    cell?.focus();
    cell?.select();
  }

  private weekday(date: string | null | undefined): string {
    const format = new Intl.DateTimeFormat(this.language.current(), { weekday: 'long' });
    return date ? format.format(new Date(`${date}T12:00:00`)) : '';
  }
}
