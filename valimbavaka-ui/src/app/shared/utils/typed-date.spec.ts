import { maskTypedDate, parseTypedDate, toTypedDate } from './typed-date';

describe('typed-date', () => {
  it.each([
    ['24', '24'],
    ['241', '24/1'],
    ['24122026', '24/12/2026'],
    ['1/2/2026', '1/2/2026'],
    ['24-12-2026', '24/12/2026'],
    ['241220260930', '24/12/2026 09:30'],
    ['24/12a', '24/12'],
  ])('pose les séparateurs de « %s » : « %s »', (typed, expected) => {
    expect(maskTypedDate(typed)).toBe(expected);
  });

  it.each([
    ['24/12/2026', '2026-12-24'],
    ['1/2/2026', '2026-02-01'],
    ['29/02/2028', '2028-02-29'],
    ['29/02/2026', null],
    ['12/24/2026', null],
    ['24/12/26', null],
    ['24/12/0026', null],
    ['', null],
    ['24/12/2026 09:30', null],
  ])('lit « %s » comme %s', (typed, expected) => {
    expect(parseTypedDate(typed)).toBe(expected);
  });

  it('lit la date avec son heure, et refuse 24:00', () => {
    expect(parseTypedDate('24/12/2026 9:30', true)).toBe('2026-12-24T09:30');
    expect(parseTypedDate('24/12/2026 24:00', true)).toBeNull();
    expect(parseTypedDate('24/12/2026', true)).toBeNull();
  });

  it('affiche une valeur ISO, avec ou sans heure, et rien pour une valeur vide', () => {
    expect(toTypedDate('2026-12-24')).toBe('24/12/2026');
    expect(toTypedDate('2026-12-24T09:30')).toBe('24/12/2026 09:30');
    expect(toTypedDate('')).toBe('');
  });
});
