/** `JJ/MM/AAAA` d'une date ISO ou d'un horodatage local (`AAAA-MM-JJ…`), quelle que soit la langue. */
export function formatDay(isoDate: string): string {
  return isoDate.slice(0, 10).split('-').reverse().join('/');
}

/** « mardi 10/11/2026 » : le jour de la semaine dans la langue de l'écran, puis la date `JJ/MM/AAAA`. */
export function formatWeekday(
  isoDate: string,
  language: string,
  weekday: 'long' | 'short' = 'long',
): string {
  const name = new Intl.DateTimeFormat(language, { weekday }).format(
    new Date(`${isoDate}T12:00:00`),
  );
  return `${name} ${formatDay(isoDate)}`;
}

/** `JJ/MM/AAAA HH:MM` d'un instant ISO du serveur, à l'heure de Madagascar. */
export function formatInstant(instant: string | number): string {
  return new Intl.DateTimeFormat('fr-FR', {
    timeZone: 'Indian/Antananarivo',
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  })
    .format(new Date(instant))
    .replace(',', '');
}
