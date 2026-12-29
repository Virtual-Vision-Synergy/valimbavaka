import { ComponentFixture, TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ToastService } from '../../../../shared/components/toast/toast-service';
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
    return { subtotal: values[0], discount: values[1], total: formatAriary(cart.total()) };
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

  it("affiche sous-total et remise mis à jour dès l'ajout d'un article", async () => {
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
  });

  describe('quantité tapée (VTE-11)', () => {
    const typeQuantity = async (value: string): Promise<HTMLInputElement> => {
      const field = element.querySelector<HTMLInputElement>('input.qty')!;
      field.value = value;
      field.dispatchEvent(new Event('change'));
      await settle();
      return field;
    };

    beforeEach(async () => {
      cart.add(SAVON);
      await settle();
    });

    it('remplace la quantité de la ligne en une saisie', async () => {
      await typeQuantity('6');

      expect(cart.quantities().get(SAVON.id)).toBe(6);
      expect(totalsShown().total).toBe(formatAriary(51000));
    });

    it('se limite au stock et le dit', async () => {
      const show = vi.spyOn(TestBed.inject(ToastService), 'show');

      const field = await typeQuantity('25');

      expect(field.value).toBe('10');
      expect(cart.quantities().get(SAVON.id)).toBe(10);
      expect(show).toHaveBeenCalledWith(
        'pos.toast.quantityLimited',
        { name: SAVON.name, stock: '10' },
        'warning',
      );
    });

    it('à la pièce, « 1,5 » ne devient pas 15 : la quantité reste et l’écran dit pourquoi', async () => {
      const show = vi.spyOn(TestBed.inject(ToastService), 'show');

      const field = await typeQuantity('1,5');

      expect(field.value).toBe('1');
      expect(cart.quantities().get(SAVON.id)).toBe(1);
      expect(show).toHaveBeenCalledWith('pos.toast.wholeOnly', { name: SAVON.name }, 'warning');
    });

    it.each([
      ['1,5', 1.5, '1,5'],
      ['0.25', 0.25, '0,25'],
      ['12', 9.5, '9,5'],
    ])('au kilo, « %s » donne %d', async (value, kept, shown) => {
      cart.start([], [], [], 0);
      cart.add({ ...SAVON, stock: 9.5, isDivisible: true });
      await settle();

      const field = await typeQuantity(value);

      expect(field.value).toBe(shown);
      expect(cart.quantities().get(SAVON.id)).toBe(kept);
    });

    it('au kilo, « + » et le catalogue prennent ce qui reste sous 1 kg', async () => {
      const butter = { ...SAVON, stock: 0.75, isDivisible: true };
      cart.start([], [], [], 0);

      expect(cart.add(butter)).toBe(true);
      expect(cart.add(butter)).toBe(false);
      expect(cart.quantities().get(SAVON.id)).toBe(0.75);
    });

    it.each(['', '0', 'abc'])('garde la quantité quand la saisie est « %s »', async (value) => {
      const field = await typeQuantity(value);

      expect(field.value).toBe('1');
      expect(cart.quantities().get(SAVON.id)).toBe(1);
    });
  });

  it('retire une ligne en un geste, quelle que soit sa quantité', async () => {
    cart.add(SAVON);
    cart.add(SAVON);
    await settle();

    element.querySelector<HTMLButtonElement>('.line-remove')?.click();
    await settle();

    expect(cart.isEmpty()).toBe(true);
  });

  it('vide le ticket seulement après confirmation', async () => {
    cart.add(SAVON);
    await settle();

    element.querySelector<HTMLButtonElement>('.empty-cart')?.click();
    await settle();
    expect(cart.isEmpty()).toBe(false);

    element.querySelector<HTMLButtonElement>('vvs-confirm-dialog .btn-danger')?.click();
    await settle();
    expect(cart.isEmpty()).toBe(true);
    expect(element.querySelector('vvs-confirm-dialog')).toBeNull();
  });

  it('met en attente depuis l’en-tête, dès le premier article (VTE-15)', async () => {
    const hold = vi.fn();
    fixture.componentInstance.hold.subscribe(hold);
    const button = () => element.querySelector<HTMLButtonElement>('[aria-keyshortcuts="F8"]');
    expect(button()).toBeNull();

    cart.add(SAVON);
    await settle();
    button()?.click();

    expect(hold).toHaveBeenCalledTimes(1);
  });

  it('ne propose plus d’associer une cliente et annonce le numéro comme prévu', () => {
    expect(element.textContent).not.toContain('cliente');
    expect(text('.number')).toBe('n° prévu VTE-0042');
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

  it('ne propose la remise spéciale qu’à l’administrateur (VTE-14)', async () => {
    await signedInAs('SELLER');
    expect(element.querySelector('vvs-pos-special')).toBeNull();

    await signedInAs('ADMIN');
    expect(element.querySelector('vvs-pos-special')).not.toBeNull();
  });
});
