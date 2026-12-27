import { Injectable } from '@angular/core';

const KEY = 'vvs.logout-pending';

/**
 * Déconnexion demandée mais pas encore confirmée par le serveur (réseau coupé). Le cookie de session n'est pas
 * lisible par la page : sans cette marque, il rouvrirait la session au retour du réseau (AUTH-06). Un simple
 * drapeau, ni jeton ni compte.
 */
@Injectable({ providedIn: 'root' })
export class PendingLogout {
  isSet(): boolean {
    try {
      // eslint-disable-next-line no-restricted-globals -- drapeau de déconnexion, ni jeton ni compte (§9)
      return localStorage.getItem(KEY) !== null;
    } catch {
      return false;
    }
  }

  remember(): void {
    try {
      // eslint-disable-next-line no-restricted-globals -- drapeau de déconnexion, ni jeton ni compte (§9)
      localStorage.setItem(KEY, '1');
    } catch {
      // Stockage indisponible (navigation privée) : la déconnexion dépend alors du seul appel au serveur.
    }
  }

  forget(): void {
    try {
      // eslint-disable-next-line no-restricted-globals -- drapeau de déconnexion, ni jeton ni compte (§9)
      localStorage.removeItem(KEY);
    } catch {
      // Stockage indisponible : rien n'a été retenu.
    }
  }
}
