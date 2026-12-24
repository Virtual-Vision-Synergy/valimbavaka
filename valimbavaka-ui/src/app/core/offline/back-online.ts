import { effect, inject, untracked } from '@angular/core';
import { ConnectivityService } from './connectivity-service';

/** Appelle `action` à chaque retour du réseau, jamais à l'ouverture de la page. À appeler dans un constructeur. */
export function onBackOnline(action: () => void): void {
  const online = inject(ConnectivityService).isOnline;
  let wasOnline = untracked(online);
  effect(() => {
    const isOnline = online();
    const isBack = isOnline && !wasOnline;
    wasOnline = isOnline;
    if (isBack) {
      untracked(action);
    }
  });
}
