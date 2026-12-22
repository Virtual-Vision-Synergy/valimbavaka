/** Jour ouvré de la boutique (AAAA-MM-JJ, heure de Madagascar), quel que soit le fuseau réglé sur le poste. */
export function businessToday(now = new Date()): string {
  return new Intl.DateTimeFormat('sv-SE', {
    timeZone: 'Indian/Antananarivo',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(now);
}

/** Date ISO locale (AAAA-MM-JJ) décalée de `offset` jours par rapport à aujourd'hui. */
export function isoDay(offset: number): string {
  const day = new Date();
  day.setDate(day.getDate() + offset);
  return [
    day.getFullYear(),
    String(day.getMonth() + 1).padStart(2, '0'),
    String(day.getDate()).padStart(2, '0'),
  ].join('-');
}
