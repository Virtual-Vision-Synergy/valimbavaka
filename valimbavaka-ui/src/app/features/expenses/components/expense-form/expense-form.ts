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
import { ChipOption, FilterChips } from '../../../../shared/components/filter-chips/filter-chips';
import { TranslatePipe, TranslateService } from '@ngx-translate/core';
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
  ExpenseWDto,
} from '../../data-access/expense-models';
import { ExpenseService } from '../../data-access/expense-service';

function positiveAmount(control: AbstractControl<string>): ValidationErrors | null {
  return (toAmount(control.value) ?? 0) > 0 ? null : { amount: true };
}

type EntryKind = 'EXPENSE' | 'WITHDRAWAL';

/** Un motif fait d'espaces seuls est refusé, comme par le serveur. */
function notBlank(control: AbstractControl<string>): ValidationErrors | null {
  return control.value.trim() ? null : { required: true };
}

/**
 * Saisie d'une dépense interne (DEP-01) sur la journée du jour. La caisse n'est demandée que pour des espèces ; pour
 * un autre moyen, la dépense est rattachée à la première caisse. En cas de refus (journée fermée…), la saisie reste.
 * Un décaissement (DEP-02) ne demande que le montant, la personne qui prend l'argent et la caisse.
 */
@Component({
  selector: 'vvs-expense-form',
  imports: [ReactiveFormsModule, TranslatePipe, FilterChips],
  templateUrl: './expense-form.html',
  styleUrl: './expense-form.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ExpenseForm {
  private readonly expenseService = inject(ExpenseService);
  private readonly toast = inject(ToastService);
  private readonly translate = inject(TranslateService);
  private readonly destroyRef = inject(DestroyRef);

  /** Caisses possibles, la boutique d'abord. */
  readonly tills = input.required<readonly StockLocationRDto[]>();
  readonly recorded = output();

  protected readonly kinds: readonly ChipOption<EntryKind>[] = [
    { value: 'EXPENSE', labelKey: 'expenses.form.kind.expense' },
    { value: 'WITHDRAWAL', labelKey: 'expenses.category.WITHDRAWAL' },
  ];
  protected readonly kind = signal<EntryKind>('EXPENSE');
  /** L'argent est remis à quelqu'un, il ne paie rien. */
  protected readonly withdrawal = computed(() => this.kind() === 'WITHDRAWAL');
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
  protected readonly paidInCash = computed(() => this.withdrawal() || this.payment() === 'CASH');
  protected readonly saving = signal(false);
  protected readonly submitted = signal(false);
  protected readonly failure = signal<string | null>(null);

  /** Le montant déjà tapé reste ; à qui l'argent est remis devient obligatoire, le motif facultatif. */
  protected setKind(kind: EntryKind): void {
    const withdrawal = kind === 'WITHDRAWAL';
    this.kind.set(kind);
    this.submitted.set(false);
    this.failure.set(null);
    const { reason, beneficiary } = this.form.controls;
    (withdrawal ? beneficiary : reason).addValidators(notBlank);
    (withdrawal ? reason : beneficiary).removeValidators(notBlank);
    reason.updateValueAndValidity();
    beneficiary.updateValueAndValidity();
    this.form.markAsUntouched();
  }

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
      .record(this.toRequest(amount, till))
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.saving.set(false)),
      )
      .subscribe({
        next: ({ queued }) => this.onRecorded(queued, amount),
        error: (error: unknown) => this.failure.set(errorMessage(error)),
      });
  }

  private toRequest(amount: number, stockLocationId: string): ExpenseWDto {
    const value = this.form.getRawValue();
    const withdrawal = this.withdrawal();
    return {
      amount,
      category: withdrawal ? 'WITHDRAWAL' : value.category,
      paymentMethod: withdrawal ? 'CASH' : value.paymentMethod,
      stockLocationId,
      reason: value.reason.trim() || this.translate.instant('expenses.form.withdrawal.reason'),
      beneficiary: value.beneficiary.trim() || null,
    };
  }

  /** Le moyen de paiement et la caisse restent : plusieurs dépenses se saisissent souvent à la suite. */
  private onRecorded(queued: boolean, amount: number): void {
    const { paymentMethod, till } = this.form.getRawValue();
    this.form.reset({ paymentMethod, till });
    this.submitted.set(false);
    this.toast.show(
      `expenses.form.${this.withdrawal() ? 'withdrawal.' : ''}${queued ? 'queued' : 'saved'}`,
      { amount: formatAriary(amount) },
      queued ? 'info' : 'success',
    );
    this.recorded.emit();
  }
}
