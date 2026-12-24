import { ClosingCountStatus, DayStatus } from './day-models';

/**
 * Caisse d'un emplacement (JR-06), en ariary. Espèces attendues = `openingFloat` (fond de caisse de la dernière
 * clôture) + ventes du jour (paiements à la livraison compris, remboursements déduits) − `cashExpenses` (dépenses,
 * DEP-01) − `withdrawals` (décaissements, DEP-02). `otherMethods` : autres moyens de paiement. Tout vaut `null` pour
 * une journée clôturée avant l'enregistrement de la caisse ; `counted`, `gap` et `countedAt` valent `null` tant que
 * rien n'est compté ; `floatLeft` est le fond de caisse gardé et `toHandOver` le reste, à remettre au chef (JR-12) ;
 * `carriedOver` est la part de `openingFloat` que la dernière clôture n'avait pas encore remise ; `required` dit
 * qu'il y a des espèces à compter.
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
  readonly openingFloat: number | null;
  readonly carriedOver: number | null;
  /** Espèces des ventes et des prestations, remboursements déduits. */
  readonly cashReceived: number | null;
  readonly counted: number | null;
  readonly floatLeft: number | null;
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
  /** Fond de caisse gardé ; `null` : tout reste dans la caisse. */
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
