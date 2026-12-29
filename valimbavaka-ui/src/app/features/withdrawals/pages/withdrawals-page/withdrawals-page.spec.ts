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
import { WithdrawalQuery, WithdrawalRDto } from '../../data-access/withdrawal-models';
import { WithdrawalService } from '../../data-access/withdrawal-service';
import { WithdrawalsPage } from './withdrawals-page';

const HANDED_OVER: WithdrawalRDto = {
  id: 'e-1',
  number: 'DEC-0001',
  businessDate: '2026-12-23',
  stockLocationId: 'store',
  stockLocationLabel: 'Boutique',
  amount: 300000,
  receivedAmount: 300000,
  reason: null,
  beneficiary: 'Le chef',
  recordedByName: 'Hanta Rasolofoson',
  confirmedByName: null,
  status: 'VALIDATED',
  cancelReason: null,
  preparedAt: null,
  confirmedAt: null,
  returnedOn: null,
  createdAt: '2026-12-23T09:00:00Z',
};
const CANCELLED: WithdrawalRDto = {
  ...HANDED_OVER,
  id: 'e-2',
  number: 'DEC-0002',
  status: 'CANCELLED',
  cancelReason: 'doublon',
};

const PREPARED: WithdrawalRDto = {
  ...HANDED_OVER,
  id: 'e-3',
  number: 'DEC-0003',
  receivedAmount: null,
  status: 'PREPARED',
  preparedAt: '2026-12-23T16:00:00Z',
};

function type(host: HTMLElement, selector: string, value: string): void {
  const input = host.querySelector<HTMLInputElement>(selector) as HTMLInputElement;
  input.value = value;
  input.dispatchEvent(new Event('input'));
}

