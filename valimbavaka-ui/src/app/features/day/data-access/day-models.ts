import { StockLocationRDto } from '../../referential/data-access/referential-models';

/** Points de vente alimentés chaque matin depuis l'entrepôt (sous-ensemble de StockLocation). */
export type DispatchDestination = 'SHOP' | 'DELIVERY' | 'SALON';

export const DISPATCH_DESTINATIONS: readonly DispatchDestination[] = ['SHOP', 'DELIVERY', 'SALON'];

/** Code stable de l'emplacement (référentiel SYS-05) → colonne de la grille. */
export const DESTINATION_BY_LOCATION_CODE: Readonly<Record<string, DispatchDestination>> = {
  STORE: 'SHOP',
  DELIVERY: 'DELIVERY',
  TRADE_SHOW: 'SALON',
};

export type DispatchQuantities = Readonly<Record<DispatchDestination, number>>;

export const NO_QUANTITIES: DispatchQuantities = { SHOP: 0, DELIVERY: 0, SALON: 0 };

/** État d'une journée : ouverte par la répartition du matin (JR-01), close par le verrouillage (JR-06). */
export type DayStatus = 'OPEN' | 'CLOSED';

/** Transfert du matin d'une destination (serveur, JR-01). */
export interface DayTransferRDto {
  readonly transferId: string;
  readonly transferNumber: string;
  readonly locationId: string;
  readonly lineCount: number;
  readonly quantity: number;
}

/** Journée de vente (serveur) : `createdAt` = heure d'ouverture, `createdBy` = qui l'a ouverte. */
export interface BusinessDayRDto {
  readonly id: string;
  readonly businessDate: string;
  readonly status: DayStatus;
  readonly transfers: readonly DayTransferRDto[];
  readonly createdAt: string;
  readonly createdBy: string | null;
}

/** Quantité d'un article envoyée vers un emplacement par un transfert du matin (serveur, JR-02). */
export interface DayQuantityRDto {
  readonly locationId: string;
  readonly quantity: number;
}

/** Article fini actif disponible à l'entrepôt (serveur) ; `yesterday` = envois du dernier jour ouvré. */
export interface DayOpeningLineRDto {
  readonly articleId: string;
  readonly code: string;
  readonly name: string;
  readonly unit: string;
  readonly threshold: number;
  readonly warehouse: number;
  readonly yesterday: readonly DayQuantityRDto[];
}

/** Grille de répartition du jour (`GET /api/v1/days/opening`) ; `day` est posé si la journée est déjà ouverte. */
export interface DayOpeningRDto {
  readonly businessDate: string;
  readonly previousDay: string | null;
  readonly day: BusinessDayRDto | null;
  readonly warehouseLocationId: string;
  readonly destinations: readonly StockLocationRDto[];
  readonly lines: readonly DayOpeningLineRDto[];
}

/** Quantité d'un article envoyée de l'entrepôt vers une destination. */
export interface DispatchLineWDto {
  readonly articleId: string;
  readonly destinationId: string;
  readonly quantity: number;
}

/** Ouverture du jour (`POST /api/v1/days`) : la date est celle du serveur ; aucune ligne = sans transfert. */
export interface DayOpeningWDto {
  readonly lines: readonly DispatchLineWDto[];
}

/** Reste de la veille réintégré automatiquement (non fourni par le serveur pour l'instant). */
export interface CarryOverRDto {
  readonly destination: DispatchDestination;
  readonly quantity: number;
}

/** Ligne de la grille : quantités proposées (zéro), modifiables ; `yesterday` = envois de la veille (JR-02). */
export interface DispatchLineRDto {
  readonly articleId: string;
  readonly reference: string;
  readonly name: string;
  readonly threshold: number;
  readonly warehouse: number;
  readonly carryOver: CarryOverRDto | null;
  readonly proposed: DispatchQuantities;
  readonly yesterday: DispatchQuantities;
}

/** Bon de transfert généré par destination à la validation. */
export interface DispatchVoucherRDto {
  readonly number: string;
  readonly destination: DispatchDestination;
  readonly lineCount: number;
  readonly units: number;
}

