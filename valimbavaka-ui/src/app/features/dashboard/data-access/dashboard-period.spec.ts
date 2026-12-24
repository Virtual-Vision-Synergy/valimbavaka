import {
  MAX_PERIOD_DAYS,
  periodDays,
  periodProblem,
  readPeriod,
  shortcutPeriod,
} from './dashboard-period';

/** DSH-05 : raccourcis et contrôles de la période, bornes comprises. */
describe('période du tableau de bord', () => {
  it.each([
    ['today', '2026-12-24', '2026-12-24'],
    ['yesterday', '2026-12-23', '2026-12-23'],
    ['last7', '2026-12-18', '2026-12-24'],
    ['thisMonth', '2026-12-01', '2026-12-24'],
    ['lastMonth', '2026-11-01', '2026-11-30'],
  ] as const)('calcule le raccourci %s du 24/12/2026', (shortcut, from, to) => {
    expect(shortcutPeriod(shortcut, '2026-12-24')).toEqual({ from, to });
  });

  it('traverse l’année et le mois de février bissextile', () => {
    expect(shortcutPeriod('yesterday', '2027-01-01')).toEqual({
      from: '2026-12-31',
      to: '2026-12-31',
    });
    expect(shortcutPeriod('lastMonth', '2027-01-15')).toEqual({
      from: '2026-12-01',
      to: '2026-12-31',
    });
    expect(shortcutPeriod('lastMonth', '2028-03-31').to).toBe('2028-02-29');
  });

  it('refuse une période incomplète, à l’envers ou de plus de 366 jours', () => {
    expect(periodProblem({ from: '', to: '2026-11-11' })).toBe('missing');
    expect(periodProblem({ from: '2026-11-12', to: '2026-11-11' })).toBe('reversed');
    expect(periodProblem({ from: '2025-11-10', to: '2026-11-11' })).toBe('tooLong');
    const longest = { from: '2025-11-11', to: '2026-11-11' };
    expect(periodDays(longest)).toBe(MAX_PERIOD_DAYS);
    expect(periodProblem(longest)).toBeNull();
    expect(periodProblem({ from: '2026-11-11', to: '2026-11-11' })).toBeNull();
  });

  it('lit l’adresse, et les 7 derniers jours si une date manque ou n’existe pas', () => {
    expect(readPeriod('2026-11-05', '2026-11-11')).toEqual({
      from: '2026-11-05',
      to: '2026-11-11',
    });
    const week = shortcutPeriod('last7');
    expect(readPeriod(undefined, undefined)).toEqual(week);
    expect(readPeriod('2026-11-05', undefined)).toEqual(week);
    expect(readPeriod('2026-02-30', '2026-11-11')).toEqual(week);
    expect(readPeriod('hier', '2026-11-11')).toEqual(week);
  });
});
