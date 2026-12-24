import { Injectable, computed, inject, linkedSignal, signal } from '@angular/core';
import { AuthStore } from '../../../core/auth/auth-store';
import {
  ClosingCountWDto,
  ClosingLineRDto,
  DISCREPANCY_REASONS,
  DayClosing,
  DayClosingCountsWDto,
  DiscrepancyReason,
  DispatchDestination,
  SELLER_REASONS,
  needsCount,
} from './day-models';

/** Quantité du serveur : 9 chiffres et 3 décimales au maximum, virgule ou point. */
const QUANTITY_PATTERN = /^\d{1,9}([.,]\d{1,3})?$/;

const SURPLUS_REASONS: readonly DiscrepancyReason[] = ['ENTRY_ERROR', 'OTHER'];

/** Ce que l'écran dit d'une ligne : l'état du serveur, ou la saisie pas encore enregistrée. */
export type ClosingRowState = 'TO_COUNT' | 'MOVED' | 'INVALID' | 'GAP' | 'EXPLAINED' | 'MATCHED';

export interface ClosingRow {
  readonly key: string;
  readonly location: DispatchDestination;
  readonly locationId: string;
  readonly line: ClosingLineRDto;
  /** Texte du champ : la quantité attendue tant que rien n'est compté, vide si le stock a bougé depuis. */
  readonly text: string;
  readonly counted: number | null;
  /** Compté − attendu ; `null` si la quantité est vide ou illisible. */
  readonly gap: number | null;
  readonly reason: DiscrepancyReason | null;
  readonly note: string;
  readonly state: ClosingRowState;
  /** L'écart est connu, mais il manque le motif ou, pour une vendeuse, ce que veut dire « Autre ». */
  readonly unexplained: boolean;
  readonly unsaved: boolean;
}

interface Typed {
  readonly count?: string;
  readonly reason?: DiscrepancyReason | null;
  readonly note?: string;
}

interface TypedDay {
  readonly date: string | undefined;
  readonly entries: Readonly<Record<string, Typed>>;
}

/**
 * Saisies de la clôture (comptages, motifs et explications du stock), par-dessus les données du serveur. Le champ part
 * de la quantité attendue : on corrige ce qui diffère, puis on enregistre (JR-11). Un comptage périmé se vide : le
 * reprendre tel quel cacherait la vente ou le transfert arrivé depuis.
 */
@Injectable()
export class ClosingState {
  readonly data = signal<DayClosing | undefined>(undefined);
  /** Sans la revue des écarts, on choisit parmi les motifs des vendeuses. */
  readonly seller = !inject(AuthStore).hasPermission('days.review-gaps');

  /** Saisies pas encore enregistrées ; relire la même journée les garde, même après une lecture en échec. */
  private readonly typed = linkedSignal<string | undefined, TypedDay>({
    source: () => this.data()?.date,
    computation: (date, previous) =>
      previous && (!date || date === previous.value.date) ? previous.value : { date, entries: {} },
  });

  readonly rows = computed<readonly ClosingRow[]>(() =>
    (this.data()?.locations ?? []).flatMap(({ location, locationId, lines }) =>
      lines.map((line) => {
        const key = `${location}:${line.articleId}`;
        const typed = this.typed().entries[key] ?? {};
        return { key, location, locationId, line, ...toEntry(line, typed, this) };
      }),
    ),
  );
  readonly toCount = computed(() => this.rows().filter((row) => isToCount(row)));
  readonly gaps = computed(() => this.rows().filter((row) => !!row.gap));
  /** Lignes que le verrouillage refuserait : pas comptées, périmées, illisibles ou sans explication. */
  readonly blocking = computed(() =>
    this.rows().filter((row) => isToCount(row) || row.state === 'INVALID' || row.unexplained),
  );
  readonly unsaved = computed(() => this.rows().filter((row) => row.unsaved));
  readonly hasInvalid = computed(() => this.rows().some((row) => row.state === 'INVALID'));

  /** Un article en trop n'est ni cassé, ni volé, ni offert : une vendeuse dit « Autre », l'administrateur approuve. */
  reasonsFor(gap: number): readonly DiscrepancyReason[] {
    if (this.seller) {
      return gap > 0 ? ['OTHER'] : SELLER_REASONS;
    }
    return gap > 0 ? SURPLUS_REASONS : DISCREPANCY_REASONS;
  }

  setCount(key: string, count: string): void {
    this.change(key, { count });
  }

  setReason(key: string, reason: string): void {
    this.change(key, { reason: (reason || null) as DiscrepancyReason | null });
  }

  setNote(key: string, note: string): void {
    this.change(key, { note });
  }

  /** Lignes saisies depuis le dernier enregistrement ; `null` s'il n'y en a aucune. */
  toCountsRequest(): DayClosingCountsWDto | null {
    const counts = this.unsaved().map(toCount);
    return counts.length ? { counts } : null;
  }

