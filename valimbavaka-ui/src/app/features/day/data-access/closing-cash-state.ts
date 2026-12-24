import { Injectable, computed, inject, linkedSignal, signal } from '@angular/core';
import { AuthStore } from '../../../core/auth/auth-store';
import { ClosingCashLineRDto, ClosingCashRDto, ClosingCashWDto } from './closing-cash-models';
import { DESTINATION_BY_LOCATION_CODE, DispatchDestination, needsCount } from './day-models';

/** Montant du serveur : 13 chiffres et 2 décimales au maximum, virgule ou point. */
const AMOUNT_PATTERN = /^\d{1,13}([.,]\d{1,2})?$/;

const AMOUNT = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 2 });

export interface ClosingCashRow {
  readonly location: DispatchDestination;
  readonly line: ClosingCashLineRDto;
  /** Texte du champ, vide tant que rien n'est compté ou qu'un nouveau comptage est attendu (JR-09). */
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
  readonly note: string;
  /** Une vendeuse explique son écart, une fois qu'il lui est montré. */
  readonly noteMissing: boolean;
  /** Montant obligatoire absent : espèces attendues, comptage effacé, périmé ou à refaire. */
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
  readonly note: string;
}

const NO_TEXT: CashTexts = { counted: '', floatLeft: '', note: '' };

/**
 * Saisie des espèces comptées par emplacement (JR-06). Le champ ne part jamais de l'attendu, et se vide quand le
 * serveur demande de recompter : premier comptage différent, ou caisse qui a bougé depuis (JR-09).
 */
@Injectable()
export class ClosingCashState {
  readonly data = signal<ClosingCashRDto | undefined>(undefined);
  /** Sans la revue des écarts, la caisse se compte à l'aveugle et un écart s'explique. */
  private readonly blind = !inject(AuthStore).hasPermission('days.review-gaps');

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
      const texts = this.texts()[line.locationId] ?? NO_TEXT;
      return location ? [toRow(location, line, texts, this.blind)] : [];
    }),
  );
  readonly missing = computed(() => this.rows().filter((row) => row.missing));
  readonly floatMissing = computed(() => this.rows().filter((row) => row.floatMissing));
  readonly noteMissing = computed(() => this.rows().filter((row) => row.noteMissing));
  /** Ce qui reste à saisir, avec les caisses concernées ; `null` quand tout est dit. */
  readonly pending = computed(() => {
    const parts = [
      { part: 'Cash', rows: this.missing() },
      { part: 'Float', rows: this.floatMissing() },
      { part: 'Note', rows: this.noteMissing() },
    ];
    const first = parts.find(({ rows }) => rows.length);
    return first
      ? { part: first.part, locations: first.rows.map((row) => row.line.label).join(', ') }
      : null;
  });
  readonly hasInvalid = computed(() => this.rows().some((row) => row.invalid || row.floatInvalid));
  /** Caisse prête pour le verrouillage : lue, complète et enregistrée. */
  readonly ready = computed(
    () =>
      !!this.data() &&
      this.pending() === null &&
      !this.hasInvalid() &&
      this.rows().every((row) => !row.unsaved),
  );

  setCounted(locationId: string, text: string): void {
    this.setText(locationId, { counted: text });
  }

  setFloatLeft(locationId: string, text: string): void {
    this.setText(locationId, { floatLeft: text });
  }

  setNote(locationId: string, text: string): void {
    this.setText(locationId, { note: text });
  }

  private setText(locationId: string, change: Partial<CashTexts>): void {
    this.texts.update((all) => ({
      ...all,
      [locationId]: { ...(all[locationId] ?? NO_TEXT), ...change },
    }));
  }

  /** Montants saisis depuis le dernier enregistrement ; `null` s'il n'y en a aucun. */
  toRequest(): ClosingCashWDto | null {
    const counts = this.rows().flatMap((row) =>
      row.counted === null || !row.unsaved
        ? []
        : [
            {
              locationId: row.line.locationId,
              counted: row.counted,
              floatLeft: row.floatLeft,
              note: row.gap ? row.note.trim() || null : null,
            },
          ],
    );
    return counts.length ? { counts } : null;
  }
}

function savedTexts(line: ClosingCashLineRDto): CashTexts {
  return {
    counted: line.counted === null || needsCount(line.status) ? '' : String(line.counted),
    floatLeft: line.floatLeft === null ? '' : String(line.floatLeft),
    note: line.note ?? '',
  };
}

function sameCount(old: ClosingCashLineRDto, line: ClosingCashLineRDto): boolean {
  return (
    old.locationId === line.locationId &&
    old.status === line.status &&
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
  blind: boolean,
): ClosingCashRow {
  const empty = texts.counted.trim() === '';
  const counted = toAmount(texts.counted);
  const gap = minus(counted, line.expected);
  return {
    location,
    line,
    text: texts.counted,
    counted,
    gap,
    invalid: !empty && counted === null,
    note: texts.note,
    noteMissing: blind && !!gap && !texts.note.trim(),
    missing: empty && (line.required || line.counted !== null),
    ...toFloat(counted, texts.floatLeft),
    unsaved:
      counted === null
        ? line.counted !== null && !needsCount(line.status)
        : isNewCount(line, counted, texts, gap),
  };
}

type FloatPart = Pick<
  ClosingCashRow,
  'floatText' | 'floatLeft' | 'withdrawn' | 'floatInvalid' | 'floatMissing'
>;

function toFloat(counted: number | null, text: string): FloatPart {
  const empty = text.trim() === '';
  const floatLeft = toAmount(text);
  return {
    floatText: text,
    floatLeft,
    withdrawn: minus(counted, floatLeft),
    floatInvalid: !empty && (floatLeft === null || (counted !== null && floatLeft > counted)),
    floatMissing: !!counted && empty,
  };
}

function isNewCount(
  line: ClosingCashLineRDto,
  counted: number,
  texts: CashTexts,
  gap: number | null,
): boolean {
  return (
    needsCount(line.status) ||
    counted !== line.counted ||
    toAmount(texts.floatLeft) !== line.floatLeft ||
    (!!gap && texts.note.trim() !== (line.note ?? ''))
  );
}
