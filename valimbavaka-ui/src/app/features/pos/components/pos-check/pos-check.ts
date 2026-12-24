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
import { TranslatePipe } from '@ngx-translate/core';
import { SalePaymentRDto } from '../../../../shared/models/commerce';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { FinishedSale } from '../../data-access/finished-sale';
import { PosCart } from '../../data-access/pos-cart';
import { PosSeller } from '../../data-access/pos-models';
import { PosDone } from '../pos-done/pos-done';
import { PosRecap } from '../pos-recap/pos-recap';

/**
 * Fenêtre de vérification avant d'enregistrer la vente (VTE-15) : articles, paiement et monnaie à relire, puis la
 * vente enregistrée. La page l'affiche avec `@if` et décide ; la fenêtre ne fait que demander.
 */
@Component({
  selector: 'vvs-pos-check',
  imports: [TranslatePipe, AriaryPipe, PosDone, PosRecap],
  templateUrl: './pos-check.html',
  styleUrl: './pos-check.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: { '(keydown)': 'onKeydown($event)' },
})
export class PosCheck {
  protected readonly cart = inject(PosCart);
  readonly sellers = input<readonly PosSeller[]>([]);
  /** Vente enregistrée ; `null` tant qu'elle reste à confirmer. */
  readonly finished = input<FinishedSale | null>(null);
  /** Action principale : enregistrer la vente, puis passer à la suivante. */
  readonly confirmed = output();
  readonly dismissed = output();

  protected readonly parts = computed<readonly SalePaymentRDto[]>(() =>
    [
      { paymentMethod: this.cart.payment(), amount: this.cart.rest() },
      ...this.cart.otherPayments(),
    ].filter((part) => part.amount > 0),
  );
  /** Paiements électroniques : l'argent doit être arrivé avant de confirmer. */
  protected readonly toVerify = computed(() =>
    this.parts()
      .map((part) => part.paymentMethod)
      .filter((method) => method !== 'CASH'),
  );
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');
  private readonly confirmButton = viewChild<ElementRef<HTMLButtonElement>>('confirmButton');

  constructor() {
    afterNextRender(() => {
      const element = this.dialog().nativeElement;
      if (typeof element.showModal === 'function') {
        element.showModal();
      } else {
        element.setAttribute('open', '');
      }
      this.confirmButton()?.nativeElement.focus();
    });
  }

  /** F12 confirme. Une touche encore enfoncée n'enregistre rien : la vente doit être relue. */
  protected onKeydown(event: KeyboardEvent): void {
    if (event.key === 'F12') {
      event.preventDefault();
      if (!event.repeat) {
        this.confirmed.emit();
      }
    } else if (event.key === 'Enter' && event.repeat) {
      event.preventDefault();
    }
  }
}
