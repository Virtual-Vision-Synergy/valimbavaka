import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { MapPin } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { Icon } from '../../../../shared/components/icon/icon';
import { StatusBadge } from '../../../../shared/components/status-badge/status-badge';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { ShortDatePipe } from '../../../../shared/pipes/short-date-pipe';
import { paidKey } from '../../data-access/delivery-mapping';
import { DeliveryRDto } from '../../data-access/delivery-models';

/** Carte d'une commande dans sa colonne de statut (LIV-01) ; sélectionnable pour le détail. */
@Component({
  selector: 'vvs-delivery-card',
  imports: [TranslatePipe, AriaryPipe, ShortDatePipe, Icon, StatusBadge],
  templateUrl: './delivery-card.html',
  styleUrl: './delivery-card.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DeliveryCard {
  protected readonly icons = { MapPin };
  readonly delivery = input.required<DeliveryRDto>();
  readonly selected = input(false);
  readonly picked = output<string>();

  /** Clé + paramètres de la mention en bas de carte, selon le statut. */
  protected readonly footer = computed(() => {
    const delivery = this.delivery();
    switch (delivery.status) {
      case 'TO_PREPARE':
        // Commande lue sur l'API (LIV-01) : pas de canal connu, on montre sa place dans la tournée.
        return delivery.channel
          ? { key: `sales.channel.${delivery.channel}`, params: {}, tone: 'muted' }
          : this.stopFooter('muted');
      case 'ON_ROUND':
        return this.stopFooter('info');
      case 'DELIVERED':
        return {
          key: delivery.prepaid ? 'deliveries.card.prepaid' : paidKey(delivery),
          params: {},
          tone: 'success',
        };
      case 'FAILED':
        return {
          key: `deliveries.reason.${delivery.failureReason ?? 'OTHER'}`,
          params: {},
          tone: 'danger',
        };
      case 'CANCELLED':
        return { key: 'deliveries.status.CANCELLED', params: {}, tone: 'muted' };
    }
  });

  private stopFooter(tone: string): { key: string; params: Record<string, number>; tone: string } {
    return {
      key: 'deliveries.card.stop',
      params: { stop: this.delivery().stop ?? 0 },
      tone,
    };
  }
}
