import { Injectable, computed, linkedSignal, signal } from '@angular/core';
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
  /** Montant plus petit que l'argent déjà préparé (DEP-04) : il n'a pas été compté avec le reste. */
  readonly belowPrepared: boolean;
  /** Compté − préparé : ce qui reste dans la caisse pour demain ; `null` tant que rien n'est compté. */
  readonly kept: number | null;
  /** Ce qui reste en plus du fond du matin sans rien de préparé pour le chef ; 0 sinon. */
  readonly unprepared: number;
  readonly note: string;
  /** Montant obligatoire absent : espèces attendues, comptage effacé ou périmé. */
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
  readonly note: string;
}

const NO_TEXT: CashTexts = { counted: '', note: '' };

/**
 * Saisie des espèces comptées par emplacement (JR-06). Le champ ne part jamais de l'attendu, et se vide quand
 * la caisse a bougé depuis le comptage (JR-09).
 */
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
          const old =
            previous?.source?.businessDate === data?.businessDate
              ? previous?.source?.locations.find((before) => sameCount(before, line))
              : undefined;
          const typed = old && previous?.value[line.locationId];
          return [line.locationId, typed ? settled(typed, old, line) : savedTexts(line)];
        }),
      ),
  });

  readonly rows = computed<readonly ClosingCashRow[]>(() =>
    (this.data()?.locations ?? []).flatMap((line) => {
      const location = DESTINATION_BY_LOCATION_CODE[line.code];
      const texts = this.texts()[line.locationId] ?? NO_TEXT;
      return location ? [toRow(location, line, texts)] : [];
    }),
  );
  readonly missing = computed(() => this.rows().filter((row) => row.missing));
  readonly hasInvalid = computed(() => this.rows().some((row) => row.invalid || row.belowPrepared));
  /** Caisses où il reste plus que le fond du matin, sans rien de préparé : rappelées avant le verrouillage (DEP-04). */
  readonly unprepared = computed(() => this.rows().filter((row) => row.unprepared > 0));
  /** Caisse prête pour le verrouillage : lue, complète et enregistrée. */
  readonly ready = computed(
    () =>
      !!this.data() &&
      this.missing().length === 0 &&
      !this.hasInvalid() &&
      this.rows().every((row) => !row.unsaved),
  );

  setCounted(locationId: string, text: string): void {
    this.setText(locationId, { counted: text });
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
    note: line.note ?? '',
  };
}

/**
 * Montants tapés, pas encore enregistrés, après un décaissement saisi entre-temps : l'argent remis quitte le compté,
 * comme au serveur (`DayClosingCash.settle`). Un compté qui manquait déjà d'autant avait été fait après la remise.
 */
function settled(typed: CashTexts, old: ClosingCashLineRDto, line: ClosingCashLineRDto): CashTexts {
  const counted = toAmount(typed.counted);
  const handedOver = minus(line.withdrawals, old.withdrawals) ?? 0;
  const left = minus(counted, handedOver);
  const gap = minus(counted, old.expected);
  if (
    handedOver <= 0 ||
    left === null ||
    left < (line.prepared ?? 0) ||
    gap === null ||
    gap + handedOver <= 0 ||
    minus(old.expected, handedOver) !== line.expected
  ) {
    return typed;
  }
  return { ...typed, counted: String(left) };
}

function sameCount(old: ClosingCashLineRDto, line: ClosingCashLineRDto): boolean {
  return (
    old.locationId === line.locationId && old.status === line.status && old.counted === line.counted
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
  const gap = minus(counted, line.expected);
  const kept = minus(counted, line.prepared ?? 0);
  return {
    location,
    line,
    text: texts.counted,
    counted,
    gap,
    invalid: !empty && counted === null,
    belowPrepared: (kept ?? 0) < 0,
    kept,
    unprepared: line.preparation ? 0 : Math.max(0, minus(kept, openingFloatOf(line)) ?? 0),
    note: texts.note,
    missing: empty && (line.required || line.counted !== null),
    unsaved:
      counted === null
        ? line.counted !== null && !needsCount(line.status)
        : isNewCount(line, counted, texts, gap),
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
    (!!gap && texts.note.trim() !== (line.note ?? ''))
  );
}

/** Fond du matin, sans ce qu'une clôture d'avant DEP-04 devait encore remettre. */
export function openingFloatOf(line: ClosingCashLineRDto): number {
  return minus(line.openingFloat ?? 0, line.carriedOver ?? 0) ?? 0;
}

/** Espèces encore à prendre par caisse, une fois lues : l'argent préparé n'y est plus. */
export function expectedCashOf(data: ClosingCashRDto | undefined): ReadonlyMap<string, number> {
  return new Map(
    data?.locations.map((line) => [
      line.locationId,
      minus(line.expected ?? 0, line.prepared ?? 0) ?? 0,
    ]),
  );
}

/** Argent préparé par caisse qui attend encore sa confirmation (DEP-04). */
export function preparedCashOf(data: ClosingCashRDto | undefined): ReadonlyMap<string, number> {
  return new Map(
    data?.locations.flatMap(({ locationId, preparation }) =>
      preparation?.status === 'PREPARED' ? [[locationId, preparation.amount] as const] : [],
    ),
  );
}
