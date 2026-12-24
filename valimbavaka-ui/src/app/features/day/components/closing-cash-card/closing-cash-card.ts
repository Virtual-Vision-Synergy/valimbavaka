import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import {
  ClosingCashRow,
  ClosingCashState,
  formatAmount,
  formatSignedAmount,
} from '../../data-access/closing-cash-state';
import { ClosingExpenseDialog } from '../closing-expense-dialog/closing-expense-dialog';

/**
 * Caisse d'un emplacement à la clôture (JR-06) : fond du matin, attendu, compté, écart, puis fond laissé pour le
 * lendemain. Une dépense oubliée se saisit d'ici (DEP-01), sans perdre les montants déjà tapés.
 */
@Component({
  selector: 'vvs-closing-cash-card',
  imports: [TranslatePipe, ClosingExpenseDialog],
  templateUrl: './closing-cash-card.html',
  styleUrl: './closing-cash-card.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ClosingCashCard {
  readonly row = input.required<ClosingCashRow>();
  readonly locked = input(false);
  readonly saving = input(false);
  readonly canSpend = input(false);
  readonly expenseRecorded = output();

  /** Fourni par la page : la caisse et le stock s'enregistrent ensemble. */
  protected readonly cashState = inject(ClosingCashState);
  protected readonly amount = formatAmount;
  protected readonly signedAmount = formatSignedAmount;
  protected readonly spending = signal(false);
  /** Pourquoi le champ est vide alors que la caisse a déjà été comptée. */
  protected readonly recount = computed(() => {
    const { status } = this.row().line;
    return status === 'RECOUNT' || status === 'MOVED' ? `day.close.cash.${status}` : null;
  });
  /** Caisse affichée d'abord : c'est elle que le formulaire propose. */
  protected readonly tills = computed(() =>
    this.cashState
      .rows()
      .map(({ line }) => ({ id: line.locationId, code: line.code, label: line.label }))
      .sort((a, b) => Number(b.id === this.shownId()) - Number(a.id === this.shownId())),
  );
  private readonly shownId = computed(() => this.row().line.locationId);

  protected onRecorded(): void {
    this.spending.set(false);
    this.expenseRecorded.emit();
  }
}
