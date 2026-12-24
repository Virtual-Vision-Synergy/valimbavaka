/** Montants ronds qu'une cliente tend souvent : un ou plusieurs billets. */
const ROUND_TO: readonly number[] = [5_000, 10_000, 20_000, 50_000, 100_000];

const MAX_SUGGESTIONS = 3;

/** Billets probables au-dessus de la somme due (45 000 → 50 000, 60 000, 100 000) ; aucun si rien n'est dû. */
export function cashSuggestions(due: number): readonly number[] {
  if (due <= 0) {
    return [];
  }
  const amounts = ROUND_TO.map((step) => Math.ceil(due / step) * step).filter(
    (amount) => amount > due,
  );
  return [...new Set(amounts)].sort((a, b) => a - b).slice(0, MAX_SUGGESTIONS);
}
