import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import {
  Observable,
  catchError,
  defer,
  finalize,
  firstValueFrom,
  from,
  map,
  throwError,
} from 'rxjs';
import { AuthStore } from '../auth/auth-store';
import { ApiError } from '../http/problem-detail';
import { ConnectivityService } from './connectivity-service';
import { EntryRequest, amountGap, createEntry, discardTrace, replayHeaders } from './outbox-entry';
import { afterFailure, asPending, failureKind } from './outbox-failure';
import {
  AmountGap,
  EntrySummary,
  OutboxEntry,
  OutboxMethod,
  RecoveredEntry,
  SubmitResult,
} from './outbox-models';
import { DISCARD_TRACE_URL, OutboxStore } from './outbox-store';
import { RetrySchedule } from './retry-schedule';
import { nextSendableEntry } from './sync-order';

const IDEMPOTENCY_HEADER = 'Idempotency-Key';
/** Un administrateur peut abandonner les saisies d'un autre compte (compte parti, poste partagé). */
const MANAGE_ACCOUNTS = 'users.update';

/**
 * File d'attente des saisies (pattern outbox) : toute écriture passe par `submit`. Hors connexion elle est
 * persistée puis rejouée dans l'ordre, toutes les 30 s au plus tard, jusqu'à ce que le serveur réponde (SYS-17).
 * L'ordre en cas de blocage suit la règle de SYS-10 (`sync-order.ts`) : les opérations attendent derrière une
 * saisie bloquée par le réseau, les fiches indépendantes passent devant. Une saisie refusée par le serveur reste
 * visible (FAILED), à traiter, sans bloquer les suivantes. Un envoi direct est gardé sur le poste jusqu'à la réponse
 * (VTE-16) : recharger la page pendant l'envoi le renvoie avec la même clé, sans l'enregistrer deux fois.
 */
@Injectable({ providedIn: 'root' })
export class OutboxService {
  private readonly http = inject(HttpClient);
  private readonly store = inject(OutboxStore);
  private readonly authStore = inject(AuthStore);
  private readonly connectivity = inject(ConnectivityService);

  private readonly entries = this.store.entries;
  private readonly refusal = signal<OutboxEntry | null>(null);
  private readonly recovery = signal<RecoveredEntry | null>(null);
  private readonly gap = signal<AmountGap | null>(null);
  private readonly syncing = signal(false);
  private readonly accountEntries = computed(() => {
    const userId = this.authStore.currentUser()?.id;
    return userId ? this.entries().filter((entry) => entry.ownerId === userId) : [];
  });
  private lastStamp = 0;
  private syncGeneration = 0;
  private clearGeneration = 0;
  private activeUserId = this.authStore.currentUser()?.id ?? null;
  private endPause: ((proceed: boolean) => void) | undefined;
  private readonly retries = new RetrySchedule();

  readonly isSyncing = this.syncing.asReadonly();
  readonly failed = computed(() =>
    this.accountEntries().filter((entry) => entry.status === 'FAILED'),
  );
  /** Saisies du compte encore à envoyer, dans l'ordre de la file (SYS-09 : affichées en lecture seule). */
  readonly pending = computed(() =>
    this.accountEntries().filter((entry) => entry.status === 'PENDING'),
  );
  /** Saisies gardées ici par d'autres comptes : elles ne partent qu'à leur reconnexion (SYS-11, SYS-17). */
  readonly fromOthers = computed(() => {
    const userId = this.authStore.currentUser()?.id;
    return this.entries().filter((entry) => entry.ownerId !== userId);
  });
  /** Dernière saisie que le serveur n'a pas enregistrée pendant un rejeu, à annoncer à la personne. */
  readonly lastRefusal = this.refusal.asReadonly();
  /** Dernière saisie interrompue puis bien enregistrée (VTE-16) : à dire, pour qu'elle ne soit pas refaite. */
  readonly recovered = this.recovery.asReadonly();
  /** Dernière vente rejouée à un autre montant que celui payé (VTE-18), à annoncer à la personne. */
  readonly lastGap = this.gap.asReadonly();
  readonly pendingCount = computed(() => this.pending().length);
  readonly failedCount = computed(() => this.failed().length);

  constructor() {
    void this.store.reload();
    effect(() => {
      const userId = this.authStore.currentUser()?.id ?? null;
      if (userId !== this.activeUserId) {
        this.activeUserId = userId;
        this.recovery.set(null);
        untracked(() => this.cancelSync());
      }
      if (this.authStore.isAuthenticated() && this.connectivity.isOnline()) {
        untracked(() => void this.flush());
      }
    });
  }

