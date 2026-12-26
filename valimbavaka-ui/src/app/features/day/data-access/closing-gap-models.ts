import { DiscrepancyReason } from './day-models';

export type ClosingGapStatus = 'TO_REVIEW' | 'REVIEWED';

/** Piste donnée par les autres écarts du même soir ; `article` vaut `null` quand l'autre côté est la caisse. */
export interface ClosingGapHintRDto {
  readonly type: 'FORGOTTEN_SALE' | 'SWAPPED';
  readonly article: string | null;
}

/** Écart trouvé par une clôture (`ClosingGapEntryRDto`, JR-09) ; `articleId` est `null` pour la caisse. */
export interface ClosingGapEntryRDto {
  readonly id: string;
  readonly businessDate: string;
  readonly location: string;
  /** Argent préparé (`expected`) puis reçu pour un autre montant (`counted`), DEP-04. */
  readonly handOver: boolean;
  readonly articleId: string | null;
  readonly reference: string | null;
  readonly name: string | null;
  readonly expected: number;
  readonly counted: number;
  /** Compté − attendu : une quantité, ou des ariary pour la caisse. */
  readonly gap: number;
  readonly value: number;
  readonly seenGap: number | null;
  readonly reason: DiscrepancyReason | null;
  readonly note: string | null;
  readonly countedBy: string | null;
  readonly hints: readonly ClosingGapHintRDto[];
  readonly status: ClosingGapStatus;
  readonly finalReason: DiscrepancyReason | null;
  readonly reviewNote: string | null;
  readonly reviewedAt: string | null;
  readonly reviewedBy: string | null;
}

export interface ClosingGapFilter {
  readonly page: number;
  readonly size: number;
  readonly status?: ClosingGapStatus;
  readonly from?: string;
  readonly to?: string;
}

export interface ClosingGapReviewWDto {
  readonly reason: DiscrepancyReason | null;
  readonly note: string | null;
}
