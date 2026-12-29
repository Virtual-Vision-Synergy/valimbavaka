import { ComponentFixture, TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { provideRouter } from '@angular/router';
import { Observable, of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { SubmitResult } from '../../../../core/offline/outbox-models';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { formatAriary } from '../../../../shared/pipes/ariary-pipe';
import { InvoiceService } from '../../../sales/data-access/invoice-service';
import { PosCatalog } from '../../components/pos-catalog/pos-catalog';
import { PosCart } from '../../data-access/pos-cart';
import { PosArticleRDto, PosContextRDto, SaleRDto } from '../../data-access/pos-models';
import { PosService } from '../../data-access/pos-service';
import { PosPage } from './pos-page';

const SAVON: PosArticleRDto = {
  id: 'art-0031',
  reference: 'ART-0031',
  barcode: '',
  name: 'Savon noir 100 g',
  price: 8500,
  range: 'BOTANIKA',
  stock: 10,
};

const SUMMARY: unknown = expect.anything();
const paidIn = (paymentMethod: string): unknown => expect.objectContaining({ paymentMethod });
const CONTEXT: PosContextRDto = {
  location: 'Boutique',
  cashierName: 'Miora Rakoto',
  sellers: [{ id: 'seller-miora', name: 'Miora Rakoto' }],
  defaultSellerId: 'seller-miora',
  channelIds: { SHOP: 'channel-store' },
  ticketNumber: 42,
  openedAt: '08:30',
  articles: [SAVON],
  promotions: [],
};

const sale = (total: number): SaleRDto => ({
  id: 'sale-42',
  number: 'VTE-0042',
  businessDayId: 'day-1',
  businessDate: '2026-11-08',
  salesChannelId: 'channel-store',
  stockLocationId: 'location-store',
  sellerId: 'seller-miora',
  paymentMethod: 'MVOLA',
  payments: [{ paymentMethod: 'MVOLA', amount: total }],
  status: 'VALIDATED',
  subtotal: total,
  discountAmount: 0,
  promotionId: null,
  total,
  lines: [
    { articleId: SAVON.id, quantity: 1, offeredQuantity: 0, unitPrice: total, lineTotal: total },
  ],
  createdAt: '2026-11-08T08:35:00Z',
  createdBy: 'seller-miora',
});

/** Encaissement (VTE-02) : le net du serveur fait foi, un écart avec le net affiché est signalé. */
describe('PosPage', () => {
  let fixture: ComponentFixture<PosPage>;
  let cart: PosCart;
  const record = vi.fn<() => Observable<SubmitResult<SaleRDto>>>();
  const show = vi.fn();

  const root = (): HTMLElement => fixture.nativeElement as HTMLElement;
  const settle = async (): Promise<void> => {
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  };
  const click = async (selector: string): Promise<void> => {
    root().querySelector<HTMLButtonElement>(selector)?.click();
    await settle();
  };
  const checkoutOneSoap = async (): Promise<void> => {
    cart.add(SAVON);
    cart.payment.set('MVOLA');
    await settle();
    await click('button.pay');
    await click('vvs-pos-check .confirm');
  };

  beforeEach(async () => {
    localStorage.clear();
    vi.resetAllMocks();
    await TestBed.configureTestingModule({
      imports: [PosPage],
      providers: [
        provideRouter([]),
        provideTestTranslations(),
        { provide: PosService, useValue: { context: () => of(CONTEXT), record } },
        {
          provide: InvoiceService,
          useValue: { getBySale: () => throwError(() => new Error('reçu')) },
        },
        { provide: ToastService, useValue: { show, toasts: () => [] } },
      ],
    }).compileComponents();
    fixture = TestBed.createComponent(PosPage);
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    cart = fixture.debugElement.injector.get(PosCart);
  });

  it('avertit quand le net encaissé par le serveur diffère du net affiché', async () => {
    record.mockReturnValue(of({ queued: false, body: sale(9000) }));

    await checkoutOneSoap();

    expect(record).toHaveBeenCalledTimes(1);
    const warning = root().querySelector('vvs-pos-done .warning')?.textContent;
    expect(warning).toContain(formatAriary(9000));
    expect(warning).toContain(formatAriary(8500));
  });

  it("montre la vente terminée et vide le ticket quand le serveur confirme l'encaissement", async () => {
    record.mockReturnValue(of({ queued: false, body: sale(8500) }));

    await checkoutOneSoap();

    expect(root().querySelector('vvs-pos-done .last-sale')?.textContent).toContain('VTE-0042');
    expect(root().querySelector('vvs-pos-done .warning')).toBeNull();
    expect(cart.isEmpty()).toBe(true);
    expect(cart.total()).toBe(0);
  });

  it('« Nouvelle vente » revient aux articles, au stock diminué, le reçu précédent encore là', async () => {
    record.mockReturnValue(of({ queued: false, body: sale(8500) }));
    await checkoutOneSoap();

    await click('vvs-pos-done button.next');

    const catalog = fixture.debugElement.query(By.directive(PosCatalog))
      .componentInstance as PosCatalog;
    expect(catalog.articles()[0].stock).toBe(9);
    expect(root().querySelector('.last-sale')?.textContent).toContain('VTE-0042');
    expect(root().textContent).toContain('n° prévu VTE-0043');

    cart.add(SAVON);
    await settle();
    expect(root().querySelector('.last-sale')).toBeNull();
  });

  it("ne propose aucun reçu pour une vente mise en file hors connexion : elle n'a pas de facture", async () => {
    record.mockReturnValue(of({ queued: true }));

    await checkoutOneSoap();

    expect(root().querySelector('vvs-pos-done')?.textContent).toContain(
      'Vente gardée sur ce poste',
    );
    expect(root().querySelector('.last-sale')).toBeNull();
  });

  it('un refus du serveur reste affiché avec le ticket intact, et un second essai aboutit (VTE-11)', async () => {
    record.mockReturnValueOnce(throwError(() => new Error('refus')));
    await checkoutOneSoap();

    expect(root().querySelector('vvs-pos-check')).toBeNull();
    expect(root().querySelector('vvs-pos-payment [role="alert"]')).not.toBeNull();
    expect(cart.quantities().get(SAVON.id)).toBe(1);

    record.mockReturnValue(of({ queued: false, body: sale(8500) }));
    await click('button.pay');
    await click('vvs-pos-check .confirm');
    expect(root().querySelector('vvs-pos-done')).not.toBeNull();
  });

  it('articles, ticket et paiement sont sur le même écran (VTE-15)', () => {
    expect(root().querySelector('vvs-pos-catalog')).not.toBeNull();
    expect(root().querySelector('vvs-pos-ticket')).not.toBeNull();
    expect(root().querySelector('vvs-pos-payment')).not.toBeNull();
    expect(root().querySelector('vvs-pos-check')).toBeNull();
  });

  it('« Encaisser » demande de vérifier ; « Corriger » ferme sans rien enregistrer (VTE-15)', async () => {
    cart.add(SAVON);
    cart.payment.set('CARD');
    await settle();

    await click('button.pay');
    expect(root().querySelector('vvs-pos-check .lines')?.textContent).toContain(SAVON.name);
    expect(record).not.toHaveBeenCalled();

    await click('vvs-pos-check .correct');
    expect(root().querySelector('vvs-pos-check')).toBeNull();
    expect(record).not.toHaveBeenCalled();
    expect(cart.quantities().get(SAVON.id)).toBe(1);
    expect(cart.payment()).toBe('CARD');
    expect(document.activeElement).toBe(root().querySelector('button.pay'));
  });

  it('sans montant reçu, « Encaisser » amène au champ à remplir (VTE-15)', async () => {
    cart.add(SAVON);
    await settle();

    await click('button.pay');

    expect(root().querySelector('vvs-pos-check')).toBeNull();
    expect(document.activeElement).toBe(root().querySelector('#pos-received'));
  });

  it('sans vendeuse, « Encaisser » amène à son choix (VTE-15)', async () => {
    cart.add(SAVON);
    cart.payment.set('MVOLA');
    cart.seller.set(null);
    await settle();

    await click('button.pay');

    expect(root().querySelector('vvs-pos-check')).toBeNull();
    expect(show).toHaveBeenCalledWith('pos.toast.sellerRequired', {}, 'warning');
    expect(document.activeElement).toBe(root().querySelector('#pos-seller'));
  });

  it.each(['MVOLA', 'ORANGE_MONEY', 'CARD'] as const)(
    'enregistre la vente avec le mode de règlement choisi (%s)',
    async (method) => {
      record.mockReturnValue(of({ queued: false, body: sale(8500) }));
      cart.add(SAVON);
      cart.payment.set(method);
      await settle();

      await click('button.pay');
      await click('vvs-pos-check .confirm');

      expect(record).toHaveBeenCalledWith(paidIn(method), SUMMARY);
    },
  );

  it('enregistre la vente en espèces par défaut quand le reçu couvre le net', async () => {
    record.mockReturnValue(of({ queued: false, body: sale(8500) }));
    cart.add(SAVON);
    cart.received.set(10000);
    await settle();

    await click('button.pay');
    await click('vvs-pos-check .confirm');

    expect(record).toHaveBeenCalledWith(paidIn('CASH'), SUMMARY);
  });

  describe('raccourcis clavier (VTE-03)', () => {
    const press = async (key: string, init: KeyboardEventInit = {}): Promise<KeyboardEvent> => {
      const event = new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true, ...init });
      document.dispatchEvent(event);
      await settle();
      return event;
    };

    it('F2 donne le focus au champ de recherche', async () => {
      const event = await press('F2');

      expect(event.defaultPrevented).toBe(true);
      expect(document.activeElement).toBe(root().querySelector('input'));
    });

    it('Entrée dans la recherche vide n’ajoute aucun article, même sans code-barres', async () => {
      const search = root().querySelector('input') as HTMLInputElement;
      const enter = () => new KeyboardEvent('keydown', { key: 'Enter', bubbles: true });

      search.dispatchEvent(enter());
      expect(cart.isEmpty()).toBe(true);

      search.value = 'savon';
      search.dispatchEvent(new Event('input'));
      fixture.detectChanges();
      await fixture.whenStable();
      search.dispatchEvent(enter());
      expect(cart.total()).toBe(8500);
    });

    it('+ ajoute une unité du dernier article et − la retire', async () => {
      cart.add(SAVON);

      await press('+');
      expect(cart.total()).toBe(17000);

      await press('-');
      await press('-');
      expect(cart.isEmpty()).toBe(true);
    });

    it('+ sur un ticket vide ouvre la recherche pour ajouter un article', async () => {
      await press('+');

      expect(cart.isEmpty()).toBe(true);
      expect(document.activeElement).toBe(root().querySelector('input'));
    });

    it('F12 ouvre la vérification, enregistre, puis ouvre la vente suivante', async () => {
      record.mockReturnValue(of({ queued: false, body: sale(8500) }));
      cart.add(SAVON);
      cart.payment.set('MVOLA');

      await press('F12');
      expect(root().querySelector('vvs-pos-check')).not.toBeNull();
      expect(record).not.toHaveBeenCalled();

      await press('F12');
      expect(record).toHaveBeenCalledTimes(1);
      expect(root().querySelector('vvs-pos-done')).not.toBeNull();

      await press('F12');
      expect(root().querySelector('vvs-pos-check')).toBeNull();
      expect(record).toHaveBeenCalledTimes(1);
    });

    it('F12 maintenu enfoncé ouvre la vérification sans enregistrer', async () => {
      cart.add(SAVON);
      cart.payment.set('MVOLA');

      await press('F12');
      await press('F12', { repeat: true });

      expect(root().querySelector('vvs-pos-check')).not.toBeNull();
      expect(record).not.toHaveBeenCalled();
    });

    it('F12 sur un ticket vide n’ouvre rien et prévient', async () => {
      await press('F12');

      expect(root().querySelector('vvs-pos-check')).toBeNull();
      expect(show).toHaveBeenCalledWith('pos.toast.ticketEmpty', {}, 'warning');
    });

    it('Échap ferme la vérification, et reste au navigateur ailleurs', async () => {
      expect((await press('Escape')).defaultPrevented).toBe(false);
      cart.add(SAVON);
      cart.payment.set('MVOLA');
      await press('F12');

      expect((await press('Escape')).defaultPrevented).toBe(true);

      expect(root().querySelector('vvs-pos-check')).toBeNull();
      expect(cart.isEmpty()).toBe(false);
    });

    it('+, − et F8 ne changent pas le ticket pendant la vérification', async () => {
      cart.add(SAVON);
      cart.payment.set('MVOLA');
      await press('F12');

      await press('+');
      await press('-');
      await press('-');
      await press('F8');

      expect(cart.quantities().get(SAVON.id)).toBe(1);
      expect(root().querySelector('vvs-pos-check')).not.toBeNull();
    });

    it('Ctrl − reste le zoom du navigateur : le ticket ne change pas', async () => {
      cart.add(SAVON);

      const event = await press('-', { ctrlKey: true });

      expect(event.defaultPrevented).toBe(false);
      expect(cart.total()).toBe(8500);
    });
  });
});
