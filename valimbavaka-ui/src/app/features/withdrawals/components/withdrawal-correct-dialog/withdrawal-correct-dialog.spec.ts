import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { WithdrawalRDto } from '../../data-access/withdrawal-models';
import { WithdrawalService } from '../../data-access/withdrawal-service';
import { WithdrawalCorrectDialog } from './withdrawal-correct-dialog';

const RECEIVED: WithdrawalRDto = {
  id: 'e-3',
  number: 'DEC-0003',
  businessDate: '2026-12-25',
  stockLocationId: 'store',
  stockLocationLabel: 'Boutique',
  amount: 29000,
  receivedAmount: 28820,
  reason: null,
  beneficiary: 'Le chef',
  recordedByName: 'Hanta Rakoto',
  confirmedByName: 'Miora Randria',
  status: 'VALIDATED',
  cancelReason: null,
  preparedAt: '2026-12-25T16:00:00Z',
  confirmedAt: '2026-12-26T06:00:00Z',
  returnedOn: null,
  createdAt: '2026-12-25T16:00:00Z',
};

/** Montant reçu mal tapé (DEP-05). */
describe('WithdrawalCorrectDialog', () => {
  const correct = vi.fn();
  const corrected = vi.fn();
  let fixture: ComponentFixture<WithdrawalCorrectDialog>;
  let element: HTMLElement;

  beforeEach(async () => {
    correct.mockReset().mockReturnValue(of({ ...RECEIVED, receivedAmount: 29000 }));
    corrected.mockReset();
    await TestBed.configureTestingModule({
      imports: [WithdrawalCorrectDialog],
      providers: [provideTestTranslations(), { provide: WithdrawalService, useValue: { correct } }],
    }).compileComponents();
    fixture = TestBed.createComponent(WithdrawalCorrectDialog);
    fixture.componentRef.setInput('withdrawal', RECEIVED);
    fixture.componentInstance.corrected.subscribe(corrected);
    await fixture.whenStable();
    element = fixture.nativeElement as HTMLElement;
  });

  const type = async (selector: string, value: string): Promise<void> => {
    const input = element.querySelector(selector) as HTMLInputElement;
    input.value = value;
    input.dispatchEvent(new Event('input'));
    await fixture.whenStable();
  };
  const submit = async (): Promise<void> => {
    element.querySelector('dialog form')?.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  };
  const status = (): string => element.querySelector('#corrected-status')?.textContent ?? '';

  it('montre les deux montants, sans proposer le nouveau', () => {
    expect(element.querySelector('#correct-intro')?.textContent).toMatch(/29\s000.*28\s820/);
    expect(element.querySelector<HTMLInputElement>('#corrected-amount')?.value).toBe('');
  });

  it("dit l'effet sur l'écart avant d'enregistrer", async () => {
    await type('#corrected-amount', '29000');
    expect(status()).toContain("Plus d'écart");
    await type('#corrected-amount', '28 500');
    expect(status()).toMatch(/manque 500/);
    await type('#corrected-amount', '29500');
    expect(status()).toMatch(/500.*de plus/);
  });

  it.each([
    ['', 'chiffres inversés'],
    ['abc', 'chiffres inversés'],
    ['28820', 'chiffres inversés'],
    ['29000', '   '],
    ['29000', 'x'.repeat(201)],
  ])("n'envoie rien pour « %s » et ce motif", async (amount, reason) => {
    await type('#corrected-amount', amount);
    await type('#correct-reason', reason);
    await submit();

    expect(correct).not.toHaveBeenCalled();
    expect(element.querySelector('.field-error')).not.toBeNull();
  });

  it('envoie le montant et le motif sans espaces autour', async () => {
    await type('#corrected-amount', '29 000');
    await type('#correct-reason', ' chiffres inversés ');
    await submit();

    expect(correct).toHaveBeenCalledWith('e-3', { received: 29000, reason: 'chiffres inversés' });
    expect(corrected).toHaveBeenCalledWith(expect.objectContaining({ receivedAmount: 29000 }));
  });

  it('garde la saisie et le message quand le serveur refuse', async () => {
    const detail = 'Ce décaissement est annulé : son montant ne se corrige plus.';
    correct.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({ status: 409, error: { status: 409, code: 'CONFLICT', detail } }),
      ),
    );
    await type('#corrected-amount', '29000');
    await type('#correct-reason', 'chiffres inversés');
    await submit();

    expect(element.querySelector('[role="alert"]')?.textContent).toContain(detail);
    expect(corrected).not.toHaveBeenCalled();
  });
});
