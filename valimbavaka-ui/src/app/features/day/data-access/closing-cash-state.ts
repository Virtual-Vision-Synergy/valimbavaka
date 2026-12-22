import { Injectable, computed, linkedSignal, signal } from '@angular/core';
import { ClosingCashLineRDto, ClosingCashRDto, ClosingCashWDto } from './closing-cash-models';
import { DESTINATION_BY_LOCATION_CODE, DispatchDestination } from './day-models';

/** Montant du serveur : 13 chiffres et 2 décimales au maximum, virgule ou point. */
const AMOUNT_PATTERN = /^\d{1,13}([.,]\d{1,2})?$/;

const AMOUNT = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 2 });

export interface ClosingCashRow {
  readonly location: DispatchDestination;
  readonly line: ClosingCashLineRDto;
  /** Texte du champ, vide tant que rien n'est compté. */
  readonly text: string;
  /** Montant saisi ; `null` si le champ est vide ou illisible. */
  readonly counted: number | null;
  /** Compté − attendu ; `null` tant que l'un des deux manque. */
  readonly gap: number | null;
  readonly invalid: boolean;
  /** Montant obligatoire absent : espèces attendues non nulles, ou comptage enregistré puis effacé. */
  readonly missing: boolean;
  readonly unsaved: boolean;
}

/** Montant saisi (« 485 000 », « 1200,5 ») en nombre ; `null` si le texte n'est pas un montant positif. */
export function toAmount(text: string): number | null {
  const compact = text.replace(/\s/g, '');
  return AMOUNT_PATTERN.test(compact) ? Number(compact.replace(',', '.')) : null;
}

/** Montant en ariary, avec ses décimales s'il en a ; « — » quand le serveur ne connaît pas la valeur. */
export function formatAmount(value: number | null): string {
  return value === null ? '—' : `${AMOUNT.format(value)} Ar`;
}

/** Écart de caisse : le même montant, précédé de son signe. */
export function formatSignedAmount(value: number | null): string {
  if (value === null) {
    return '—';
  }
  const sign = value > 0 ? '+' : value < 0 ? '−' : '';
  return `${sign}${formatAmount(Math.abs(value))}`;
}

/** Saisie des espèces comptées par emplacement (JR-06) : le champ part du comptage enregistré, jamais de l'attendu. */
@Injectable()
export class ClosingCashState {
  readonly data = signal<ClosingCashRDto | undefined>(undefined);

  private readonly texts = linkedSignal<Readonly<Record<string, string>>>(() =>
    Object.fromEntries(
      (this.data()?.locations ?? []).map((line) => [
        line.locationId,
        line.counted === null ? '' : String(line.counted),
      ]),
    ),
  );

  readonly rows = computed<readonly ClosingCashRow[]>(() =>
    (this.data()?.locations ?? []).flatMap((line) => {
      const location = DESTINATION_BY_LOCATION_CODE[line.code];
      return location ? [toRow(location, line, this.texts()[line.locationId] ?? '')] : [];
    }),
  );
  readonly missing = computed(() => this.rows().filter((row) => row.missing));
  readonly hasInvalid = computed(() => this.rows().some((row) => row.invalid));
  /** Caisse prête pour le verrouillage : lue, complète et enregistrée. */
  readonly ready = computed(
    () =>
      !!this.data() &&
      this.missing().length === 0 &&
      this.rows().every((row) => !row.invalid && !row.unsaved),
  );

  setCounted(locationId: string, text: string): void {
    this.texts.update((all) => ({ ...all, [locationId]: text }));
  }

  /** Montants saisis ; `null` s'il n'y en a aucun. */
  toRequest(): ClosingCashWDto | null {
    const counts = this.rows().flatMap((row) =>
      row.counted === null ? [] : [{ locationId: row.line.locationId, counted: row.counted }],
    );
    return counts.length ? { counts } : null;
  }
}

function toRow(
  location: DispatchDestination,
  line: ClosingCashLineRDto,
  text: string,
): ClosingCashRow {
  const empty = text.trim() === '';
  const counted = toAmount(text);
  return {
    location,
    line,
    text,
    counted,
    gap:
      counted === null || line.expected === null
        ? null
        : Math.round((counted - line.expected) * 100) / 100,
    invalid: !empty && counted === null,
    missing: empty && (!!line.expected || line.counted !== null),
    unsaved: counted !== line.counted,
  };
}
