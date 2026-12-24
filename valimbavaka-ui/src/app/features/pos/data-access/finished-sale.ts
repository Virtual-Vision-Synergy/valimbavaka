import { SubmitResult } from '../../../core/offline/outbox-models';
import { PosCart, PricedLine } from './pos-cart';
import { PosContextRDto, SaleRDto } from './pos-models';
import { changeDue, remainder } from './pos-pricing';

/** Étape de la vente (VTE-11). */
export type PosStep = 'ITEMS' | 'PAYMENT' | 'DONE';

/** Vente terminée, telle que la vendeuse doit la conclure : reçu, monnaie à rendre, écart de prix éventuel. */
export interface FinishedSale {
  /** `null` : la vente attend le réseau, elle n'a encore ni numéro ni reçu. */
  readonly sale: SaleRDto | null;
  readonly total: number;
  /** Net affiché avant l'encaissement ; différent de `total` si un prix a changé entre-temps. */
  readonly displayedTotal: number;
  /** Monnaie à rendre (négatif : il manque) ; `null` quand rien n'est payé en espèces. */
  readonly change: number | null;
}

/**
 * Conclut la vente à partir du ticket encore rempli : le net du serveur fait foi (VTE-02), donc la monnaie est
 * recalculée dessus quand les espèces paient le reste.
 */
export function finishSale(result: SubmitResult<SaleRDto>, cart: PosCart): FinishedSale {
  const displayedTotal = cart.total();
  const sale = result.queued ? null : (result.body ?? null);
  const total = sale?.total ?? displayedTotal;
  const adjustment = cart.payment() === 'CASH' ? remainder(total, [displayedTotal]) : 0;
  const cashDue = cart.cashDue() + adjustment;
  const change = cart.cashDue() > 0 ? changeDue(cart.received(), cashDue) : null;
  return { sale, total, displayedTotal, change };
}

/** Contexte du poste après une vente : le stock vendu est retiré du catalogue et le numéro prévu avance. */
export function afterSale(ctx: PosContextRDto, sold: readonly PricedLine[]): PosContextRDto {
  const quantities = new Map(sold.map((line) => [line.article.id, line.quantity]));
  return {
    ...ctx,
    ticketNumber: ctx.ticketNumber + 1,
    articles: ctx.articles.map((article) => ({
      ...article,
      stock: Math.max(0, article.stock - (quantities.get(article.id) ?? 0)),
    })),
  };
}
