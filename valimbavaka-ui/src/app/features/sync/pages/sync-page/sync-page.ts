import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
import { LanguageService } from '../../../../core/i18n/language-service';
import { ConnectivityService } from '../../../../core/offline/connectivity-service';
import { OutboxEntry } from '../../../../core/offline/outbox-models';
import { OutboxService } from '../../../../core/offline/outbox-service';
import { OutboxStore } from '../../../../core/offline/outbox-store';
import { ConfirmDialog } from '../../../../shared/components/confirm-dialog/confirm-dialog';
import { StatusBadge } from '../../../../shared/components/status-badge/status-badge';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { formatInstant } from '../../../../shared/utils/format-date';
import {
  entryDetail,
  entryKind,
  isDayStep,
  unnamedUnits,
} from '../../data-access/entry-description';
import { SyncService } from '../../data-access/sync-service';

/** Décision à confirmer : abandonner la saisie, ou la compter sur la journée d'aujourd'hui. */
interface Decision {
  readonly entry: OutboxEntry;
  readonly kind: 'discard' | 'late';
}

/**
 * Suivi des saisies gardées sur ce poste (SYS-09, SYS-17) : à traiter (le serveur ne les a pas enregistrées, avec
 * le motif), en attente d'envoi, et celles d'autres comptes. Chaque ligne dit ce qu'est la saisie : nature,
 * articles, montant et heure.
 */
@Component({
  selector: 'vvs-sync-page',
  imports: [TranslatePipe, ConfirmDialog, StatusBadge],
  templateUrl: './sync-page.html',
  styleUrl: './sync-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SyncPage {
  private readonly outbox = inject(OutboxService);
  private readonly toast = inject(ToastService);
  private readonly translate = inject(TranslateService);
  private readonly language = inject(LanguageService);
  private readonly syncService = inject(SyncService);

  protected readonly failed = this.outbox.failed;
  protected readonly pending = this.outbox.pending;
  protected readonly fromOthers = this.outbox.fromOthers;
  protected readonly isSyncing = this.outbox.isSyncing;
  protected readonly isOnline = inject(ConnectivityService).isOnline;
  protected readonly decision = signal<Decision | null>(null);

  /** Les ventes n'envoient que des identifiants : les noms sont lus au serveur si une saisie n'a pas les siens. */
  private readonly needsNames = computed(() =>
    [...this.failed(), ...this.pending(), ...this.fromOthers()].some(
      (entry) => unnamedUnits(entry, []) > 0,
    ),
  );
  private readonly articles = rxResource({
    params: () => (this.needsNames() && this.isOnline() ? {} : undefined),
    stream: () => this.syncService.sellableArticles(),
    defaultValue: [],
  });

  constructor() {
    void inject(OutboxStore).reload();
  }

  protected async retry(entry: OutboxEntry): Promise<void> {
    const offline = !this.isOnline();
    await this.outbox.retry(entry.id);
    this.toast.show(offline ? 'sync.page.retriedOffline' : 'sync.page.retried', {}, 'info');
  }

  protected sendNow(): void {
    void this.outbox.sendNow();
  }

  protected ask(kind: Decision['kind'], entry: OutboxEntry): void {
    this.decision.set({ kind, entry });
  }

  protected cancel(): void {
    this.decision.set(null);
  }

  protected async confirm(): Promise<void> {
    const decision = this.decision();
    this.decision.set(null);
    if (decision?.kind === 'discard') {
      await this.outbox.discard(decision.entry.id, this.describe(decision.entry));
      this.toast.show('sync.page.discarded');
    } else if (decision) {
      await this.outbox.retry(decision.entry.id, true);
      this.toast.show('sync.page.lateSent', {}, 'info');
    }
  }

  protected canDiscard(entry: OutboxEntry): boolean {
    return this.outbox.canDiscard(entry);
  }

  /** Saisie d'un autre jour que la personne peut compter aujourd'hui ; une étape de journée se refait. */
  protected canCountToday(entry: OutboxEntry): boolean {
    return entry.errorCode === 'LATE_ENTRY' && !isDayStep(entry);
  }

  /** Renvoyée telle quelle, une saisie d'un autre jour serait refusée de nouveau. */
  protected canRetry(entry: OutboxEntry): boolean {
    return entry.errorCode !== 'LATE_ENTRY';
  }

  /** « Vente : 2 × Savon coco · 24 000 Ar », ou « Vente : 2 article(s) » tant que les noms sont inconnus. */
  protected describe(entry: OutboxEntry): string {
    this.language.current();
    const units = unnamedUnits(entry, this.articles.value());
    const detail = [
      entryDetail(entry, this.articles.value()),
      units > 0 ? this.translate.instant('sync.page.units', { count: units }) : '',
    ].filter((part) => part !== '');
    const kind: string = this.translate.instant(`sync.kind.${entryKind(entry)}`);
    return detail.length > 0 ? `${kind} : ${detail.join(' · ')}` : kind;
  }

  /** Motif affiché : le message du serveur, ou l'explication d'un envoi qu'il n'a jamais confirmé. */
  protected reason(entry: OutboxEntry): string {
    return entry.errorCode === 'REQUEST_IN_PROGRESS'
      ? this.translate.instant('sync.page.unconfirmed')
      : (entry.errorMessage ?? this.translate.instant('sync.page.noReason'));
  }

  /** Sans code d'erreur, rien n'a répondu à la place du serveur : le dire, plutôt qu'« erreur inattendue ». */
  protected lastError(entry: OutboxEntry): string {
    return entry.errorCode
      ? this.translate.instant('sync.page.lastError', { message: entry.errorMessage })
      : this.translate.instant('sync.page.unreachable');
  }

  /** Date et heure de la saisie, `JJ/MM/AAAA HH:MM`. */
  protected savedAt(entry: OutboxEntry): string {
    return formatInstant(entry.createdAt);
  }
}
