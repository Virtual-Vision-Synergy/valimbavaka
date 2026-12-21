import { TestBed } from '@angular/core/testing';
import { HeldTicket, HeldTicketStore } from './held-ticket-store';

const KEY = 'vvs-held-tickets';

const TICKET: Omit<HeldTicket, 'id'> = {
  heldAt: '2026-12-21T07:30:00.000Z',
  channel: 'SHOP',
  sellerId: 'seller-miora',
  sellerName: 'Miora Rakoto',
  lines: [{ articleId: 'art-0031', name: 'Savon noir 100 g', quantity: 2 }],
  promoCode: null,
  payment: 'CASH',
};

/** Tickets en attente gardés sur le poste (VTE-06). */
describe('HeldTicketStore', () => {
  const open = (): HeldTicketStore => {
    TestBed.resetTestingModule();
    return TestBed.inject(HeldTicketStore);
  };

  beforeEach(() => localStorage.clear());
  afterEach(() => {
    vi.restoreAllMocks();
    localStorage.clear();
  });

  it('retrouve les tickets après un rechargement de la page', () => {
    expect(open().hold(TICKET)).toBe(true);

    const reloaded = open();

    expect(reloaded.count()).toBe(1);
    expect(reloaded.tickets()[0]).toMatchObject(TICKET);
  });

  it('retire un seul ticket, y compris du stockage', () => {
    const store = open();
    store.hold(TICKET);
    store.hold({ ...TICKET, sellerName: 'Hanta' });

    store.remove(store.tickets()[0].id);

    expect(store.tickets().map((ticket) => ticket.sellerName)).toEqual(['Hanta']);
    expect(open().count()).toBe(1);
  });

  it.each([
    ['illisible', '{pas du json'],
    ['d’une ancienne version', JSON.stringify({ version: 0, tickets: [{ id: 't1' }] })],
    ['d’une autre forme', JSON.stringify(['t1'])],
  ])('ignore une donnée %s sans planter', (_case, raw) => {
    localStorage.setItem(KEY, raw);

    const store = open();

    expect(store.count()).toBe(0);
    expect(store.hold(TICKET)).toBe(true);
    expect(open().count()).toBe(1);
  });

  it('écarte un ticket abîmé et garde les autres', () => {
    const tickets = [{ ...TICKET, id: 't1' }, { ...TICKET, id: 't2', lines: [] }, null];
    localStorage.setItem(KEY, JSON.stringify({ version: 1, tickets }));

    expect(
      open()
        .tickets()
        .map((ticket) => ticket.id),
    ).toEqual(['t1']);
  });

  it('garde le ticket en mémoire et le dit quand le navigateur refuse l’écriture', () => {
    const store = open();
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new Error('quota');
    });

    expect(store.hold(TICKET)).toBe(false);
    expect(store.hold(TICKET)).toBe(false);

    expect(store.count()).toBe(2);
  });

  it('suit les tickets ajoutés dans un autre onglet et ne les écrase pas', () => {
    const store = open();
    const other = { version: 1, tickets: [{ ...TICKET, id: 'autre-onglet' }] };
    localStorage.setItem(KEY, JSON.stringify(other));
    window.dispatchEvent(new StorageEvent('storage', { key: KEY }));
    expect(store.count()).toBe(1);

    store.hold(TICKET);

    expect(store.count()).toBe(2);
    expect(store.tickets()[0].id).toBe('autre-onglet');
  });
});
