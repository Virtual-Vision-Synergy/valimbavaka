import { HeldTicket } from '../../../shared/data-access/held-ticket-store';
import { heldTotal, resumableLines } from './held-ticket';
import { PosArticleRDto, PosPromotionRDto } from './pos-models';

const article = (id: string, price: number, stock: number): PosArticleRDto => ({
  id,
  reference: id,
  barcode: '',
  name: id,
  price,
  range: 'BOTANIKA',
  stock,
});

const TICKET: HeldTicket = {
  id: 't1',
  heldAt: '2026-12-21T07:30:00.000Z',
  channel: 'SHOP',
  sellerId: null,
  sellerName: null,
  lines: [
    { articleId: 'savon', name: 'Savon noir', quantity: 3 },
    { articleId: 'gommage', name: 'Gommage café', quantity: 1 },
    { articleId: 'baume', name: 'Baume miel', quantity: 2 },
  ],
  promoCode: null,
  payment: 'CASH',
};

const PROMOTION: PosPromotionRDto = {
  id: 'promo',
  name: 'Noël',
  kind: 'PERCENT',
  value: 10,
  articleIds: ['savon'],
  channels: ['SHOP'],
};

describe('resumableLines', () => {
  it('réduit au stock, écarte les articles absents ou en rupture et les nomme tous', () => {
    const articles = [article('savon', 8500, 2), article('gommage', 12500, 5)];

    expect(resumableLines(TICKET, { articles, promotions: [] })).toEqual({
      lines: [
        { articleId: 'savon', quantity: 2 },
        { articleId: 'gommage', quantity: 1 },
      ],
      missing: ['Savon noir', 'Baume miel'],
    });
  });

  it('garde une quantité au kilo, dans la limite du stock (VTE-19)', () => {
    const sugar = { ...article('savon', 8000, 1.25), isDivisible: true };
    const held = { ...TICKET, lines: [{ articleId: 'savon', name: 'Beurre', quantity: 1.5 }] };

    expect(resumableLines(held, { articles: [sugar], promotions: [] }).lines).toEqual([
      { articleId: 'savon', quantity: 1.25 },
    ]);
  });

  it('ne nomme personne quand tout est disponible', () => {
    const articles = ['savon', 'gommage', 'baume'].map((id) => article(id, 1000, 10));

    expect(resumableLines(TICKET, { articles, promotions: [] }).missing).toEqual([]);
  });
});

describe('heldTotal', () => {
  it('recalcule au prix et avec la promotion du moment, sur les seules lignes disponibles', () => {
    const articles = [article('savon', 9000, 10), article('gommage', 12500, 5)];

    expect(heldTotal(TICKET, { articles, promotions: [] })).toBe(39500);
    expect(heldTotal(TICKET, { articles, promotions: [PROMOTION] })).toBe(36800);
  });
});

describe('unités offertes d’un ticket en attente (VTE-10)', () => {
  const articles = [article('savon', 8500, 2)];
  const gift: HeldTicket = {
    ...TICKET,
    lines: [{ articleId: 'savon', name: 'Savon noir', quantity: 3, offeredQuantity: 3 }],
  };

  it('les garde pour l’administrateur, sans dépasser la quantité reprise', () => {
    expect(resumableLines(gift, { articles, promotions: [] }, true).lines).toEqual([
      { articleId: 'savon', quantity: 2, offeredQuantity: 2 },
    ]);
    expect(heldTotal(gift, { articles, promotions: [] }, true)).toBe(0);
  });

  it('les rend payantes pour qui ne peut pas offrir', () => {
    expect(resumableLines(gift, { articles, promotions: [] }).lines).toEqual([
      { articleId: 'savon', quantity: 2 },
    ]);
    expect(heldTotal(gift, { articles, promotions: [] })).toBe(17000);
  });
});

describe('remise spéciale d’un ticket en attente (VTE-14)', () => {
  const articles = [article('savon', 8500, 10)];
  const held: HeldTicket = {
    ...TICKET,
    lines: [{ articleId: 'savon', name: 'Savon noir', quantity: 2 }],
    special: { kind: 'AMOUNT', value: 2000 },
  };

  it('compte pour l’administrateur, pas pour une vendeuse', () => {
    expect(heldTotal(held, { articles, promotions: [] }, true)).toBe(15000);
    expect(heldTotal(held, { articles, promotions: [] })).toBe(17000);
  });
});
