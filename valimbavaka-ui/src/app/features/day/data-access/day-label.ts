import { formatWeekday } from '../../../shared/utils/format-date';

/** Date d'une journée, ex. « mardi 10/11/2026 » ; vide sans date. */
export function dayLabel(date: string | null | undefined, language: string): string {
  return date ? formatWeekday(date, language) : '';
}
