import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { DecimalPipe } from '../../../../shared/pipes/decimal-pipe';
import { DeliveryArticle } from '../../data-access/delivery-models';

/** Articles d'une commande, un par ligne : « 2 × Savon noir » (JR-10). */
@Component({
  selector: 'vvs-delivery-articles',
  imports: [TranslatePipe, DecimalPipe],
  templateUrl: './delivery-articles.html',
  styleUrl: './delivery-articles.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DeliveryArticles {
  readonly articles = input.required<readonly DeliveryArticle[]>();
}
