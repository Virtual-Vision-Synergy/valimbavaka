import { DOCUMENT } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { DestroyRef, Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { Subscription } from 'rxjs';
import { AuthStore } from '../../auth/auth-store';
import { NotificationReadStorage } from './notification-read-storage';
import { AppNotification, NOTIFICATION_SOURCES, NotificationKind } from './notification-sources';

const REFRESH_INTERVAL_MS = 5 * 60_000;

type ItemsBySource = Readonly<Partial<Record<NotificationKind, readonly AppNotification[]>>>;

/**
 * Notifications du compte connecté, déduites des API existantes que ses permissions autorisent : chargées à
 * l'ouverture de session, à l'ouverture du panneau et toutes les 5 minutes tant que l'onglet est visible ; tout
 * s'arrête à la déconnexion. Une lecture qui échoue garde ce que sa source avait donné.
 */
@Injectable({ providedIn: 'root' })
export class NotificationService {
  private readonly http = inject(HttpClient);
  private readonly authStore = inject(AuthStore);
  private readonly readStorage = inject(NotificationReadStorage);
  private readonly document = inject(DOCUMENT);

  private readonly items = signal<ItemsBySource>({});
  private readonly failed = signal<ReadonlySet<NotificationKind>>(new Set());
  private readonly readIds = signal<ReadonlySet<string>>(new Set());
  private loading = new Subscription();
  private timer: ReturnType<typeof setInterval> | undefined;
  private lastRefresh = 0;

  /** Change avec le compte ou ses permissions, pas au renouvellement du jeton. */
  private readonly session = computed(() => {
    const user = this.authStore.currentUser();
    return user ? [user.id, ...user.permissions].join('|') : null;
  });

  readonly notifications = computed(() =>
    NOTIFICATION_SOURCES.flatMap((source) => this.items()[source.key] ?? []).map((item) => ({
      ...item,
      read: this.readIds().has(item.id),
    })),
  );
  readonly unreadCount = computed(() => this.notifications().filter((item) => !item.read).length);
  /** Rien à montrer parce qu'une lecture a échoué, et non parce qu'il n'y a rien à signaler. */
  readonly unavailable = computed(
    () => this.notifications().length === 0 && this.failed().size > 0,
  );

  constructor() {
    const onVisibilityChange = (): void => this.refreshIfDue();
    this.document.addEventListener('visibilitychange', onVisibilityChange);
    inject(DestroyRef).onDestroy(() => {
      this.document.removeEventListener('visibilitychange', onVisibilityChange);
      this.stop();
    });
    effect(() => {
      const session = this.session();
      untracked(() => this.restart(session !== null));
    });
  }

  refresh(): void {
    if (!this.authStore.currentUser()) {
      return;
    }
    const now = new Date();
    this.lastRefresh = now.getTime();
    this.loading.unsubscribe();
    this.loading = new Subscription();
    for (const source of NOTIFICATION_SOURCES) {
      if (source.permissions.every((permission) => this.authStore.hasPermission(permission))) {
        this.loading.add(
          source.load(this.http, now).subscribe({
            next: (items) => this.onLoaded(source.key, items),
            error: () => this.failed.update((failed) => new Set(failed).add(source.key)),
          }),
        );
      }
    }
  }

  markAsRead(id: string): void {
    this.saveRead(new Set(this.readIds()).add(id));
  }

  markAllAsRead(): void {
    this.saveRead(new Set([...this.readIds(), ...this.notifications().map((item) => item.id)]));
  }

  private restart(signedIn: boolean): void {
    this.stop();
    this.items.set({});
    this.failed.set(new Set());
    const user = this.authStore.currentUser();
    this.readIds.set(user ? this.readStorage.load(user.id) : new Set());
    if (signedIn) {
      this.refresh();
      this.timer = setInterval(() => this.refreshIfVisible(), REFRESH_INTERVAL_MS);
    }
  }

  private stop(): void {
    clearInterval(this.timer);
    this.timer = undefined;
    this.loading.unsubscribe();
  }

  private refreshIfVisible(): void {
    if (this.document.visibilityState === 'visible') {
      this.refresh();
    }
  }

  /** L'onglet redevient visible : les tours manqués pendant qu'il était caché sont rattrapés. */
  private refreshIfDue(): void {
    if (Date.now() - this.lastRefresh >= REFRESH_INTERVAL_MS) {
      this.refreshIfVisible();
    }
  }

  private onLoaded(key: NotificationKind, items: readonly AppNotification[]): void {
    this.items.update((current) => ({ ...current, [key]: items }));
    this.failed.update((failed) => new Set([...failed].filter((source) => source !== key)));
    this.forgetSettled(key, items);
  }

  /** Un sujet réglé (article réapprovisionné…) n'est plus « lu » : s'il revient, il est signalé de nouveau. */
  private forgetSettled(key: NotificationKind, items: readonly AppNotification[]): void {
    const current = new Set(items.map((item) => item.id));
    const kept = [...this.readIds()].filter((id) => !id.startsWith(`${key}:`) || current.has(id));
    if (kept.length !== this.readIds().size) {
      this.saveRead(new Set(kept));
    }
  }

  private saveRead(ids: ReadonlySet<string>): void {
    this.readIds.set(ids);
    const user = this.authStore.currentUser();
    if (user) {
      this.readStorage.save(user.id, ids);
    }
  }
}
