import { formatDay } from './format-date';

const TYPED = /^(\d{1,2})\/(\d{1,2})\/(\d{4})(?: (\d{1,2}):(\d{2}))?$/;
const MIN_YEAR = 1900;

/** Texte d'un champ date : `JJ/MM/AAAA`, suivi de l'heure pour un horodatage `AAAA-MM-JJTHH:MM`. */
export function toTypedDate(value: string): string {
  const [date, time] = value.split('T');
  return time ? `${formatDay(date)} ${time.slice(0, 5)}` : formatDay(date);
}

/** Pose les séparateurs pendant la frappe : `24122026` devient `24/12/2026`, sans gêner l'effacement. */
export function maskTypedDate(text: string): string {
  return text
    .replace(/[.-]/g, '/')
    .replace(/[^\d/: ]/g, '')
    .replace(/\/{2,}/g, '/')
    .replace(/^(\d{2})(\d)/, '$1/$2')
    .replace(/^(\d{1,2}\/\d{2})(\d)/, '$1/$2')
    .replace(/^(\d{1,2}\/\d{1,2}\/\d{4}) ?(\d)/, '$1 $2')
    .replace(/ (\d{2})(\d)/, ' $1:$2');
}

/** Valeur ISO d'une date saisie en entier, ou `null` si elle est incomplète ou n'existe pas (31/02). */
export function parseTypedDate(text: string, withTime = false): string | null {
  const match = TYPED.exec(text.trim());
  if (!match || withTime !== (match[4] !== undefined)) {
    return null;
  }
  const [year, month, day] = [Number(match[3]), Number(match[2]), Number(match[1])];
  const date = new Date(Date.UTC(year, month - 1, day));
  if (year < MIN_YEAR || date.getUTCMonth() !== month - 1 || date.getUTCDate() !== day) {
    return null;
  }
  const isoDate = date.toISOString().slice(0, 10);
  return withTime ? withHour(isoDate, Number(match[4]), Number(match[5])) : isoDate;
}

function withHour(isoDate: string, hours: number, minutes: number): string | null {
  const valid = hours < 24 && minutes < 60;
  return valid
    ? `${isoDate}T${String(hours).padStart(2, '0')}:${String(minutes).padStart(2, '0')}`
    : null;
}
