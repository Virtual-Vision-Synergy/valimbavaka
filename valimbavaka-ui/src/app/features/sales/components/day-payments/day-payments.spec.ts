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

  it('ne parle pas des prestations quand le total n’en contient pas', async () => {
    await render({ ...TOTALS, payments: [MVOLA] });

    expect(texts()[0]).toBe('Total encaissé15 500 ArToutes les ventes');
  });

  it('donne le total de chaque moyen, prestations et remboursements à part', async () => {
    await render(TOTALS);

    expect(texts()).toEqual([
      'Total encaissé35 500 ArVentes et prestations',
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

  it('montre toujours espèces et MVola, même un jour sans vente', async () => {
    await render({ ...TOTALS, payments: [] });

    expect(texts().slice(1)).toEqual(['Espèces0 Ar 0 vente', 'MVola0 Ar 0 vente']);
  });

  it('donne les espèces avant et après les dépenses payées en espèces (VTE-15)', async () => {
    await render(TOTALS);
    fixture.componentRef.setInput('summary', SUMMARY);
    fixture.componentRef.setInput('expenses', 12500);
    fixture.componentRef.setInput('cashExpenses', 8000);
    await fixture.whenStable();

    const names = Array.from(element.querySelectorAll('.tile .name')).map((n) => n.textContent);
    expect(names).toEqual([
      'Total encaissé',
      'Espèces avant dépenses',
      'Espèces après dépenses',
      'MVola',
      'Net du jour',
    ]);
    const after = element.querySelector('.cash-after')?.textContent?.replace(/\s+/g, ' ').trim();
    expect(after).toBe('Espèces après dépenses12 000 Ar Dépenses en espèces −8 000 Ar');
  });

  it('sans dépenses comparables, ne montre que les espèces encaissées', async () => {
    await render(TOTALS);

    expect(element.querySelector('.cash-after')).toBeNull();
  });

  it('donne le net du jour, dépenses retirées', async () => {
    await render(TOTALS);
    fixture.componentRef.setInput('summary', SUMMARY);
    fixture.componentRef.setInput('expenses', 12500);
    await fixture.whenStable();

    expect(net()).toBe('30 000 Ar');
  });

  const netName = (): string | undefined =>
    element.querySelector('.net .name')?.textContent?.trim();

  it('ne dit pas « du jour » pour les ventes d’un canal ou d’une vendeuse (VTE-17)', async () => {
    await render(TOTALS);
    fixture.componentRef.setInput('summary', SUMMARY);
    await fixture.whenStable();

    expect(netName()).toBe('Net des ventes');
    expect(net()).toBe('42 500 Ar');
  });

  it('ne donne pas de net tant que les dépenses manquent, et propose de les relire (VTE-17)', async () => {
    let retries = 0;
    await render(TOTALS);
    fixture.componentInstance.expensesRetry.subscribe(() => retries++);
    fixture.componentRef.setInput('summary', SUMMARY);
    fixture.componentRef.setInput('expensesUnread', 'LOADING');
    await fixture.whenStable();
    expect(netName()).toBe('Net du jour');
    expect(net()).toBe('—');
    expect(element.querySelector('.unread')).toBeNull();

    fixture.componentRef.setInput('expensesUnread', 'FAILED');
    await fixture.whenStable();
    expect(net()).toBe('—');
    element.querySelector<HTMLButtonElement>('.unread button')?.click();
    expect(retries).toBe(1);
  });
});
