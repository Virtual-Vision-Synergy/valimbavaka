import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Subject, of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { provideTestTranslations } from '../../../../core/i18n/i18n-testing';
import { SubmitResult } from '../../../../core/offline/outbox-models';
import { ExpenseRDto } from '../../data-access/expense-models';
import { ExpenseService } from '../../data-access/expense-service';
import { ExpenseForm } from './expense-form';

const TILLS = [
  { id: 'store', code: 'STORE', label: 'Boutique' },
  { id: 'delivery', code: 'DELIVERY', label: 'Livraison' },
];

/** Saisie d'une dépense (DEP-01) : ce que la vendeuse voit et ce qui part au serveur. */
describe('ExpenseForm', () => {
  const record = vi.fn();
  let fixture: ComponentFixture<ExpenseForm>;
  let element: HTMLElement;
  let recorded: number;

  const set = (id: string, value: string, event = 'input'): void => {
    const field = element.querySelector<HTMLInputElement>(`#${id}`) as HTMLInputElement;
    field.value = value;
    field.dispatchEvent(new Event(event));
  };
  const submit = async (): Promise<void> => {
    element.querySelector('form')?.dispatchEvent(new Event('submit'));
    await fixture.whenStable();
  };

  beforeEach(async () => {
    record.mockReset();
    await TestBed.configureTestingModule({
      imports: [ExpenseForm],
      providers: [provideTestTranslations(), { provide: ExpenseService, useValue: { record } }],
    }).compileComponents();
    fixture = TestBed.createComponent(ExpenseForm);
    fixture.componentRef.setInput('tills', TILLS);
    recorded = 0;
    fixture.componentInstance.recorded.subscribe(() => recorded++);
    await fixture.whenStable();
    element = fixture.nativeElement as HTMLElement;
  });

  it("n'envoie rien sans montant ni motif et explique pourquoi", async () => {
    set('expense-amount', '0');
    set('expense-reason', '   ');

    await submit();

    expect(record).not.toHaveBeenCalled();
    expect(element.querySelectorAll('.field-error')).toHaveLength(2);
  });

  it('envoie une seule fois une saisie nettoyée, puis vide le formulaire', async () => {
    const answer = new Subject<SubmitResult<ExpenseRDto>>();
    record.mockReturnValue(answer);
    set('expense-amount', '12 500,5');
    set('expense-reason', '  taxi ');
    set('expense-category', 'TRANSPORT', 'change');
    set('expense-till', 'delivery', 'change');

    await submit();
    await submit();
    answer.next({ queued: true } as SubmitResult<ExpenseRDto>);
    answer.complete();
    await fixture.whenStable();

    expect(record).toHaveBeenCalledTimes(1);
    expect(record).toHaveBeenCalledWith({
      amount: 12500.5,
      category: 'TRANSPORT',
      paymentMethod: 'CASH',
      stockLocationId: 'delivery',
      reason: 'taxi',
      beneficiary: null,
    });
    expect(recorded).toBe(1);
    expect(element.querySelector<HTMLInputElement>('#expense-amount')?.value).toBe('');
    expect(element.querySelector('.field-error')).toBeNull();
  });

  it('ne demande pas la caisse pour un paiement MVola', async () => {
    set('expense-payment', 'MVOLA', 'change');
    await fixture.whenStable();

    expect(element.querySelector('#expense-till')).toBeNull();
  });

  it("enregistre l'argent remis au chef sans catégorie, règlement ni motif à remplir", async () => {
    record.mockReturnValue(of({ queued: true }));
    element.querySelectorAll<HTMLButtonElement>('vvs-filter-chips button')[1].click();
    await fixture.whenStable();
    expect(element.querySelector('#expense-category')).toBeNull();
    expect(element.querySelector('#expense-payment')).toBeNull();

    set('expense-amount', '500 000');
    await submit();
    expect(record).not.toHaveBeenCalled();
    expect(element.querySelector('.field-error')?.textContent).toContain(
      "à qui l'argent est remis",
    );

    set('expense-beneficiary', ' Le chef ');
    await submit();
    expect(record).toHaveBeenCalledWith({
      amount: 500000,
      category: 'WITHDRAWAL',
      paymentMethod: 'CASH',
      stockLocationId: 'store',
      reason: "Remise d'espèces",
      beneficiary: 'Le chef',
    });
  });

  it('redemande le motif, pas la personne, en revenant à une dépense', async () => {
    const kinds = element.querySelectorAll<HTMLButtonElement>('vvs-filter-chips button');
    kinds[1].click();
    kinds[0].click();
    set('expense-amount', '1000');

    await submit();

    expect(element.querySelector('#expense-reason-error')).not.toBeNull();
    expect(element.querySelector('#expense-beneficiary-error')).toBeNull();
  });

  it('garde la saisie et affiche le refus du serveur', async () => {
    record.mockReturnValue(throwError(() => new Error('La journée est déjà clôturée.')));
    set('expense-amount', '15000');
    set('expense-reason', 'déjeuner');

    await submit();

    expect(element.querySelector('.alert')?.textContent).toContain('déjà clôturée');
    expect(element.querySelector<HTMLInputElement>('#expense-amount')?.value).toBe('15000');
    expect(recorded).toBe(0);
  });
});
