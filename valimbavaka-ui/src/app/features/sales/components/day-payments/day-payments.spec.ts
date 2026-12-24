import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import {
  DayPaymentRDto,
  DayPaymentsRDto,
  SaleDaySummaryRDto,
} from '../../data-access/sales-models';
import { DayPayments, PaymentChoice } from './day-payments';

const CASH: DayPaymentRDto = {
  paymentMethod: 'CASH',
  salesCount: 2,
  sold: 22000,
  refunded: 3000,
  services: 1000,
  net: 20000,
};
const MVOLA: DayPaymentRDto = {
  paymentMethod: 'MVOLA',
  salesCount: 1,
  sold: 15500,
  refunded: 0,
  services: 0,
  net: 15500,
};
const TOTALS: DayPaymentsRDto = {
  businessDate: '2026-12-24',
  cashHidden: false,
  payments: [CASH, MVOLA],
};

const SUMMARY: SaleDaySummaryRDto = {
  businessDate: '2026-12-24',
  quantity: 5,
  amount: 42500,
  articles: [],
  returnedQuantity: 0,
  returnedAmount: 0,
  returnedArticles: [],
  netAmount: 42500,
  sellers: [],
};

describe('DayPayments', () => {
  let fixture: ComponentFixture<DayPayments>;
  let element: HTMLElement;

  const tiles = (): HTMLButtonElement[] => Array.from(element.querySelectorAll('button'));
  const texts = (): string[] =>
    tiles().map((tile) => tile.textContent?.replace(/\s+/g, ' ').trim() ?? '');

  const net = (): string =>
    element.querySelector('.net strong')?.textContent?.replace(/\s+/g, ' ').trim() ?? '';

  async function render(totals: DayPaymentsRDto, value: PaymentChoice = 'ALL'): Promise<void> {
    await TestBed.configureTestingModule({
      imports: [DayPayments],
      providers: [provideTestTranslations()],
    }).compileComponents();
    fixture = TestBed.createComponent(DayPayments);
    fixture.componentRef.setInput('totals', totals);
    fixture.componentRef.setInput('value', value);
    element = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
  }

  it('donne le total de chaque moyen, prestations et remboursements à part', async () => {
    await render(TOTALS);

    expect(texts()).toEqual([
      'Total encaissé35 500 Ar Toutes les ventes',
      'Espèces20 000 Ar 2 ventes 22 000 Ar Prestations +1 000 Ar Remboursé −3 000 Ar',
      'MVola15 500 Ar 1 vente',
    ]);
    expect(element.querySelector('.help')).toBeNull();
  });

  it('choisit un moyen, puis revient à tous en le touchant de nouveau', async () => {
    await render(TOTALS);

    tiles()[2].click();
    await fixture.whenStable();
    expect(fixture.componentInstance.value()).toBe('MVOLA');
    expect(tiles()[2].getAttribute('aria-pressed')).toBe('true');

    tiles()[2].click();
    expect(fixture.componentInstance.value()).toBe('ALL');
  });

  it('garde affiché le moyen choisi quand un autre filtre ne lui laisse rien', async () => {
    await render({ ...TOTALS, payments: [CASH] }, 'MVOLA');

    expect(texts()[2]).toBe('MVola0 Ar 0 vente');
  });

  it('dit pourquoi les espèces sont masquées et ne donne pas le total', async () => {
    const hidden = { sold: null, refunded: null, services: null, net: null };
    await render({ ...TOTALS, cashHidden: true, payments: [{ ...CASH, ...hidden }, MVOLA] });

    expect(texts()).toEqual([
      'Total encaisséMasqué Toutes les ventes',
      'EspècesMasqué 2 ventes',
      'MVola15 500 Ar 1 vente',
    ]);
    expect(element.querySelector('.help')?.textContent).toContain('après la clôture');
  });

  it('montre toujours espèces et MVola, même un jour sans vente', async () => {
    await render({ ...TOTALS, payments: [] });

    expect(texts().slice(1)).toEqual(['Espèces0 Ar 0 vente', 'MVola0 Ar 0 vente']);
  });

  it('donne le net du jour, dépenses retirées', async () => {
    await render(TOTALS);
    fixture.componentRef.setInput('summary', SUMMARY);
    fixture.componentRef.setInput('expenses', 12500);
    await fixture.whenStable();

    expect(net()).toBe('30 000 Ar');
  });

  it('masque aussi le net tant que les espèces le sont', async () => {
    await render({ ...TOTALS, cashHidden: true });
    fixture.componentRef.setInput('summary', SUMMARY);
    await fixture.whenStable();

    expect(net()).toBe('Masqué');
    expect(element.querySelector('.day-net')).toBeNull();
  });
});
