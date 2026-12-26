import { Injectable, computed, linkedSignal, signal } from '@angular/core';
import { ClosingCashLineRDto, ClosingCashRDto, ClosingCashWDto } from './closing-cash-models';
import { ClosingFloat, floatOf, minus, toAmount } from './closing-float';
import { DESTINATION_BY_LOCATION_CODE, DispatchDestination, needsCount } from './day-models';

const AMOUNT = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 2 });

export interface ClosingCashRow extends ClosingFloat {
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
  readonly note: string;
  /** Montant obligatoire absent : espèces attendues, comptage effacé ou périmé. */
  readonly missing: boolean;
  readonly unsaved: boolean;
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
  /** Fond gardé ; `null` tant que personne n'y a touché : l'écran propose alors le fond habituel. */
  readonly float: string | null;
  readonly note: string;
}

type CashTextsByLocation = Readonly<Record<string, CashTexts>>;

const NO_TEXT: CashTexts = { counted: '', float: null, note: '' };

/**
 * Saisie des espèces comptées par emplacement (JR-06). Le champ ne part jamais de l'attendu, et se vide quand
 * la caisse a bougé depuis le comptage (JR-09).
 */
@Injectable()
export class ClosingCashState {
  readonly data = signal<ClosingCashRDto | undefined>(undefined);

  /** Une relecture (dépense saisie, verrou refusé) garde le texte tapé tant que le comptage enregistré est le même. */
  private readonly texts = linkedSignal<ClosingCashRDto | undefined, CashTextsByLocation>({
    source: this.data,
    computation: (data, previous) => {
      const sameDay = previous?.source?.businessDate === data?.businessDate;
      const before = sameDay ? previous : undefined;
      return Object.fromEntries(
        (data?.locations ?? []).map((line) => [
          line.locationId,
          textsAfter(line, before?.source, before?.value[line.locationId]),
        ]),
      );
    },
  });

  readonly rows = computed<readonly ClosingCashRow[]>(() =>
    (this.data()?.locations ?? []).flatMap((line) => {
      const location = DESTINATION_BY_LOCATION_CODE[line.code];
      const texts = this.texts()[line.locationId] ?? NO_TEXT;
      return location ? [toRow(location, line, texts)] : [];
    }),
  );
  readonly missing = computed(() => this.rows().filter((row) => row.missing));
  readonly hasInvalid = computed(() =>
    this.rows().some((row) => row.invalid || row.belowPrepared || row.floatInvalid),
  );
  /** Caisses comptées sans fond gardé : on ne sait pas ce qui reste pour demain (JR-14). */
  readonly floatMissing = computed(() => this.rows().filter((row) => row.floatMissing));
  /** Caisses où l'argent en plus du fond gardé n'est pas encore préparé pour le chef. */
  readonly unprepared = computed(() => this.rows().filter((row) => row.toPrepare > 0));
  /** Caisse prête pour le verrouillage : lue, complète et enregistrée. */
  readonly ready = computed(
    () =>
      !!this.data() &&
      this.missing().length + this.floatMissing().length + this.unprepared().length === 0 &&
      !this.hasInvalid() &&
      this.rows().every((row) => !row.unsaved),
  );

  setCounted(locationId: string, text: string): void {
    this.setText(locationId, { counted: text });
  }

  setFloat(locationId: string, text: string): void {
    this.setText(locationId, { float: text });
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

/** Le fond tapé reste tant qu'on est sur la même journée, même une fois le comptage enregistré (JR-14). */
function textsAfter(
  line: ClosingCashLineRDto,
  before: ClosingCashRDto | undefined,
  typed: CashTexts | undefined,
): CashTexts {
  const old = before?.locations.find((candidate) => sameCount(candidate, line));
  const texts = typed && old ? settled(typed, old, line) : savedTexts(line);
  return { ...texts, float: typed?.float ?? null };
}

function savedTexts(line: ClosingCashLineRDto): CashTexts {
  return {
    counted: line.counted === null || needsCount(line.status) ? '' : String(line.counted),
    float: null,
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

function toRow(
  location: DispatchDestination,
  line: ClosingCashLineRDto,
  texts: CashTexts,
): ClosingCashRow {
  const empty = texts.counted.trim() === '';
  const counted = toAmount(texts.counted);
  const gap = minus(counted, line.expected);
  return {
    ...floatOf(line, counted, texts.float),
    location,
    line,
    text: texts.counted,
    counted,
    gap,
    invalid: !empty && counted === null,
    belowPrepared: (minus(counted, line.prepared ?? 0) ?? 0) < 0,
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
