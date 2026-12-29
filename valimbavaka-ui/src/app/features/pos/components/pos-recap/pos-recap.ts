import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { DecimalPipe } from '../../../../shared/pipes/decimal-pipe';
import { PosCart } from '../../data-access/pos-cart';
import { PosSeller } from '../../data-access/pos-models';
import { countArticles } from '../../data-access/pos-pricing';

/** Rappel du ticket dans la fenêtre de vérification (VTE-15) : à relire avec la cliente, sans rien changer. */
@Component({
  selector: 'vvs-pos-recap',
  imports: [TranslatePipe, AriaryPipe, DecimalPipe],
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
  protected readonly units = computed(() => countArticles(this.cart.priced()));
}
