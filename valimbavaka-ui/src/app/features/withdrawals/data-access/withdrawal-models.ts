import { PageQuery } from '../../../shared/models/page-response';

export type WithdrawalStatus = 'VALIDATED' | 'CANCELLED';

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
  readonly recordedByName: string;
  readonly status: WithdrawalStatus;
  readonly cancelReason: string | null;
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

/** Total d'une période, sans les décaissements annulés. */
export interface WithdrawalSummaryRDto {
  readonly from: string;
  readonly to: string;
  readonly count: number;
  readonly total: number;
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
