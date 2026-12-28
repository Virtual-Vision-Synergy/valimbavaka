import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  computed,
  effect,
  inject,
  linkedSignal,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { CircleCheck, CircleX, CloudUpload, Navigation, Phone, Wifi, WifiOff } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthStore } from '../../../../core/auth/auth-store';
import { errorMessage } from '../../../../core/http/problem-detail';
import { LanguageService } from '../../../../core/i18n/language-service';
import { onBackOnline } from '../../../../core/offline/back-online';
import { ConnectivityService } from '../../../../core/offline/connectivity-service';
import { OutboxService } from '../../../../core/offline/outbox-service';
import { Icon } from '../../../../shared/components/icon/icon';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { StatusBadge } from '../../../../shared/components/status-badge/status-badge';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { ShortDatePipe } from '../../../../shared/pipes/short-date-pipe';
import { DeliveryPaymentSheet } from '../../components/delivery-payment-sheet/delivery-payment-sheet';
import { DeliveryArticles } from '../../components/delivery-articles/delivery-articles';
import { mapsHref, telHref } from '../../data-access/delivery-links';
import { isCollected, isPendingStop, timeOf } from '../../data-access/delivery-mapping';
import {
  DeliveryPayment,
  DeliveryRDto,
  DeliveryStatusWDto,
  FailureReason,
} from '../../data-access/delivery-models';
import { DeliveryService } from '../../data-access/delivery-service';
import { loadedValue } from '../../../../shared/utils/loaded-value';
import { formatWeekday } from '../../../../shared/utils/format-date';

/** Délai pendant lequel la dernière saisie peut être annulée avant envoi. */
export const UNDO_DELAY_MS = 5000;

const FAILURE_REASONS: readonly FailureReason[] = [
  'ABSENT',
  'ADDRESS_NOT_FOUND',
  'REFUSED',
  'OTHER',
];

interface PendingChange {
  readonly delivery: DeliveryRDto;
  readonly change: DeliveryStatusWDto;
  readonly previous: readonly DeliveryRDto[];
  readonly timer: ReturnType<typeof setTimeout>;
}

/**
 * Tournée du jour du livreur (LIV-02, LIV-08), pensée pour une main, dehors et parfois hors ligne :
 * un seul arrêt mis en avant (le premier, ou celui que le livreur choisit, LIV-10), deux grosses actions,
 * annulation possible pendant 5 s.
 * Les arrêts viennent de l'API (LIV-02), ceux des jours précédents en tête, marqués en retard (LIV-09) ;
 * « Livré et encaissé » demande seulement comment le client a payé (LIV-03, LIV-09) ;
 * « Échec » part vers l'API avec son motif (LIV-04).
 */
@Component({
  selector: 'vvs-driver-round-page',
  imports: [
    DeliveryArticles,
    ReactiveFormsModule,
    TranslatePipe,
    AriaryPipe,
    ShortDatePipe,
    Icon,
    ListState,
    StatusBadge,
    DeliveryPaymentSheet,
  ],
  templateUrl: './driver-round-page.html',
  styleUrl: './driver-round-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '(window:pagehide)': 'commit()' },
})
export class DriverRoundPage {
  private readonly deliveryService = inject(DeliveryService);
  private readonly authStore = inject(AuthStore);
  private readonly language = inject(LanguageService);
  private readonly connectivity = inject(ConnectivityService);
  private readonly toast = inject(ToastService);
  private readonly failureDialog = viewChild<ElementRef<HTMLDialogElement>>('failureDialog');
  private readonly nextTitle = viewChild<ElementRef<HTMLHeadingElement>>('nextTitle');

  protected readonly icons = {
    CircleCheck,
    CircleX,
    CloudUpload,
    Navigation,
    Phone,
    Wifi,
    WifiOff,
  };
  protected readonly reasons = FAILURE_REASONS;
  protected readonly telHref = telHref;
  protected readonly mapsHref = mapsHref;
  protected readonly hour = timeOf;
  protected readonly online = this.connectivity.isOnline;
  protected readonly pendingSync = inject(OutboxService).pendingCount;

  protected readonly round = rxResource({ stream: () => this.deliveryService.myRound() });
  protected readonly loadedRound = computed(() => loadedValue(this.round));
  protected readonly stops = linkedSignal<readonly DeliveryRDto[]>(
    () => this.loadedRound()?.stops ?? [],
  );
  protected readonly pending = signal<PendingChange | null>(null);
  protected readonly failing = signal<DeliveryRDto | null>(null);
  /** Commande livrée dont on attend la façon de payer. */
  protected readonly paying = signal<DeliveryRDto | null>(null);
  protected readonly failureForm = inject(FormBuilder).nonNullable.group({
    reason: ['ABSENT' as FailureReason],
    note: ['', Validators.maxLength(280)],
    stayedInStore: [false],
  });

