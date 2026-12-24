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
  expectedCashOf,
  formatAmount,
  formatSignedAmount,
} from '../../data-access/closing-cash-state';
import { ExpenseForm } from '../../../expenses/components/expense-form/expense-form';
import { WithdrawalForm } from '../../../withdrawals/components/withdrawal-form/withdrawal-form';
import { ClosingEntryDialog } from '../closing-entry-dialog/closing-entry-dialog';

/**
 * Caisse d'un emplacement à la clôture (JR-06) : fond du matin, encaissé, attendu, compté, écart, puis fond gardé et
 * reste à remettre au chef (JR-12). Une dépense (DEP-01) ou un décaissement (DEP-02) oublié se saisit
 * d'ici, sans perdre les montants déjà tapés.
 */
@Component({
  selector: 'vvs-closing-cash-card',
  imports: [TranslatePipe, ClosingEntryDialog, ExpenseForm, WithdrawalForm],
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
  /** Une dépense ou un décaissement vient de changer les espèces attendues. */
  readonly cashChanged = output();

  /** Fourni par la page : la caisse et le stock s'enregistrent ensemble. */
  protected readonly cashState = inject(ClosingCashState);
  protected readonly amount = formatAmount;
  protected readonly signedAmount = formatSignedAmount;
  protected readonly entry = signal<'expense' | 'withdrawal' | null>(null);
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
  /** Fond du matin, sans ce que la dernière clôture devait encore remettre. */
  protected readonly openingFloat = computed(() => {
    const { openingFloat, carriedOver } = this.row().line;
    return (openingFloat ?? 0) - (carriedOver ?? 0);
  });
  protected readonly expectedCash = computed(() => expectedCashOf(this.cashState.data()));
  private readonly shownId = computed(() => this.row().line.locationId);

  protected onRecorded(): void {
    this.entry.set(null);
    this.cashChanged.emit();
  }
}
