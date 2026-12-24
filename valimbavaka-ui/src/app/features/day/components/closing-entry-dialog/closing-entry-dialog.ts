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

/** Fenêtre d'une saisie faite sans quitter la clôture : dépense (DEP-01) ou décaissement (DEP-02), projeté dedans. */
@Component({
  selector: 'vvs-closing-entry-dialog',
  imports: [TranslatePipe],
  templateUrl: './closing-entry-dialog.html',
  styleUrl: './closing-entry-dialog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ClosingEntryDialog {
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  /** Identifiant du titre du formulaire affiché. */
  readonly labelledBy = input.required<string>();
  readonly closed = output();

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
