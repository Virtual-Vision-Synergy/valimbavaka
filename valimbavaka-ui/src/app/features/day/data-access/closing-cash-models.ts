import { WithdrawalStatus } from '../../withdrawals/data-access/withdrawal-models';
import { ClosingCountStatus, DayStatus } from './day-models';

/** Décaissement préparé à la clôture (DEP-04) ; `status` le suit après le verrouillage. */
export interface ClosingPreparationRDto {
  readonly id: string;
  readonly number: string;
  readonly stockLocationId: string;
  readonly amount: number;
  readonly status: WithdrawalStatus;
  readonly recordedByName: string;
  readonly createdAt: string;
}

/**
 * Caisse d'un emplacement (JR-06), en ariary. Espèces attendues = `openingFloat` (fond de caisse de la dernière
 * clôture) + ventes du jour (paiements à la livraison compris, remboursements déduits) − `cashExpenses` (dépenses,
 * DEP-01) − `withdrawals` (décaissements, DEP-02). `otherMethods` : autres moyens de paiement. Tout vaut `null` pour
 * une journée clôturée avant l'enregistrement de la caisse ; `counted`, `gap` et `countedAt` valent `null` tant que
 * rien n'est compté ; `prepared` est la part du compté mise de côté pour le chef (DEP-04) et `floatLeft` le reste, avec
 * lequel le lendemain commence ; `returned` est l'argent préparé un autre soir et remis en caisse ce jour-là, déjà
 * retiré de `withdrawals`. `toHandOver` et `carriedOver` ne servent qu'aux clôtures d'avant DEP-04 (JR-12) : ce
 * qu'elles laissaient à remettre. `required` dit qu'il y a des espèces à compter.
 */
export interface ClosingCashLineRDto {
  readonly locationId: string;
  readonly code: string;
  readonly label: string;
  readonly expected: number | null;
  readonly otherMethods: number | null;
  readonly cashExpenses: number | null;
  /** Espèces remises dans la journée (décaissements, DEP-02), déduites elles aussi. */
  readonly withdrawals: number | null;
  readonly returned: number | null;
  readonly openingFloat: number | null;
  readonly carriedOver: number | null;
  /** Espèces des ventes et des prestations, remboursements déduits. */
  readonly cashReceived: number | null;
  readonly counted: number | null;
  readonly floatLeft: number | null;
  /** Fond gardé le dernier soir où de l'argent a été préparé (JR-14) ; `null` si ce n'est jamais arrivé. */
  readonly suggestedFloat: number | null;
  readonly prepared: number | null;
  readonly preparation: ClosingPreparationRDto | null;
  readonly toHandOver: number | null;
  readonly gap: number | null;
  readonly countedAt: string | null;
  readonly status: ClosingCountStatus;
  readonly required: boolean;
  readonly note: string | null;
}

/**
 * Réponse de `GET /api/v1/days/closing/cash`. Les prestations salon sont données à part : leur moyen de paiement
 * n'est pas saisi, elles ne font donc pas partie des espèces attendues.
 */
export interface ClosingCashRDto {
  readonly businessDate: string;
  readonly status: DayStatus;
  readonly locations: readonly ClosingCashLineRDto[];
  readonly servicesCount: number;
  readonly servicesTotal: number;
  /** Ventes du jour, toutes caisses, remboursements déduits. */
  readonly salesTotal: number;
  /** Dépenses internes du jour (DEP-01), tous moyens de paiement. */
  readonly expensesTotal: number;
  /** Ventes moins dépenses ; négatif si la journée a plus coûté que rapporté. */
  readonly netTotal: number;
}

/** Espèces comptées d'un emplacement, envoyées à `PUT /api/v1/days/closing/cash` (2 décimales au maximum). */
export interface ClosingCashCountWDto {
  readonly locationId: string;
  readonly counted: number;
  /** Explication de l'écart. */
  readonly note: string | null;
}

export interface ClosingCashWDto {
  readonly counts: readonly ClosingCashCountWDto[];
}

/** Argent à mettre de côté pour le chef (DEP-04), avec le comptage de sa caisse : tout est enregistré, ou rien. */
export interface ClosingPreparationWDto {
  readonly count: ClosingCashCountWDto;
  readonly amount: number;
}

/**
 * Réponse de `GET /api/v1/days/closing/checklist` : points à vérifier avant le verrouillage. Seule `blockingDate` le
 * bloque : la journée plus ancienne à clôturer d'abord (JR-15).
 * `deliveriesDone` compte les livraisons du jour livrées, en échec ou annulées ; `lateShootings` les sorties dont le
 * retour prévu est dépassé, `forgottenDate` la plus ancienne journée passée que personne n'a clôturée (`null` si
 * aucune).
 */
export interface ClosingChecklistRDto {
  readonly deliveriesDone: number;
  readonly deliveriesTotal: number;
  readonly lateShootings: number;
  readonly forgottenDate: string | null;
  readonly blockingDate: string | null;
}
