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
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { errorMessage } from '../../../../core/http/problem-detail';
import {
  CANCELLATION_REASON_MAX,
  DeliveryOrderRDto,
  DeliveryRDto,
} from '../../data-access/delivery-models';
import { DeliveryService } from '../../data-access/delivery-service';
import { openDialog } from '../../data-access/open-dialog';

/**
 * Annulation motivée d'une commande à préparer (LIV-09, administrateur). Le parent l'affiche avec `@if` : la boîte
 * s'ouvre à la création. Un refus du serveur (déjà livrée, déjà annulée) reste affiché dans la boîte.
 */
@Component({
  selector: 'vvs-delivery-cancel-dialog',
  imports: [ReactiveFormsModule, TranslatePipe],
  templateUrl: './delivery-cancel-dialog.html',
  styleUrl: './delivery-cancel-dialog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DeliveryCancelDialog {
  private readonly deliveryService = inject(DeliveryService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  readonly delivery = input.required<DeliveryRDto>();
  readonly confirmed = output<DeliveryOrderRDto>();
  readonly dismissed = output();

  protected readonly maxLength = CANCELLATION_REASON_MAX;
  /** Un motif fait d'espaces ne motive rien : refusé comme un motif vide (même règle que le serveur). */
  protected readonly form = inject(FormBuilder).nonNullable.group({
    reason: [
      '',
      [
        Validators.pattern(/\S/),
        Validators.required,
        Validators.maxLength(CANCELLATION_REASON_MAX),
      ],
    ],
    goodsLeft: [false],
  });
  protected readonly submitting = signal(false);
  protected readonly submitted = signal(false);
  protected readonly failure = signal<string | null>(null);

  constructor() {
    afterNextRender(() => openDialog(this.dialog().nativeElement));
  }

  protected showReasonError(): boolean {
    const reason = this.form.controls.reason;
    return reason.invalid && (reason.touched || this.submitted());
  }

  protected close(): void {
    if (!this.submitting()) {
      this.dismissed.emit();
    }
  }

  protected submit(): void {
    this.submitted.set(true);
    if (this.form.invalid || this.submitting()) {
      return;
    }
    const { reason, goodsLeft } = this.form.getRawValue();
    this.failure.set(null);
    this.submitting.set(true);
    this.deliveryService
      .cancelOrder(this.delivery().id, { reason: reason.trim(), goodsLeft })
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.submitting.set(false)),
      )
      .subscribe({
        next: (order) => this.confirmed.emit(order),
        error: (error: unknown) => this.failure.set(errorMessage(error)),
      });
  }
}
