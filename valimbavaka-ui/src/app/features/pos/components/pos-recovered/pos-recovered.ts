import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  output,
} from '@angular/core';
import { CircleCheck, Clock, X } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { OutboxService } from '../../../../core/offline/outbox-service';
import { Icon } from '../../../../shared/components/icon/icon';
import { formatAriary } from '../../../../shared/pipes/ariary-pipe';
import { SaleRDto } from '../../data-access/pos-models';
import { SALES_URL } from '../../data-access/pos-service';

/**
 * Page rechargée pendant l'envoi d'une vente (VTE-16) : dit que la vente part toute seule, puis qu'elle est
 * enregistrée, avec son numéro, pour que personne ne la ressaisisse. Rien ne s'affiche le reste du temps.
 */
@Component({
  selector: 'vvs-pos-recovered',
  imports: [TranslatePipe, Icon],
  templateUrl: './pos-recovered.html',
  styleUrl: './pos-recovered.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PosRecovered {
  private readonly outbox = inject(OutboxService);

  protected readonly icons = { CircleCheck, Clock, X };
  /** La vente vient d'être retrouvée au serveur : le stock affiché date peut-être d'avant. */
  readonly recorded = output<void>();

  protected readonly sending = computed(() =>
    this.outbox.pending().find((entry) => entry.sending && entry.url === SALES_URL),
  );
  protected readonly sale = computed(() => {
    const recovered = this.outbox.recovered();
    return recovered?.url === SALES_URL ? (recovered.body as SaleRDto) : null;
  });
  protected readonly amount = computed(() => {
    const amount = this.sale()?.total ?? this.sending()?.summary?.amount;
    return amount === undefined ? '' : formatAriary(amount);
  });

  constructor() {
    effect(() => {
      if (this.sale()) {
        this.recorded.emit();
      }
    });
  }

  protected close(): void {
    this.outbox.forgetRecovered();
  }
}
