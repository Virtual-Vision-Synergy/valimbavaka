import { ComponentFixture, TestBed } from '@angular/core/testing';
import { vi } from 'vitest';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { formatAriary } from '../../../../shared/pipes/ariary-pipe';
import { PosCart } from '../../data-access/pos-cart';
import { PosArticleRDto } from '../../data-access/pos-models';
import { PosCheck } from './pos-check';

const SAVON: PosArticleRDto = {
  id: 'art-0031',
  reference: 'ART-0031',
  barcode: '',
  name: 'Savon noir 100 g',
  price: 8500,
  range: 'BOTANIKA',
  stock: 10,
};

/** Fenêtre de vérification (VTE-15) : ce qui sera enregistré, à relire avant de confirmer. */
describe('PosCheck', () => {
  let fixture: ComponentFixture<PosCheck>;
  let cart: PosCart;
  let element: HTMLElement;
  const confirmed = vi.fn();
  const dismissed = vi.fn();

  const rows = (): string[] =>
    Array.from(element.querySelectorAll('.paid > div')).map((row) =>
      Array.from(row.children)
        .map((cell) => cell.textContent?.trim())
        .join(' : '),
    );
  const press = (key: string, init: KeyboardEventInit = {}): KeyboardEvent => {
    const event = new KeyboardEvent('keydown', { key, bubbles: true, cancelable: true, ...init });
    element.querySelector('dialog')?.dispatchEvent(event);
    return event;
  };

  beforeEach(async () => {
    confirmed.mockReset();
    dismissed.mockReset();
    await TestBed.configureTestingModule({
      imports: [PosCheck],
      providers: [PosCart, provideTestTranslations()],
    }).compileComponents();
    cart = TestBed.inject(PosCart);
    cart.start([SAVON], [], [], 0);
    cart.add(SAVON);
    cart.seller.set('seller-miora');
    cart.received.set(10000);
    fixture = TestBed.createComponent(PosCheck);
    fixture.componentRef.setInput('sellers', [{ id: 'seller-miora', name: 'Miora Rakoto' }]);
    fixture.componentInstance.confirmed.subscribe(confirmed);
    fixture.componentInstance.dismissed.subscribe(dismissed);
    element = fixture.nativeElement as HTMLElement;
    document.body.appendChild(element);
    await fixture.whenStable();
  });

  afterEach(() => element.remove());

  it('montre les articles, la vendeuse, le montant reçu et la monnaie à rendre', () => {
    expect(element.querySelector('.lines')?.textContent).toContain('Savon noir 100 g');
    expect(element.querySelector('.meta')?.textContent).toContain('Miora Rakoto');
    expect(rows()).toEqual([
      `Espèces : ${formatAriary(8500)}`,
      `Montant reçu : ${formatAriary(10000)}`,
      `À rendre : ${formatAriary(1500)}`,
    ]);
    expect(element.querySelector('.hint')).toBeNull();
  });

  it('en paiement partagé, montre chaque part et demande si l’argent MVola est arrivé', async () => {
    cart.setPart('MVOLA', 3000);
    cart.received.set(5500);
    await fixture.whenStable();

    expect(rows().slice(0, 2)).toEqual([
      `Espèces : ${formatAriary(5500)}`,
      `MVola : ${formatAriary(3000)}`,
    ]);
    expect(element.querySelectorAll('.hint')).toHaveLength(1);
    expect(element.querySelector('.hint')?.textContent).toContain('MVola');
  });

  it('F12 confirme une fois ; une touche encore enfoncée n’enregistre rien', () => {
    press('F12', { repeat: true });
    expect(press('Enter', { repeat: true }).defaultPrevented).toBe(true);
    expect(confirmed).not.toHaveBeenCalled();

    press('F12');
    expect(confirmed).toHaveBeenCalledTimes(1);
  });

  it('« Corriger » demande de fermer, sans confirmer', () => {
    element.querySelector<HTMLButtonElement>('.correct')?.click();

    expect(dismissed).toHaveBeenCalledTimes(1);
    expect(confirmed).not.toHaveBeenCalled();
  });

  it('ne change plus rien pendant l’envoi', async () => {
    cart.locked.set(true);
    await fixture.whenStable();

    const confirm = element.querySelector<HTMLButtonElement>('.confirm');
    expect(confirm?.disabled).toBe(true);
    expect(confirm?.textContent?.trim()).toBe('Enregistrement…');
    expect(element.querySelector<HTMLButtonElement>('.correct')?.disabled).toBe(true);
  });
});
