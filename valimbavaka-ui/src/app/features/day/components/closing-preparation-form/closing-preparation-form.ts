import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  OnInit,
  computed,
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
import {
  ClosingCashRow,
  formatAmount,
  openingFloatOf,
  toAmount,
} from '../../data-access/closing-cash-state';
import { DayService } from '../../data-access/day-service';

/**
 * Argent mis de côté pour le chef à la clôture (DEP-04) : une seule somme, proposée pour que le fond du matin reste.
 * Le fond de demain s'affiche pendant la saisie. Le comptage part avec elle : le serveur garde les deux, ou rien.
 */
@Component({
  selector: 'vvs-closing-preparation-form',
  imports: [TranslatePipe],
  templateUrl: './closing-preparation-form.html',
  styleUrl: './closing-preparation-form.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ClosingPreparationForm implements OnInit {
  private readonly dayService = inject(DayService);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);

  readonly row = input.required<ClosingCashRow>();
  /** Journée de la clôture affichée. */
  readonly date = input.required<string>();
  readonly prepared = output<ClosingCashRDto>();

  protected readonly amount = formatAmount;
  protected readonly counted = computed(() => this.row().counted ?? 0);
  protected readonly text = signal('');
  protected readonly submitted = signal(false);
  protected readonly saving = signal(false);
  protected readonly failure = signal<string | null>(null);
  /** Clé du message d'erreur ; `null` si la somme peut être préparée. */
  protected readonly error = computed(() => {
    const value = toAmount(this.text());
    if (value === null || value === 0) {
      return 'day.close.preparation.amountInvalid';
    }
    return value > this.counted() ? 'day.close.preparation.tooMuch' : null;
  });
  /** Une somme trop grande se dit tout de suite ; un champ vide, seulement à la validation. */
  protected readonly shownError = computed(() =>
    this.submitted() || this.text().trim() ? this.error() : null,
  );
  protected readonly kept = computed(() =>
    this.error() ? null : Math.round((this.counted() - (toAmount(this.text()) ?? 0)) * 100) / 100,
  );

  ngOnInit(): void {
    const suggested = this.counted() - openingFloatOf(this.row().line);
    if (suggested > 0) {
      this.text.set(String(Math.round(suggested * 100) / 100));
    }
  }

  protected submit(event: Event): void {
    event.preventDefault();
    this.submitted.set(true);
    const amount = toAmount(this.text());
    if (this.error() || amount === null || this.saving()) {
      return;
    }
    const { line, gap, note } = this.row();
    const count = {
      locationId: line.locationId,
      counted: this.counted(),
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
        error: (error: unknown) => this.failure.set(errorMessage(error)),
      });
  }
}
