import { ClosingCountStatus, DayStatus } from './day-models';

/**
 * Caisse d'un emplacement (JR-06), en ariary. Espèces attendues = `openingFloat` (fond laissé par la dernière clôture)
 * + ventes du jour (paiements à la livraison compris, remboursements déduits) − `cashExpenses` (dépenses, DEP-01).
 * `otherMethods` : autres moyens de paiement. Tout vaut `null` pour une journée clôturée avant l'enregistrement de la
 * caisse ; `counted`, `gap` et `countedAt` valent `null` tant que rien n'est compté ; `floatLeft` est la part du
 * compté laissée en caisse pour le lendemain. La vendeuse compte à l'aveugle (JR-09) : `expected` et `gap` lui sont
 * cachés jusqu'à son second comptage ; `required` dit qu'il y a des espèces à compter.
 */
export interface ClosingCashLineRDto {
  readonly locationId: string;
  readonly code: string;
  readonly label: string;
  readonly expected: number | null;
  readonly otherMethods: number | null;
  readonly cashExpenses: number | null;
  readonly openingFloat: number | null;
  readonly counted: number | null;
  readonly floatLeft: number | null;
  readonly gap: number | null;
  readonly countedAt: string | null;
  readonly status: ClosingCountStatus;
  readonly required: boolean;
  readonly note: string | null;
  readonly seenGap: number | null;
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
  /** Ventes du jour, toutes caisses, remboursements déduits ; caché tant que la caisse se compte à l'aveugle. */
  readonly salesTotal: number | null;
  /** Dépenses internes du jour (DEP-01), tous moyens de paiement. */
  readonly expensesTotal: number;
  /** Ventes moins dépenses ; négatif si la journée a plus coûté que rapporté. */
  readonly netTotal: number | null;
}

/** Espèces comptées d'un emplacement, envoyées à `PUT /api/v1/days/closing/cash` (2 décimales au maximum). */
export interface ClosingCashCountWDto {
  readonly locationId: string;
  readonly counted: number;
  /** Fond laissé en caisse, au plus le montant compté ; `null` s'il n'est pas dit. */
  readonly floatLeft: number | null;
  /** Explication de l'écart. */
  readonly note: string | null;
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
