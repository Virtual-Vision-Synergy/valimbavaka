import { cashSuggestions } from './cash-suggestions';

describe('cashSuggestions', () => {
  it.each([
    [45000, [50000, 60000, 100000]],
    [8500, [10000, 20000, 50000]],
    [100000, []],
    [137000, [140000, 150000, 200000]],
    [0, []],
  ])('propose des montants ronds au-dessus de %i Ar', (due, expected) => {
    expect(cashSuggestions(due)).toEqual(expected);
  });
});
