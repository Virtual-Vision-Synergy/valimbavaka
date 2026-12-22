import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { DecimalPipe } from '../../../../shared/pipes/decimal-pipe';
import { SaleDaySummaryRDto } from '../../data-access/sales-models';

/** Tout ce qui a été vendu dans la journée, article par article (VTE-07) ; le bloc se replie. */
@Component({
  selector: 'vvs-sold-articles',
  imports: [TranslatePipe, AriaryPipe, DecimalPipe],
  templateUrl: './sold-articles.html',
  styleUrl: './sold-articles.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SoldArticles {
  readonly summary = input.required<SaleDaySummaryRDto>();
}
