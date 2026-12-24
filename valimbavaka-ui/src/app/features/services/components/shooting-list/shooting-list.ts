import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { StatusBadge } from '../../../../shared/components/status-badge/status-badge';
import { WhenPipe } from '../../../transfers/data-access/when-pipe';
import { ShootingRowRDto, ShootingStatus } from '../../data-access/service-models';
import { Tone } from '../../../../shared/models/tone';
import { DecimalPipe } from '../../../../shared/pipes/decimal-pipe';
import { Pagination } from '../../../../shared/components/pagination/pagination';
import { pageSlice } from '../../../../shared/utils/page-slice';

const TONES: Readonly<Record<ShootingStatus, Tone>> = {
  OUT: 'warning',
  LATE: 'danger',
  RETURNED: 'success',
};

/** Sorties de produits pour shooting (SHO-01 à SHO-03) : retour prévu, retards, réintégration. */
@Component({
  selector: 'vvs-shooting-list',
  imports: [DecimalPipe, TranslatePipe, WhenPipe, StatusBadge, Pagination],
  templateUrl: './shooting-list.html',
  styleUrl: './shooting-list.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ShootingList {
  readonly shootings = input.required<readonly ShootingRowRDto[]>();
  /** Bouton « Réintégrer » affiché seulement avec la permission `shootings.return` (SHO-02). */
  readonly canReturn = input(true);
  readonly returned = output<string>();
  protected readonly rows = pageSlice('shootings', 10, this.shootings);
  protected readonly tones = TONES;
}
