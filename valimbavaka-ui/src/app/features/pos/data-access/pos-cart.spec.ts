import { TestBed } from '@angular/core/testing';
import { formatAriary } from '../../../shared/pipes/ariary-pipe';
import { PosCart } from './pos-cart';
import { POS_FIXTURE, POS_TICKET_FIXTURE } from './pos-fixtures';
import { PosArticleRDto, PosPromotionRDto } from './pos-models';

const article = (id: string, name: string, price: number, stock = 10): PosArticleRDto => ({
  id,
  reference: id.toUpperCase(),
  barcode: '',
  name,
  price,
  range: 'BOTANIKA',
  stock,
});

const SAVON = article('art-0031', 'Savon noir 100 g', 8500, 2);
const GOMMAGE = article('art-0087', 'Gommage café 200 g', 12500);

/** Promotion de la maquette (Octobre rose, 15 %), ramenée aux articles de ce test. */
const promotion = (overrides: Partial<PosPromotionRDto> = {}): PosPromotionRDto => ({
  ...POS_FIXTURE.promotions[0],
  articleIds: [SAVON.id, GOMMAGE.id],
  ...overrides,
});

/** Calcul automatique du ticket en caisse (VTE-02) : chaque changement recalcule les totaux. */
describe('PosCart', () => {
  let cart: PosCart;

  const totals = () => ({
    subtotal: cart.subtotal(),
    discount: cart.discount(),
    total: cart.total(),
  });

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [PosCart] });
    cart = TestBed.inject(PosCart);
    cart.start([SAVON, GOMMAGE], [], [], 0);
  });

  it("met à jour sous-total, remise et net à payer à chaque ajout d'article", () => {
    cart.add(SAVON);
    expect(totals()).toEqual({ subtotal: 8500, discount: 0, total: 8500 });

    cart.add(SAVON);
    expect(totals()).toEqual({ subtotal: 17000, discount: 0, total: 17000 });

    cart.add(GOMMAGE);
    expect(totals()).toEqual({ subtotal: 29500, discount: 0, total: 29500 });
  });

  it('applique la remise de ligne de la promotion aux seuls articles ciblés', () => {
    cart.start(POS_FIXTURE.articles, POS_FIXTURE.promotions, POS_TICKET_FIXTURE, 60000);

    expect(totals()).toEqual({ subtotal: 64000, discount: 5700, total: 58300 });
    const discounted = cart.priced().filter((line) => line.discount > 0);
    expect(discounted.map((line) => line.discount)).toEqual([3825, 1875]);
    expect(cart.appliedPromotion()?.name).toBe('Octobre rose');
  });

  it("applique la promotion seulement sur les canaux qu'elle vise", () => {
    const facebookOnly = promotion({ channels: ['FACEBOOK'] });
    cart.start([SAVON, GOMMAGE], [facebookOnly], [], 0);
    cart.add(SAVON);
    expect(cart.discount()).toBe(0);
    expect(cart.appliedPromotion()).toBeNull();

    cart.channel.set('FACEBOOK');

    expect(cart.discount()).toBe(1275);
    expect(cart.total()).toBe(7225);
    expect(cart.appliedPromotion()?.name).toBe('Octobre rose');
  });

  it("retire un montant fixe une seule fois du ticket et ne l'affiche sur aucune ligne", () => {
    const amount = promotion({ kind: 'AMOUNT', value: 2000 });
    cart.start([SAVON, GOMMAGE], [amount], [], 0);

    cart.add(SAVON);
    cart.add(GOMMAGE);

    expect(totals()).toEqual({ subtotal: 21000, discount: 2000, total: 19000 });
    expect(cart.priced().map((line) => line.discount)).toEqual([0, 0]);
  });

  it('offre une unité par groupe de deux achetées avec une promotion BUY_X', () => {
    const savon = { ...SAVON, stock: 10 };
    const buyTwo = promotion({ kind: 'BUY_X', value: 2, articleIds: [savon.id] });
    cart.start([savon], [buyTwo], [], 0);

    cart.add(savon);
    expect(cart.discount()).toBe(0);
    cart.add(savon);

    expect(cart.priced()[0]).toMatchObject({ discount: 8500, rate: 0, offered: true });
    expect(cart.total()).toBe(8500);
  });

  it('ne présente pas comme offert un montant retiré par article (ITEM_AMOUNT)', () => {
    const perItem = promotion({ kind: 'ITEM_AMOUNT', value: 1000, articleIds: [SAVON.id] });
    cart.start([SAVON], [perItem], [], 0);

    cart.add(SAVON);
    cart.add(SAVON);

    expect(cart.priced()[0]).toMatchObject({ discount: 2000, rate: 0, offered: false });
  });

  it("choisit la promotion la plus avantageuse quand plusieurs s'appliquent", () => {
    const percent = promotion();
    const amount = promotion({ id: 'montant', name: 'Mille ariary', kind: 'AMOUNT', value: 1000 });
    cart.start([SAVON, GOMMAGE], [amount, percent], [], 0);

    cart.add(SAVON);

    expect(cart.appliedPromotion()?.name).toBe('Octobre rose');
    expect(cart.discount()).toBe(1275);
  });

  it('applique un code promo validé : le net baisse et le code est retenu (VTE-04)', () => {
    cart.add(SAVON);

    cart.applyCode('OCTO20', promotion({ id: 'code', name: 'Code Octobre', value: 20 }));

    expect(cart.appliedPromotion()?.name).toBe('Code Octobre');
    expect(cart.appliedCode()).toBe('OCTO20');
    expect(totals()).toEqual({ subtotal: 8500, discount: 1700, total: 6800 });
  });

  it("n'applique pas le code quand la promotion automatique donne plus, sans cumul (VTE-04)", () => {
    cart.start([SAVON, GOMMAGE], [promotion({ value: 30 })], [], 0);
    cart.add(SAVON);

    cart.applyCode('OCTO20', promotion({ id: 'code', name: 'Code Octobre', value: 20 }));

    expect(cart.appliedPromotion()?.name).toBe('Octobre rose');
    expect(cart.promoCode()).toBe('OCTO20');
    expect(cart.appliedCode()).toBeNull();
    expect(cart.discount()).toBe(2550);
  });

  it('retire le code promo : le net revient au prix du catalogue (VTE-04)', () => {
    cart.add(SAVON);
    cart.applyCode('OCTO20', promotion({ id: 'code', value: 20 }));

    cart.removeCode();

    expect(cart.promoCode()).toBeNull();
    expect(totals()).toEqual({ subtotal: 8500, discount: 0, total: 8500 });
  });

  it('ne retient pas le code quand le canal du ticket change pour un canal non couvert (VTE-04)', () => {
    cart.add(SAVON);
    cart.applyCode('OCTO20', promotion({ id: 'code', value: 20, channels: ['SHOP'] }));

    cart.channel.set('PHONE');

    expect(cart.appliedCode()).toBeNull();
    expect(cart.discount()).toBe(0);
  });

  it('ouvre puis ferme la saisie du code, et la ferme quand le code est appliqué (VTE-04)', () => {
    cart.promoEntry.set(true);

    cart.applyCode('OCTO20', promotion({ id: 'code' }));

    expect(cart.promoEntry()).toBe(false);
  });

  it("recalcule les totaux quand une unité est retirée, jusqu'au ticket vide", () => {
    cart.add(SAVON);
    cart.add(SAVON);
    cart.add(GOMMAGE);
    expect(cart.total()).toBe(29500);

    cart.decrement(SAVON.id);
    expect(cart.total()).toBe(21000);
    cart.decrement(SAVON.id);
    expect(cart.total()).toBe(12500);
    cart.decrement(GOMMAGE.id);

    expect(totals()).toEqual({ subtotal: 0, discount: 0, total: 0 });
    expect(cart.isEmpty()).toBe(true);
  });

  it('refuse un ajout au-delà du stock sans changer les totaux', () => {
    cart.add(SAVON);
    cart.add(SAVON);

    const added = cart.add(SAVON);

    expect(added).toBe(false);
    expect(cart.total()).toBe(17000);
    expect(cart.announcement()).toEqual({
      key: 'pos.toast.outOfStock',
      params: { name: 'Savon noir 100 g' },
    });
  });

  it('prend la quantité tapée dans la limite du stock, offerts compris (VTE-11)', () => {
    cart.add(SAVON);

    expect(cart.setQuantity(SAVON.id, 2)).toBe(2);
    expect(cart.total()).toBe(17000);
    cart.offer(SAVON.id, 2);

    expect(cart.setQuantity(SAVON.id, 99)).toBe(2);
    expect(cart.setQuantity(SAVON.id, 1)).toBe(1);
    expect(cart.priced()[0].offeredQuantity).toBe(1);
  });

  it.each([0, -1, 1.5, Number.NaN])('ignore la quantité tapée %s (VTE-11)', (typed) => {
    cart.add(SAVON);

    expect(cart.setQuantity(SAVON.id, typed)).toBe(1);
    expect(cart.total()).toBe(8500);
  });

  it('retire toute une ligne, sauf pendant l’envoi (VTE-11)', () => {
    cart.add(SAVON);
    cart.add(SAVON);

    cart.locked.set(true);
    cart.remove(SAVON.id);
    expect(cart.isEmpty()).toBe(false);

    cart.locked.set(false);
    cart.remove(SAVON.id);
    expect(cart.isEmpty()).toBe(true);
  });

  it("calcule le rendu monnaie et bloque l'encaissement en espèces si le reçu ne couvre pas le net", () => {
    cart.start(POS_FIXTURE.articles, POS_FIXTURE.promotions, POS_TICKET_FIXTURE, 60000);
    cart.seller.set('seller-miora');
    expect(cart.change()).toBe(1700);
    expect(cart.canCheckout()).toBe(true);

    cart.received.set(50000);
    expect(cart.change()).toBe(-8300);
    expect(cart.canCheckout()).toBe(false);

    cart.payment.set('MVOLA');
    expect(cart.canCheckout()).toBe(true);
  });

  it("annonce le net à payer aux lecteurs d'écran après chaque ajout ou retrait", () => {
    cart.add(SAVON);
    expect(cart.announcement()).toEqual({
      key: 'pos.ticket.added',
      params: { name: 'Savon noir 100 g', quantity: '1', total: formatAriary(8500) },
    });

    cart.add(GOMMAGE);
    cart.decrement(SAVON.id);
    expect(cart.announcement()?.key).toBe('pos.ticket.removed');
    expect(cart.announcement()?.params['total']).toBe(formatAriary(12500));
  });

  it('remet les totaux à zéro au ticket suivant en gardant la vendeuse', () => {
    cart.seller.set('seller-miora');
    cart.add(GOMMAGE);
    cart.received.set(20000);
    cart.payment.set('CARD');

    cart.applyCode('OCTO20', promotion({ id: 'code' }));
    cart.clear();

    expect(cart.promoCode()).toBeNull();
    expect(totals()).toEqual({ subtotal: 0, discount: 0, total: 0 });
    expect(cart.received()).toBe(0);
    expect(cart.change()).toBe(0);
    expect(cart.payment()).toBe('CASH');
    expect(cart.seller()).toBe('seller-miora');
    expect(cart.canCheckout()).toBe(false);
  });

  describe('paiement en plusieurs modes (VTE-05)', () => {
    beforeEach(() => {
      cart.add(GOMMAGE);
      cart.seller.set('seller-miora');
    });

    it('laisse le reste au mode principal et calcule le rendu sur la seule part en espèces', () => {
      cart.setPart('MVOLA', 5000);
      cart.received.set(10000);

      expect(cart.otherPayments()).toEqual([{ paymentMethod: 'MVOLA', amount: 5000 }]);
      expect(cart.rest()).toBe(7500);
      expect(cart.change()).toBe(2500);
      expect(cart.canCheckout()).toBe(true);
    });

    it('demande les espèces reçues quand elles sont une part et non le reste', () => {
      cart.payment.set('MVOLA');
      cart.setPart('CASH', 2500);
      expect(cart.cashDue()).toBe(2500);
      expect(cart.canCheckout()).toBe(false);

      cart.received.set(2500);
      expect(cart.canCheckout()).toBe(true);
    });

    it('refuse des parts qui ne laissent rien au mode principal', () => {
      cart.payment.set('CARD');
      cart.setPart('MVOLA', 12500);

      expect(cart.splitTooHigh()).toBe(true);
      expect(cart.canCheckout()).toBe(false);
    });

    it('oublie la part du mode devenu principal, et tout le partage au ticket suivant', () => {
      cart.setPart('MVOLA', 5000);
      cart.payment.set('MVOLA');
      expect(cart.otherPayments()).toEqual([]);

      cart.clear();
      expect(cart.split()).toBeNull();
    });
  });

  it('retire du net la valeur de ce qui est offert et garde la quantité (VTE-10)', () => {
    cart.add(SAVON);
    cart.add(SAVON);

    cart.offer(SAVON.id, 1);

    expect(totals()).toEqual({ subtotal: 17000, discount: 8500, total: 8500 });
    expect(cart.priced()[0]).toMatchObject({ quantity: 2, offeredQuantity: 1, given: 8500 });
    expect(cart.appliedPromotion()).toBeNull();
  });

  it('applique la promotion à la part payée seulement', () => {
    cart.start([SAVON, GOMMAGE], [promotion()], [], 0);
    cart.add(SAVON);
    cart.add(SAVON);

    cart.offer(SAVON.id, 1);

    // 8 500 offerts, puis 15 % des 8 500 payés
    expect(totals()).toEqual({ subtotal: 17000, discount: 9775, total: 7225 });
  });

  it('n’offre jamais plus que la quantité et suit une unité retirée', () => {
    cart.add(SAVON);
    cart.add(SAVON);

    cart.offer(SAVON.id, 5);
    expect(totals().total).toBe(0);

    cart.decrement(SAVON.id);
    expect(cart.priced()[0].offeredQuantity).toBe(1);

    cart.offer(SAVON.id, 0);
    expect(totals()).toEqual({ subtotal: 8500, discount: 0, total: 8500 });
  });

  it('encaisse un ticket entièrement offert sans montant reçu', () => {
    cart.seller.set('miora');
    cart.add(SAVON);

    cart.offer(SAVON.id, 1);

    expect(cart.canCheckout()).toBe(true);
  });

  it('retire la remise de l’administrateur du net, après la promotion et les offerts (VTE-14)', () => {
    cart.start([SAVON], [promotion()], [], 0);
    cart.add(SAVON);
    cart.add(SAVON);
    cart.offer(SAVON.id, 1);

    // 7 225 restent à payer après l'offert et la promotion : 10 % arrondis à l'ariary
    cart.special.set({ kind: 'PERCENT', value: 10 });

    expect(cart.specialAmount()).toBe(723);
    expect(totals()).toEqual({ subtotal: 17000, discount: 9775, total: 6502 });
  });

  it('ignore une remise qui ne laisse rien à payer et la reprend si le ticket grossit (VTE-14)', () => {
    cart.add(SAVON);
    cart.special.set({ kind: 'AMOUNT', value: 8500 });
    expect(cart.specialAmount()).toBe(0);
    expect(cart.total()).toBe(8500);

    cart.add(SAVON);
    expect(cart.total()).toBe(8500);

    cart.clear();
    expect(cart.special()).toBeNull();
  });
});