/** Grille affichée par l'écran d'ouverture, construite à partir de `DayOpeningRDto`. */
export interface DayOpeningGrid {
  readonly date: string;
  readonly previousDay: string | null;
  readonly rounds: number;
  readonly lines: readonly DispatchLineRDto[];
  /** Identifiant de l'emplacement de chaque colonne ; absent si l'emplacement est inactif. */
  readonly destinationIds: Partial<Record<DispatchDestination, string>>;
  /** Bons du matin si la journée est déjà ouverte, sinon null. */
  readonly vouchers: readonly DispatchVoucherRDto[] | null;
}

/** Motif obligatoire pour tout écart de comptage à la clôture (JR-05). */
export type DiscrepancyReason = 'BREAKAGE' | 'LOSS' | 'ENTRY_ERROR' | 'SAMPLE' | 'OTHER';

export const DISCREPANCY_REASONS: readonly DiscrepancyReason[] = [
  'BREAKAGE',
  'LOSS',
  'ENTRY_ERROR',
  'SAMPLE',
  'OTHER',
];

/** Motifs offerts aux vendeuses (JR-09) ; « Autre » attend l'accord de l'administrateur. */
export const SELLER_REASONS: readonly DiscrepancyReason[] = ['BREAKAGE', 'LOSS', 'OTHER'];

/**
 * État d'un comptage donné par le serveur (JR-09) : pas compté, à recompter (le premier comptage à l'aveugle diffère),
 * périmé (le stock ou la caisse a bougé depuis), écart à expliquer, écart expliqué, juste.
 */
export type ClosingCountStatus =
  'NOT_COUNTED' | 'RECOUNT' | 'MOVED' | 'UNEXPLAINED' | 'EXPLAINED' | 'MATCHED';

/** Ce comptage ne vaut plus rien : il faut en saisir un autre. */
export function needsCount(status: ClosingCountStatus): boolean {
  return status === 'NOT_COUNTED' || status === 'RECOUNT' || status === 'MOVED';
}

/**
 * Un article d'un emplacement à la clôture (`ClosingViewLineRDto`). Les quantités attendues valent `null` tant que la
 * vendeuse ne doit pas les connaître : elle compte à l'aveugle (JR-09).
 */
export interface ClosingLineRDto {
  readonly articleId: string;
  readonly reference: string;
  readonly name: string;
  /** Stock présent à l'ouverture de la journée (reste des jours précédents). */
  readonly opening: number | null;
  /** Entré directement dans l'emplacement : réceptions, productions et corrections d'inventaire (parfois négatif). */
  readonly received: number | null;
  readonly transferred: number | null;
  readonly returned: number | null;
  readonly sold: number | null;
  readonly delivered: number | null;
  readonly salon: number | null;
  readonly shooting: number | null;
  /** Théorique = report + reçu + transféré + retour − vendu − livré − salon − shooting. */
  readonly theoretical: number | null;
  readonly systemStock: number | null;
  readonly status: ClosingCountStatus;
  /** Comptage du soir enregistré (JR-05) ; `null` tant que la ligne n'est pas comptée. */
  readonly counted: number | null;
  readonly reason: DiscrepancyReason | null;
  readonly note: string | null;
  /** Premier écart vu par la vendeuse avant qu'elle ne change son comptage ; montré à l'administrateur seulement. */
  readonly seenGap: number | null;
}

export interface ClosingLocationRDto {
  readonly locationId: string;
  /** Code stable de l'emplacement (`STORE`, `DELIVERY`, `TRADE_SHOW`). */
  readonly code: string;
  readonly label: string;
  readonly lines: readonly ClosingLineRDto[];
}

/** Réponse de `GET /api/v1/days/closing`. */
export interface DayClosingRDto {
  readonly businessDayId: string;
  readonly businessDate: string;
  readonly status: DayStatus;
  readonly locations: readonly ClosingLocationRDto[];
}

export interface ClosingLocation {
  readonly location: DispatchDestination;
  /** Identifiant de l'emplacement, envoyé avec chaque comptage. */
  readonly locationId: string;
  readonly lines: readonly ClosingLineRDto[];
}

export interface DayClosing {
  readonly date: string;
  /** `CLOSED` une fois la journée verrouillée (JR-06) : plus aucune saisie, consultation seule. */
  readonly status: DayStatus;
  readonly locations: readonly ClosingLocation[];
}

