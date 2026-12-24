import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { formatAriary } from '../../../../shared/pipes/ariary-pipe';
import { PosCart } from '../../data-access/pos-cart';
import { PosArticleRDto } from '../../data-access/pos-models';
import { PosSpecial } from './pos-special';

const SAVON: PosArticleRDto = {
  id: 'savon',
  reference: 'ART-0031',
  barcode: '',
  name: 'Savon noir 100 g',
  price: 10000,
  range: 'BOTANIKA',
  stock: 10,
};

/** Remise spéciale du ticket (VTE-14) : le net obtenu se voit avant d'appliquer. */
describe('PosSpecial', () => {
  let fixture: ComponentFixture<PosSpecial>;
  let cart: PosCart;
  let element: HTMLElement;

  const settle = async (): Promise<void> => {
    fixture.detectChanges();
    await fixture.whenStable();
  };
  const click = async (selector: string): Promise<void> => {
    element.querySelector<HTMLElement>(selector)?.click();
    await settle();
  };
  const type = async (value: string): Promise<void> => {
    const field = element.querySelector<HTMLInputElement>('#pos-special-value')!;
    field.value = value;
    field.dispatchEvent(new Event('input'));
    await settle();
  };
  const submit = () => element.querySelector<HTMLButtonElement>('button[type=submit]')!;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [PosSpecial],
      providers: [PosCart, provideTestTranslations()],
    }).compileComponents();
    cart = TestBed.inject(PosCart);
    cart.start([SAVON], [], [{ articleId: 'savon', quantity: 2 }], 0);
    fixture = TestBed.createComponent(PosSpecial);
    element = fixture.nativeElement as HTMLElement;
    await settle();
    await click('.add');
  });

  it('montre le net d’un pourcentage, l’applique, puis le retire', async () => {
    await type('10');
    expect(element.querySelector('.result')?.textContent).toContain(formatAriary(18000));
    expect(cart.total()).toBe(20000);

    submit().click();
    await settle();
    expect(cart.total()).toBe(18000);
    expect(element.querySelector('.granted')?.textContent).toContain(formatAriary(2000));

    await click('.remove');
    expect(cart.total()).toBe(20000);
  });

  it('refuse une remise qui ne laisse rien à payer', async () => {
    await type('100');

    expect(element.querySelector('.result')?.textContent).toContain('inférieure au net');
    expect(submit().disabled).toBe(true);
    expect(cart.special()).toBeNull();
  });

  it('ne garde que les chiffres et n’applique rien sans montant', async () => {
    await type('abc');

    expect(element.querySelector<HTMLInputElement>('#pos-special-value')?.value).toBe('');
    expect(submit().disabled).toBe(true);
  });
});
