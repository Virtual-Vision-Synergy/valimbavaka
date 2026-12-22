/** Date d'une journée dans la langue de l'écran, ex. « mardi 10 novembre » ; vide sans date. */
export function dayLabel(date: string | null | undefined, language: string): string {
  return date
    ? new Intl.DateTimeFormat(language, {
        weekday: 'long',
        day: 'numeric',
        month: 'long',
      }).format(new Date(`${date}T12:00:00`))
    : '';
}
