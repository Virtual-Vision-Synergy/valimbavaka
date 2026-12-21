import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ArrowRight } from 'lucide';
import { TranslatePipe } from '@ngx-translate/core';
import { Icon } from '../../../../shared/components/icon/icon';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { CommissionFollowUpRDto } from '../../../commissions/data-access/commission-models';

/** Suivi du mois de la vendeuse connectée (COM-04) : commission estimée, ventes et objectif s'il est fixé. */
@Component({
  selector: 'vvs-my-commission-card',
  imports: [RouterLink, TranslatePipe, AriaryPipe, Icon, ListState],
  templateUrl: './my-commission-card.html',
  styleUrl: './my-commission-card.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MyCommissionCard {
  protected readonly icons = { ArrowRight };
  /** Absent tant que la lecture charge. */
  readonly followUp = input<CommissionFollowUpRDto>();
  readonly failed = input(false);
  readonly retry = output();

  /** Largeur de la barre (0 à 100) ; nulle sans objectif. */
  protected readonly fill = computed(() => {
    const percent = this.followUp()?.targetProgressPercent ?? null;
    return percent === null ? null : Math.min(100, Math.max(0, percent));
  });
}
