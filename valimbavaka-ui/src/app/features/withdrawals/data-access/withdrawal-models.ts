import { PageQuery } from '../../../shared/models/page-response';
import { Tone } from '../../../shared/models/tone';

/** `PREPARED` : mis de côté à la clôture, attend le montant reçu (DEP-04) ; `VALIDATED` : effectué. */
export type WithdrawalStatus = 'PREPARED' | 'VALIDATED' | 'CANCELLED';

export const WITHDRAWAL_TONES: Readonly<Record<WithdrawalStatus, Tone>> = {
  PREPARED: 'warning',
  VALIDATED: 'success',
  CANCELLED: 'danger',
};

/** Décaissement (DEP-02, miroir de `WithdrawalRDto` sans les libellés d'export). */
export interface WithdrawalRDto {
  readonly id: string;
  readonly number: string;
  readonly businessDate: string;
  readonly beneficiary: string;
  readonly reason: string | null;
  readonly stockLocationId: string;
  readonly stockLocationLabel: string | null;
  readonly amount: number;
  /** Montant vraiment reçu ; `null` tant qu'il est seulement préparé. */
  readonly receivedAmount: number | null;
  readonly recordedByName: string;
  readonly confirmedByName: string | null;
  readonly status: WithdrawalStatus;
  readonly cancelReason: string | null;
  readonly preparedAt: string | null;
  readonly confirmedAt: string | null;
  /** Journée dont la caisse a repris l'argent, s'il a été annulé après le verrouillage de la sienne. */
  readonly returnedOn: string | null;
  readonly createdAt: string;
}

/** Nouveau décaissement, en espèces : le serveur fixe le numéro, le jour, l'auteur et le statut. */
export interface WithdrawalWDto {
  readonly amount: number;
  readonly stockLocationId: string;
  readonly beneficiary: string;
  readonly reason: string | null;
}

export interface WithdrawalCancellationWDto {
  readonly reason: string;
}

/** Montant reçu d'un décaissement préparé (DEP-04), et par qui. */
export interface WithdrawalConfirmationWDto {
  readonly received: number;
  readonly beneficiary: string;
}

/** Bon montant d'une remise déjà confirmée (DEP-05), et pourquoi il change. */
export interface WithdrawalCorrectionWDto {
  readonly received: number;
  readonly reason: string;
}

/** Total des décaissements effectués d'une période ; `pending…` : à remettre encore, tous jours compris. */
export interface WithdrawalSummaryRDto {
  readonly from: string;
  readonly to: string;
  readonly count: number;
  readonly total: number;
  readonly pendingCount: number;
  readonly pendingTotal: number;
}

export interface WithdrawalPeriod {
  readonly from: string;
  readonly to: string;
}

export interface WithdrawalFilter extends WithdrawalPeriod {
  readonly status?: WithdrawalStatus;
}

export type WithdrawalQuery = PageQuery & WithdrawalFilter;

/** Longueurs maximales et période, comme le serveur. */
export const WITHDRAWAL_BENEFICIARY_MAX = 100;
export const WITHDRAWAL_REASON_MAX = 200;
export const WITHDRAWAL_MAX_DAYS = 366;
