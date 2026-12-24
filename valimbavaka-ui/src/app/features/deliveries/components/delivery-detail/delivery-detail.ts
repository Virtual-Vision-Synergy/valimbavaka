import { ChangeDetectionStrategy, Component, computed, inject, input, output } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { AuthStore } from '../../../../core/auth/auth-store';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { StatusBadge } from '../../../../shared/components/status-badge/status-badge';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { ShortDatePipe } from '../../../../shared/pipes/short-date-pipe';
import { DeliveryArticles } from '../delivery-articles/delivery-articles';
import { eventTime, paidKey } from '../../data-access/delivery-mapping';
import { DeliveryRDto } from '../../data-access/delivery-models';
import { DeliveryService } from '../../data-access/delivery-service';
import { DELIVERY_EVENT_TONES, DELIVERY_STATUS_TONES } from '../../data-access/delivery-tones';

/**
 * Détail d'une commande (LIV-06) : client, tournée, montant et historique lu sur l'API (une étape par ligne du
 * journal, avec son heure et son auteur). L'administrateur y modifie ou annule une commande à préparer (LIV-09).
 */
@Component({
  selector: 'vvs-delivery-detail',
  imports: [
    DeliveryArticles,
    RouterLink,
    TranslatePipe,
    AriaryPipe,
    ShortDatePipe,
    StatusBadge,
    ListState,
  ],
  templateUrl: './delivery-detail.html',
  styleUrl: './delivery-detail.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class DeliveryDetail {
  private readonly deliveryService = inject(DeliveryService);
  private readonly authStore = inject(AuthStore);

  readonly delivery = input.required<DeliveryRDto>();
  readonly editRequested = output();
  readonly cancelRequested = output();

  protected readonly canUpdate = computed(() => this.allows('deliveries.update'));
  protected readonly canCancel = computed(() => this.allows('deliveries.cancel'));

  protected readonly history = rxResource({
    // La commande relue après une modification est un nouvel objet : son historique est relu avec elle.
    params: () => this.delivery(),
    stream: ({ params }) => this.deliveryService.history(params.id),
  });
  protected readonly statusTones = DELIVERY_STATUS_TONES;
  protected readonly eventTones = DELIVERY_EVENT_TONES;
  protected readonly eventTime = eventTime;
  protected readonly paidKey = paidKey;

  private allows(permission: string): boolean {
    return this.delivery().status === 'TO_PREPARE' && this.authStore.hasPermission(permission);
  }
}
