import { EntrySummary, SubmitResult } from '../../../core/offline/outbox-models';
import { PosCart, PricedLine } from './pos-cart';
import { toSaleWDto, withOtherPayments, withPromoCode, withSpecialDiscount } from './pos-mapping';
import { PosContextRDto, SaleRDto, SaleWDto } from './pos-models';
import { changeDue, remainder } from './pos-pricing';

/** Où en est la vente (VTE-15) : formulaire à remplir, fenêtre de vérification, vente enregistrée. */
export type PosStep = 'FORM' | 'CHECK' | 'DONE';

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

/** Vente à envoyer (VTE-01), telle que le ticket la montre ; le serveur fixe prix et numéro. */
export function saleToRecord(cart: PosCart, channelId: string, sellerId: string): SaleWDto {
  const sold = toSaleWDto(channelId, sellerId, cart.payment(), cart.priced());
  const priced = withPromoCode(withOtherPayments(sold, cart.otherPayments()), cart.appliedCode());
  const sale = withSpecialDiscount(priced, cart.specialAmount());
  return { ...sale, displayedTotal: Math.round(cart.total() * 100) / 100 };
}

/** Ce que la vente contient, en clair : elle peut attendre sur ce poste avant d'avoir un numéro. */
export function saleSummary(cart: PosCart): EntrySummary {
  const lines = cart.priced().map((line) => ({ name: line.article.name, quantity: line.quantity }));
  return { lines, amount: cart.total() };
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