  /** Le serveur a pris ces lignes : l'écran repart de sa réponse. */
  accepted(request: DayClosingCountsWDto): void {
    const saved = new Set(request.counts.map((count) => `${count.locationId}:${count.articleId}`));
    const keys = this.rows()
      .filter((row) => saved.has(`${row.locationId}:${row.line.articleId}`))
      .map((row) => row.key);
    this.typed.update(({ date, entries }) => ({
      date,
      entries: Object.fromEntries(Object.entries(entries).filter(([key]) => !keys.includes(key))),
    }));
  }

  private change(key: string, change: Typed): void {
    this.typed.update(({ date, entries }) => ({
      date,
      entries: { ...entries, [key]: { ...entries[key], ...change } },
    }));
  }
}

function isToCount(row: ClosingRow): boolean {
  return row.state === 'TO_COUNT' || row.state === 'MOVED';
}

function toCount(row: ClosingRow): ClosingCountWDto {
  const explained = !!row.gap && !row.unexplained;
  return {
    locationId: row.locationId,
    articleId: row.line.articleId,
    counted: row.counted ?? 0,
    reason: explained ? row.reason : null,
    note: explained ? row.note.trim() || null : null,
  };
}

/** « 0,25 » ou « 12 » en nombre ; `null` si le texte n'est pas une quantité positive. */
function toQuantity(text: string): number | null {
  const compact = text.replace(/\s/g, '');
  return QUANTITY_PATTERN.test(compact) ? Number(compact.replace(',', '.')) : null;
}

type Entry = Omit<ClosingRow, 'key' | 'location' | 'locationId' | 'line'>;

type Explanation = Pick<ClosingRow, 'reason' | 'note'> & { readonly unexplained: boolean };

function toEntry(line: ClosingLineRDto, typed: Typed, state: ClosingState): Entry {
  const text =
    typed.count ?? (state.data()?.status === 'OPEN' ? openText(line) : quantityText(line.counted));
  const counted = toQuantity(text);
  const gap = gapOf(counted, line.theoretical);
  const explanation = explain(line, typed, gap, state);
  return {
    text,
    counted,
    gap,
    ...explanation,
    state: isUntouched(line, typed, text)
      ? waitingState(line)
      : typedState(counted, gap, explanation.unexplained),
    unsaved: counted !== null && isNew(line, counted, gap, explanation),
  };
}

/** Rien de compté : la quantité attendue, sauf un stock négatif, qui ne se compte pas. */
function openText(line: ClosingLineRDto): string {
  if (line.status === 'NOT_COUNTED') {
    return line.theoretical < 0 ? '' : quantityText(line.theoretical);
  }
  return line.status === 'MOVED' ? '' : quantityText(line.counted);
}

/** Champ vide, ou quantité proposée que personne n'a encore confirmée. */
function isUntouched(line: ClosingLineRDto, typed: Typed, text: string): boolean {
  return !text.trim() || (typed.count === undefined && needsCount(line.status));
}

function gapOf(counted: number | null, expected: number): number | null {
  return counted === null ? null : Math.round((counted - expected) * 1000) / 1000;
}

/** Un motif qui ne va plus avec l'écart (« Casse » pour un article en trop) est à choisir de nouveau. */
function explain(
  line: ClosingLineRDto,
  typed: Typed,
  gap: number | null,
  state: ClosingState,
): Explanation {
  const given = typed.reason === undefined ? line.reason : typed.reason;
  const reason = given && gap && !state.reasonsFor(gap).includes(given) ? null : given;
  const note = typed.note ?? line.note ?? '';
  return { reason, note, unexplained: !!gap && !isExplained(reason, note, state) };
}

/** « Autre » ne dit rien seul : la vendeuse écrit ce qui s'est passé, l'administrateur approuve. */
function isExplained(reason: DiscrepancyReason | null, note: string, state: ClosingState): boolean {
  return !!reason && (reason !== 'OTHER' || !state.seller || !!note.trim());
}

/** Une explication commencée ne part pas seule : le serveur la refuserait. */
function isNew(
  line: ClosingLineRDto,
  counted: number,
  gap: number | null,
  explanation: Explanation,
): boolean {
  if (needsCount(line.status) || counted !== line.counted) {
    return true;
  }
  const { reason, note, unexplained } = explanation;
  return !!gap && !unexplained && (reason !== line.reason || note.trim() !== (line.note ?? ''));
}

function waitingState(line: ClosingLineRDto): ClosingRowState {
  return line.status === 'MOVED' ? 'MOVED' : 'TO_COUNT';
}

function typedState(
  counted: number | null,
  gap: number | null,
  unexplained: boolean,
): ClosingRowState {
  if (counted === null) {
    return 'INVALID';
  }
  if (!gap) {
    return 'MATCHED';
  }
  return unexplained ? 'GAP' : 'EXPLAINED';
}

function quantityText(value: number | null): string {
  return value === null ? '' : String(value).replace('.', ',');
}
