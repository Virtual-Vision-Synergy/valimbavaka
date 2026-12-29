import { costsOf, toRows } from './lot-draft';
import { MaterialRDto } from './production-models';

const material = (id: string, unitCost: number | null): MaterialRDto => ({
  id,
  reference: id,
  name: id,
  unit: 'kg',
  available: 100,
  unitCost,
});

const MATERIALS = [material('huile', 1200), material('base', null)];

describe('costsOf', () => {
  it('calcule le coût et la marge quand toutes les matières ont un coût', () => {
    const rows = toRows([{ materialId: 'huile', quantity: 2 }], MATERIALS);

    expect(costsOf(rows, 10, 1000)).toEqual({ materials: 2400, perUnit: 240, margin: 76 });
  });

  it('laisse le coût et la marge inconnus dès qu’une matière n’a pas de coût', () => {
    const lines = [
      { materialId: 'huile', quantity: 2 },
      { materialId: 'base', quantity: 1 },
    ];
    const rows = toRows(lines, MATERIALS);

    expect(rows[1].cost).toBeNull();
    expect(costsOf(rows, 10, 1000)).toEqual({ materials: null, perUnit: null, margin: null });
  });
});
