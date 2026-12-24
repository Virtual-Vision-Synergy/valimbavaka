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
import { ServiceRecordRowRDto } from '../../data-access/service-models';
import { CANCEL_REASON_MAX } from '../../data-access/service-record-models';
import { ServiceRecordService } from '../../data-access/service-record-service';

/** Un motif fait d'espaces seuls ne motive rien : refusé comme un motif vide (le serveur applique la même règle). */
function notBlank(control: AbstractControl<string>): ValidationErrors | null {
  return control.value.trim() ? null : { required: true };
}

/**
 * Annulation motivée d'une prestation (SRV-05, administrateur) dans un <dialog> modal natif (focus piégé, Échap =
 * fermer). Le parent l'affiche avec `@if` : il s'ouvre à la création. En cas de refus du serveur (déjà annulée,
 * journée clôturée), le message reste dans le dialogue.
 */
@Component({
  selector: 'vvs-service-cancel-dialog',
  imports: [ReactiveFormsModule, TranslatePipe],
  templateUrl: './service-cancel-dialog.html',
  styleUrl: './service-cancel-dialog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ServiceCancelDialog {
  private readonly serviceRecords = inject(ServiceRecordService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  readonly service = input.required<ServiceRecordRowRDto>();
  readonly confirmed = output();
  readonly cancelled = output();

  protected readonly maxLength = CANCEL_REASON_MAX;
  protected readonly form = inject(FormBuilder).nonNullable.group({
    reason: ['', [notBlank, Validators.maxLength(CANCEL_REASON_MAX)]],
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
    this.serviceRecords
      .cancel(this.service().id, { reason: this.form.controls.reason.value.trim() })
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.submitting.set(false)),
      )
      .subscribe({
        next: () => this.confirmed.emit(),
        error: (error: unknown) => this.failure.set(errorMessage(error)),
      });
  }
}
