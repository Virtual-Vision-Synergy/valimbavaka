import { createEntry, discardTrace } from './outbox-entry';

describe('discardTrace', () => {
  const entry = createEntry({ method: 'POST', url: '/api/v1/sales' }, null, 0);

  it('garde tel quel un texte court', () => {
    expect(discardTrace(entry, 'Vente : 2 × Savon · 20 000 Ar')['summary']).toBe(
      'Vente : 2 × Savon · 20 000 Ar',
    );
  });

  it('coupe un ticket très long au milieu et garde le montant à la fin (VTE-18)', () => {
    const label = `Vente : ${'1 × Crème visage karité, '.repeat(15)} · 525 000 Ar`;

    const summary = discardTrace(entry, label)['summary'] ?? '';

    expect(summary).toHaveLength(250);
    expect(summary.startsWith('Vente : 1 × Crème')).toBe(true);
    expect(summary.endsWith('· 525 000 Ar')).toBe(true);
  });
});
