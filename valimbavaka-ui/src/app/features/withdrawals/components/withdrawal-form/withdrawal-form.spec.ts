import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Subject, throwError } from 'rxjs';
import { vi } from 'vitest';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { SubmitResult } from '../../../../core/offline/outbox-models';
import { WithdrawalRDto } from '../../data-access/withdrawal-models';
import { WithdrawalService } from '../../data-access/withdrawal-service';
import { WithdrawalForm } from './withdrawal-form';

const TILLS = [
  { id: 'store', code: 'STORE', label: 'Boutique' },
  { id: 'delivery', code: 'DELIVERY', label: 'Livraison' },
];

/** Saisie d'un décaissement (DEP-02) : ce que l'administrateur voit et ce qui part au serveur. */
describe('WithdrawalForm', () => {
  const record = vi.fn();
  let fixture: ComponentFixture<WithdrawalForm>;
  let element: HTMLElement;
  let recorded: number;

  const set = (id: string, value: string, event = 'input'): void => {
    const field = element.querySelector<HTMLInputElement>(`#${id}`) as HTMLInputElement;
    field.value = value;
    field.dispatchEvent(new Event(event));
  };
  const value = (id: string): string | undefined =>
    element.querySelector<HTMLInputElement>(`#${id}`)?.value;
  const submit = async (): Promise<void> => {
    element.querySelector('form')?.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  };

  beforeEach(async () => {
    record.mockReset();
    await TestBed.configureTestingModule({
      imports: [WithdrawalForm],
      providers: [provideTestTranslations(), { provide: WithdrawalService, useValue: { record } }],
    }).compileComponents();
    fixture = TestBed.createComponent(WithdrawalForm);
    fixture.componentRef.setInput('tills', TILLS);
    recorded = 0;
    fixture.componentInstance.recorded.subscribe(() => recorded++);
    await fixture.whenStable();
    element = fixture.nativeElement as HTMLElement;
  });

  it("n'envoie rien sans montant ni personne et explique pourquoi", async () => {
    set('withdrawal-amount', '0');
    set('withdrawal-beneficiary', '   ');

    await submit();

    expect(record).not.toHaveBeenCalled();
    expect(element.querySelectorAll('.field-error')).toHaveLength(2);
  });

  it('envoie une seule fois ce qui est remis au chef, puis vide le montant', async () => {
    const answer = new Subject<SubmitResult<WithdrawalRDto>>();
    record.mockReturnValue(answer);
    set('withdrawal-amount', '300 000');
    set('withdrawal-till', 'delivery', 'change');

    await submit();
    await submit();
    answer.next({ queued: true } as SubmitResult<WithdrawalRDto>);
    answer.complete();
    await fixture.whenStable();

    expect(record).toHaveBeenCalledTimes(1);
    expect(record).toHaveBeenCalledWith({
      amount: 300000,
      stockLocationId: 'delivery',
      beneficiary: 'Le chef',
      reason: null,
    });
    expect(recorded).toBe(1);
    expect(value('withdrawal-amount')).toBe('');
    expect(value('withdrawal-beneficiary')).toBe('Le chef');
  });

  it("prend toute la caisse d'un geste et signale un montant plus grand", async () => {
    expect(element.querySelector('.take-all')).toBeNull();

    fixture.componentRef.setInput('cash', new Map([['store', 530000]]));
    await fixture.whenStable();
    element.querySelector<HTMLButtonElement>('.take-all')?.click();
    await fixture.whenStable();
    expect(value('withdrawal-amount')).toBe('530000');
    expect(element.querySelector('.too-much')).toBeNull();

    set('withdrawal-amount', '530001');
    await fixture.whenStable();
    expect(element.querySelector('.too-much')).not.toBeNull();
  });

  it("rappelle l'argent déjà préparé de la caisse choisie (DEP-04)", async () => {
    fixture.componentRef.setInput('prepared', new Map([['delivery', 40000]]));
    await fixture.whenStable();
    expect(element.querySelector('.already-prepared')).toBeNull();

    set('withdrawal-till', 'delivery', 'change');
    await fixture.whenStable();
    expect(element.querySelector('.already-prepared')?.textContent).toMatch(/40\s000 Ar/);
  });

  it('garde la saisie, affiche le refus du serveur et fait relire la caisse', async () => {
    const refused = vi.fn();
    fixture.componentInstance.refused.subscribe(refused);
    record.mockReturnValue(throwError(() => new Error('La journée est déjà clôturée.')));
    set('withdrawal-amount', '15000');

    await submit();

    expect(element.querySelector('.alert')?.textContent).toContain('déjà clôturée');
    expect(value('withdrawal-amount')).toBe('15000');
    expect(recorded).toBe(0);
    expect(refused).toHaveBeenCalledOnce();
  });
});
