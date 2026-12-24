import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { TranslatePipe } from '@ngx-translate/core';
import { map, of } from 'rxjs';
import { AuthStore } from '../../../../core/auth/auth-store';
import { DateInput } from '../../../../shared/components/date-input/date-input';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { businessToday } from '../../../../shared/models/iso-day';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { DecimalPipe } from '../../../../shared/pipes/decimal-pipe';
import { loadedValue } from '../../../../shared/utils/loaded-value';
import { SalonProductRDto, ServiceRecordRowRDto } from '../../data-access/service-models';
import { toServiceRow } from '../../data-access/service-record-mapping';
import { ServiceRecordListQuery } from '../../data-access/service-record-models';
import { ServiceRecordService } from '../../data-access/service-record-service';
import { ServiceCancelDialog } from '../service-cancel-dialog/service-cancel-dialog';

const WHOLE_DAY: ServiceRecordListQuery = {
  page: 1,
  size: 100,
  sortBy: 'createdAt',
  sortDirection: 'DESC',
};

/**
 * Prestations d'un jour. La vendeuse voit les siennes, données par la page (SRV-03). L'administrateur
 * (`service-records.cancel`, SRV-05) voit celles de toute l'équipe au jour choisi, repère les consommations
 * au-dessus de la recette et peut annuler une prestation. Une prestation annulée reste visible, hors du total.
 */
@Component({
  selector: 'vvs-service-day-panel',
  imports: [AriaryPipe, DateInput, DecimalPipe, ListState, ServiceCancelDialog, TranslatePipe],
  templateUrl: './service-day-panel.html',
  styleUrl: './service-day-panel.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ServiceDayPanel {
  private readonly serviceRecords = inject(ServiceRecordService);
  private readonly authStore = inject(AuthStore);
  private readonly toast = inject(ToastService);

  /** Prestations du jour du compte connecté. */
  readonly mine = input.required<readonly ServiceRecordRowRDto[]>();
  /** Articles proposés, pour l'unité des quantités consommées. */
  readonly products = input.required<readonly SalonProductRDto[]>();
  /** Une prestation vient d'être annulée : la page relit le stock salon. */
  readonly changed = output();

  protected readonly today = businessToday();
  protected readonly day = signal(this.today);
  protected readonly canCancel = computed(() =>
    this.authStore.hasPermission('service-records.cancel'),
  );
  protected readonly toCancel = signal<ServiceRecordRowRDto | null>(null);
  protected readonly team = rxResource({
    params: () => (this.canCancel() ? this.day() : ''),
    stream: ({ params: date }) =>
      date
        ? this.serviceRecords.list({ ...WHOLE_DAY, date }).pipe(map((page) => page.items))
        : of([]),
  });

  protected readonly rows = computed<readonly ServiceRecordRowRDto[]>(() => {
    if (!this.canCancel()) {
      return this.mine();
    }
    const units = new Map(this.products().map((product) => [product.id, product.unit]));
    return (loadedValue(this.team) ?? []).map((record) => toServiceRow(record, units));
  });
  private readonly kept = computed(() => this.rows().filter((row) => !row.cancelled));
  protected readonly count = computed(() => this.kept().length);
  protected readonly total = computed(() => this.kept().reduce((sum, row) => sum + row.price, 0));

  /** Champ vidé : retour à aujourd'hui. */
  protected choose(day: string): void {
    this.day.set(day || this.today);
  }

  protected onCancelled(): void {
    this.toast.show('services.cancel.doneToast', { number: this.toCancel()?.number ?? '' });
    this.toCancel.set(null);
    this.reload();
    this.changed.emit();
  }

  /** Relit la liste de l'équipe (appelé par la page après un enregistrement). */
  reload(): void {
    if (this.canCancel()) {
      this.team.reload();
    }
  }
}
