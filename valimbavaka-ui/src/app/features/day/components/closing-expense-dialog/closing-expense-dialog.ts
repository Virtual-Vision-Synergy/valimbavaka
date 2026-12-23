import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  afterNextRender,
  input,
  output,
  viewChild,
} from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { ExpenseForm } from '../../../expenses/components/expense-form/expense-form';
import { StockLocationRDto } from '../../../referential/data-access/referential-models';

/** Saisie d'une dépense interne (DEP-01) sans quitter la clôture. */
@Component({
  selector: 'vvs-closing-expense-dialog',
  imports: [TranslatePipe, ExpenseForm],
  templateUrl: './closing-expense-dialog.html',
  styleUrl: './closing-expense-dialog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ClosingExpenseDialog {
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  readonly tills = input.required<readonly StockLocationRDto[]>();
  readonly closed = output();
  readonly recorded = output();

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
}
