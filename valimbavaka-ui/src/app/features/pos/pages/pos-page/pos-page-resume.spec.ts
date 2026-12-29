import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Observable, Subject, of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { HeldTicket, HeldTicketStore } from '../../../../shared/data-access/held-ticket-store';
import { PosCart } from '../../data-access/pos-cart';
import { PosArticleRDto, PosContextRDto } from '../../data-access/pos-models';
import { PosService } from '../../data-access/pos-service';
import { PosPage } from './pos-page';

const article = (id: string, name: string, price: number, stock = 10): PosArticleRDto => ({
  id,
  reference: id,
  barcode: '',
  name,
  price,
  range: 'BOTANIKA',
  stock,
});

const SAVON = article('savon', 'Savon noir 100 g', 8500);
const GOMMAGE = article('gommage', 'Gommage café 200 g', 12500);

const CONTEXT: PosContextRDto = {
  location: 'Boutique',
  cashierName: 'Miora Rakoto',
  sellers: [
    { id: 'seller-miora', name: 'Miora Rakoto' },
    { id: 'seller-hanta', name: 'Hanta Rabe' },
  ],
  defaultSellerId: 'seller-miora',
  channelIds: { SHOP: 'channel-store', FACEBOOK: 'channel-facebook' },
  ticketNumber: 42,
  openedAt: '08:30',
  articles: [SAVON, GOMMAGE],
  promotions: [],
};

const TICKET: Omit<HeldTicket, 'id'> = {
  heldAt: '2026-12-21T07:30:00.000Z',
  channel: 'FACEBOOK',
  sellerId: 'seller-hanta',
  sellerName: 'Hanta Rabe',
  lines: [
    { articleId: 'savon', name: 'Savon noir 100 g', quantity: 2 },
    { articleId: 'gommage', name: 'Gommage café 200 g', quantity: 1 },
  ],
  promoCode: null,
  payment: 'MVOLA',
};

