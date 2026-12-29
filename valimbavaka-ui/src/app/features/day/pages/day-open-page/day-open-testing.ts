import { BusinessDayRDto, DayOpeningGrid, NO_QUANTITIES } from '../../data-access/day-models';
import { TransferSummaryRDto } from '../../../transfers/data-access/transfer-models';

/** Données de test de l'ouverture : deux articles à l'entrepôt, deux bons du matin. */
export const GRID: DayOpeningGrid = {
  date: '2026-11-08',
  previousDay: '2026-11-07',
  unclosedDay: null,
  rounds: 0,
  destinationIds: { SHOP: 'store-id', DELIVERY: 'delivery-id', SALON: 'salon-id' },
  vouchers: null,
  lines: [
    {
      articleId: 'soap',
      reference: 'ART-0031',
      name: 'Savon noir',
      threshold: 40,
      warehouse: 20,
      carryOver: null,
      proposed: NO_QUANTITIES,
      yesterday: { SHOP: 12, DELIVERY: 5, SALON: 0 },
    },
    {
      articleId: 'oil',
      reference: 'ART-0087',
      name: 'Huile de coco',
      threshold: 10,
      warehouse: 6,
      carryOver: null,
      proposed: NO_QUANTITIES,
      yesterday: NO_QUANTITIES,
    },
  ],
};

export const OPENED: BusinessDayRDto = {
  id: 'day-id',
  businessDate: '2026-11-08',
  status: 'OPEN',
  transfers: [
    {
      transferId: 't1',
      transferNumber: 'TRF-0093',
      locationId: 'store-id',
      lineCount: 1,
      quantity: 12,
    },
    {
      transferId: 't2',
      transferNumber: 'TRF-0094',
      locationId: 'delivery-id',
      lineCount: 1,
      quantity: 5,
    },
  ],
  createdAt: '2026-11-08T04:30:00Z',
  createdBy: null,
};

/** Bon du matin tel que l'historique des transferts (TRF-01) le renvoie. */
export const morningTransfer = (number: string): TransferSummaryRDto => ({
  id: `id-${number}`,
  number,
  origin: 'MORNING',
  status: 'VALIDATED',
  fromLocationId: 'warehouse-id',
  fromLocationLabel: 'Entrepôt',
  toLocationId: 'store-id',
  toLocationLabel: 'Boutique',
  lineCount: 1,
  quantity: 12,
  createdAt: '2026-11-08T04:30:00Z',
  createdBy: 'admin-id',
  createdByName: 'Hanta Rasolofoson',
});
