import { Injectable, computed, signal } from '@angular/core';
import { formatAriary } from '../../../shared/pipes/ariary-pipe';
import { formatDecimal } from '../../../shared/pipes/decimal-pipe';
import {
  COUNTER_PAYMENTS,
  SalePaymentRDto,
  SpecialDiscount,
} from '../../../shared/models/commerce';
import {
  PaymentMethod,
  PosArticleRDto,
  PosPromotionRDto,
  PosTicketLineRDto,
  SaleChannel,
} from './pos-models';
import {
  bestPromotion,
  changeDue,
  lineTotal,
  remainder,
  specialAmount,
  ticketTotals,
} from './pos-pricing';

export interface CartLine {
  readonly article: PosArticleRDto;
  readonly quantity: number;
  /** Unités de la ligne offertes par l'administrateur (VTE-10) : sorties du stock, jamais payées. */
  readonly offeredQuantity: number;
}

/**
 * Ligne valorisée : total de la ligne (règle du serveur), montant de remise (arrondi à l'ariary) et taux
 * (promotion en pourcentage seulement, 0 sinon). `offered` : unités offertes (`BUY_X`), et non un montant retiré.
 * `given` : valeur de ce que l'administrateur offre (VTE-10), à part de la promotion.
 */
export interface PricedLine extends CartLine {
  readonly gross: number;
  readonly rate: number;
  readonly discount: number;
  readonly offered: boolean;
  readonly given: number;
}

/** Code promo saisi et la promotion que le serveur lui associe. */
interface TypedPromoCode {
  readonly code: string;
  readonly promotion: PosPromotionRDto;
}

/** Message à annoncer aux lecteurs d'écran (clé + paramètres traduits à l'affichage). */
export interface CartAnnouncement {
  readonly key: string;
  readonly params: Readonly<Record<string, string | number>>;
}

/** Trois décimales au plus, comme le serveur : 1,1 − 1 ne laisse pas 0,10000000000000009. */
function toQuantity(value: number): number {
  return Math.round(value * 1000) / 1000;
}

/**
 * Ticket en cours d'un poste de caisse (état local, fourni par la page) : lignes, canal, paiement
 * et totaux recalculés à chaque changement (VTE-02, `pos-pricing`). Le serveur fait foi à l'encaissement.
 */
@Injectable()
export class PosCart {
  private readonly lines = signal<readonly CartLine[]>([]);
  private readonly promotions = signal<readonly PosPromotionRDto[]>([]);
  /** Code promo validé par le serveur (VTE-04) ; sa promotion concurrence l'automatique. */
  private readonly typedCode = signal<TypedPromoCode | null>(null);

  readonly channel = signal<SaleChannel>('SHOP');
  /** Mode de règlement ; quand le paiement est partagé, celui qui prend le reste. */
  readonly payment = signal<PaymentMethod>('CASH');
  /** Montants saisis par mode quand le paiement est partagé (VTE-05) ; `null` : un seul mode paie tout. */
  readonly split = signal<Readonly<Partial<Record<PaymentMethod, number>>> | null>(null);
  /** Vendeuse créditée de la vente (VTE-01) ; conservée d'un ticket à l'autre. */
  readonly seller = signal<string | null>(null);
  readonly received = signal(0);
  /** Vrai pendant l'envoi de la vente : le ticket vendu ne change plus jusqu'à la réponse. */
  readonly locked = signal(false);
  readonly announcement = signal<CartAnnouncement | null>(null);
  /** Remise accordée par l'administrateur (VTE-14), en plus de la promotion et des articles offerts. */
  readonly special = signal<SpecialDiscount | null>(null);
  /** Vrai quand la saisie du code promo est ouverte (bouton ou F6). */
  readonly promoEntry = signal(false);

