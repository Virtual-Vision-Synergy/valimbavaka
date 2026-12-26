import { ClosingCashLineRDto, ClosingCashRDto } from './closing-cash-models';
import { ClosingGapEntryRDto } from './closing-gap-models';
import { ClosingLineRDto, DayClosingRDto } from './day-models';

/** Réponses du serveur à la clôture, à n'utiliser que dans les tests. */
export const SOAP: ClosingLineRDto = {
  articleId: 'soap',
  reference: 'ART-0031',
  name: 'Savon noir',
  opening: 4,
  received: 0,
  transferred: 30,
  returned: 1,
  sold: 19,
  delivered: 0,
  salon: 0,
  shooting: 2,
  theoretical: 14,
  systemStock: 14,
  status: 'NOT_COUNTED',
  counted: null,
  reason: null,
  note: null,
};

export const OIL: ClosingLineRDto = {
  ...SOAP,
  articleId: 'oil',
  reference: 'ART-0087',
  name: 'Huile de coco',
  opening: 0,
  transferred: 10,
  returned: 0,
  sold: 4,
  shooting: 0,
  theoretical: 6,
  systemStock: 6,
};

/** Savon compté 12 pour 14, expliqué ; huile juste. */
export const SAVED_LINES: readonly ClosingLineRDto[] = [
  { ...SOAP, status: 'EXPLAINED', counted: 12, reason: 'BREAKAGE', note: 'Deux flacons tombés' },
  { ...OIL, status: 'MATCHED', counted: 6 },
];

export function closingOf(
  lines: readonly ClosingLineRDto[] = [SOAP, OIL],
  status: 'OPEN' | 'CLOSED' = 'OPEN',
): DayClosingRDto {
  return {
    businessDayId: 'day-id',
    businessDate: '2026-11-11',
    status,
    locations: [
      { locationId: 'store-id', code: 'STORE', label: 'Boutique', lines },
      { locationId: 'delivery-id', code: 'DELIVERY', label: 'Livraison', lines: [] },
      { locationId: 'salon-id', code: 'TRADE_SHOW', label: 'Salon', lines: [] },
    ],
  };
}

/** Boutique : 486 500 Ar attendus, pas encore comptés. */
export const TILL: ClosingCashLineRDto = {
  locationId: 'store-id',
  code: 'STORE',
  label: 'Boutique',
  expected: 486500,
  otherMethods: 7000,
  cashExpenses: 0,
  withdrawals: 0,
  returned: 0,
  openingFloat: 0,
  carriedOver: 0,
  cashReceived: 486500,
  counted: null,
  floatLeft: null,
  suggestedFloat: null,
  prepared: 0,
  preparation: null,
  toHandOver: null,
  gap: null,
  countedAt: null,
  status: 'NOT_COUNTED',
  required: true,
  note: null,
};

export const TILL_SAVED: ClosingCashLineRDto = {
  ...TILL,
  counted: 485000,
  floatLeft: 485000,
  toHandOver: 0,
  gap: -1500,
  countedAt: '2026-11-11T15:00:00Z',
  status: 'EXPLAINED',
  note: 'Monnaie rendue en trop',
};

/** 436 500 Ar préparés par Hanta sur 486 500 comptés : 50 000 restent pour demain (DEP-04). */
export const TILL_PREPARED: ClosingCashLineRDto = {
  ...TILL,
  counted: 486500,
  floatLeft: 50000,
  prepared: 436500,
  preparation: {
    id: 'dec-1',
    number: 'DEC-0005',
    stockLocationId: 'store-id',
    amount: 436500,
    status: 'PREPARED',
    recordedByName: 'Hanta R.',
    createdAt: '2026-11-11T15:00:00Z',
  },
  toHandOver: 0,
  gap: 0,
  countedAt: '2026-11-11T15:00:00Z',
  status: 'MATCHED',
};

const NO_CASH = { ...TILL, expected: 0, otherMethods: 0, required: false };

/** Caisse de la boutique `store`, rien à compter ailleurs. */
export function cashOf(
  store: Partial<ClosingCashLineRDto> = {},
  day: Partial<ClosingCashRDto> = {},
): ClosingCashRDto {
  return {
    businessDate: '2026-11-11',
    status: 'OPEN',
    locations: [
      { ...TILL, ...store },
      { ...NO_CASH, locationId: 'delivery-id', code: 'DELIVERY', label: 'Livraison' },
      { ...NO_CASH, locationId: 'salon-id', code: 'TRADE_SHOW', label: 'Salon' },
    ],
    servicesCount: 2,
    servicesTotal: 60000,
    salesTotal: 640000,
    expensesTotal: 25000,
    netTotal: 615000,
    ...day,
  };
}

/** Deux savons manquants, « Autre » choisi avant JR-11. */
export const SOAP_GAP: ClosingGapEntryRDto = {
  id: 'gap-1',
  businessDate: '2026-11-11',
  location: 'Boutique',
  handOver: false,
  articleId: 'soap',
  reference: 'ART-0031',
  name: 'Savon noir',
  expected: 14,
  counted: 12,
  gap: -2,
  value: -30000,
  seenGap: null,
  reason: 'OTHER',
  note: 'Donnés à une cliente',
  countedBy: 'Lova Andria',
  hints: [],
  status: 'TO_REVIEW',
  finalReason: null,
  reviewNote: null,
  reviewedAt: null,
  reviewedBy: null,
};

export const CASH_GAP: ClosingGapEntryRDto = {
  ...SOAP_GAP,
  id: 'gap-2',
  articleId: null,
  reference: null,
  name: null,
  expected: 486500,
  counted: 485000,
  gap: -1500,
  value: -1500,
  reason: null,
  note: 'Monnaie rendue en trop',
};
