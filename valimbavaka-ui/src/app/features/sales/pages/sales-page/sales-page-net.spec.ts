import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ExpenseService } from '../../../expenses/data-access/expense-service';
import { ReferentialService } from '../../../referential/data-access/referential-service';
import { SaleDaySummaryRDto } from '../../data-access/sales-models';
import { SalesService } from '../../data-access/sales-service';
import { SalesPage } from './sales-page';

const SUMMARY: SaleDaySummaryRDto = {
  businessDate: '2026-12-24',
  quantity: 5,
  amount: 42500,
  articles: [],
  returnedQuantity: 0,
  returnedAmount: 0,
  returnedArticles: [],
  netAmount: 42500,
  sellers: [{ id: 'miora', name: 'Miora Rakoto' }],
};
const NO_SALE = { items: [], page: 1, pageSize: 10, totalCount: 0, totalPages: 0 };

/** Net du jour (DEP-01, VTE-17) : les dépenses du jour affiché en sont toujours retirées. */
describe('SalesPage, net du jour', () => {
  let fixture: ComponentFixture<SalesPage>;
  let element: HTMLElement;
  const daySummary = vi.fn();
  const expenses = vi.fn();

  async function renderAs(role: 'ADMIN' | 'SELLER'): Promise<void> {
    daySummary.mockReset().mockReturnValue(of(SUMMARY));
    expenses.mockReset().mockReturnValue(of({ total: 12500 }));
    await TestBed.configureTestingModule({
      imports: [SalesPage],
      providers: [
        provideRouter([]),
        provideTestTranslations(),
        { provide: ReferentialService, useValue: { listSalesChannels: () => of([]) } },
        { provide: ExpenseService, useValue: { summary: expenses } },
        {
          provide: SalesService,
          useValue: {
            list: () => of(NO_SALE),
            daySummary,
            dayPayments: () => of({ businessDate: '2026-12-24', payments: [] }),
          },
        },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    fixture = TestBed.createComponent(SalesPage);
    element = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
  }

  const net = (): string =>
    element.querySelector('.net strong')?.textContent?.replace(/\s+/g, ' ').trim() ?? '';
  const chooseSeller = async (value: string): Promise<void> => {
    const select = element.querySelector('#sales-seller') as HTMLSelectElement;
    select.value = value;
    select.dispatchEvent(new Event('change'));
    await fixture.whenStable();
  };

  it('retire les dépenses internes des ventes du jour, y compris pour une vendeuse', async () => {
    await renderAs('SELLER');

    const amounts = Array.from(element.querySelectorAll('.day-net dd')).map((dd) =>
      dd.textContent?.replace(/\s+/g, ' ').trim(),
    );
    expect(amounts).toEqual(['42 500 Ar', '−12 500 Ar']);
    expect(net()).toBe('30 000 Ar');
  });

  it('ne retire pas les dépenses des ventes d’une seule vendeuse', async () => {
    await renderAs('ADMIN');
    await chooseSeller('miora');

    expect(element.querySelectorAll('.day-net dd')).toHaveLength(1);
    expect(net()).toBe('42 500 Ar');
  });

  it('retire toujours les dépenses du jour affiché, même date vidée (VTE-17)', async () => {
    await renderAs('ADMIN');
    const field = element.querySelector('vvs-date-input input') as HTMLInputElement;
    const shown = field.value;
    field.value = '';
    field.dispatchEvent(new Event('input'));
    field.dispatchEvent(new Event('blur'));
    await fixture.whenStable();

    expect(field.value).toBe(shown);
    expect(net()).toBe('30 000 Ar');
  });

  it('ne montre pas un net sans dépenses quand leur lecture échoue, puis les relit (VTE-17)', async () => {
    await renderAs('ADMIN');
    expenses.mockReturnValue(throwError(() => new Error('coupure')));
    await chooseSeller('miora');
    await chooseSeller('ALL');
    expect(net()).toBe('—');

    expenses.mockReturnValue(of({ total: 12500 }));
    element.querySelector<HTMLButtonElement>('.unread button')?.click();
    await fixture.whenStable();
    expect(net()).toBe('30 000 Ar');
  });

  it('ne garde pas les ventes d’avant quand leur total n’est pas lu, et propose de relire (VTE-17)', async () => {
    await renderAs('ADMIN');
    daySummary.mockReturnValue(throwError(() => new Error('coupure')));
    await chooseSeller('miora');

    expect(element.querySelector('.net')).toBeNull();
    expect(element.querySelector('vvs-sold-articles')).toBeNull();
    expect(element.querySelector('vvs-list-state')?.textContent).toContain('Réessayer');
  });
});
