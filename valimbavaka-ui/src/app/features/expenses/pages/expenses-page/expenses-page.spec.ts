import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ConnectivityService } from '../../../../core/offline/connectivity-service';
import { businessToday } from '../../../../shared/models/iso-day';
import { ReferentialService } from '../../../referential/data-access/referential-service';
import { ExpenseRDto } from '../../data-access/expense-models';
import { ExpenseService } from '../../data-access/expense-service';
import { ExpensesPage } from './expenses-page';

const LUNCH: ExpenseRDto = {
  id: 'e-1',
  number: 'DEP-0001',
  businessDate: '2026-12-23',
  category: 'MEAL',
  paymentMethod: 'CASH',
  stockLocationId: 'store',
  stockLocationLabel: 'Boutique',
  amount: 15000,
  reason: "Déjeuner de l'équipe",
  beneficiary: null,
  recordedByName: 'Hanta Rasolofoson',
  status: 'VALIDATED',
  cancelReason: null,
  createdAt: '2026-12-23T09:00:00Z',
};
const CANCELLED: ExpenseRDto = {
  ...LUNCH,
  id: 'e-2',
  number: 'DEP-0002',
  status: 'CANCELLED',
  cancelReason: 'doublon',
};

/** Dépenses internes (DEP-01) : liste, totaux et annulation réservée à l'administrateur. */
describe('ExpensesPage', () => {
  const list = vi.fn();
  const summary = vi.fn();
  const listStockLocations = vi.fn(() => of([]));
  const isOnline = signal(true);
  let fixture: ComponentFixture<ExpensesPage>;
  let element: HTMLElement;

  const render = async (role: 'ADMIN' | 'SELLER'): Promise<void> => {
    list
      .mockReset()
      .mockReturnValue(
        of({ items: [LUNCH, CANCELLED], page: 1, pageSize: 10, totalCount: 2, totalPages: 1 }),
      );
    summary.mockReset().mockReturnValue(
      of({
        from: '2026-12-23',
        to: '2026-12-23',
        count: 1,
        total: 15000,
        cashTotal: 15000,
        withdrawn: 500000,
        categories: [{ category: 'MEAL', count: 1, amount: 15000 }],
      }),
    );
    await TestBed.configureTestingModule({
      imports: [ExpensesPage],
      providers: [
        provideRouter([]),
        provideTestTranslations(),
        { provide: ExpenseService, useValue: { list, summary } },
        { provide: ReferentialService, useValue: { listStockLocations } },
        { provide: ConnectivityService, useValue: { isOnline } },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    fixture = TestBed.createComponent(ExpensesPage);
    await fixture.whenStable();
    element = fixture.nativeElement as HTMLElement;
  };

  it("montre à la vendeuse les dépenses d'aujourd'hui, sans bouton d'annulation", async () => {
    await render('SELLER');

    expect(list).toHaveBeenCalledWith(
      expect.objectContaining({ page: 1, from: businessToday(), to: businessToday() }),
    );
    expect(element.querySelectorAll('tbody tr')).toHaveLength(2);
    expect(element.querySelector('.totals')?.textContent).toContain('15');
    expect(element.querySelector('.withdrawn')?.textContent).toMatch(/500\s000/);
    expect(element.querySelector('tbody')?.textContent).toContain('doublon');
    expect(element.querySelectorAll('tbody button')).toHaveLength(0);
  });

  it("propose à l'administrateur d'annuler une dépense encore valable seulement", async () => {
    await render('ADMIN');

    const buttons = element.querySelectorAll<HTMLButtonElement>('tbody button');
    expect(buttons).toHaveLength(1);
    buttons[0].click();
    await fixture.whenStable();

    expect(element.querySelector('dialog')?.textContent).toContain('DEP-0001');
  });

  it("n'interroge pas le serveur pour une période à l'envers", async () => {
    await render('SELLER');
    list.mockClear();
    const from = element.querySelector<HTMLInputElement>('input[type="date"]') as HTMLInputElement;
    from.value = '2999-01-01';
    from.dispatchEvent(new Event('change'));
    await fixture.whenStable();

    expect(list).not.toHaveBeenCalled();
    expect(element.querySelector('.invalid')).not.toBeNull();
  });

  it('relit les caisses et la liste au retour du réseau (AUTH-05)', async () => {
    isOnline.set(false);
    await render('SELLER');
    listStockLocations.mockClear();
    list.mockClear();

    isOnline.set(true);
    await fixture.whenStable();

    expect(listStockLocations).toHaveBeenCalledTimes(1);
    expect(list).toHaveBeenCalledTimes(1);
  });
});