  /**
   * Envoie la saisie, ou la met en file si le réseau est coupé ou si des saisies plus anciennes attendent.
   * `summary` : contenu lisible (articles, montant) montré sur la page Synchronisation si elle attend.
   */
  submit<T = unknown>(
    method: OutboxMethod,
    url: string,
    body?: unknown,
    summary?: EntrySummary,
  ): Observable<SubmitResult<T>> {
    const owner = this.authStore.currentUser();
    if (!owner || !this.authStore.isAuthenticated()) {
      return throwError(
        () => new ApiError(401, 'UNAUTHENTICATED', 'Une session active est requise.'),
      );
    }
    this.recovery.set(null);
    const entry = this.newEntry({ method, url, body, summary });
    if (!this.connectivity.isOnline() || this.pendingCount() > 0) {
      return this.enqueue<T>(entry, true);
    }
    return this.sendDirect<T>(entry);
  }

  /** L'annonce d'une saisie retrouvée a été lue. */
  forgetRecovered(): void {
    this.recovery.set(null);
  }

  /** Rejoue les saisies dans l'ordre ; une saisie en attente de relance ne retient que son couloir (SYS-10). */
  async flush(): Promise<void> {
    const ownerId = this.authStore.currentUser()?.id;
    if (this.syncing() || !ownerId || !this.canSyncAccount(ownerId)) {
      return;
    }
    const generation = this.syncGeneration;
    this.syncing.set(true);
    try {
      await this.flushAccount(ownerId, generation);
    } finally {
      this.resumeFlushIfNeeded(generation);
    }
  }

  /**
   * Remet une saisie FAILED en attente puis lance le rejeu. L'état est rechargé avant le rejeu pour que l'écran la
   * montre « en attente » même hors ligne ou pendant une synchronisation (SYS-09). `lateAccepted` : la personne
   * accepte qu'une saisie d'un autre jour compte pour la journée d'aujourd'hui (SYS-17).
   */
  async retry(id: string, lateAccepted = false): Promise<void> {
    const entry = this.failed().find((candidate) => candidate.id === id);
    if (entry) {
      await this.store.put({ ...asPending(entry), lateAccepted });
      this.endPause?.(true);
      await this.flush();
    }
  }

  /** Essaie tout de suite les saisies en attente, sans attendre la prochaine relance (SYS-17). */
  async sendNow(): Promise<void> {
    this.retries.clear();
    this.pending().forEach((entry) => this.retries.dueNow(entry.id));
    this.endPause?.(true);
    await this.flush();
  }

  /**
   * Supprime définitivement une saisie ; l'écran demande une confirmation avant (SYS-09). `label` décrit la saisie
   * pour le journal du serveur : la trace part par la file, dès que le réseau le permet (SYS-17).
   */
  async discard(id: string, label: string): Promise<void> {
    const entry = this.entries().find((candidate) => candidate.id === id);
    if (!entry || !this.canDiscard(entry)) {
      return;
    }
    if (entry.url !== DISCARD_TRACE_URL) {
      const body = discardTrace(entry, label);
      await this.store.put(this.newEntry({ method: 'POST', url: DISCARD_TRACE_URL, body }));
    }
    this.retries.forget(id);
    await this.store.remove(id);
    this.endPause?.(true);
    void this.flush();
  }

  /** Une saisie à soi quand le serveur l'a refusée ; celle d'un autre compte avec le droit de gérer les comptes. */
  canDiscard(entry: OutboxEntry): boolean {
    return entry.ownerId === this.authStore.currentUser()?.id
      ? entry.status === 'FAILED'
      : this.authStore.hasPermission(MANAGE_ACCOUNTS);
  }

  /** Vide la file à la demande ; une déconnexion conserve les saisies attribuées à chaque compte. */
  async clear(): Promise<void> {
    this.clearGeneration += 1;
    this.cancelSync();
    await this.store.clear();
    this.retries.clear();
  }

  /** Envoi direct, gardé sur le poste jusqu'à la réponse (VTE-16) ; sans réseau, la saisie rejoint la file. */
  private sendDirect<T>(entry: OutboxEntry): Observable<SubmitResult<T>> {
    return defer(() => {
      const clearGeneration = this.clearGeneration;
      let answered = false;
      void this.store.hold(entry);
      return this.send(entry, {}).pipe(
        map((response) => {
          answered = true;
          void this.store.release(entry.id);
          return { queued: false, body: response as T };
        }),
        catchError((error: unknown) => {
          answered = true;
          if (failureKind(error) !== 'REFUSED' && clearGeneration === this.clearGeneration) {
            return this.enqueue<T>(afterFailure(entry, error), true);
          }
          void this.store.release(entry.id);
          return throwError(() => error);
        }),
        finalize(() => {
          if (!answered) {
            void this.store.handOver(entry.id).then(() => this.flush());
          }
        }),
      );
    });
  }

