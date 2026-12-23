import { ComponentFixture, TestBed } from '@angular/core/testing';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { formatAriary } from '../../../../shared/pipes/ariary-pipe';
import { PosCart } from '../../data-access/pos-cart';
import { PosArticleRDto } from '../../data-access/pos-models';
import { PosTicket } from './pos-ticket';

const SAVON: PosArticleRDto = {
  id: 'art-0031',
  reference: 'ART-0031',
  barcode: '',
  name: 'Savon noir 100 g',
  price: 8500,
  range: 'BOTANIKA',
  stock: 10,
};

/** Ticket du poste de caisse (VTE-02) : les montants affichés suivent le panier sans action de la vendeuse. */
describe('PosTicket', () => {
  let fixture: ComponentFixture<PosTicket>;
  let cart: PosCart;
  let element: HTMLElement;

  const text = (selector: string): string =>
    element
      .querySelector(selector)
      ?.textContent?.replace(/[\t\n ]+/g, ' ')
      .trim() ?? '';

  const totalsShown = () => {
    const values = Array.from(element.querySelectorAll('.totals dd.num')).map((dd) =>
      dd.textContent?.trim(),
    );
    return { subtotal: values[0], discount: values[1], total: text('.net strong') };
  };

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PosTicket],
      providers: [PosCart, provideTestTranslations()],
    }).compileComponents();
    cart = TestBed.inject(PosCart);
    cart.start([SAVON], [], [], 0);
    await create();
  });

  const create = async (): Promise<void> => {
    fixture = TestBed.createComponent(PosTicket);
    fixture.componentRef.setInput('ticketNumber', 42);
    fixture.componentRef.setInput('cashierName', 'Miora Rakoto');
    fixture.componentRef.setInput('openedAt', '08:30');
    element = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
    await fixture.whenStable();
  };

  it("affiche sous-total, remise et net à payer mis à jour dès l'ajout d'un article", async () => {
    expect(totalsShown()).toEqual({
      subtotal: formatAriary(0),
      discount: formatAriary(0),
      total: formatAriary(0),
    });

    cart.add(SAVON);
    cart.add(SAVON);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(totalsShown()).toEqual({
      subtotal: formatAriary(17000),
      discount: formatAriary(0),
      total: formatAriary(17000),
    });
    expect(text('.line-total')).toBe(formatAriary(17000));
    expect(text('button.pay')).toContain(`Encaisser ${formatAriary(17000)}`);
  });

  it("garde le paiement, le total et « Encaisser » hors de la zone d'articles qui défile", () => {
    cart.add(SAVON);
    fixture.detectChanges();

    expect(element.querySelector('.body .lines')).not.toBeNull();
    expect(element.querySelector('.body .payments, .body .net, .body .pay')).toBeNull();
    expect(element.querySelector('.foot .net')).not.toBeNull();
    expect(element.querySelector('.foot button.pay')).not.toBeNull();
  });

  it('affiche le rendu ou le manque selon le montant reçu', async () => {
    cart.add(SAVON);
    cart.received.set(10000);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(text('output.change')).toBe(formatAriary(1500));

    cart.received.set(5000);
    fixture.detectChanges();
    await fixture.whenStable();

    expect(text('output.change')).toBe(`Manque ${formatAriary(3500)}`);
    expect(element.querySelector('output.change')?.classList).toContain('missing');
  });

  it('dit pourquoi « Encaisser » est bloqué, puis « Montant exact » débloque en un geste', async () => {
    const settle = async (): Promise<void> => {
      fixture.detectChanges();
      await fixture.whenStable();
    };
    cart.add(SAVON);
    await settle();
    expect(text('#pos-blocked')).toContain('Choisissez la vendeuse');

    cart.seller.set('seller-miora');
    await settle();
    expect(text('#pos-blocked')).toContain('Saisissez le montant reçu');
    expect(element.querySelector('button.pay')?.getAttribute('aria-describedby')).toBe(
      'pos-blocked',
    );

    cart.received.set(5000);
    await settle();
    expect(text('#pos-blocked')).toContain(`il manque ${formatAriary(3500)}`);

    element.querySelector<HTMLButtonElement>('button.exact')?.click();
    await settle();
    expect(cart.received()).toBe(8500);
    expect(element.querySelector('#pos-blocked')).toBeNull();
    expect(element.querySelector<HTMLButtonElement>('button.pay')?.disabled).toBe(false);
  });

  it('ne propose plus d’associer une cliente et annonce le numéro comme prévu', () => {
    expect(element.textContent).not.toContain('cliente');
    expect(text('.number')).toBe('n° prévu VTE-0042');
  });

  describe('mode de règlement (VTE-05)', () => {
    const radios = (): HTMLInputElement[] =>
      Array.from(element.querySelectorAll<HTMLInputElement>('input[name="pos-payment"]'));

    const choose = async (method: string): Promise<void> => {
      radios()
        .find((radio) => radio.value === method)
        ?.click();
      fixture.detectChanges();
      await fixture.whenStable();
    };

    it("propose espèces, MVola, Orange Money et carte, espèces étant choisi à l'ouverture", () => {
      expect(radios().map((radio) => radio.value)).toEqual([
        'CASH',
        'MVOLA',
        'ORANGE_MONEY',
        'CARD',
      ]);
      expect(
        radios()
          .filter((radio) => radio.checked)
          .map((radio) => radio.value),
      ).toEqual(['CASH']);
      expect(text('.payment.selected')).toBe('Espèces');
    });

    it('enregistre le mode choisi dans le ticket, un seul mode à la fois', async () => {
      await choose('CARD');

      expect(cart.payment()).toBe('CARD');
      expect(
        radios()
          .filter((radio) => radio.checked)
          .map((radio) => radio.value),
      ).toEqual(['CARD']);
      expect(text('.payment.selected')).toBe('Carte');
    });

    it('masque la saisie du reçu hors espèces et encaisse sans montant reçu', async () => {
      cart.add(SAVON);
      cart.seller.set('seller-miora');
      fixture.detectChanges();
      await fixture.whenStable();
      expect(element.querySelector('#pos-received')).not.toBeNull();
      expect(element.querySelector<HTMLButtonElement>('button.pay')?.disabled).toBe(true);

      await choose('MVOLA');

      expect(element.querySelector('#pos-received')).toBeNull();
      expect(element.querySelector<HTMLButtonElement>('button.pay')?.disabled).toBe(false);
    });

    const settle = async (): Promise<void> => {
      fixture.detectChanges();
      await fixture.whenStable();
    };

    it('partage le paiement : la vendeuse saisit la part MVola, le reste en espèces est affiché', async () => {
      cart.add(SAVON);
      cart.seller.set('seller-miora');
      await settle();
      element.querySelector<HTMLButtonElement>('vvs-pos-split button')?.click();
      await settle();

      const part = element.querySelector<HTMLInputElement>('#pos-part-MVOLA');
      part!.value = '3 000';
      part!.dispatchEvent(new Event('input'));
      await settle();

      expect(text('.rest')).toContain('Reste en Espèces');
      expect(text('.rest strong')).toBe(formatAriary(5500));
      expect(text('button.exact')).toContain(formatAriary(5500));

      part!.value = '9000';
      part!.dispatchEvent(new Event('input'));
      await settle();
      expect(text('#pos-blocked')).toContain('dépassent le net à payer');
    });

    it('ne propose pas « à la livraison », réservé au livreur', () => {
      expect(radios().map((radio) => radio.value)).not.toContain('ON_DELIVERY');
    });
  });

  const settle = async (): Promise<void> => {
    fixture.detectChanges();
    await fixture.whenStable();
  };
  const signedInAs = async (role: 'ADMIN' | 'SELLER'): Promise<void> => {
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    await create();
    cart.add(SAVON);
    cart.add(SAVON);
    await settle();
  };

  it('l’administrateur offre une unité, la voit déduite, puis se ravise (VTE-10)', async () => {
    await signedInAs('ADMIN');

    element.querySelector<HTMLButtonElement>('.gift-add')?.click();
    await settle();

    expect(text('.line-gift .line-discount')).toContain('1 offert');
    expect(totalsShown()).toEqual({
      subtotal: formatAriary(17000),
      discount: `−${formatAriary(8500)}`,
      total: formatAriary(8500),
    });

    element.querySelector<HTMLButtonElement>('.gift-remove')?.click();
    await settle();

    expect(totalsShown().total).toBe(formatAriary(17000));
    expect(element.querySelector('.gift-remove')).toBeNull();
  });

  it('ne propose plus d’offrir quand toute la ligne l’est déjà', async () => {
    await signedInAs('ADMIN');
    cart.offer(SAVON.id, 2);
    await settle();

    expect(element.querySelector('.gift-add')).toBeNull();
    expect(totalsShown().total).toBe(formatAriary(0));
  });

  it('ne propose pas d’offrir à une vendeuse', async () => {
    await signedInAs('SELLER');

    expect(element.querySelector('.line-gift')).toBeNull();
  });
});
