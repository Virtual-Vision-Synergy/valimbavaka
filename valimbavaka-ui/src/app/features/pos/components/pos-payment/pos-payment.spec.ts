import { ComponentFixture, TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { formatAriary } from '../../../../shared/pipes/ariary-pipe';
import { PosCart } from '../../data-access/pos-cart';
import { PosArticleRDto } from '../../data-access/pos-models';
import { PosPayment } from './pos-payment';

const SAVON: PosArticleRDto = {
  id: 'art-0031',
  reference: 'ART-0031',
  barcode: '',
  name: 'Savon noir 100 g',
  price: 8500,
  range: 'BOTANIKA',
  stock: 10,
};

/** Paiement (VTE-05, VTE-15), à côté du ticket : mode, espèces reçues, monnaie, puis demande de vérification. */
describe('PosPayment', () => {
  let fixture: ComponentFixture<PosPayment>;
  let cart: PosCart;
  let element: HTMLElement;
  const checkout = vi.fn();

  const text = (selector: string): string =>
    element
      .querySelector(selector)
      ?.textContent?.replace(/[\t\n ]+/g, ' ')
      .trim() ?? '';
  const settle = async (): Promise<void> => {
    fixture.detectChanges();
    await fixture.whenStable();
  };
  const pay = () => element.querySelector<HTMLButtonElement>('button.pay');
  const radios = (): HTMLInputElement[] =>
    Array.from(element.querySelectorAll<HTMLInputElement>('input[name="pos-payment"]'));
  const choose = async (method: string): Promise<void> => {
    radios()
      .find((radio) => radio.value === method)
      ?.click();
    await settle();
  };

  beforeEach(async () => {
    checkout.mockReset();
    await TestBed.configureTestingModule({
      imports: [PosPayment],
      providers: [PosCart, provideTestTranslations()],
    }).compileComponents();
    cart = TestBed.inject(PosCart);
    cart.start([SAVON], [], [], 0);
    cart.add(SAVON);
    cart.seller.set('seller-miora');
    fixture = TestBed.createComponent(PosPayment);
    fixture.componentInstance.checkout.subscribe(checkout);
    element = fixture.nativeElement as HTMLElement;
    document.body.appendChild(element);
    await settle();
  });

  afterEach(() => element.remove());

  it('ne prend pas le curseur : la vente commence par la recherche d’un article', () => {
    expect(document.activeElement).not.toBe(element.querySelector('#pos-received'));
  });

  it('un ticket vide garde le formulaire en place, sans consigne ni encaissement', async () => {
    cart.clear();
    await settle();

    expect(element.querySelector('#pos-received')).not.toBeNull();
    expect(element.querySelector('#pos-blocked')).toBeNull();
    expect(element.querySelector('.nothing')).toBeNull();
    expect(pay()?.disabled).toBe(true);
  });

  it('demande la vendeuse avant le montant reçu', async () => {
    cart.seller.set(null);
    await settle();

    expect(text('#pos-blocked')).toContain('Choisissez la vendeuse');
  });

  it('rappelle dans la barre du bas les articles et le net (SYS-18)', async () => {
    cart.add(SAVON);
    await settle();

    expect(text('.see')).toBe('Voir le ticket (2 articles)');
    expect(text('.net strong')).toBe(formatAriary(17000));
  });

  it('affiche la monnaie à rendre ou ce qui manque selon le montant reçu', async () => {
    expect(text('output.change')).toBe('—');

    cart.received.set(10000);
    await settle();
    expect(text('output.change')).toBe(formatAriary(1500));

    cart.received.set(5000);
    await settle();
    expect(text('output.change')).toBe(`Manque ${formatAriary(3500)}`);
    expect(element.querySelector('output.change')?.classList).toContain('missing');
  });

  it('dit ce qui manque pour encaisser, puis « Montant exact » suffit', async () => {
    expect(text('#pos-blocked')).toContain('Saisissez le montant reçu');
    expect(pay()?.getAttribute('aria-describedby')).toBe('pos-blocked');

    cart.received.set(5000);
    await settle();
    expect(text('#pos-blocked')).toContain(`il manque ${formatAriary(3500)}`);

    element.querySelector<HTMLButtonElement>('button.exact')?.click();
    await settle();
    expect(cart.received()).toBe(8500);
    expect(element.querySelector('#pos-blocked')).toBeNull();
    expect(pay()?.getAttribute('aria-describedby')).toBeNull();
  });

  it('propose les billets probables et remplit le montant reçu en un geste', async () => {
    const notes = () => Array.from(element.querySelectorAll<HTMLButtonElement>('button.note'));
    expect(notes().map((note) => note.textContent?.trim())).toEqual(
      [10000, 20000, 50000].map((amount) => formatAriary(amount)),
    );

    notes()[0].click();
    await settle();

    expect(cart.received()).toBe(10000);
  });

  it('Entrée dans le montant reçu vaut « Encaisser »', () => {
    element
      .querySelector('form.cash')
      ?.dispatchEvent(new Event('submit', { cancelable: true, bubbles: true }));

    expect(checkout).toHaveBeenCalledTimes(1);
  });

  it("propose espèces, MVola, Orange Money et carte, espèces étant choisi à l'ouverture", () => {
    expect(radios().map((radio) => radio.value)).toEqual(['CASH', 'MVOLA', 'ORANGE_MONEY', 'CARD']);
    expect(text('.payment.selected')).toBe('Espèces');
  });

  it('hors espèces, ne demande pas de montant reçu', async () => {
    await choose('MVOLA');

    expect(cart.payment()).toBe('MVOLA');
    expect(element.querySelector('#pos-received')).toBeNull();
    expect(pay()?.disabled).toBe(false);
  });

  it('partage le paiement : la part MVola est saisie, le reste en espèces est affiché', async () => {
    element.querySelector<HTMLButtonElement>('vvs-pos-split button')?.click();
    await settle();
    const part = element.querySelector<HTMLInputElement>('#pos-part-MVOLA')!;

    part.value = '3 000';
    part.dispatchEvent(new Event('input'));
    await settle();
    expect(text('.rest strong')).toBe(formatAriary(5500));

    element.querySelector<HTMLButtonElement>('button.exact')?.click();
    await settle();
    expect(cart.received()).toBe(5500);

    part.value = '9000';
    part.dispatchEvent(new Event('input'));
    await settle();
    expect(text('#pos-blocked')).toContain('dépassent le net à payer');
  });

  it('un ticket entièrement offert s’encaisse sans rien demander', async () => {
    cart.offer(SAVON.id, 1);
    await settle();

    expect(element.querySelector('#pos-received')).toBeNull();
    expect(text('.nothing')).toContain('rien à payer');
    expect(pay()?.disabled).toBe(false);
  });

  it('garde le refus du serveur à l’écran', async () => {
    fixture.componentRef.setInput('failure', 'Stock insuffisant pour ART-0031.');
    await settle();

    expect(text('[role="alert"]')).toContain('Stock insuffisant pour ART-0031.');
    expect(cart.isEmpty()).toBe(false);
  });

  it('dit quel article manque quand le stock a baissé pendant la vente', async () => {
    cart.setQuantity(SAVON.id, 6);
    cart.refresh([{ ...SAVON, stock: 3 }]);
    fixture.componentRef.setInput('failure', 'Stock insuffisant.');
    await settle();

    expect(text('.shortage')).toBe('Savon noir 100 g : 3 en stock, 6 sur le ticket.');
    expect(cart.quantities().get(SAVON.id)).toBe(6);
  });

  it('ne change plus rien pendant l’envoi', async () => {
    cart.received.set(10000);
    cart.locked.set(true);
    await settle();

    expect(pay()?.disabled).toBe(true);
    expect(element.querySelector<HTMLFieldSetElement>('fieldset')?.disabled).toBe(true);
  });
});
