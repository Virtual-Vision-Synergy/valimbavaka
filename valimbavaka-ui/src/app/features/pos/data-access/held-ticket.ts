import { HeldTicket } from '../../../shared/data-access/held-ticket-store';
import { PosCart } from './pos-cart';
import { PosContextRDto, PosSeller, PosTicketLineRDto } from './pos-models';
import { bestPromotion, lineTotal, remainder, specialAmount, ticketTotals } from './pos-pricing';

/** Lignes d'un ticket que le catalogue du moment permet de reprendre, et noms des articles qui manquent. */
export interface ResumableLines {
  readonly lines: readonly PosTicketLineRDto[];
  /** Articles retirés de la vente, en rupture, ou dont la quantité a dû être réduite au stock. */
  readonly missing: readonly string[];
}

type Catalog = Pick<PosContextRDto, 'articles' | 'promotions'>;

/** Ce qu'il faut pour reprendre le ticket en cours plus tard : jamais de prix ni de numéro de vente. */
export function toHeldTicket(
  cart: PosCart,
  sellers: readonly PosSeller[],
  now: Date,
): Omit<HeldTicket, 'id'> {
  const sellerId = cart.seller();
  const special = cart.special();
  return {
    heldAt: now.toISOString(),
    channel: cart.channel(),
    sellerId,
    sellerName: sellers.find((seller) => seller.id === sellerId)?.name ?? null,
    lines: cart.priced().map(({ article, quantity, offeredQuantity }) => ({
      articleId: article.id,
      name: article.name,
      quantity,
      ...(offeredQuantity > 0 && { offeredQuantity }),
    })),
    promoCode: cart.promoCode(),
    ...(special && { special }),
    payment: cart.payment(),
  };
}

/** Sans le droit d'offrir (`canOffer`), les unités offertes par l'administrateur redeviennent payantes (VTE-10). */
export function resumableLines(
  ticket: HeldTicket,
  catalog: Catalog,
  canOffer = false,
): ResumableLines {
  const articles = new Map(catalog.articles.map((article) => [article.id, article]));
  const lines: PosTicketLineRDto[] = [];
  const missing: string[] = [];
  for (const line of ticket.lines) {
    const stock = articles.get(line.articleId)?.stock ?? 0;
    const quantity = Math.min(line.quantity, Math.floor(stock));
    if (quantity > 0) {
      const offeredQuantity = canOffer ? Math.min(line.offeredQuantity ?? 0, quantity) : 0;
      lines.push({
        articleId: line.articleId,
        quantity,
        ...(offeredQuantity > 0 && { offeredQuantity }),
      });
    }
    if (quantity < line.quantity) {
      missing.push(line.name);
    }
  }
  return { lines, missing };
}

/**
 * Net à payer du ticket au prix du moment, avec la meilleure promotion automatique de son canal. Le code promo,
 * que seul le serveur peut vérifier, n'est pas compté.
 */
export function heldTotal(ticket: HeldTicket, catalog: Catalog, canOffer = false): number {
  const articles = new Map(catalog.articles.map((article) => [article.id, article]));
  const priced = resumableLines(ticket, catalog, canOffer).lines.map((line) => {
    const unitPrice = articles.get(line.articleId)?.price ?? 0;
    const quantity = line.quantity - (line.offeredQuantity ?? 0);
    return {
      articleId: line.articleId,
      unitPrice,
      quantity,
      gross: lineTotal(unitPrice, quantity),
    };
  });
  const { lineDiscounts, ticketDiscount } = bestPromotion(
    catalog.promotions,
    ticket.channel,
    priced,
  );
  const lines = priced.map((line, i) => ({ gross: line.gross, discount: lineDiscounts[i] ?? 0 }));
  const { total } = ticketTotals(lines, ticketDiscount);
  const special = canOffer ? (ticket.special ?? null) : null;
  return remainder(total, [specialAmount(total, special)]);
}