  private readonly grossLines = computed(() =>
    this.lines().map((line) => {
      const gross = lineTotal(line.article.price, line.quantity);
      const paid = lineTotal(line.article.price, line.quantity - line.offeredQuantity);
      return { ...line, gross, given: remainder(gross, [paid]) };
    }),
  );
  /**
   * Promotion retenue par le poste (PRO-02, VTE-04) : la plus avantageuse, automatique ou par code, sans cumul,
   * sur ce qui est payé seulement.
   */
  private readonly applied = computed(() =>
    bestPromotion(
      this.promotions(),
      this.channel(),
      this.grossLines().map((line) => ({
        articleId: line.article.id,
        unitPrice: line.article.price,
        quantity: line.quantity - line.offeredQuantity,
        gross: remainder(line.gross, [line.given]),
      })),
      this.typedCode()?.promotion ?? null,
    ),
  );
  readonly priced = computed<readonly PricedLine[]>(() => {
    const { promotion, lineDiscounts } = this.applied();
    const rate = promotion?.kind === 'PERCENT' ? promotion.value : 0;
    return this.grossLines().map((line, index) => {
      const discount = lineDiscounts[index] ?? 0;
      const offered = discount > 0 && promotion?.kind === 'BUY_X';
      return { ...line, rate: discount > 0 ? rate : 0, discount, offered };
    });
  });
  readonly quantities = computed(
    () => new Map(this.lines().map((line) => [line.article.id, line.quantity])),
  );
  readonly isEmpty = computed(() => this.lines().length === 0);
  private readonly totals = computed(() =>
    ticketTotals(
      this.priced().map(({ gross, discount, given }) => ({ gross, discount: discount + given })),
      this.applied().ticketDiscount,
    ),
  );
  readonly subtotal = computed(() => this.totals().subtotal);
  /** Promotion et articles offerts ; la remise spéciale est à part. */
  readonly discount = computed(() => this.totals().discount);
  /** Net avant la remise spéciale : c'est sur lui que porte un pourcentage. */
  readonly totalBeforeSpecial = computed(() => this.totals().total);
  readonly specialAmount = computed(() => specialAmount(this.totalBeforeSpecial(), this.special()));
  readonly total = computed(() => remainder(this.totalBeforeSpecial(), [this.specialAmount()]));
  /** Parts payées avec un autre mode que `payment` : seules celles-ci partent au serveur, qui calcule le reste. */
  readonly otherPayments = computed<readonly SalePaymentRDto[]>(() =>
    COUNTER_PAYMENTS.filter((method) => method !== this.payment()).flatMap((paymentMethod) => {
      const amount = this.split()?.[paymentMethod] ?? 0;
      return amount > 0 ? [{ paymentMethod, amount }] : [];
    }),
  );
  /** Ce que `payment` doit payer : le net moins les autres parts (nul ou négatif : parts trop élevées). */
  readonly rest = computed(() =>
    remainder(
      this.total(),
      this.otherPayments().map((part) => part.amount),
    ),
  );
  readonly splitTooHigh = computed(() => this.otherPayments().length > 0 && this.rest() <= 0);
  /** Part à recevoir en espèces : c'est sur elle que se calcule le rendu. */
  readonly cashDue = computed(() =>
    this.payment() === 'CASH'
      ? Math.max(this.rest(), 0)
      : (this.otherPayments().find((part) => part.paymentMethod === 'CASH')?.amount ?? 0),
  );
  readonly change = computed(() => changeDue(this.received(), this.cashDue()));
  /** Lignes que le stock ne couvre plus : une collègue a vendu entre-temps (VTE-11). */
  readonly shortages = computed(() =>
    this.priced().filter((line) => line.quantity > line.article.stock),
  );
  /** Les articles et la vendeuse sont connus : on peut demander le paiement (VTE-11). */
  readonly readyToPay = computed(() => !this.isEmpty() && this.seller() !== null);
  readonly appliedPromotion = computed(() =>
    this.discount() > 0 ? this.applied().promotion : null,
  );
  /** Code promo saisi, qu'il soit retenu ou non. */
  readonly promoCode = computed(() => this.typedCode()?.code ?? null);
  /** Code promo qui donne la remise du ticket ; `null` sans effet ou si l'automatique donne plus. */
  readonly appliedCode = computed(() => {
    const typed = this.typedCode();
    return typed && this.appliedPromotion()?.id === typed.promotion.id ? typed.code : null;
  });
  readonly canCheckout = computed(
    () => this.readyToPay() && !this.splitTooHigh() && (this.cashDue() === 0 || this.change() >= 0),
  );

  /** Ouvre le poste ou reprend un ticket : promotions automatiques du jour et lignes au prix du catalogue. */
  start(
    articles: readonly PosArticleRDto[],
    promotions: readonly PosPromotionRDto[],
    openTicket: readonly PosTicketLineRDto[],
    received: number,
  ): void {
    const byId = new Map(articles.map((article) => [article.id, article]));
    this.promotions.set(promotions);
    this.received.set(received);
    this.lines.set(
      openTicket.flatMap((line) => {
        const article = byId.get(line.articleId);
        const offeredQuantity = line.offeredQuantity ?? 0;
        return article ? [{ article, quantity: line.quantity, offeredQuantity }] : [];
      }),
    );
  }

  /** Met les lignes au prix et au stock relus sur le serveur, sans toucher aux quantités voulues (VTE-11). */
  refresh(articles: readonly PosArticleRDto[]): void {
    const byId = new Map(articles.map((article) => [article.id, article]));
    this.lines.update((lines) =>
      lines.map((line) => ({ ...line, article: byId.get(line.article.id) ?? line.article })),
    );
  }

  /** Retient le code promo validé par le serveur pour ce ticket ; ferme la saisie. */
  applyCode(code: string, promotion: PosPromotionRDto): void {
    this.typedCode.set({ code, promotion });
    this.promoEntry.set(false);
  }

  /** Saisit la part payée avec un mode ; ouvre le partage s'il ne l'est pas. */
  setPart(method: PaymentMethod, amount: number): void {
    this.split.update((parts) => ({ ...parts, [method]: amount }));
  }

  /** Retire le code promo du ticket. */
  removeCode(): void {
    this.typedCode.set(null);
  }

