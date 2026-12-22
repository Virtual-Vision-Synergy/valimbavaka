import { afterEach, beforeEach, vi } from 'vitest';
import { businessDate, businessToday, isoDay } from './iso-day';

/** Jour de la boutique : celui de Madagascar (UTC+3), quel que soit le fuseau du poste. */
describe('iso-day', () => {
  beforeEach(() => {
    vi.useFakeTimers({ toFake: ['Date'] });
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it.each([
    ['2026-12-31T20:59:00Z', '2026-12-31', '2027-01-01'],
    ['2026-12-31T21:00:00Z', '2027-01-01', '2027-01-02'],
  ])('à %s, le jour ouvré est %s et le lendemain %s', (instant, today, tomorrow) => {
    vi.setSystemTime(new Date(instant));

    expect(businessToday()).toBe(today);
    expect(isoDay(0)).toBe(today);
    expect(isoDay(1)).toBe(tomorrow);
  });

  it('donne une date dont les champs locaux sont ceux de Madagascar', () => {
    vi.setSystemTime(new Date('2026-12-31T22:30:00Z'));

    const date = businessDate();

    expect([date.getFullYear(), date.getMonth(), date.getDate()]).toEqual([2027, 0, 1]);
  });
});
