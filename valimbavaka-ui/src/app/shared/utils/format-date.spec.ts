import { formatDay, formatInstant, formatWeekday } from './format-date';

describe('format-date', () => {
  it('écrit une date ISO ou un horodatage en JJ/MM/AAAA', () => {
    expect(formatDay('2026-12-04')).toBe('04/12/2026');
    expect(formatDay('2026-12-04T10:15')).toBe('04/12/2026');
  });

  it('garde JJ/MM/AAAA dans toutes les langues, seul le jour de la semaine est traduit', () => {
    expect(formatWeekday('2026-11-10', 'fr')).toBe('mardi 10/11/2026');
    expect(formatWeekday('2026-11-10', 'en-US')).toBe('Tuesday 10/11/2026');
  });

  it("écrit un instant à l'heure de Madagascar, déjà le lendemain à 21:30 UTC", () => {
    expect(formatInstant('2026-11-30T21:30:00Z')).toBe('01/12/2026 00:30');
  });
});
