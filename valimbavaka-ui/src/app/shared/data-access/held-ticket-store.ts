import { DOCUMENT, DestroyRef, Injectable, computed, inject, signal } from '@angular/core';
import {
  COUNTER_PAYMENTS,
  PaymentMethod,
  SALE_CHANNELS,
  SaleChannel,
  SpecialDiscount,
} from '../models/commerce';
import { newUuid } from '../utils/uuid';

/** Ligne d'un ticket en attente ; le libellé ne sert qu'à nommer l'article, aucun prix n'est figé. */
export interface HeldTicketLine {
  readonly articleId: string;
  readonly name: string;
  readonly quantity: number;
  /** Part offerte (VTE-10) ; absente quand rien n'est offert. */
  readonly offeredQuantity?: number;
}

/**
 * Un ticket de caisse mis en attente (VTE-06), gardé sur ce poste. Ce n'est pas une vente : ni numéro, ni prix ;
 * à la reprise, prix, stock et promotions viennent du catalogue du moment.
 */
export interface HeldTicket {
  readonly id: string;
  /** Instant de la mise en attente (ISO 8601). */
  readonly heldAt: string;
  readonly channel: SaleChannel;
  readonly sellerId: string | null;
  readonly sellerName: string | null;
  readonly lines: readonly HeldTicketLine[];
  readonly promoCode: string | null;
  /** Remise de l'administrateur (VTE-14) ; absente quand il n'y en a pas. */
  readonly special?: SpecialDiscount;
  readonly payment: PaymentMethod;
  /** Montants saisis par mode quand le paiement est partagé (VTE-05) ; absents avec un seul mode. */
  readonly split?: Readonly<Partial<Record<PaymentMethod, number>>>;
}

const STORAGE_KEY = 'vvs-held-tickets';
/** À augmenter si la forme d'un ticket change : les données d'une autre version sont ignorées. */
const STORAGE_VERSION = 1;

/** Règlements possibles à la caisse (« à la livraison » est réservé au livreur). */

/**
 * Tickets en attente du poste : alimenté par la caisse, compté par la clôture du jour. Ils sont gardés dans le
 * navigateur (décision client du 21/12/2026), donc survivent au rechargement et à la déconnexion, et restent
 * communs aux onglets. Sans stockage local, ils ne vivent que le temps de la page.
 */
@Injectable({ providedIn: 'root' })
export class HeldTicketStore {
  private readonly items = signal<readonly HeldTicket[]>(readTickets() ?? []);

  /** Vrai quand la dernière écriture a échoué : la mémoire est alors plus complète que le stockage. */
  private memoryOnly = false;

  readonly tickets = this.items.asReadonly();
  readonly count = computed(() => this.items().length);

  constructor() {
    const view = inject(DOCUMENT).defaultView;
    const listener = (event: StorageEvent): void => {
      if (!this.memoryOnly && (event.key === STORAGE_KEY || event.key === null)) {
        this.items.set(readTickets() ?? []);
      }
    };
    view?.addEventListener('storage', listener);
    inject(DestroyRef).onDestroy(() => view?.removeEventListener('storage', listener));
  }

  /** Garde un ticket ; `false` si le navigateur n'a pas pu l'écrire (il reste alors en mémoire). */
  hold(ticket: Omit<HeldTicket, 'id'>): boolean {
    return this.update((tickets) => [...tickets, { ...ticket, id: newUuid() }]);
  }

  remove(id: string): void {
    this.update((tickets) => tickets.filter((ticket) => ticket.id !== id));
  }

  /** Repart de ce qui est stocké : un autre onglet a pu ajouter ou retirer un ticket entre-temps. */
  private update(change: (tickets: readonly HeldTicket[]) => readonly HeldTicket[]): boolean {
    const next = change(this.current());
    this.items.set(next);
    this.memoryOnly = !writeTickets(next);
    return !this.memoryOnly;
  }

  private current(): readonly HeldTicket[] {
    return this.memoryOnly ? this.items() : (readTickets() ?? this.items());
  }
}

/** `null` si le stockage est inaccessible ; une donnée illisible ou d'une autre version donne une liste vide. */
function readTickets(): readonly HeldTicket[] | null {
  let raw: string | null;
  try {
    // eslint-disable-next-line no-restricted-globals -- panier du poste, ni jeton ni donnée cliente (§9)
    raw = localStorage.getItem(STORAGE_KEY);
  } catch {
    return null;
  }
  try {
    const stored: unknown = JSON.parse(raw ?? 'null');
    return isRecord(stored) &&
      stored['version'] === STORAGE_VERSION &&
      Array.isArray(stored['tickets'])
      ? stored['tickets'].filter(isHeldTicket)
      : [];
  } catch {
    return [];
  }
}

function writeTickets(tickets: readonly HeldTicket[]): boolean {
  try {
    // eslint-disable-next-line no-restricted-globals -- panier du poste, ni jeton ni donnée cliente (§9)
    localStorage.setItem(STORAGE_KEY, JSON.stringify({ version: STORAGE_VERSION, tickets }));
    return true;
  } catch {
    return false;
  }
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}

function isHeldTicket(value: unknown): value is HeldTicket {
  return (
    isRecord(value) &&
    hasTicketHeader(value) &&
    hasTicketLines(value) &&
    (value['special'] === undefined || isSpecial(value['special'])) &&
    (value['split'] === undefined || isSplit(value['split']))
  );
}

function isSpecial(value: unknown): value is SpecialDiscount {
  return (
    isRecord(value) &&
    (value['kind'] === 'PERCENT' || value['kind'] === 'AMOUNT') &&
    typeof value['value'] === 'number' &&
    value['value'] > 0
  );
}

function isSplit(value: unknown): value is NonNullable<HeldTicket['split']> {
  return (
    isRecord(value) &&
    Object.entries(value).every(
      ([method, amount]) =>
        COUNTER_PAYMENTS.some((payment) => payment === method) &&
        typeof amount === 'number' &&
        amount >= 0,
    )
  );
}

function hasTicketHeader(value: Record<string, unknown>): boolean {
  return (
    typeof value['id'] === 'string' &&
    typeof value['heldAt'] === 'string' &&
    !Number.isNaN(Date.parse(value['heldAt'])) &&
    SALE_CHANNELS.some((channel) => channel === value['channel']) &&
    COUNTER_PAYMENTS.some((payment) => payment === value['payment']) &&
    ['sellerId', 'sellerName', 'promoCode'].every(
      (key) => value[key] === null || typeof value[key] === 'string',
    )
  );
}

function hasTicketLines(value: Record<string, unknown>): boolean {
  const lines = value['lines'];
  return Array.isArray(lines) && lines.length > 0 && lines.every(isHeldLine);
}

function isHeldLine(value: unknown): value is HeldTicketLine {
  return (
    isRecord(value) &&
    typeof value['articleId'] === 'string' &&
    typeof value['name'] === 'string' &&
    typeof value['quantity'] === 'number' &&
    value['quantity'] > 0 &&
    (value['offeredQuantity'] === undefined || typeof value['offeredQuantity'] === 'number')
  );
}
