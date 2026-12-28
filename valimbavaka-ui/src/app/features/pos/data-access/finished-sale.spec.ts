import { TestBed } from '@angular/core/testing';
import { afterSale, finishSale, saleSummary, saleToRecord } from './finished-sale';
import { PosCart } from './pos-cart';
import { POS_FIXTURE } from './pos-fixtures';
import { SaleRDto } from './pos-models';

const ARTICLE = { ...POS_FIXTURE.articles[0], price: 8500, stock: 5 };
const sale = (total: number): SaleRDto => ({ number: 'VTE-0042', total }) as SaleRDto;

/** Fin d'une vente (VTE-11) : le net du serveur fait foi jusque dans la monnaie à rendre. */
describe('finishSale', () => {
  let cart: PosCart;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [PosCart] });
    cart = TestBed.inject(PosCart);
    cart.start([ARTICLE], [], [], 0);
    cart.add(ARTICLE);
    cart.received.set(10000);
  });

  it('rend la monnaie sur le net affiché quand le serveur le confirme', () => {
    expect(finishSale({ queued: false, body: sale(8500) }, cart)).toMatchObject({
      total: 8500,
      displayedTotal: 8500,
      change: 1500,
    });
  });

  it('recalcule la monnaie quand un prix a changé, jusqu’à dire ce qui manque', () => {
    expect(finishSale({ queued: false, body: sale(9000) }, cart).change).toBe(1000);
    expect(finishSale({ queued: false, body: sale(11000) }, cart).change).toBe(-1000);
  });

  it('garde la part en espèces quand un autre mode paie le reste', () => {
    cart.payment.set('MVOLA');
    cart.setPart('CASH', 3000);
    cart.received.set(5000);

    expect(finishSale({ queued: false, body: sale(9000) }, cart).change).toBe(2000);
  });

  it('n’a pas de monnaie à rendre sans espèces', () => {
    cart.payment.set('CARD');

    expect(finishSale({ queued: false, body: sale(8500) }, cart).change).toBeNull();
  });

  it('hors connexion, garde le net affiché et n’a pas de vente à montrer', () => {
    expect(finishSale({ queued: true }, cart)).toEqual({
      sale: null,
      total: 8500,
      displayedTotal: 8500,
      change: 1500,
    });
  });

  it('décrit la vente en clair pour le temps où elle n’a pas de numéro (VTE-16)', () => {
    cart.setQuantity(ARTICLE.id, 2);

    expect(saleSummary(cart)).toEqual({
      lines: [{ name: ARTICLE.name, quantity: 2 }],
      amount: 17000,
    });
  });

  it('envoie le net affiché, pour que le serveur signale un écart après une coupure (VTE-18)', () => {
    cart.setQuantity(ARTICLE.id, 2);

    expect(saleToRecord(cart, 'canal', 'vendeuse').displayedTotal).toBe(17000);
  });

  it('retire du catalogue ce qui vient d’être vendu et avance le numéro prévu', () => {
    cart.setQuantity(ARTICLE.id, 5);
    const ctx = afterSale({ ...POS_FIXTURE, articles: [ARTICLE] }, cart.priced());

    expect(ctx.articles[0].stock).toBe(0);
    expect(ctx.ticketNumber).toBe(POS_FIXTURE.ticketNumber + 1);
  });
});
