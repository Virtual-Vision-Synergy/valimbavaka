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
import { cashOf } from '../../../day/data-access/closing-testing';
import { DayService } from '../../../day/data-access/day-service';
import { ReferentialService } from '../../../referential/data-access/referential-service';
import { WithdrawalRDto } from '../../data-access/withdrawal-models';
import { WithdrawalService } from '../../data-access/withdrawal-service';
import { WithdrawalsPage } from './withdrawals-page';

const HANDED_OVER: WithdrawalRDto = {
  id: 'e-1',
  number: 'DEC-0001',
  businessDate: '2026-12-23',
  stockLocationId: 'store',
  stockLocationLabel: 'Boutique',
  amount: 300000,
  reason: null,
  beneficiary: 'Le chef',
  recordedByName: 'Hanta Rasolofoson',
  status: 'VALIDATED',
  cancelReason: null,
  createdAt: '2026-12-23T09:00:00Z',
};
const CANCELLED: WithdrawalRDto = {
  ...HANDED_OVER,
  id: 'e-2',
  number: 'DEC-0002',
  status: 'CANCELLED',
  cancelReason: 'doublon',
};

/** Décaissements (DEP-02) : liste, total et annulation réservée à l'administrateur. */
describe('WithdrawalsPage', () => {
  const list = vi.fn();
  const summary = vi.fn();
  const listStockLocations = vi.fn(() =>
    of([{ id: 'store-id', code: 'STORE', label: 'Boutique' }]),
  );
  const isOnline = signal(true);
  let fixture: ComponentFixture<WithdrawalsPage>;
  let element: HTMLElement;

  const render = async (role: 'ADMIN' | 'SELLER'): Promise<void> => {
    list.mockReset().mockReturnValue(
      of({
        items: [HANDED_OVER, CANCELLED],
        page: 1,
        pageSize: 10,
        totalCount: 2,
        totalPages: 1,
      }),
    );
    summary.mockReset().mockReturnValue(
      of({
        from: '2026-12-23',
        to: '2026-12-23',
        count: 1,
        total: 300000,
      }),
    );
    await TestBed.configureTestingModule({
      imports: [WithdrawalsPage],
      providers: [
        provideRouter([]),
        provideTestTranslations(),
        { provide: WithdrawalService, useValue: { list, summary } },
        { provide: ReferentialService, useValue: { listStockLocations } },
        { provide: DayService, useValue: { cash: () => of(cashOf({ expected: 530000 })) } },
        { provide: ConnectivityService, useValue: { isOnline } },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser(role));
    fixture = TestBed.createComponent(WithdrawalsPage);
    await fixture.whenStable();
    element = fixture.nativeElement as HTMLElement;
  };

  it("montre à la vendeuse les décaissements d'aujourd'hui, sans bouton d'annulation", async () => {
    await render('SELLER');

    expect(list).toHaveBeenCalledWith(
      expect.objectContaining({ page: 1, from: businessToday(), to: businessToday() }),
    );
    expect(element.querySelectorAll('tbody tr')).toHaveLength(2);
    expect(element.querySelector('.totals')?.textContent).toContain('300');
    expect(element.querySelector('tbody')?.textContent).toContain('doublon');
    expect(element.querySelectorAll('tbody button')).toHaveLength(0);
    expect(element.querySelector('.till-cash')?.textContent).toMatch(/530\s000/);
  });

  it("propose à l'administrateur d'annuler un décaissement encore valable seulement", async () => {
    await render('ADMIN');

    const buttons = element.querySelectorAll<HTMLButtonElement>('tbody button');
    expect(buttons).toHaveLength(1);
    buttons[0].click();
    await fixture.whenStable();

    expect(element.querySelector('dialog')?.textContent).toContain('DEC-0001');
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
