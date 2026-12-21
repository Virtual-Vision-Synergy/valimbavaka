import { Injectable } from '@angular/core';

const KEY_PREFIX = 'vvs.notifications-read.';

/** Notifications lues, par compte et sur ce poste : des identifiants techniques, aucune donnée sensible. */
@Injectable({ providedIn: 'root' })
export class NotificationReadStorage {
  load(userId: string): ReadonlySet<string> {
    try {
      // eslint-disable-next-line no-restricted-globals -- identifiants de notifications lues, rien de sensible (§9)
      const stored: unknown = JSON.parse(localStorage.getItem(KEY_PREFIX + userId) ?? '[]');
      return new Set(Array.isArray(stored) ? stored.filter((id) => typeof id === 'string') : []);
    } catch {
      return new Set();
    }
  }

  save(userId: string, ids: ReadonlySet<string>): void {
    try {
      // eslint-disable-next-line no-restricted-globals -- identifiants de notifications lues, rien de sensible (§9)
      localStorage.setItem(KEY_PREFIX + userId, JSON.stringify([...ids]));
    } catch {
      // Stockage indisponible (navigation privée) : l'état « lu » vaut pour la session seulement.
    }
  }
}
