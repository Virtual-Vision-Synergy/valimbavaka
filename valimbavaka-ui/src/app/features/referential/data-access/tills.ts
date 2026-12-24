import { StockLocationRDto } from './referential-models';

/** Points de vente comptés à la clôture, la boutique d'abord ; l'entrepôt n'a pas de caisse. */
const TILL_CODES: readonly string[] = ['STORE', 'DELIVERY', 'TRADE_SHOW'];

export function tillsOf(locations: readonly StockLocationRDto[]): readonly StockLocationRDto[] {
  return locations
    .filter((location) => TILL_CODES.includes(location.code))
    .sort((a, b) => TILL_CODES.indexOf(a.code) - TILL_CODES.indexOf(b.code));
}