  protected readonly firstName = computed(() => this.authStore.currentUser()?.firstName ?? '');
  protected readonly longDate = computed(() => {
    const date = this.loadedRound()?.date;
    return date ? formatWeekday(date, this.language.current()) : '';
  });
  protected readonly upcoming = computed(() =>
    this.stops().filter((stop) => isPendingStop(stop.status)),
  );
  /** Arrêt que le livreur fait avant les autres (LIV-10) ; terminé, on revient à l'ordre de la tournée. */
  private readonly chosenId = signal<string | null>(null);
  protected readonly next = computed(
    () => this.upcoming().find((stop) => stop.id === this.chosenId()) ?? this.upcoming()[0],
  );
  protected readonly later = computed(() =>
    this.upcoming().filter((stop) => stop.id !== this.next().id),
  );
  protected readonly doneCount = computed(() => this.stops().length - this.upcoming().length);
  protected readonly collected = computed(() =>
    this.sumToCollect(this.stops().filter(isCollected)),
  );
  /** Encaissé par MVola ou Orange Money : le reste est l'argent que le livreur rapporte à la boutique. */
  protected readonly mobileMoney = computed(() =>
    this.sumToCollect(
      this.stops().filter(
        (stop) =>
          isCollected(stop) &&
          (stop.paymentMethod === 'MVOLA' || stop.paymentMethod === 'ORANGE_MONEY'),
      ),
    ),
  );
  protected readonly remaining = computed(() => this.sumToCollect(this.upcoming()));

  private destroyed = false;
  private hadQueued = false;

  constructor() {
    inject(DestroyRef).onDestroy(() => {
      this.commit();
      this.destroyed = true;
    });
    effect(() => {
      const queued = this.pendingSync();
      untracked(() => this.reloadWhenQueueDrained(queued));
    });
    onBackOnline(() => this.refreshKnownRound());
  }

  /** Retour du réseau : la tournée gardée est relue, sauf si des saisies partent encore (la file s'en charge). */
  private refreshKnownRound(): void {
    if (!this.pendingSync() && !this.pending()) {
      this.round.reload();
    }
  }

  /** Met cet arrêt en avant et y ramène l'écran : la cliente suivante n'est pas toujours la première de la liste. */
  protected choose(delivery: DeliveryRDto): void {
    this.chosenId.set(delivery.id);
    this.nextTitle()?.nativeElement.focus();
  }

  /** Payée d'avance, la commande est livrée d'un geste ; sinon le livreur dit comment le client a payé. */
  protected markDelivered(delivery: DeliveryRDto): void {
    if (delivery.prepaid) {
      this.apply(delivery, { status: 'DELIVERED', failureReason: null, note: null });
    } else {
      this.paying.set(delivery);
    }
  }

  protected confirmPayment(delivery: DeliveryRDto, paymentMethod: DeliveryPayment): void {
    this.paying.set(null);
    this.apply(delivery, { status: 'DELIVERED', failureReason: null, note: null, paymentMethod });
  }

  protected openFailure(delivery: DeliveryRDto): void {
    this.failing.set(delivery);
    this.failureForm.reset();
    this.failureDialog()?.nativeElement.showModal();
  }

  protected closeFailure(): void {
    this.failureDialog()?.nativeElement.close();
  }

  protected confirmFailure(): void {
    const delivery = this.failing();
    if (!delivery || this.failureForm.invalid) {
      return;
    }
    const { reason, note, stayedInStore } = this.failureForm.getRawValue();
    this.apply(delivery, {
      status: 'FAILED',
      failureReason: reason,
      note: note.trim() || null,
      ...(stayedInStore ? { goodsLeft: false } : {}),
    });
    this.closeFailure();
  }

  protected undo(): void {
    const pending = this.pending();
    if (pending) {
      clearTimeout(pending.timer);
      this.stops.set(pending.previous);
      this.pending.set(null);
    }
  }

  private apply(delivery: DeliveryRDto, change: DeliveryStatusWDto): void {
    this.commit();
    const previous = this.stops();
    this.stops.update((stops) =>
      stops.map((stop) =>
        stop.id === delivery.id
          ? {
              ...stop,
              status: change.status,
              failureReason: change.failureReason,
              paymentMethod: change.paymentMethod ?? null,
            }
          : stop,
      ),
    );
    const timer = setTimeout(() => this.commit(), UNDO_DELAY_MS);
    this.pending.set({ delivery, change, previous, timer });
  }

  /**
   * Au retour du réseau, la file se vide (LIV-08, SYS-02) : on relit la tournée pour montrer l'état du serveur,
   * y compris une saisie qu'il a refusée. Sans toucher à une saisie encore dans son délai d'annulation.
   */
  private reloadWhenQueueDrained(queued: number): void {
    if (queued > 0) {
      this.hadQueued = true;
    } else if (this.hadQueued && !this.pending()) {
      this.hadQueued = false;
      this.round.reload();
    }
  }

  /** Envoie la saisie en attente d'annulation (au délai, à la saisie suivante, en quittant ou en fermant l'onglet). */
  protected commit(): void {
    const pending = this.pending();
    if (pending) {
      clearTimeout(pending.timer);
      this.pending.set(null);
      this.deliveryService.updateStatus(pending.delivery.id, pending.change).subscribe({
        error: (error: unknown) => this.onRefused(pending.delivery, error),
      });
    }
  }

  /** Saisie refusée par le serveur (déjà livrée, articles absents de la livraison…) : on relit la tournée. */
  private onRefused(delivery: DeliveryRDto, error: unknown): void {
    this.toast.show(
      'deliveries.driver.refusedToast',
      { name: delivery.customerName, message: errorMessage(error) },
      'danger',
    );
    if (!this.destroyed) {
      this.round.reload();
    }
  }

  private sumToCollect(stops: readonly DeliveryRDto[]): number {
    return stops.filter((stop) => !stop.prepaid).reduce((sum, stop) => sum + stop.amount, 0);
  }
}
