import { businessToday } from '../../../shared/models/iso-day';

/** Jours ouvrés choisis, bornes comprises (AAAA-MM-JJ) ; une borne vide = champ de date vidé. */
export interface DashboardPeriod {
  readonly from: string;
  readonly to: string;
}

export type PeriodShortcut = 'today' | 'yesterday' | 'last7' | 'thisMonth' | 'lastMonth';
export type PeriodProblem = 'missing' | 'reversed' | 'tooLong';

/** Plus longue période acceptée par le serveur, en jours (bornes comprises). */
export const MAX_PERIOD_DAYS = 366;

export const PERIOD_SHORTCUTS: readonly PeriodShortcut[] = [
  'today',
  'yesterday',
  'last7',
  'thisMonth',
  'lastMonth',
];

const DAY_MS = 24 * 60 * 60 * 1000;

function toIso(time: number): string {
  return new Date(time).toISOString().slice(0, 10);
}

/** Vrai pour une date qui existe : ni « 2026-02-30 », ni un texte quelconque dans l'adresse. */
function isIsoDay(value: string | undefined): value is string {
  if (!value || !/^\d{4}-\d{2}-\d{2}$/.test(value)) {
    return false;
  }
  const time = Date.parse(value);
  return !Number.isNaN(time) && toIso(time) === value;
}

/** Période d'un raccourci à partir du jour de la boutique (heure de Madagascar). */
export function shortcutPeriod(shortcut: PeriodShortcut, today = businessToday()): DashboardPeriod {
  const time = Date.parse(today);
  const firstOfMonth = `${today.slice(0, 7)}-01`;
  switch (shortcut) {
    case 'today':
      return { from: today, to: today };
    case 'yesterday': {
      const yesterday = toIso(time - DAY_MS);
      return { from: yesterday, to: yesterday };
    }
    case 'last7':
      return { from: toIso(time - 6 * DAY_MS), to: today };
    case 'thisMonth':
      return { from: firstOfMonth, to: today };
    case 'lastMonth': {
      const last = toIso(Date.parse(firstOfMonth) - DAY_MS);
      return { from: `${last.slice(0, 7)}-01`, to: last };
    }
  }
}

/** Période lue dans l'adresse ; les 7 derniers jours si une des deux dates manque ou n'existe pas. */
export function readPeriod(from: string | undefined, to: string | undefined): DashboardPeriod {
  return isIsoDay(from) && isIsoDay(to) ? { from, to } : shortcutPeriod('last7');
}

/** Nombre de jours de la période, bornes comprises. */
export function periodDays(period: DashboardPeriod): number {
  return Math.round((Date.parse(period.to) - Date.parse(period.from)) / DAY_MS) + 1;
}

/** Ce qui ferait refuser la période par le serveur (422) ; `null` si elle est bonne. */
export function periodProblem(period: DashboardPeriod): PeriodProblem | null {
  if (!period.from || !period.to) {
    return 'missing';
  }
  const days = periodDays(period);
  return days < 1 ? 'reversed' : days > MAX_PERIOD_DAYS ? 'tooLong' : null;
}
