import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  OnInit,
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
import { ShortDatePipe } from '../../../../shared/pipes/short-date-pipe';
import { toAmount } from '../../../day/data-access/closing-cash-state';
import { WITHDRAWAL_BENEFICIARY_MAX, WithdrawalRDto } from '../../data-access/withdrawal-models';
import { WithdrawalService } from '../../data-access/withdrawal-service';

/**
 * Remise d'un décaissement préparé (DEP-04, administrateur). Le montant reçu se compte et se tape, il n'est jamais
 * proposé : une différence s'affiche tout de suite et devient un écart à vérifier. Le parent l'affiche avec `@if`.
 */
@Component({
  selector: 'vvs-withdrawal-confirm-dialog',
  imports: [TranslatePipe, AriaryPipe, ShortDatePipe],
  templateUrl: './withdrawal-confirm-dialog.html',
  styleUrl: './withdrawal-confirm-dialog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class WithdrawalConfirmDialog implements OnInit {
  private readonly withdrawalService = inject(WithdrawalService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  readonly withdrawal = input.required<WithdrawalRDto>();
  readonly confirmed = output<WithdrawalRDto>();
  readonly closed = output();

  protected readonly beneficiaryMax = WITHDRAWAL_BENEFICIARY_MAX;
  protected readonly receivedText = signal('');
  protected readonly beneficiary = signal('');
  protected readonly received = computed(() => toAmount(this.receivedText()));
  /** Reçu − préparé ; `null` tant que le montant n'est pas lisible. */
  protected readonly difference = computed(() => {
    const received = this.received();
    return received === null ? null : Math.round((received - this.withdrawal().amount) * 100) / 100;
  });
  protected readonly missing = computed(() => Math.max(0, -(this.difference() ?? 0)));
  protected readonly extra = computed(() => Math.max(0, this.difference() ?? 0));
  protected readonly submitted = signal(false);
  protected readonly submitting = signal(false);
  protected readonly failure = signal<string | null>(null);
  protected readonly receivedInvalid = computed(
    () => (this.submitted() || !!this.receivedText().trim()) && this.received() === null,
  );
  protected readonly beneficiaryInvalid = computed(() => {
    const name = this.beneficiary().trim();
    return !name || name.length > WITHDRAWAL_BENEFICIARY_MAX;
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

  ngOnInit(): void {
    this.beneficiary.set(this.withdrawal().beneficiary);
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
    if (received === null || this.beneficiaryInvalid() || this.submitting()) {
      return;
    }
    this.failure.set(null);
    this.submitting.set(true);
    this.withdrawalService
      .confirm(this.withdrawal().id, { received, beneficiary: this.beneficiary().trim() })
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
