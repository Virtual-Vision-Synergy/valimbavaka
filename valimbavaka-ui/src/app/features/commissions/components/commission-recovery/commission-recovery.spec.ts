import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { AuthStore } from '../../../../core/auth/auth-store';
import { buildUser } from '../../../../core/auth/auth-testing';
import { ApiError } from '../../../../core/http/problem-detail';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { formatAriary } from '../../../../shared/pipes/ariary-pipe';
import { CommissionRDto } from '../../data-access/commission-models';
import { CommissionRecoveryService } from '../../data-access/commission-recovery-service';
import { CommissionRecovery } from './commission-recovery';

const commission = (number: string, amount: number): CommissionRDto => ({
  id: number,
  sourceType: 'SALE',
  sourceId: `s-${number}`,
  sourceNumber: number,
  sellerId: 'u1',
  sellerName: 'Miora Rakoto',
  salesChannelId: 'ch1',
  salonServiceId: null,
  businessDate: '2026-11-08',
  revenue: amount * 20,
  baseAmount: amount * 20,
  base: 'REVENUE',
  rate: 5,
  rateSource: 'SELLER',
  ruleId: null,
  amount,
  status: 'CANCELLED',
  costMissing: false,
  createdAt: '2026-11-08T08:30:00Z',
});

describe('CommissionRecovery (COM-08)', () => {
  let fixture: ComponentFixture<CommissionRecovery>;
  let element: HTMLElement;
  const toRecover = vi.fn<CommissionRecoveryService['toRecover']>();
  const settle = vi.fn<CommissionRecoveryService['settle']>();
  const show = vi.fn<ToastService['show']>();

  const open = async (items: CommissionRDto[]): Promise<void> => {
    show.mockReset();
    toRecover.mockReset().mockReturnValue(of(items));
    settle.mockReset().mockReturnValue(of(commission('VTE-0042', 1600)));
    await TestBed.configureTestingModule({
      imports: [CommissionRecovery],
      providers: [
        provideTestTranslations(),
        { provide: CommissionRecoveryService, useValue: { toRecover, settle } },
        { provide: ToastService, useValue: { show } },
      ],
    }).compileComponents();
    TestBed.inject(AuthStore).signIn('jeton', buildUser('ADMIN'));
    fixture = TestBed.createComponent(CommissionRecovery);
    element = fixture.nativeElement as HTMLElement;
    await fixture.whenStable();
  };

  const settleFirst = async (): Promise<void> => {
    element.querySelector<HTMLButtonElement>('tbody button')?.click();
    await fixture.whenStable();
    const confirm = [
      ...element.querySelectorAll<HTMLButtonElement>('vvs-confirm-dialog button'),
    ].find((button) => button.textContent?.trim() === 'Marquer comme réglée');
    confirm?.click();
    await fixture.whenStable();
  };

  it('n’affiche rien sans commission à récupérer', async () => {
    await open([]);

    expect(element.querySelector('section')).toBeNull();
  });

  it('montre la vente, la vendeuse, le montant et le total à récupérer', async () => {
    await open([commission('VTE-0042', 1600), commission('VTE-0050', 900)]);

    const rows = element.querySelectorAll('tbody tr');
    expect(rows).toHaveLength(2);
    expect(rows[0].textContent).toContain('VTE-0042');
    expect(rows[0].textContent).toContain('Miora Rakoto');
    expect(rows[0].textContent).toContain(formatAriary(1600));
    expect(element.querySelector('.total')?.textContent).toContain(formatAriary(2500));
  });

  it('ne règle rien avant la confirmation, puis relit la liste', async () => {
    await open([commission('VTE-0042', 1600)]);
    element.querySelector<HTMLButtonElement>('tbody button')?.click();
    await fixture.whenStable();
    expect(settle).not.toHaveBeenCalled();

    toRecover.mockReturnValue(of([]));
    await settleFirst();

    expect(settle).toHaveBeenCalledExactlyOnceWith('VTE-0042');
    expect(element.querySelector('section')).toBeNull();
  });

  it('dit pourquoi le serveur a refusé', async () => {
    await open([commission('VTE-0042', 1600)]);
    settle.mockReturnValue(throwError(() => new ApiError(409, 'CONFLICT', 'déjà réglée')));

    await settleFirst();

    expect(show).toHaveBeenCalledWith(
      'commissionRecovery.failed',
      { reason: 'déjà réglée' },
      'danger',
    );
  });

  it('prévient quand la liste ne se charge pas', async () => {
    await open([]);
    toRecover.mockReturnValue(throwError(() => new ApiError(0, undefined, 'réseau coupé')));
    fixture = TestBed.createComponent(CommissionRecovery);
    await fixture.whenStable();

    const alert = (fixture.nativeElement as HTMLElement).querySelector('[role="alert"]');
    expect(alert?.textContent).toContain("n'ont pas pu être chargées");
    expect(alert?.textContent).toContain('Réessayer');
  });
});
