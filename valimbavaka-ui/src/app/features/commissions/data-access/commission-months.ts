/** Mois `AAAA-MM` décalé de `offset` mois par rapport à `from`. */
export function monthKey(from: Date, offset: number): string {
  const day = new Date(from.getFullYear(), from.getMonth() + offset, 1);
  return `${day.getFullYear()}-${String(day.getMonth() + 1).padStart(2, '0')}`;
}

/**
 * Jours restants du mois `AAAA-MM`, aujourd'hui compris : 0 pour un mois passé, tout le mois pour un mois à venir.
 */
export function daysLeftInMonth(month: string, today: Date): number {
  const [year, number] = month.split('-').map(Number);
  const daysInMonth = new Date(year, number, 0).getDate();
  const current = monthKey(today, 0);
  if (month < current) {
    return 0;
  }
  return month === current ? daysInMonth - today.getDate() + 1 : daysInMonth;
}

/** Première et dernière journée (`AAAA-MM-JJ`) du mois `AAAA-MM`. */
export function monthRange(month: string): { from: string; to: string } {
  const [year, monthNumber] = month.split('-').map(Number);
  const lastDay = new Date(year, monthNumber, 0).getDate();
  return { from: `${month}-01`, to: `${month}-${String(lastDay).padStart(2, '0')}` };
}

/** Journée en cours à Madagascar (`AAAA-MM-JJ`), comme les dates d'effet du serveur. */
export function businessToday(now = new Date()): string {
  return new Intl.DateTimeFormat('en-CA', { timeZone: 'Indian/Antananarivo' }).format(now);
}
