import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { PosCart } from '../../data-access/pos-cart';
import { PosSeller } from '../../data-access/pos-models';

/** Rappel du ticket dans la fenêtre de vérification (VTE-15) : à relire avec la cliente, sans rien changer. */
@Component({
  selector: 'vvs-pos-recap',
  imports: [TranslatePipe, AriaryPipe],
  templateUrl: './pos-recap.html',
  styleUrl: './pos-recap.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PosRecap {
  protected readonly cart = inject(PosCart);
  readonly sellers = input<readonly PosSeller[]>([]);
  protected readonly sellerName = computed(
    () => this.sellers().find((seller) => seller.id === this.cart.seller())?.name ?? '',
  );
  protected readonly units = computed(() =>
    this.cart.priced().reduce((sum, line) => sum + line.quantity, 0),
  );
}
