import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  afterNextRender,
  computed,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { errorMessage } from '../../../../core/http/problem-detail';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { toAmount } from '../../../day/data-access/closing-float';
import { WITHDRAWAL_REASON_MAX, WithdrawalRDto } from '../../data-access/withdrawal-models';
import { WithdrawalService } from '../../data-access/withdrawal-service';

/**
 * Montant reçu mal tapé à la remise (DEP-05, administrateur), même après la clôture : le bon montant et un motif.
 * L'effet sur l'écart à vérifier se lit avant d'enregistrer. Le parent l'affiche avec `@if`.
 */
@Component({
  selector: 'vvs-withdrawal-correct-dialog',
  imports: [TranslatePipe, AriaryPipe],
  templateUrl: './withdrawal-correct-dialog.html',
  styleUrl: './withdrawal-correct-dialog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class WithdrawalCorrectDialog {
  private readonly withdrawalService = inject(WithdrawalService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  readonly withdrawal = input.required<WithdrawalRDto>();
  readonly corrected = output<WithdrawalRDto>();
  readonly closed = output();

  protected readonly reasonMax = WITHDRAWAL_REASON_MAX;
  protected readonly receivedText = signal('');
  protected readonly reason = signal('');
  protected readonly received = computed(() => toAmount(this.receivedText()));
  protected readonly unchanged = computed(
    () => this.received() !== null && this.received() === this.withdrawal().receivedAmount,
  );
  /** Reçu − préparé ; `null` tant que le nouveau montant n'est pas bon à enregistrer. */
  protected readonly difference = computed(() => {
    const received = this.received();
    return received === null || this.unchanged()
      ? null
      : Math.round((received - this.withdrawal().amount) * 100) / 100;
  });
  protected readonly gap = computed(() => Math.abs(this.difference() ?? 0));
  protected readonly submitted = signal(false);
  protected readonly submitting = signal(false);
  protected readonly failure = signal<string | null>(null);
  protected readonly receivedInvalid = computed(
    () => (this.submitted() || !!this.receivedText().trim()) && this.received() === null,
  );
  protected readonly reasonInvalid = computed(() => {
    const reason = this.reason().trim();
    return !reason || reason.length > WITHDRAWAL_REASON_MAX;
  });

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

  protected close(): void {
    if (!this.submitting()) {
      this.closed.emit();
    }
  }

  protected submit(event: Event): void {
    event.preventDefault();
    this.submitted.set(true);
    const received = this.received();
    if (received === null || this.unchanged() || this.reasonInvalid() || this.submitting()) {
      return;
    }
    this.failure.set(null);
    this.submitting.set(true);
    this.withdrawalService
      .correct(this.withdrawal().id, { received, reason: this.reason().trim() })
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.submitting.set(false)),
      )
      .subscribe({
        next: (withdrawal) => this.corrected.emit(withdrawal),
        error: (error: unknown) => this.failure.set(errorMessage(error)),
      });
  }
}
