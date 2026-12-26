import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { ShortDatePipe } from '../../../../shared/pipes/short-date-pipe';
import { WithdrawalRDto } from '../../data-access/withdrawal-models';

/** Argent préparé aux clôtures, pas encore confirmé (DEP-04) : combien, depuis quand, préparé par qui. */
@Component({
  selector: 'vvs-pending-withdrawals',
  imports: [TranslatePipe, AriaryPipe, ShortDatePipe],
  templateUrl: './pending-withdrawals.html',
  styleUrl: './pending-withdrawals.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class PendingWithdrawals {
  readonly withdrawals = input.required<readonly WithdrawalRDto[]>();
  readonly canConfirm = input(false);
  readonly canCancel = input(false);
  readonly confirm = output<WithdrawalRDto>();
  readonly cancelRequested = output<WithdrawalRDto>();

  protected readonly total = computed(() =>
    this.withdrawals().reduce((sum, { amount }) => sum + amount, 0),
  );
}
