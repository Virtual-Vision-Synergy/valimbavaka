import { DOCUMENT } from '@angular/common';
import { DestroyRef, Injectable, InjectionToken, inject, signal } from '@angular/core';

const DEVICE_HOSTS = new Set(['localhost', '127.0.0.1', '[::1]']);

/**
 * Vrai quand le serveur tourne sur l'ordinateur lui-même (poste de la boutique) : couper le Wi-Fi n'empêche pas de
 * le joindre (SYS-17).
 */
export const SERVER_ON_DEVICE = new InjectionToken<boolean>('SERVER_ON_DEVICE', {
  providedIn: 'root',
  factory: () => DEVICE_HOSTS.has(inject(DOCUMENT).defaultView?.location.hostname ?? ''),
});

/**
 * État du réseau du navigateur, réactif (événements `online` / `offline`). Avec un serveur sur le poste, l'état du
 * Wi-Fi ne dit rien : toujours en ligne, un serveur arrêté se voit à l'échec de l'envoi.
 */
@Injectable({ providedIn: 'root' })
export class ConnectivityService {
  private readonly online = signal(true);
  readonly isOnline = this.online.asReadonly();

  constructor() {
    const view = inject(DOCUMENT).defaultView;
    if (!view || inject(SERVER_ON_DEVICE)) {
      return;
    }
    this.online.set(view.navigator.onLine);
    const goOnline = (): void => this.online.set(true);
    const goOffline = (): void => this.online.set(false);
    view.addEventListener('online', goOnline);
    view.addEventListener('offline', goOffline);
    inject(DestroyRef).onDestroy(() => {
      view.removeEventListener('online', goOnline);
      view.removeEventListener('offline', goOffline);
    });
  }
}