/** Liste des tickets en attente (VTE-06) : reprise sans perte et suppression confirmée. */
describe('PosPage - reprise d’un ticket en attente', () => {
  let fixture: ComponentFixture<PosPage>;
  let cart: PosCart;
  let store: HeldTicketStore;
  const context = vi.fn<() => Observable<PosContextRDto>>();
  const checkPromoCode = vi.fn();
  const show = vi.fn();
  const root = (): HTMLElement => fixture.nativeElement as HTMLElement;

  const settle = async (): Promise<void> => {
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const press = async (label: string): Promise<void> => {
    Array.from(root().querySelectorAll('button'))
      .filter((button) => button.textContent?.trim() === label)
      .at(-1)
      ?.click();
    await settle();
  };
  const openHeld = async (): Promise<void> => {
    root().querySelector<HTMLButtonElement>('button[aria-haspopup="dialog"]')?.click();
    await settle();
  };

  beforeEach(async () => {
    localStorage.clear();
    context.mockReset().mockReturnValue(of(CONTEXT));
    checkPromoCode.mockReset();
    show.mockReset();
    await TestBed.configureTestingModule({
      imports: [PosPage],
      providers: [
        provideRouter([]),
        provideTestTranslations(),
        { provide: PosService, useValue: { context, checkPromoCode, record: vi.fn() } },
        { provide: ToastService, useValue: { show, toasts: () => [] } },
      ],
    }).compileComponents();
    store = TestBed.inject(HeldTicketStore);
    fixture = TestBed.createComponent(PosPage);
    document.body.appendChild(root());
    await settle();
    cart = fixture.debugElement.injector.get(PosCart);
  });

  afterEach(() => {
    root().remove();
    localStorage.clear();
  });

  it('liste les tickets avec vendeuse, nombre d’articles et total recalculé', async () => {
    store.hold(TICKET);
    await openHeld();

    const row = root().querySelector('vvs-pos-held-dialog .ticket')?.textContent ?? '';
    expect(row).toContain('Hanta Rabe');
    expect(row).toContain('3 articles');
    expect(row).toMatch(/29\s500 Ar/);
    expect(root().querySelector('.held')?.textContent?.trim()).toBe('1');
  });

  it('reprend le ticket avec les prix du catalogue relu, son canal, sa vendeuse et son règlement', async () => {
    store.hold(TICKET);
    const newPrice = { ...SAVON, price: 9000 };
    context.mockReturnValue(of({ ...CONTEXT, articles: [newPrice, GOMMAGE] }));
    await openHeld();

    await press('Reprendre');

    expect(cart.total()).toBe(30500);
    expect(cart.channel()).toBe('FACEBOOK');
    expect(cart.seller()).toBe('seller-hanta');
    expect(cart.payment()).toBe('MVOLA');
    expect(store.count()).toBe(0);
    expect(root().querySelector('vvs-pos-held-dialog')).toBeNull();
    expect(document.activeElement).toBe(root().querySelector('button[aria-haspopup="dialog"]'));
  });

  it('reprend le paiement partagé tel qu’il était saisi (VTE-19)', async () => {
    store.hold({ ...TICKET, payment: 'CASH', split: { MVOLA: 10000 } });
    await openHeld();

    await press('Reprendre');

    expect(cart.split()).toEqual({ MVOLA: 10000 });
    expect(cart.payment()).toBe('CASH');
  });

  it('met d’abord le panier en cours en attente : aucune ligne n’est perdue', async () => {
    store.hold(TICKET);
    cart.add(GOMMAGE);
    await openHeld();

    await press('Reprendre');

    expect([...cart.quantities()]).toEqual([
      ['savon', 2],
      ['gommage', 1],
    ]);
    expect(store.tickets()).toHaveLength(1);
    expect(store.tickets()[0].lines).toEqual([
      { articleId: 'gommage', name: 'Gommage café 200 g', quantity: 1 },
    ]);
  });

  it('reprend les lignes possibles et nomme les articles manquants', async () => {
    store.hold(TICKET);
    context.mockReturnValue(of({ ...CONTEXT, articles: [SAVON] }));
    await openHeld();

    await press('Reprendre');

    expect([...cart.quantities()]).toEqual([['savon', 2]]);
    expect(show).toHaveBeenCalledWith(
      'pos.toast.resumedPartly',
      { names: 'Gommage café 200 g' },
      'warning',
    );
  });

  it('laisse le ticket en attente et le panier intact quand aucun article n’est disponible', async () => {
    store.hold(TICKET);
    cart.add(SAVON);
    context.mockReturnValue(of({ ...CONTEXT, articles: [] }));
    await openHeld();

    await press('Reprendre');

    expect(store.count()).toBe(1);
    expect(cart.isEmpty()).toBe(false);
    expect(show).toHaveBeenCalledWith('pos.toast.resumeImpossible', expect.anything(), 'warning');
  });

  it('reprend avec le catalogue affiché quand le réseau est coupé', async () => {
    store.hold(TICKET);
    context.mockReturnValue(throwError(() => new Error('réseau')));
    await openHeld();

    await press('Reprendre');

    expect(cart.total()).toBe(29500);
  });

  it('fait revérifier le code promo par le serveur', async () => {
    checkPromoCode.mockReturnValue(new Subject());
    store.hold({ ...TICKET, promoCode: 'NOEL10' });
    await openHeld();

    await press('Reprendre');

    expect(checkPromoCode).toHaveBeenCalledWith('NOEL10', 'channel-facebook');
  });

  it('supprime seulement après confirmation', async () => {
    store.hold(TICKET);
    await openHeld();

    await press('Supprimer');
    expect(store.count()).toBe(1);
    await press('Annuler');
    expect(store.count()).toBe(1);

    await press('Supprimer');
    root().querySelector<HTMLButtonElement>('vvs-confirm-dialog .btn-danger')?.click();
    await settle();

    expect(store.count()).toBe(0);
    expect(root().textContent).toContain('Aucun ticket en attente');
  });

  it('F8 dans la liste ouverte ne met rien en attente', async () => {
    cart.add(SAVON);
    await openHeld();

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'F8', cancelable: true }));
    await settle();

    expect(store.count()).toBe(0);
  });
});
