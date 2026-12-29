import { CurrentUserRDto } from '../auth/auth-models';
import { newUuid } from '../../shared/utils/uuid';
import { AmountGap, EntrySummary, OutboxEntry, OutboxMethod } from './outbox-models';

/** Heure de la saisie, envoyée au rejeu seulement : le serveur signale une saisie d'une autre journée (SYS-17). */
const ENTERED_AT_HEADER = 'X-Entered-At';
const LATE_ENTRY_HEADER = 'X-Late-Entry';
/** Longueur acceptée par le serveur pour décrire une saisie abandonnée. */
const SUMMARY_MAX_LENGTH = 250;
/** Fin gardée d'une description trop longue : le montant y est (VTE-18). */
const SUMMARY_TAIL_LENGTH = 30;

/** Écriture à envoyer, telle que l'écran la demande. */
export interface EntryRequest {
  readonly method: OutboxMethod;
  readonly url: string;
  readonly body?: unknown;
  readonly summary?: EntrySummary;
}

/** Saisie neuve du compte connecté ; `createdAt` fixe sa place dans la file. */
export function createEntry(
  request: EntryRequest,
  owner: CurrentUserRDto | null,
  createdAt: number,
): OutboxEntry {
  return {
    id: newUuid(),
    ownerId: owner?.id,
    ownerName: owner ? `${owner.firstName} ${owner.lastName}` : undefined,
    method: request.method,
    url: request.url,
    body: request.body,
    createdAt,
    attempts: 0,
    status: 'PENDING',
    summary: request.summary,
  };
}

/** En-têtes d'une saisie partie après coup ; un envoi direct n'en a pas (l'horloge du poste peut être fausse). */
export function replayHeaders(entry: OutboxEntry): Record<string, string> {
  const enteredAt = { [ENTERED_AT_HEADER]: new Date(entry.createdAt).toISOString() };
  return entry.lateAccepted ? { ...enteredAt, [LATE_ENTRY_HEADER]: 'accepted' } : enteredAt;
}

/**
 * Écart entre le montant montré à la personne et le `total` enregistré par le serveur au rejeu (VTE-18) ; `null` si
 * la saisie n'a pas de montant ou si les deux sont égaux, à l'arrondi près (moins de 1 Ar).
 */
export function amountGap(entry: OutboxEntry, response: unknown): AmountGap | null {
  const displayed = entry.summary?.amount;
  const recorded = (response as { readonly total?: unknown } | null)?.total;
  if (displayed === undefined || typeof recorded !== 'number') {
    return null;
  }
  return Math.abs(recorded - displayed) < 1 ? null : { displayed, recorded };
}

/** Trace d'une saisie abandonnée, pour le journal du serveur (SYS-17). */
export function discardTrace(entry: OutboxEntry, label: string): Record<string, string | null> {
  return {
    entryKey: entry.id,
    enteredAt: new Date(entry.createdAt).toISOString(),
    summary: shorten(label),
    enteredBy: entry.ownerName ?? null,
  };
}

function shorten(label: string): string {
  if (label.length <= SUMMARY_MAX_LENGTH) {
    return label;
  }
  const start = label.slice(0, SUMMARY_MAX_LENGTH - SUMMARY_TAIL_LENGTH - 1);
  return `${start}…${label.slice(-SUMMARY_TAIL_LENGTH)}`;
}
