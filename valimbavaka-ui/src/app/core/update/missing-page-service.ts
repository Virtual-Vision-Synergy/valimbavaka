import { DOCUMENT } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { NavigationError } from '@angular/router';
import { ToastService } from '../../shared/components/toast/toast-service';

/** Message de Chrome et Edge, de Firefox puis de Safari quand le fichier d'une page ne se charge pas. */
const MISSING_CHUNK = /dynamically imported module|importing a module script failed/i;
const LAST_RELOAD_KEY = 'vvs.lastUpdateReload';
/** Un second échec si rapproché ne vient pas d'une mise à jour : on n'entre pas dans une boucle de rechargements. */
const RELOAD_PAUSE_MS = 30_000;

/**
 * Page dont le fichier n'existe plus : l'application a été mise à jour pendant que cet onglet était ouvert. Elle est
 * rechargée sur la page demandée, seulement si le serveur répond ; sinon un message explique pourquoi rien ne s'ouvre.
 */
@Injectable({ providedIn: 'root' })
export class MissingPageService {
  private readonly http = inject(HttpClient);
  private readonly toast = inject(ToastService);
  private readonly view = inject(DOCUMENT).defaultView;

  handle(failure: NavigationError): void {
    const message = failure.error instanceof Error ? failure.error.message : '';
    if (!this.view || !MISSING_CHUNK.test(message)) {
      return;
    }
    if (this.reloadedRecently(this.view)) {
      this.explain();
      return;
    }
    const view = this.view;
    this.http
      .get('/index.html', { responseType: 'text', headers: { 'Cache-Control': 'no-cache' } })
      .subscribe({
        next: () => {
          view.sessionStorage.setItem(LAST_RELOAD_KEY, String(Date.now()));
          view.location.assign(failure.url);
        },
        error: () => this.explain(),
      });
  }

  private reloadedRecently(view: Window): boolean {
    const last = Number(view.sessionStorage.getItem(LAST_RELOAD_KEY) ?? 0);
    return Date.now() - last < RELOAD_PAUSE_MS;
  }

  private explain(): void {
    this.toast.show('common.pageNotLoaded', {}, 'warning');
  }
}