  /** Ajoute une unité, ou ce qui reste d'un article au kilo ; refuse au-delà du stock de l'emplacement. */
  add(article: PosArticleRDto): boolean {
    if (this.refuseWhileLocked()) {
      return false;
    }
    const quantity = this.quantities().get(article.id) ?? 0;
    const step = article.isDivisible ? Math.min(1, toQuantity(article.stock - quantity)) : 1;
    if (step <= 0 || quantity + step > article.stock) {
      this.announce('pos.toast.outOfStock', { name: article.name });
      return false;
    }
    this.lines.update((lines) =>
      quantity === 0
        ? [...lines, { article, quantity: step, offeredQuantity: 0 }]
        : lines.map((line) =>
            line.article.id === article.id
              ? { ...line, quantity: toQuantity(line.quantity + step) }
              : line,
          ),
    );
    this.announce('pos.ticket.added', {
      name: article.name,
      quantity: formatDecimal(quantity + step),
      total: formatAriary(this.total()),
    });
    return true;
  }

  /** Retire une unité ; la ligne disparaît à zéro. */
  decrement(articleId: string): void {
    const line = this.lines().find((item) => item.article.id === articleId);
    if (!line || this.refuseWhileLocked()) {
      return;
    }
    this.lines.update((lines) =>
      line.quantity <= 1
        ? lines.filter((item) => item.article.id !== articleId)
        : lines.map((item) =>
            item.article.id === articleId
              ? {
                  ...item,
                  quantity: toQuantity(item.quantity - 1),
                  offeredQuantity: Math.min(item.offeredQuantity, toQuantity(item.quantity - 1)),
                }
              : item,
          ),
    );
    this.announce(line.quantity <= 1 ? 'pos.ticket.removed' : 'pos.ticket.decreased', {
      name: line.article.name,
      quantity: formatDecimal(line.quantity - 1),
      total: formatAriary(this.total()),
    });
  }

  /**
   * Quantité tapée pour une ligne (VTE-11), ramenée au stock de l'emplacement. Une saisie vide, nulle ou illisible ne
   * change rien : retirer une ligne reste un geste à part. Une fraction n'est gardée que pour un article au kilo ou au
   * litre (VTE-19). Rend la quantité gardée.
   */
  setQuantity(articleId: string, typed: number): number {
    const line = this.lines().find((item) => item.article.id === articleId);
    if (!line) {
      return 0;
    }
    const { isDivisible, stock } = line.article;
    const wanted = isDivisible ? toQuantity(typed) : typed;
    const isUsable = wanted > 0 && (isDivisible || Number.isInteger(wanted));
    if (!isUsable || this.refuseWhileLocked()) {
      return line.quantity;
    }
    const most = isDivisible ? stock : Math.floor(stock);
    const quantity = most > 0 ? Math.min(wanted, most) : 1;
    const offeredQuantity = Math.min(line.offeredQuantity, quantity);
    this.lines.update((lines) =>
      lines.map((item) => (item === line ? { ...item, quantity, offeredQuantity } : item)),
    );
    this.announce('pos.ticket.quantitySet', {
      name: line.article.name,
      quantity: formatDecimal(quantity),
      total: formatAriary(this.total()),
    });
    return quantity;
  }

  /** Retire toute la ligne, quelle que soit sa quantité. */
  remove(articleId: string): void {
    const line = this.lines().find((item) => item.article.id === articleId);
    if (!line || this.refuseWhileLocked()) {
      return;
    }
    this.lines.update((lines) => lines.filter((item) => item !== line));
    this.announce('pos.ticket.removed', {
      name: line.article.name,
      total: formatAriary(this.total()),
    });
  }

  /** Unités offertes d'une ligne (VTE-10), de 0 à toute la quantité ; le serveur vérifie le droit de les offrir. */
  offer(articleId: string, units: number): void {
    const line = this.lines().find((item) => item.article.id === articleId);
    if (!line || this.refuseWhileLocked()) {
      return;
    }
    const offeredQuantity = Math.max(0, Math.min(units, line.quantity));
    this.lines.update((lines) =>
      lines.map((item) => (item === line ? { ...item, offeredQuantity } : item)),
    );
    this.announce('pos.ticket.offeredChanged', {
      name: line.article.name,
      quantity: offeredQuantity,
      total: formatAriary(this.total()),
    });
  }

  /** Article de la dernière ligne (cible des raccourcis + / −). */
  lastArticle(): PosArticleRDto | undefined {
    return this.lines().at(-1)?.article;
  }

  clear(): void {
    this.lines.set([]);
    this.typedCode.set(null);
    this.special.set(null);
    this.promoEntry.set(false);
    this.received.set(0);
    this.payment.set('CASH');
    this.split.set(null);
  }

  private refuseWhileLocked(): boolean {
    if (this.locked()) {
      this.announce('pos.toast.busy', {});
    }
    return this.locked();
  }

  private announce(key: string, params: Readonly<Record<string, string | number>>): void {
    this.announcement.set({ key, params });
  }
}