/** Comptage d'une ligne envoyé à `PUT /api/v1/days/closing/counts` : le serveur calcule théorique et écart. */
export interface ClosingCountWDto {
  readonly locationId: string;
  readonly articleId: string;
  readonly counted: number;
  readonly reason: DiscrepancyReason | null;
  readonly note: string | null;
}

export interface DayClosingCountsWDto {
  readonly counts: readonly ClosingCountWDto[];
}

/**
 * Écran de clôture à partir de la réponse du serveur : un bloc par colonne (Boutique, Livraison, Salon). Un emplacement
 * inconnu de la grille est ignoré.
 */
export function toDayClosing(closing: DayClosingRDto): DayClosing {
  const locations = closing.locations.flatMap((block): ClosingLocation[] => {
    const location = DESTINATION_BY_LOCATION_CODE[block.code];
    if (!location) {
      return [];
    }
    return [{ location, locationId: block.locationId, lines: block.lines }];
  });
  return {
    date: closing.businessDate,
    status: closing.status,
    locations,
  };
}

export function sumQuantities(quantities: DispatchQuantities): number {
  return quantities.SHOP + quantities.DELIVERY + quantities.SALON;
}

/**
 * Grille de l'écran à partir de la réponse du serveur : quantités proposées à zéro, quantités du dernier
 * jour ouvré rangées par colonne (un emplacement hors grille est ignoré).
 */
export function toOpeningGrid(opening: DayOpeningRDto): DayOpeningGrid {
  const destinationIds: Partial<Record<DispatchDestination, string>> = {};
  for (const location of opening.destinations) {
    const destination = DESTINATION_BY_LOCATION_CODE[location.code];
    if (destination) {
      destinationIds[destination] = location.id;
    }
  }
  return {
    date: opening.businessDate,
    previousDay: opening.previousDay,
    rounds: 0,
    destinationIds,
    vouchers: opening.day ? toVouchers(opening.day, destinationIds) : null,
    lines: opening.lines.map((line) => ({
      articleId: line.articleId,
      reference: line.code,
      name: line.name,
      threshold: line.threshold,
      warehouse: line.warehouse,
      carryOver: null,
      proposed: NO_QUANTITIES,
      yesterday: toQuantities(line.yesterday, destinationIds),
    })),
  };
}

/** Quantités d'un article par colonne, à partir des quantités par emplacement du serveur. */
export function toQuantities(
  sent: readonly DayQuantityRDto[],
  destinationIds: DayOpeningGrid['destinationIds'],
): DispatchQuantities {
  const quantities: Record<DispatchDestination, number> = { ...NO_QUANTITIES };
  for (const entry of sent) {
    const destination = DISPATCH_DESTINATIONS.find(
      (key) => destinationIds[key] === entry.locationId,
    );
    if (destination) {
      quantities[destination] += Number(entry.quantity);
    }
  }
  return quantities;
}

/** Bons du matin d'une journée ouverte, dans l'ordre du serveur ; un emplacement hors grille est ignoré. */
export function toVouchers(
  day: BusinessDayRDto,
  destinationIds: DayOpeningGrid['destinationIds'],
): DispatchVoucherRDto[] {
  return day.transfers.flatMap((transfer) => {
    const destination = DISPATCH_DESTINATIONS.find(
      (key) => destinationIds[key] === transfer.locationId,
    );
    return destination
      ? [
          {
            number: transfer.transferNumber,
            destination,
            lineCount: transfer.lineCount,
            units: transfer.quantity,
          },
        ]
      : [];
  });
}

/** Corps de l'ouverture : une ligne par article et par destination dont la quantité est positive. */
export function toDayOpeningWDto(
  grid: DayOpeningGrid,
  rows: readonly { readonly articleId: string; readonly quantities: DispatchQuantities }[],
): DayOpeningWDto {
  const lines: DispatchLineWDto[] = [];
  for (const row of rows) {
    for (const destination of DISPATCH_DESTINATIONS) {
      const destinationId = grid.destinationIds[destination];
      const quantity = row.quantities[destination];
      if (destinationId && quantity > 0) {
        lines.push({ articleId: row.articleId, destinationId, quantity });
      }
    }
  }
  return { lines };
}
