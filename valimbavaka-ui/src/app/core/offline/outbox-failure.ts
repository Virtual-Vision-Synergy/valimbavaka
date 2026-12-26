import { ApiError, errorMessage } from '../http/problem-detail';
import { OutboxEntry } from './outbox-models';

/**
 * Cause d'un envoi raté (SYS-17). NETWORK : le serveur n'a pas répondu (coupure, arrêt, session à renouveler), la
 * saisie reste en attente sans limite. SERVER : il a répondu par une erreur interne ou traite encore l'envoi
 * précédent, on insiste un peu. REFUSED : il a refusé.
 */
export type FailureKind = 'NETWORK' | 'SERVER' | 'REFUSED';

const NETWORK_STATUSES = new Set([0, 401, 408, 429, 502, 503, 504]);
/** 409 provisoire : le serveur traite encore le premier envoi ; un 409 métier, lui, est un refus. */
const REQUEST_IN_PROGRESS = 'REQUEST_IN_PROGRESS';
/** Au-delà, une même erreur interne ne passera pas toute seule : la garder en attente bloquerait la caisse. */
const MAX_SERVER_ERRORS = 5;

export function failureKind(error: unknown): FailureKind {
  if (!(error instanceof ApiError)) {
    return 'REFUSED';
  }
  if (NETWORK_STATUSES.has(error.status)) {
    return 'NETWORK';
  }
  return error.status >= 500 || error.code === REQUEST_IN_PROGRESS ? 'SERVER' : 'REFUSED';
}

/** La saisie après un envoi raté : en attente d'une relance, ou à traiter par la personne (FAILED). */
export function afterFailure(entry: OutboxEntry, error: unknown): OutboxEntry {
  const kind = failureKind(error);
  const serverErrors = (entry.serverErrors ?? 0) + (kind === 'SERVER' ? 1 : 0);
  const stillPending =
    kind === 'NETWORK' || (kind === 'SERVER' && serverErrors < MAX_SERVER_ERRORS);
  return {
    ...entry,
    attempts: entry.attempts + 1,
    serverErrors,
    status: stillPending ? 'PENDING' : 'FAILED',
    errorMessage: errorMessage(error),
    errorCode: error instanceof ApiError ? error.code : undefined,
    networkFailure: undefined,
  };
}

/** La saisie telle qu'à son premier essai : renvoi demandé par la personne, ou ancienne coupure notée comme refus. */
export function asPending(entry: OutboxEntry): OutboxEntry {
  return {
    ...entry,
    attempts: 0,
    serverErrors: 0,
    status: 'PENDING',
    sending: undefined,
    errorMessage: undefined,
    errorCode: undefined,
    networkFailure: undefined,
  };
}
