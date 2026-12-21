import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  afterNextRender,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { ProductRangeRDto } from '../../../referential/data-access/referential-models';

/**
 * Choix de la nouvelle gamme d'une sélection d'articles (ART-05), dans un <dialog> modal natif (focus piégé,
 * Échap = annuler). Le parent l'affiche avec `@if` et rend le focus au bouton d'origine à la fermeture.
 */
@Component({
  selector: 'vvs-range-change-dialog',
  imports: [TranslatePipe],
  templateUrl: './range-change-dialog.html',
  styleUrl: './range-change-dialog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RangeChangeDialog {
  readonly ranges = input.required<readonly ProductRangeRDto[]>();
  readonly count = input.required<number>();
  readonly busy = input(false);
  readonly confirmed = output<string>();
  readonly cancelled = output();

  protected readonly rangeId = signal('');
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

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

  protected submit(): void {
    if (this.rangeId() && !this.busy()) {
      this.confirmed.emit(this.rangeId());
    }
  }
}
