import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { takeUntilDestroyed, toSignal } from '@angular/core/rxjs-interop';
import {
  AbstractControl,
  FormBuilder,
  ReactiveFormsModule,
  ValidationErrors,
  Validators,
} from '@angular/forms';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { errorMessage } from '../../../../core/http/problem-detail';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { formatAriary } from '../../../../shared/pipes/ariary-pipe';
import { toAmount } from '../../../day/data-access/closing-cash-state';
import { StockLocationRDto } from '../../../referential/data-access/referential-models';
import {
  EXPENSE_BENEFICIARY_MAX,
  EXPENSE_CATEGORIES,
  EXPENSE_PAYMENTS,
  EXPENSE_REASON_MAX,
  ExpenseCategory,
  ExpensePayment,
} from '../../data-access/expense-models';
import { ExpenseService } from '../../data-access/expense-service';

function positiveAmount(control: AbstractControl<string>): ValidationErrors | null {
  return (toAmount(control.value) ?? 0) > 0 ? null : { amount: true };
}

/** Un motif fait d'espaces seuls est refusé, comme par le serveur. */
function notBlank(control: AbstractControl<string>): ValidationErrors | null {
  return control.value.trim() ? null : { required: true };
}

/**
 * Saisie d'une dépense interne (DEP-01) sur la journée du jour. La caisse n'est demandée que pour des espèces ; pour
 * un autre moyen, la dépense est rattachée à la première caisse. En cas de refus (journée fermée…), la saisie reste.
 */
@Component({
  selector: 'vvs-expense-form',
  imports: [ReactiveFormsModule, TranslatePipe],
  templateUrl: './expense-form.html',
  styleUrl: './expense-form.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ExpenseForm {
  private readonly expenseService = inject(ExpenseService);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);

  /** Caisses possibles, la boutique d'abord. */
  readonly tills = input.required<readonly StockLocationRDto[]>();
  readonly recorded = output();

  protected readonly categories = EXPENSE_CATEGORIES;
  protected readonly payments = EXPENSE_PAYMENTS;
  protected readonly reasonMax = EXPENSE_REASON_MAX;
  protected readonly beneficiaryMax = EXPENSE_BENEFICIARY_MAX;
  protected readonly form = inject(FormBuilder).nonNullable.group({
    amount: ['', [positiveAmount]],
    category: ['MEAL' as ExpenseCategory],
    reason: ['', [notBlank, Validators.maxLength(EXPENSE_REASON_MAX)]],
    beneficiary: ['', [Validators.maxLength(EXPENSE_BENEFICIARY_MAX)]],
    paymentMethod: ['CASH' as ExpensePayment],
    till: [''],
  });
  private readonly payment = toSignal(this.form.controls.paymentMethod.valueChanges, {
    initialValue: 'CASH' as ExpensePayment,
  });
  protected readonly paidInCash = computed(() => this.payment() === 'CASH');
  protected readonly saving = signal(false);
  protected readonly submitted = signal(false);
  protected readonly failure = signal<string | null>(null);

  protected showError(name: 'amount' | 'reason' | 'beneficiary'): boolean {
    const control = this.form.controls[name];
    return control.invalid && (control.touched || this.submitted());
  }

  protected submit(): void {
    this.submitted.set(true);
    const value = this.form.getRawValue();
    const amount = toAmount(value.amount);
    const till = (this.paidInCash() && value.till) || this.tills().at(0)?.id;
    if (this.form.invalid || this.saving() || amount === null || !till) {
      return;
    }
    this.failure.set(null);
    this.saving.set(true);
    this.expenseService
      .record({
        amount,
        category: value.category,
        paymentMethod: value.paymentMethod,
        stockLocationId: till,
        reason: value.reason.trim(),
        beneficiary: value.beneficiary.trim() || null,
      })
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.saving.set(false)),
      )
      .subscribe({
        next: ({ queued }) => this.onRecorded(queued, amount),
        error: (error: unknown) => this.failure.set(errorMessage(error)),
      });
  }

  /** Le moyen de paiement et la caisse restent : plusieurs dépenses se saisissent souvent à la suite. */
  private onRecorded(queued: boolean, amount: number): void {
    const { paymentMethod, till } = this.form.getRawValue();
    this.form.reset({ paymentMethod, till });
    this.submitted.set(false);
    this.toast.show(
      queued ? 'expenses.form.queued' : 'expenses.form.saved',
      { amount: formatAriary(amount) },
      queued ? 'info' : 'success',
    );
    this.recorded.emit();
  }
}
