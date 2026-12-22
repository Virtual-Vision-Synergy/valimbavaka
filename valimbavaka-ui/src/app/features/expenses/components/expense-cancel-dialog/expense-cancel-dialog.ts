import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  afterNextRender,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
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
import { EXPENSE_REASON_MAX, ExpenseRDto } from '../../data-access/expense-models';
import { ExpenseService } from '../../data-access/expense-service';

/** Un motif fait d'espaces seuls ne motive rien : refusé comme un motif vide (le serveur applique la même règle). */
function notBlank(control: AbstractControl<string>): ValidationErrors | null {
  return control.value.trim() ? null : { required: true };
}

/**
 * Annulation motivée d'une dépense (DEP-01, administrateur) dans un <dialog> modal natif (focus piégé, Échap = fermer).
 * Le parent l'affiche avec `@if` : il s'ouvre à la création. En cas de refus du serveur (déjà annulée, journée
 * clôturée), le message reste dans le dialogue.
 */
@Component({
  selector: 'vvs-expense-cancel-dialog',
  imports: [ReactiveFormsModule, TranslatePipe],
  templateUrl: './expense-cancel-dialog.html',
  styleUrl: './expense-cancel-dialog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ExpenseCancelDialog {
  private readonly expenseService = inject(ExpenseService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  readonly expense = input.required<ExpenseRDto>();
  readonly confirmed = output<ExpenseRDto>();
  readonly cancelled = output();

  protected readonly maxLength = EXPENSE_REASON_MAX;
  protected readonly form = inject(FormBuilder).nonNullable.group({
    reason: ['', [notBlank, Validators.maxLength(EXPENSE_REASON_MAX)]],
  });
  protected readonly submitting = signal(false);
  protected readonly submitted = signal(false);
  protected readonly failure = signal<string | null>(null);

  constructor() {
    afterNextRender(() => {
      const element = this.dialog().nativeElement;
      if (typeof element.showModal === 'function') {
        element.showModal();
      } else {
        element.setAttribute('open', '');
      }
    });
  }

  protected showReasonError(): boolean {
    const reason = this.form.controls.reason;
    return reason.invalid && (reason.touched || this.submitted());
  }

  protected cancel(): void {
    if (!this.submitting()) {
      this.cancelled.emit();
    }
  }

  protected submit(): void {
    this.submitted.set(true);
    if (this.form.invalid || this.submitting()) {
      return;
    }
    this.failure.set(null);
    this.submitting.set(true);
    this.expenseService
      .cancel(this.expense().id, { reason: this.form.controls.reason.value.trim() })
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.submitting.set(false)),
      )
      .subscribe({
        next: (expense) => this.confirmed.emit(expense),
        error: (error: unknown) => this.failure.set(errorMessage(error)),
      });
  }
}
