import { toBusinessTimestamp } from './when-pipe';

describe('toBusinessTimestamp', () => {
  it.each([
    ['2026-12-22T07:42:10.5Z', '2026-12-22T10:42'],
    ['2026-12-22T21:05:00Z', '2026-12-23T00:05'],
  ])('ramène %s à l’heure de Madagascar : %s', (instant, expected) => {
    expect(toBusinessTimestamp(instant)).toBe(expected);
  });
});
