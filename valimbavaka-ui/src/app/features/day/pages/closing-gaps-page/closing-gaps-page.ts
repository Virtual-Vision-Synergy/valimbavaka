import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  linkedSignal,
  signal,
} from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { TranslatePipe } from '@ngx-translate/core';
import { DateInput } from '../../../../shared/components/date-input/date-input';
import { ChipOption, FilterChips } from '../../../../shared/components/filter-chips/filter-chips';
import { ListState } from '../../../../shared/components/list-state/list-state';
import { PageHeader } from '../../../../shared/components/page-header/page-header';
import { Pagination } from '../../../../shared/components/pagination/pagination';
import { StatusBadge } from '../../../../shared/components/status-badge/status-badge';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { formatDecimal } from '../../../../shared/pipes/decimal-pipe';
import { ShortDatePipe } from '../../../../shared/pipes/short-date-pipe';
import { loadedValue } from '../../../../shared/utils/loaded-value';
import { rememberedPageSize } from '../../../../shared/utils/page-size';
import { ClosingGapDialog } from '../../components/closing-gap-dialog/closing-gap-dialog';
import { formatAmount, formatSignedAmount } from '../../data-access/closing-cash-state';
import {
  ClosingGapEntryRDto,
  ClosingGapHintRDto,
  ClosingGapStatus,
} from '../../data-access/closing-gap-models';
import { ClosingGapService } from '../../data-access/closing-gap-service';

/**
 * Écarts à vérifier (JR-09) : ce que chaque clôture a trouvé en plus ou en moins, l'explication donnée, les pistes et
 * la décision de l'administrateur. La décision est une trace : ni le stock ni la caisse ne changent.
 */
@Component({
  selector: 'vvs-closing-gaps-page',
  imports: [
    TranslatePipe,
    ShortDatePipe,
    DateInput,
    FilterChips,
    ListState,
    PageHeader,
    Pagination,
    StatusBadge,
    ClosingGapDialog,
  ],
  templateUrl: './closing-gaps-page.html',
  styleUrl: './closing-gaps-page.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ClosingGapsPage {
  private readonly gapService = inject(ClosingGapService);
  private readonly toast = inject(ToastService);

  protected readonly pageSize = rememberedPageSize('closing-gaps', 10);
  protected readonly status = signal<ClosingGapStatus>('TO_REVIEW');
  protected readonly statusOptions: readonly ChipOption<ClosingGapStatus>[] = [
    { value: 'TO_REVIEW', labelKey: 'day.gaps.status.TO_REVIEW' },
    { value: 'REVIEWED', labelKey: 'day.gaps.status.REVIEWED' },
  ];
  /** Dates vides : toutes les journées, pour qu'aucun écart ancien ne reste oublié. */
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly invalidPeriod = computed(
    () => !!this.from() && !!this.to() && this.to() < this.from(),
  );
  protected readonly page = linkedSignal({
    source: () => [this.status(), this.from(), this.to()],
    computation: () => 1,
  });
  protected readonly gaps = rxResource({
    params: () =>
      this.invalidPeriod()
        ? undefined
        : {
            page: this.page(),
            size: this.pageSize(),
            status: this.status(),
            from: this.from() || undefined,
            to: this.to() || undefined,
          },
    stream: ({ params }) => this.gapService.list(params),
  });
  protected readonly loaded = computed(() => loadedValue(this.gaps));
  protected readonly deciding = signal<ClosingGapEntryRDto | null>(null);
  protected readonly signedAmount = formatSignedAmount;

  protected showAllDays(): void {
    this.from.set('');
    this.to.set('');
  }

  protected quantity(gap: ClosingGapEntryRDto, value: number): string {
    return gap.articleId === null ? formatAmount(value) : formatDecimal(value);
  }

  protected signed(gap: ClosingGapEntryRDto, value: number): string {
    if (gap.articleId === null) {
      return formatSignedAmount(value);
    }
    return `${value > 0 ? '+' : value < 0 ? '−' : ''}${formatDecimal(Math.abs(value))}`;
  }

  protected hintKey(hint: ClosingGapHintRDto): string {
    const cash = hint.type === 'FORGOTTEN_SALE' && hint.article === null ? '_CASH' : '';
    return `day.gaps.hint.${hint.type}${cash}`;
  }

  protected onReviewed(): void {
    this.deciding.set(null);
    this.toast.show('day.gaps.saved');
    // La dernière ligne d'une page vient de partir : la page précédente existe encore.
    if (this.loaded()?.items.length === 1 && this.page() > 1 && this.status() === 'TO_REVIEW') {
      this.page.update((page) => page - 1);
      return;
    }
    this.gaps.reload();
  }
}
