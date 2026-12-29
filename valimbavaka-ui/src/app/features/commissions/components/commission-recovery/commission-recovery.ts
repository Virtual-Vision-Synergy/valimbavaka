import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  computed,
  inject,
  signal,
} from '@angular/core';
import { rxResource, takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { AuthStore } from '../../../../core/auth/auth-store';
import { errorMessage } from '../../../../core/http/problem-detail';
import { ConfirmDialog } from '../../../../shared/components/confirm-dialog/confirm-dialog';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { ShortDatePipe } from '../../../../shared/pipes/short-date-pipe';
import { loadedValue } from '../../../../shared/utils/loaded-value';
import { CommissionRDto } from '../../data-access/commission-models';
import { CommissionRecoveryService } from '../../data-access/commission-recovery-service';

/**
 * Commissions validées dont la vente a été annulée ensuite (COM-08) : la vendeuse les a peut-être déjà reçues.
 * L'application signale, l'administrateur décide ; rien n'est retenu tout seul. Sans commission à récupérer, rien ne
 * s'affiche.
 */
@Component({
  selector: 'vvs-commission-recovery',
  imports: [AriaryPipe, ConfirmDialog, ShortDatePipe, TranslatePipe],
  templateUrl: './commission-recovery.html',
  styleUrl: './commission-recovery.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class CommissionRecovery {
  private readonly recoveryService = inject(CommissionRecoveryService);
  private readonly toast = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);

  protected readonly canSettle = inject(AuthStore).hasPermission('commissions.validate');
  protected readonly recovery = rxResource({ stream: () => this.recoveryService.toRecover() });
  protected readonly commissions = computed(() => loadedValue(this.recovery) ?? []);
  protected readonly total = computed(() =>
    this.commissions().reduce((sum, commission) => sum + commission.amount, 0),
  );
  /** Commission dont le règlement attend la confirmation. */
  protected readonly pending = signal<CommissionRDto | null>(null);
  protected readonly isSettling = signal(false);

  protected confirm(commission: CommissionRDto): void {
    this.pending.set(null);
    this.isSettling.set(true);
    this.recoveryService
      .settle(commission.id)
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.isSettling.set(false)),
      )
      .subscribe({
        next: () => {
          this.toast.show('commissionRecovery.done', { number: commission.sourceNumber });
          this.recovery.reload();
        },
        error: (error: unknown) => {
          this.toast.show('commissionRecovery.failed', { reason: errorMessage(error) }, 'danger');
          this.recovery.reload();
        },
      });
  }
}
