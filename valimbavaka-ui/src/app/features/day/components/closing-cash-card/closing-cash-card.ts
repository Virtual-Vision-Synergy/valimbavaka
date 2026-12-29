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
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { errorMessage } from '../../../../core/http/problem-detail';
import { StatusBadge } from '../../../../shared/components/status-badge/status-badge';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { ClosingCashRDto } from '../../data-access/closing-cash-models';
import {
  ClosingCashRow,
  ClosingCashState,
  expectedCashOf,
  formatAmount,
  formatSignedAmount,
  openingFloatOf,
  preparedCashOf,
} from '../../data-access/closing-cash-state';
import { ExpenseForm } from '../../../expenses/components/expense-form/expense-form';
import { WithdrawalForm } from '../../../withdrawals/components/withdrawal-form/withdrawal-form';
import { WITHDRAWAL_TONES } from '../../../withdrawals/data-access/withdrawal-models';
import { DayService } from '../../data-access/day-service';
import { ClosingEntryDialog } from '../closing-entry-dialog/closing-entry-dialog';
import { ClosingPreparationForm } from '../closing-preparation-form/closing-preparation-form';

/**
 * Caisse d'un emplacement à la clôture (JR-06) : fond du matin, encaissé, attendu, compté, écart, fond gardé pour
 * demain (JR-14), puis l'argent préparé pour le chef (DEP-04). Une dépense (DEP-01) ou un décaissement (DEP-02) oublié
 * se saisit d'ici, sans perdre les montants déjà tapés.
 */
@Component({
  selector: 'vvs-closing-cash-card',
  imports: [
    TranslatePipe,
    StatusBadge,
    ClosingEntryDialog,
    ClosingPreparationForm,
    ExpenseForm,
    WithdrawalForm,
  ],
  templateUrl: './closing-cash-card.html',
  styleUrl: './closing-cash-card.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ClosingCashCard {
  readonly row = input.required<ClosingCashRow>();
  readonly locked = input(false);
  readonly saving = input(false);
  readonly canSpend = input(false);
  readonly canWithdraw = input(false);
  readonly canPrepare = input(false);
  /** Journée plus ancienne à clôturer avant de préparer quoi que ce soit (JR-15) ; vide si aucune. */
  readonly blockingDay = input('');
  /** Une dépense ou un décaissement vient de changer les espèces attendues. */
  readonly cashChanged = output();
  /** Caisse relue par le serveur après une préparation ou son annulation. */
  readonly cashSaved = output<ClosingCashRDto>();

  /** Fourni par la page : la caisse et le stock s'enregistrent ensemble. */
  protected readonly cashState = inject(ClosingCashState);
  private readonly dayService = inject(DayService);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);
  protected readonly amount = formatAmount;
  protected readonly signedAmount = formatSignedAmount;
  protected readonly entry = signal<'expense' | 'withdrawal' | 'preparation' | null>(null);
  protected readonly cancelling = signal(false);
  protected readonly cancelFailure = signal<string | null>(null);
  protected readonly preparationTones = WITHDRAWAL_TONES;
  /** Pourquoi le champ est vide alors que la caisse a déjà été comptée. */
  protected readonly recount = computed(() => {
    return this.row().line.status === 'MOVED' ? 'day.close.cash.MOVED' : null;
  });
  /** Caisse affichée d'abord : c'est elle que le formulaire propose. */
  protected readonly tills = computed(() =>
    this.cashState
      .rows()
      .map(({ line }) => ({ id: line.locationId, code: line.code, label: line.label }))
      .sort((a, b) => Number(b.id === this.shownId()) - Number(a.id === this.shownId())),
  );
  protected readonly openingFloat = computed(() => openingFloatOf(this.row().line));
  /** Décaissements du jour, sans l'argent remis en caisse, montré sur sa propre ligne. */
  protected readonly handedOver = computed(() => {
    const { withdrawals, returned } = this.row().line;
    return (withdrawals ?? 0) + (returned ?? 0);
  });
  /** On ne prépare que ce qui dépasse le fond gardé : le bouton attend les deux montants. */
  protected readonly preparable = computed(
    () => this.row().toPrepare > 0 && !this.saving() && !this.blockingDay(),
  );
  protected readonly expectedCash = computed(() => expectedCashOf(this.cashState.data()));
  protected readonly preparedCash = computed(() => preparedCashOf(this.cashState.data()));
  private readonly shownId = computed(() => this.row().line.locationId);

  protected onRecorded(): void {
    this.entry.set(null);
    this.cashChanged.emit();
  }

  protected onPrepared(cash: ClosingCashRDto): void {
    this.entry.set(null);
    this.cancelFailure.set(null);
    this.cashSaved.emit(cash);
  }

  /** Rien n'est perdu : l'argent reste compté dans la caisse, on peut préparer une autre somme. */
  protected cancelPreparation(): void {
    const date = this.cashState.data()?.businessDate;
    if (this.cancelling() || !date) {
      return;
    }
    this.cancelling.set(true);
    this.cancelFailure.set(null);
    this.dayService
      .cancelPreparation(this.shownId(), date)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.cancelling.set(false)),
      )
      .subscribe({
        next: (cash) => {
          this.toast.show('day.close.preparation.cancelled');
          this.cashSaved.emit(cash);
        },
        error: (error: unknown) => {
          this.cancelFailure.set(errorMessage(error));
          this.cashChanged.emit();
        },
      });
  }
}
