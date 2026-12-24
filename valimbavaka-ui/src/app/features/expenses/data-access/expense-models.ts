import { PageQuery } from '../../../shared/models/page-response';

/**
 * Catégories (miroir de `ExpenseCategory`). `WITHDRAWAL`, le décaissement, n'est pas une dépense : l'argent est
 * remis au chef ou à la banque, il sort de la caisse sans toucher au net (DEP-02).
 */
export type ExpenseCategory =
  'MEAL' | 'TRANSPORT' | 'SUPPLIES' | 'MAINTENANCE' | 'OTHER' | 'WITHDRAWAL';

/** Ce qu'une dépense peut payer. */
export const EXPENSE_CATEGORIES: readonly ExpenseCategory[] = [
  'MEAL',
  'TRANSPORT',
  'SUPPLIES',
  'MAINTENANCE',
  'OTHER',
];

/** Moyens de paiement (miroir de `ExpensePayment`) : seules les espèces sortent de la caisse de la clôture. */
export type ExpensePayment = 'CASH' | 'MVOLA' | 'ORANGE_MONEY' | 'CARD';

export const EXPENSE_PAYMENTS: readonly ExpensePayment[] = [
  'CASH',
  'MVOLA',
  'ORANGE_MONEY',
  'CARD',
];

export type ExpenseStatus = 'VALIDATED' | 'CANCELLED';

/** Dépense interne (DEP-01, miroir de `ExpenseRDto` sans les libellés d'export). */
export interface ExpenseRDto {
  readonly id: string;
  readonly number: string;
  readonly businessDate: string;
  readonly category: ExpenseCategory;
  readonly paymentMethod: ExpensePayment;
  readonly stockLocationId: string;
  readonly stockLocationLabel: string | null;
  readonly amount: number;
  readonly reason: string;
  readonly beneficiary: string | null;
  readonly recordedByName: string;
  readonly status: ExpenseStatus;
  readonly cancelReason: string | null;
  readonly createdAt: string;
}

/** Nouvelle dépense : le serveur fixe le numéro, le jour, l'auteur et le statut. */
export interface ExpenseWDto {
  readonly amount: number;
  readonly category: ExpenseCategory;
  readonly paymentMethod: ExpensePayment;
  readonly stockLocationId: string;
  readonly reason: string;
  readonly beneficiary: string | null;
}

export interface ExpenseCancellationWDto {
  readonly reason: string;
}

export interface ExpenseCategoryTotalRDto {
  readonly category: ExpenseCategory;
  readonly count: number;
  readonly amount: number;
}

/** Totaux d'une période, sans les dépenses annulées. */
export interface ExpenseSummaryRDto {
  readonly from: string;
  readonly to: string;
  readonly count: number;
  readonly total: number;
  readonly cashTotal: number;
  /** Espèces remises (décaissements), hors des autres totaux. */
  readonly withdrawn: number;
  readonly categories: readonly ExpenseCategoryTotalRDto[];
}

export interface ExpensePeriod {
  readonly from: string;
  readonly to: string;
}

export interface ExpenseFilter extends ExpensePeriod {
  readonly category?: ExpenseCategory;
  readonly status?: ExpenseStatus;
}

export type ExpenseQuery = PageQuery & ExpenseFilter;

/** Longueurs maximales et période, comme le serveur. */
export const EXPENSE_REASON_MAX = 200;
export const EXPENSE_BENEFICIARY_MAX = 100;
export const EXPENSE_MAX_DAYS = 366;
