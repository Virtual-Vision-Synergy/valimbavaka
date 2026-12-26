import { ClosingCashRow, ClosingCashState } from './closing-cash-state';
import { ClosingState } from './closing-state';

export interface ClosingHint {
  readonly key: string;
  readonly params: Readonly<Record<string, string | number>>;
}

/**
 * Prochaine chose à faire à la clôture, une seule à la fois : lisible, enregistré, stock complet, puis caisse.
 * `blockedBy` : journée plus ancienne à clôturer d'abord (JR-15), vide si aucune.
 */
export function closingHint(
  stock: ClosingState,
  cash: ClosingCashState,
  blockedBy: string,
): ClosingHint {
  if (stock.hasInvalid()) {
    return hint('invalidStock');
  }
  if (cash.hasInvalid()) {
    return hint('invalidCash');
  }
  if (stock.unsaved().length) {
    return hint('unsaved', { count: stock.unsaved().length });
  }
  if (stock.blocking().length) {
    return hint('blocking', { count: stock.blocking().length });
  }
  return cashHint(cash, blockedBy);
}

function cashHint(cash: ClosingCashState, blockedBy: string): ClosingHint {
  const missing = cash.missing();
  if (missing.length) {
    return hint('missingCash', { locations: labels(missing) });
  }
  if (cash.floatMissing().length) {
    return hint('floatMissing', { locations: labels(cash.floatMissing()) });
  }
  if (blockedBy) {
    return hint('blocked', { date: blockedBy });
  }
  if (cash.unprepared().length) {
    return hint('unprepared', { locations: labels(cash.unprepared()) });
  }
  return hint(cash.ready() ? 'ready' : 'unsavedCash');
}

function hint(key: string, params: ClosingHint['params'] = {}): ClosingHint {
  return { key: `day.close.count.${key}`, params };
}

function labels(rows: readonly ClosingCashRow[]): string {
  return rows.map((row) => row.line.label).join(', ');
}
