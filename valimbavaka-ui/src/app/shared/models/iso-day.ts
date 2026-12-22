/** Jour ouvré de la boutique (AAAA-MM-JJ, heure de Madagascar), quel que soit le fuseau réglé sur le poste. */
export function businessToday(now = new Date()): string {
  return new Intl.DateTimeFormat('sv-SE', {
    timeZone: 'Indian/Antananarivo',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(now);
}

/** Jour ouvré de la boutique en `Date` (à midi) : année, mois et jour sont ceux de Madagascar. */
export function businessDate(now = new Date()): Date {
  return new Date(`${businessToday(now)}T12:00:00`);
}

/** Date ISO (AAAA-MM-JJ) décalée de `offset` jours par rapport au jour ouvré de la boutique. */
export function isoDay(offset: number): string {
  const day = businessDate();
  day.setDate(day.getDate() + offset);
  return [
    day.getFullYear(),
    String(day.getMonth() + 1).padStart(2, '0'),
    String(day.getDate()).padStart(2, '0'),
  ].join('-');
}
