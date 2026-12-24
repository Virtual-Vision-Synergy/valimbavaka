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
import { WITHDRAWAL_REASON_MAX, WithdrawalRDto } from '../../data-access/withdrawal-models';
import { WithdrawalService } from '../../data-access/withdrawal-service';

/** Un motif fait d'espaces seuls ne motive rien : refusé comme un motif vide (le serveur applique la même règle). */
function notBlank(control: AbstractControl<string>): ValidationErrors | null {
  return control.value.trim() ? null : { required: true };
}

/**
 * Annulation motivée d'un décaissement (DEP-02, administrateur) dans un <dialog> modal natif (focus piégé, Échap =
 * fermer). Le parent l'affiche avec `@if` : il s'ouvre à la création. En cas de refus du serveur (déjà annulé, journée
 * clôturée), le message reste dans le dialogue.
 */
@Component({
  selector: 'vvs-withdrawal-cancel-dialog',
  imports: [ReactiveFormsModule, TranslatePipe],
  templateUrl: './withdrawal-cancel-dialog.html',
  styleUrl: './withdrawal-cancel-dialog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class WithdrawalCancelDialog {
  private readonly withdrawalService = inject(WithdrawalService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  readonly withdrawal = input.required<WithdrawalRDto>();
  readonly confirmed = output<WithdrawalRDto>();
  readonly cancelled = output();

  protected readonly maxLength = WITHDRAWAL_REASON_MAX;
  protected readonly form = inject(FormBuilder).nonNullable.group({
    reason: ['', [notBlank, Validators.maxLength(WITHDRAWAL_REASON_MAX)]],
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
    this.withdrawalService
      .cancel(this.withdrawal().id, { reason: this.form.controls.reason.value.trim() })
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.submitting.set(false)),
      )
      .subscribe({
        next: (withdrawal) => this.confirmed.emit(withdrawal),
        error: (error: unknown) => this.failure.set(errorMessage(error)),
      });
  }
}
