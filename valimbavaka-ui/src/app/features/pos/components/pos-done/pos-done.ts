import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  afterNextRender,
  computed,
  inject,
  input,
  output,
  viewChild,
} from '@angular/core';
import { CircleCheck, CloudOff } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthStore } from '../../../../core/auth/auth-store';
import { Icon } from '../../../../shared/components/icon/icon';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { FinishedSale } from '../../data-access/finished-sale';
import { PosLastSale } from '../pos-last-sale/pos-last-sale';

/** Vente enregistrée, dans la fenêtre de vérification (VTE-15) : monnaie à rendre, reçu, puis vente suivante. */
@Component({
  selector: 'vvs-pos-done',
  imports: [TranslatePipe, AriaryPipe, Icon, PosLastSale],
  templateUrl: './pos-done.html',
  styleUrl: './pos-done.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PosDone {
  protected readonly icons = { CircleCheck, CloudOff };
  /** Seul l'administrateur émet un avoir : le conseil en cas d'erreur n'est pas le même. */
  protected readonly canCredit = inject(AuthStore).hasPermission('invoices.credit');
  readonly finished = input.required<FinishedSale>();
  readonly next = output();
  /** Prix changé entre l'affichage et l'encaissement : la somme demandée n'était pas la bonne. */
  protected readonly adjusted = computed(
    () => this.finished().total !== this.finished().displayedTotal,
  );
  private readonly heading = viewChild.required<ElementRef<HTMLElement>>('heading');

  constructor() {
    // Le titre et non le bouton : une touche Entrée encore enfoncée passerait la monnaie à rendre.
    afterNextRender(() => this.heading().nativeElement.focus());
  }
}
