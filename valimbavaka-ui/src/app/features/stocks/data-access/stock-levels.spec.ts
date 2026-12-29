import { levelAt, urgencyAt } from './stock-levels';
import { StockRowRDto } from './stock-models';

const row = (overrides: Partial<StockRowRDto>): StockRowRDto => ({
  articleId: 'art-1',
  reference: 'ART-0031',
  name: 'Savon noir 100 g',
  range: 'BOTANIKA',
  quantities: { WAREHOUSE: 0, SHOP: 0, DELIVERY: 0, SALON: 0 },
  neverKeptAt: [],
  threshold: 40,
  unitCost: 0,
  ...overrides,
});

describe('stock-levels', () => {
  it('ne met pas en rupture un article jamais gardé à cet emplacement', () => {
    const never = row({ neverKeptAt: ['SALON'] });

    expect(levelAt(never, 'SALON')).toBe('OK');
    expect(levelAt(never, 'DELIVERY')).toBe('OUT');
    expect(levelAt(never, 'ALL')).toBe('OUT');
  });

  it('classe la rupture avant tout, puis le stock bas, puis un article sans seuil ou jamais gardé', () => {
    const quantities = { WAREHOUSE: 1, SHOP: 0, DELIVERY: 0, SALON: 0 };
    const out = urgencyAt(row({ threshold: 0 }), 'ALL');
    const low = urgencyAt(row({ quantities }), 'ALL');
    const noThreshold = urgencyAt(row({ quantities, threshold: 0 }), 'ALL');

    expect(out).toBeLessThan(low);
    expect(low).toBeLessThan(noThreshold);
    expect(urgencyAt(row({ neverKeptAt: ['SALON'] }), 'SALON')).toBe(noThreshold);
  });
});
