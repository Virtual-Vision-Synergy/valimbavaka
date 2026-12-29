import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { errorMessage } from '../../../../core/http/problem-detail';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { ClosingCashRDto } from '../../data-access/closing-cash-models';
import { ClosingCashRow, formatAmount } from '../../data-access/closing-cash-state';
import { DayService } from '../../data-access/day-service';

/**
 * Argent mis de côté pour le chef à la clôture (DEP-04) : la somme vient du fond gardé écrit sur la carte (JR-14), on
 * la confirme ici. Le comptage part avec elle : le serveur garde les deux, ou rien.
 */
@Component({
  selector: 'vvs-closing-preparation-form',
  imports: [TranslatePipe],
  templateUrl: './closing-preparation-form.html',
  styleUrl: './closing-preparation-form.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ClosingPreparationForm {
  private readonly dayService = inject(DayService);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);

  readonly row = input.required<ClosingCashRow>();
  /** Journée de la clôture affichée. */
  readonly date = input.required<string>();
  readonly prepared = output<ClosingCashRDto>();
  /** Le serveur a refusé, souvent parce que quelqu'un a déjà préparé : la caisse affichée est à relire (DEP-06). */
  readonly refused = output();

  protected readonly amount = formatAmount;
  protected readonly saving = signal(false);
  protected readonly failure = signal<string | null>(null);

  protected submit(event: Event): void {
    event.preventDefault();
    const { line, counted, toPrepare: amount, gap, note } = this.row();
    if (counted === null || amount <= 0 || this.saving()) {
      return;
    }
    const count = {
      locationId: line.locationId,
      counted,
      note: gap ? note.trim() || null : null,
    };
    this.failure.set(null);
    this.saving.set(true);
    this.dayService
      .prepareWithdrawal({ count, amount }, this.date())
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.saving.set(false)),
      )
      .subscribe({
        next: (cash) => {
          this.toast.show('day.close.preparation.saved', { amount: formatAmount(amount) });
          this.prepared.emit(cash);
        },
        error: (error: unknown) => {
          this.failure.set(errorMessage(error));
          this.refused.emit();
        },
      });
  }
}
