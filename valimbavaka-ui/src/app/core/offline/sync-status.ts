import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  untracked,
} from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { Check, WifiOff } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { ConnectivityService } from './connectivity-service';
import { OutboxService } from './outbox-service';
import { Icon } from '../../shared/components/icon/icon';
import { ToastService } from '../../shared/components/toast/toast-service';
import { formatAriary } from '../../shared/pipes/ariary-pipe';

const SALES_URL = '/api/v1/sales';
const TILL_PAGE = '/pos';

/** Indicateur discret de l'état du réseau et des saisies en attente de synchronisation (SYS-02). */
@Component({
  selector: 'vvs-sync-status',
  imports: [RouterLink, TranslatePipe, Icon],
  templateUrl: './sync-status.html',
  styleUrl: './sync-status.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class SyncStatus {
  protected readonly icons = { Check, WifiOff };
  protected readonly isOnline = inject(ConnectivityService).isOnline;
  private readonly outbox = inject(OutboxService);

  protected readonly pendingCount = this.outbox.pendingCount;
  protected readonly failedCount = this.outbox.failedCount;
  protected readonly othersCount = computed(() => this.outbox.fromOthers().length);

  /** La saisie part en arrière-plan : son refus est annoncé, où que soit la personne (SYS-17). */
  constructor() {
    const toast = inject(ToastService);
    const router = inject(Router);
    effect(() => {
      if (this.outbox.lastRefusal()) {
        untracked(() => toast.show('sync.refusedToast', {}, 'warning'));
      }
    });
    effect(() => {
      const gap = this.outbox.lastGap();
      if (gap) {
        const amounts = {
          displayed: formatAriary(gap.displayed),
          recorded: formatAriary(gap.recorded),
        };
        untracked(() => toast.show('sync.amountGapToast', amounts, 'warning'));
      }
    });
    // Page rechargée pendant un envoi (VTE-16) : sans ce mot, la personne referait sa saisie. La caisse le dit
    // elle-même pour ses ventes, avec le numéro.
    effect(() => {
      const recovered = this.outbox.recovered();
      if (recovered && !(recovered.url === SALES_URL && router.url.startsWith(TILL_PAGE))) {
        untracked(() => toast.show('sync.recoveredToast', {}, 'success'));
      }
    });
  }
}
