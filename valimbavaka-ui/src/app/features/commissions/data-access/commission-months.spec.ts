import { businessToday, daysLeftInMonth, monthKey, monthRange } from './commission-months';

describe('commission-months', () => {
  it("décale le mois en passant les changements d'année", () => {
    const date = new Date(2026, 0, 31);

    expect(monthKey(date, 0)).toBe('2026-01');
    expect(monthKey(date, -1)).toBe('2025-12');
    expect(monthKey(date, 13)).toBe('2027-02');
  });

  it("compte les jours restants du mois en cours, aujourd'hui compris", () => {
    expect(daysLeftInMonth('2026-11', new Date(2026, 10, 11))).toBe(20);
    expect(daysLeftInMonth('2026-11', new Date(2026, 10, 30))).toBe(1);
  });

  it('ne laisse aucun jour à un mois passé et tout le mois à un mois à venir', () => {
    expect(daysLeftInMonth('2026-10', new Date(2026, 10, 11))).toBe(0);
    expect(daysLeftInMonth('2026-12', new Date(2026, 10, 11))).toBe(31);
  });
});

describe('monthRange et businessToday', () => {
  it('should give the first and last days of a month', () => {
    expect(monthRange('2026-11')).toEqual({ from: '2026-11-01', to: '2026-11-30' });
    expect(monthRange('2028-02')).toEqual({ from: '2028-02-01', to: '2028-02-29' });
  });

  it('should give the day in Madagascar, already tomorrow at 21:30 UTC', () => {
    expect(businessToday(new Date('2026-12-20T20:30:00Z'))).toBe('2026-12-20');
    expect(businessToday(new Date('2026-12-20T21:30:00Z'))).toBe('2026-12-21');
  });
});
