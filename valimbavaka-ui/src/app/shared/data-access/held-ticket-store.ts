import { Injectable, computed, signal } from '@angular/core';

/** Un ticket de caisse mis en attente (VTE-06), gardé sur ce poste. */
export interface HeldTicket {
  readonly id: string;
}

/** Tickets en attente du poste : alimenté par la caisse, compté par la clôture du jour. */
@Injectable({ providedIn: 'root' })
export class HeldTicketStore {
  private readonly items = signal<readonly HeldTicket[]>([]);

  readonly tickets = this.items.asReadonly();
  readonly count = computed(() => this.items().length);
}