/** Décaissements (DEP-02) : liste, total et annulation réservée à l'administrateur. */
describe('WithdrawalsPage', () => {
  const list = vi.fn();
  const summary = vi.fn();
  const confirm = vi.fn();
  const correct = vi.fn();
  const listStockLocations = vi.fn(() =>
    of([{ id: 'store-id', code: 'STORE', label: 'Boutique' }]),
  );
  const isOnline = signal(true);
  let fixture: ComponentFixture<WithdrawalsPage>;
  let element: HTMLElement;

  const render = async (
    prepared: readonly WithdrawalRDto[] = [],
    rows: readonly WithdrawalRDto[] = [HANDED_OVER, CANCELLED],
  ): Promise<void> => {
    list.mockReset().mockImplementation((query: WithdrawalQuery) =>
      of({
        items: query.status === 'PREPARED' ? prepared : rows,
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
        pendingCount: 0,
        pendingTotal: 0,
      }),
    );
    await TestBed.configureTestingModule({
      imports: [WithdrawalsPage],
      providers: [
        provideRouter([]),
        provideTestTranslations(),
        { provide: WithdrawalService, useValue: { list, summary, confirm, correct } },
        { provide: ReferentialService, useValue: { listStockLocations } },
        { provide: DayService, useValue: { cash: () => of(cashOf({ expected: 530000 })) } },
        { provide: ConnectivityService, useValue: { isOnline } },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser('ADMIN'));
    fixture = TestBed.createComponent(WithdrawalsPage);
    await fixture.whenStable();
    element = fixture.nativeElement as HTMLElement;
  };

  it("montre les décaissements d'aujourd'hui, ce qu'il reste dans la caisse et le total", async () => {
    await render();

    expect(list).toHaveBeenCalledWith(
      expect.objectContaining({ page: 1, from: businessToday(), to: businessToday() }),
    );
    expect(element.querySelectorAll('tbody tr')).toHaveLength(2);
    expect(element.querySelector('.totals')?.textContent).toContain('300');
    expect(element.querySelector('tbody')?.textContent).toContain('doublon');
    expect(element.querySelector('.till-cash')?.textContent).toMatch(/530\s000/);
  });

  it("dit quand l'argent a été reçu, à l'heure de Madagascar, et par qui (DEP-06)", async () => {
    const receipt = { confirmedAt: '2026-12-26T21:30:00Z', confirmedByName: 'Miora Randria' };
    await render([], [{ ...HANDED_OVER, ...receipt }]);

    expect(element.querySelector('tbody')?.textContent).toContain(
      'Reçu le 27/12/2026 00:30 · confirmé par Miora Randria',
    );
  });

  it("propose d'annuler un décaissement encore valable seulement", async () => {
    await render();

    const buttons = element.querySelectorAll<HTMLButtonElement>('tbody button');
    expect(buttons).toHaveLength(1);
    buttons[0].click();
    await fixture.whenStable();

    expect(element.querySelector('dialog')?.textContent).toContain('DEC-0001');
  });

  it('corrige une remise confirmée seulement, puis relit la liste (DEP-05)', async () => {
    const received = { ...PREPARED, status: 'VALIDATED' as const, receivedAmount: 290000 };
    correct.mockReturnValue(of({ ...received, receivedAmount: 300000 }));
    await render([], [HANDED_OVER, received, { ...received, id: 'e-4', status: 'CANCELLED' }]);

    const buttons = element.querySelectorAll<HTMLButtonElement>('tbody .correct');
    expect(buttons).toHaveLength(1);
    buttons[0].click();
    await fixture.whenStable();
    list.mockClear();
    type(element, '#corrected-amount', '300 000');
    type(element, '#correct-reason', 'chiffres inversés');
    element.querySelector('dialog form')?.dispatchEvent(new Event('submit'));
    await fixture.whenStable();

    expect(correct).toHaveBeenCalledWith('e-3', { received: 300000, reason: 'chiffres inversés' });
    expect(element.querySelector('dialog')).toBeNull();
    expect(list).toHaveBeenCalled();
  });

  it("n'interroge pas le serveur pour une période à l'envers", async () => {
    await render();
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
    await render();
    listStockLocations.mockClear();
    list.mockClear();

    isOnline.set(true);
    await fixture.whenStable();

    expect(listStockLocations).toHaveBeenCalledTimes(1);
    // La liste de la période et celle des remises en attente.
    expect(list).toHaveBeenCalledTimes(2);
  });

  it('confirme une remise avec le montant reçu, tapé à la main, et dit ce qui manque (DEP-04)', async () => {
    await render([PREPARED]);
    confirm.mockReturnValue(of({ ...PREPARED, status: 'VALIDATED', receivedAmount: 290000 }));
    const pending = element.querySelector('vvs-pending-withdrawals') as HTMLElement;
    expect(pending.textContent).toContain('Préparé par Hanta Rasolofoson');

    pending.querySelector<HTMLButtonElement>('.btn-primary')?.click();
    await fixture.whenStable();
    const received = element.querySelector<HTMLInputElement>(
      '#received-amount',
    ) as HTMLInputElement;
    const submit = async (): Promise<void> => {
      element.querySelector('dialog form')?.dispatchEvent(new Event('submit'));
      await fixture.whenStable();
    };
    expect(received.value).toBe('');
    await submit();
    expect(confirm).not.toHaveBeenCalled();

    received.value = '290 000';
    received.dispatchEvent(new Event('input'));
    await fixture.whenStable();
    expect(element.querySelector('.difference')?.textContent).toMatch(/Il manque 10\s000 Ar/);
    await submit();

    expect(confirm).toHaveBeenCalledWith('e-3', { received: 290000, beneficiary: 'Le chef' });
    expect(element.querySelector('dialog')).toBeNull();
  });

  it('ne montre pas de remise en attente quand il n’y en a pas (DEP-04)', async () => {
    await render();

    expect(element.querySelector('vvs-pending-withdrawals')).toBeNull();
    expect(element.querySelector('tbody vvs-status-badge')?.textContent).toContain('Effectué');
  });
});
