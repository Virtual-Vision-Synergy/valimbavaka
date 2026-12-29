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
import { AriaryPipe, formatAriary } from '../../../../shared/pipes/ariary-pipe';
import { toAmount } from '../../../day/data-access/closing-float';
import { StockLocationRDto } from '../../../referential/data-access/referential-models';
import {
  WITHDRAWAL_BENEFICIARY_MAX,
  WITHDRAWAL_REASON_MAX,
} from '../../data-access/withdrawal-models';
import { WithdrawalService } from '../../data-access/withdrawal-service';

function positiveAmount(control: AbstractControl<string>): ValidationErrors | null {
  return (toAmount(control.value) ?? 0) > 0 ? null : { amount: true };
}

/** Un nom fait d'espaces seuls est refusé, comme par le serveur. */
function notBlank(control: AbstractControl<string>): ValidationErrors | null {
  return control.value.trim() ? null : { required: true };
}

/** Presque toujours le propriétaire : le nom est proposé, il se change. */
const USUAL_BENEFICIARY = 'Le chef';

/**
 * Saisie d'un décaissement (DEP-02) : des espèces de la caisse remises à quelqu'un, sur la journée du jour. Les espèces
 * de la caisse, quand elles sont connues, se prennent d'un geste. En cas de refus (journée fermée…), la saisie reste.
 */
@Component({
  selector: 'vvs-withdrawal-form',
  imports: [ReactiveFormsModule, TranslatePipe, AriaryPipe],
  templateUrl: './withdrawal-form.html',
  styleUrl: './withdrawal-form.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class WithdrawalForm {
  private readonly withdrawalService = inject(WithdrawalService);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);

  /** Caisses possibles, la boutique d'abord. */
  readonly tills = input.required<readonly StockLocationRDto[]>();
  /** Espèces attendues par caisse ; vide quand elles ne sont pas connues (hors ligne, journée fermée). */
  readonly cash = input<ReadonlyMap<string, number>>(new Map());
  /** Argent déjà préparé par caisse (DEP-04) : il se confirme, il ne se saisit pas une deuxième fois. */
  readonly prepared = input<ReadonlyMap<string, number>>(new Map());
  /** Le serveur a refusé : les montants affichés sont peut-être dépassés, la page les relit (DEP-06). */
  readonly refused = output();
  readonly recorded = output();

  protected readonly reasonMax = WITHDRAWAL_REASON_MAX;
  protected readonly beneficiaryMax = WITHDRAWAL_BENEFICIARY_MAX;
  protected readonly form = inject(FormBuilder).nonNullable.group({
    amount: ['', [positiveAmount]],
    till: [''],
    beneficiary: [USUAL_BENEFICIARY, [notBlank, Validators.maxLength(WITHDRAWAL_BENEFICIARY_MAX)]],
    reason: ['', [Validators.maxLength(WITHDRAWAL_REASON_MAX)]],
  });
  private readonly till = toSignal(this.form.controls.till.valueChanges, { initialValue: '' });
  private readonly amount = toSignal(this.form.controls.amount.valueChanges, { initialValue: '' });
  private readonly tillId = computed(() => this.till() || (this.tills().at(0)?.id ?? ''));
  /** Espèces de la caisse choisie, d'après les ventes et ce qui en est déjà sorti. */
  protected readonly tillCash = computed(() => {
    const cash = this.cash().get(this.tillId());
    return cash === undefined ? null : Math.max(0, cash);
  });
  protected readonly tillPrepared = computed(() => this.prepared().get(this.tillId()) ?? 0);
  /** Un montant plus grand que la caisse est signalé, pas refusé : le tiroir a raison sur l'application. */
  protected readonly tooMuch = computed(
    () => (toAmount(this.amount()) ?? 0) > (this.tillCash() ?? 0),
  );
  protected readonly saving = signal(false);
  protected readonly submitted = signal(false);
  protected readonly failure = signal<string | null>(null);

  protected showError(name: 'amount' | 'reason' | 'beneficiary'): boolean {
    const control = this.form.controls[name];
    return control.invalid && (control.touched || this.submitted());
  }

  protected takeAll(available: number): void {
    this.form.controls.amount.setValue(String(available));
  }

  protected submit(): void {
    this.submitted.set(true);
    const value = this.form.getRawValue();
    const amount = toAmount(value.amount);
    const till = value.till || this.tills().at(0)?.id;
    if (this.form.invalid || this.saving() || amount === null || !till) {
      return;
    }
    this.failure.set(null);
    this.saving.set(true);
    this.withdrawalService
      .record({
        amount,
        stockLocationId: till,
        beneficiary: value.beneficiary.trim(),
        reason: value.reason.trim() || null,
      })
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.saving.set(false)),
      )
      .subscribe({
        next: ({ queued }) => this.onRecorded(queued, amount),
        error: (error: unknown) => {
          this.failure.set(errorMessage(error));
          this.refused.emit();
        },
      });
  }

  private onRecorded(queued: boolean, amount: number): void {
    this.form.reset({ till: this.form.getRawValue().till });
    this.submitted.set(false);
    this.toast.show(
      queued ? 'withdrawals.form.queued' : 'withdrawals.form.saved',
      { amount: formatAriary(amount) },
      queued ? 'info' : 'success',
    );
    this.recorded.emit();
  }
}
