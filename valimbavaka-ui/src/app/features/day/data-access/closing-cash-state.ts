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
  /** Texte du fond laissé pour le lendemain, vide tant qu'il n'est pas dit. */
  readonly floatText: string;
  readonly floatLeft: number | null;
  /** Compté − fond laissé : ce qui sort de la caisse le soir. */
  readonly withdrawn: number | null;
  /** Fond illisible, ou plus grand que le montant compté. */
  readonly floatInvalid: boolean;
  /** Des espèces sont comptées, mais on ne sait pas combien restent dans la caisse. */
  readonly floatMissing: boolean;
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

interface CashTexts {
  readonly counted: string;
  readonly floatLeft: string;
}

const NO_TEXT: CashTexts = { counted: '', floatLeft: '' };

/** Saisie des espèces comptées par emplacement (JR-06) : le champ part du comptage enregistré, jamais de l'attendu. */
@Injectable()
export class ClosingCashState {
  readonly data = signal<ClosingCashRDto | undefined>(undefined);

  /** Une relecture (dépense saisie, verrou refusé) garde le texte tapé tant que le comptage enregistré est le même. */
  private readonly texts = linkedSignal<
    ClosingCashRDto | undefined,
    Readonly<Record<string, CashTexts>>
  >({
    source: this.data,
    computation: (data, previous) =>
      Object.fromEntries(
        (data?.locations ?? []).map((line) => {
          const same =
            previous?.source?.businessDate === data?.businessDate &&
            previous?.source?.locations.some((old) => sameCount(old, line));
          const typed = same ? previous?.value[line.locationId] : undefined;
          return [line.locationId, typed ?? savedTexts(line)];
        }),
      ),
  });

  readonly rows = computed<readonly ClosingCashRow[]>(() =>
    (this.data()?.locations ?? []).flatMap((line) => {
      const location = DESTINATION_BY_LOCATION_CODE[line.code];
      return location ? [toRow(location, line, this.texts()[line.locationId] ?? NO_TEXT)] : [];
    }),
  );
  readonly missing = computed(() => this.rows().filter((row) => row.missing));
  readonly floatMissing = computed(() => this.rows().filter((row) => row.floatMissing));
  /** Ce qui reste à saisir, avec les caisses concernées ; `null` quand tout est dit. */
  readonly pending = computed(() => {
    const missing = this.missing().length > 0;
    const rows = missing ? this.missing() : this.floatMissing();
    return rows.length
      ? {
          part: missing ? 'Cash' : 'Float',
          locations: rows.map((row) => row.line.label).join(', '),
        }
      : null;
  });
  readonly hasInvalid = computed(() => this.rows().some((row) => row.invalid || row.floatInvalid));
  /** Caisse prête pour le verrouillage : lue, complète et enregistrée. */
  readonly ready = computed(
    () =>
      !!this.data() &&
      this.missing().length === 0 &&
      this.floatMissing().length === 0 &&
      !this.hasInvalid() &&
      this.rows().every((row) => !row.unsaved),
  );

  setCounted(locationId: string, text: string): void {
    this.setText(locationId, { counted: text });
  }

  setFloatLeft(locationId: string, text: string): void {
    this.setText(locationId, { floatLeft: text });
  }

  private setText(locationId: string, change: Partial<CashTexts>): void {
    this.texts.update((all) => ({
      ...all,
      [locationId]: { ...(all[locationId] ?? NO_TEXT), ...change },
    }));
  }

  /** Montants saisis ; `null` s'il n'y en a aucun. */
  toRequest(): ClosingCashWDto | null {
    const counts = this.rows().flatMap((row) =>
      row.counted === null
        ? []
        : [
            {
              locationId: row.line.locationId,
              counted: row.counted,
              floatLeft: row.floatLeft,
            },
          ],
    );
    return counts.length ? { counts } : null;
  }
}

function savedTexts(line: ClosingCashLineRDto): CashTexts {
  return {
    counted: line.counted === null ? '' : String(line.counted),
    floatLeft: line.floatLeft === null ? '' : String(line.floatLeft),
  };
}

function sameCount(old: ClosingCashLineRDto, line: ClosingCashLineRDto): boolean {
  return (
    old.locationId === line.locationId &&
    old.counted === line.counted &&
    old.floatLeft === line.floatLeft
  );
}

function minus(from: number | null, value: number | null): number | null {
  return from === null || value === null ? null : Math.round((from - value) * 100) / 100;
}

function toRow(
  location: DispatchDestination,
  line: ClosingCashLineRDto,
  texts: CashTexts,
): ClosingCashRow {
  const empty = texts.counted.trim() === '';
  const counted = toAmount(texts.counted);
  const floatEmpty = texts.floatLeft.trim() === '';
  const floatLeft = toAmount(texts.floatLeft);
  return {
    location,
    line,
    text: texts.counted,
    counted,
    gap: minus(counted, line.expected),
    invalid: !empty && counted === null,
    floatText: texts.floatLeft,
    floatLeft,
    withdrawn: minus(counted, floatLeft),
    floatInvalid: !floatEmpty && (floatLeft === null || (counted !== null && floatLeft > counted)),
    floatMissing: !!counted && floatEmpty,
    missing: empty && (!!line.expected || line.counted !== null),
    unsaved: counted !== line.counted || (counted !== null && floatLeft !== line.floatLeft),
  };
}
