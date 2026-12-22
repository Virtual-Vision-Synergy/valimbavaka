import { DayStatus } from './day-models';

/**
 * Caisse d'un emplacement (JR-06), en ariary : espèces attendues d'après les ventes du jour (paiements à la livraison
 * compris, remboursements et dépenses en espèces déduits), autres moyens de paiement, et `cashExpenses`, les dépenses
 * déjà déduites (DEP-01). Tout vaut `null` pour une journée clôturée avant l'enregistrement de la caisse ; `counted`,
 * `gap` et `countedAt` valent `null` tant que rien n'est compté.
 */
export interface ClosingCashLineRDto {
  readonly locationId: string;
  readonly code: string;
  readonly label: string;
  readonly expected: number | null;
  readonly otherMethods: number | null;
  readonly cashExpenses: number | null;
  readonly counted: number | null;
  readonly gap: number | null;
  readonly countedAt: string | null;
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
}

/** Espèces comptées d'un emplacement, envoyées à `PUT /api/v1/days/closing/cash` (2 décimales au maximum). */
export interface ClosingCashCountWDto {
  readonly locationId: string;
  readonly counted: number;
}

export interface ClosingCashWDto {
  readonly counts: readonly ClosingCashCountWDto[];
}

/**
 * Réponse de `GET /api/v1/days/closing/checklist` : points à vérifier avant le verrouillage, sans le bloquer.
 * `deliveriesDone` compte les livraisons du jour livrées, en échec ou annulées ; `lateShootings` les sorties dont le
 * retour prévu est dépassé, `forgottenDate` la plus ancienne journée passée que personne n'a clôturée (`null` si
 * aucune).
 */
export interface ClosingChecklistRDto {
  readonly deliveriesDone: number;
  readonly deliveriesTotal: number;
  readonly lateShootings: number;
  readonly forgottenDate: string | null;
}