  private enqueue<T>(entry: OutboxEntry, flushAfter: boolean): Observable<SubmitResult<T>> {
    const stored = this.store.put(entry).then(() => {
      this.endPause?.(true);
      if (flushAfter && this.connectivity.isOnline()) {
        void this.flush();
      }
      return { queued: true } as SubmitResult<T>;
    });
    return from(stored);
  }

  /** Un seul essai ; en erreur transitoire, la relance est planifiée et les autres couloirs continuent. */
  private async syncOnce(entry: OutboxEntry, generation: number): Promise<boolean> {
    let response: unknown;
    try {
      response = await firstValueFrom(this.send(entry, replayHeaders(entry)));
    } catch (error: unknown) {
      if (!this.isActive(entry, generation)) {
        return false;
      }
      await this.recordFailure(entry, error);
      return true;
    }
    if (!this.isActive(entry, generation)) {
      return false;
    }
    this.retries.forget(entry.id);
    await this.store.remove(entry.id);
    this.gap.set(amountGap(entry, response));
    if (entry.sending) {
      this.recovery.set({ url: entry.url, body: response });
    }
    return true;
  }

  private async recordFailure(entry: OutboxEntry, error: unknown): Promise<void> {
    const updated = afterFailure(entry, error);
    this.retries.forget(entry.id);
    if (updated.status === 'PENDING') {
      this.retries.schedule(entry.id, updated.attempts);
    }
    await this.store.put(updated);
    if (updated.status === 'FAILED') {
      this.refusal.set(updated);
    }
  }

  /** Attend la prochaine relance ; une nouvelle saisie, un renvoi ou un abandon réveille la boucle. */
  private pause(delayMs: number, generation: number): Promise<boolean> {
    return new Promise((resolve) => {
      const timeout = setTimeout(() => this.endPause?.(true), delayMs);
      this.endPause = (proceed) => {
        clearTimeout(timeout);
        this.endPause = undefined;
        resolve(proceed && generation === this.syncGeneration);
      };
    });
  }

  private send(entry: OutboxEntry, headers: Record<string, string>): Observable<unknown> {
    if (!this.canSend(entry)) {
      return throwError(
        () => new ApiError(401, 'UNAUTHENTICATED', 'Le compte d’origine doit être connecté.'),
      );
    }
    return this.http.request(entry.method, entry.url, {
      body: entry.body,
      headers: { [IDEMPOTENCY_HEADER]: entry.id, ...headers },
    });
  }

  private newEntry(request: EntryRequest): OutboxEntry {
    this.lastStamp = Math.max(Date.now(), this.lastStamp + 1);
    return createEntry(request, this.authStore.currentUser(), this.lastStamp);
  }

  private async flushAccount(ownerId: string, generation: number): Promise<void> {
    await this.store.reload();
    while (generation === this.syncGeneration && this.canSyncAccount(ownerId)) {
      this.retries.restore(this.pending());
      const entry = this.nextSendable();
      if (entry) {
        if (!(await this.syncOnce(entry, generation))) {
          break;
        }
        continue;
      }
      const delayMs = this.retries.nextDelay(this.pending(), Date.now());
      if (delayMs === null || !(await this.pause(delayMs, generation))) {
        break;
      }
    }
  }

  private nextSendable(): OutboxEntry | undefined {
    const now = Date.now();
    return nextSendableEntry(this.accountEntries(), (entry) => this.retries.isDue(entry, now));
  }

  private isActive(entry: OutboxEntry, generation: number): boolean {
    return generation === this.syncGeneration && this.canSend(entry);
  }

  private canSend(entry: OutboxEntry): boolean {
    return entry.ownerId !== undefined && this.canSyncAccount(entry.ownerId);
  }

  private cancelSync(): void {
    this.syncGeneration += 1;
    this.endPause?.(false);
  }

  private resumeFlushIfNeeded(generation: number): void {
    this.syncing.set(false);
    const pendingWork =
      generation !== this.syncGeneration ||
      this.nextSendable() !== undefined ||
      this.retries.nextDelay(this.pending(), Date.now()) !== null;
    if (pendingWork) {
      void this.flush();
    }
  }

  private canSyncAccount(userId: string): boolean {
    return Boolean(
      this.authStore.isAuthenticated() &&
      this.authStore.currentUser()?.id === userId &&
      this.connectivity.isOnline(),
    );
  }
}
