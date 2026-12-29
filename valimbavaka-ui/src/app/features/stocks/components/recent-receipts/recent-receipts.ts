import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { rxResource } from '@angular/core/rxjs-interop';
import { FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { errorMessage } from '../../../../core/http/problem-detail';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { businessToday } from '../../../../shared/models/iso-day';
import { ShortDatePipe } from '../../../../shared/pipes/short-date-pipe';
import { loadedValue } from '../../../../shared/utils/loaded-value';
import { SupplierReceiptRDto } from '../../data-access/stock-models';
import { StockService } from '../../data-access/stock-service';
import { ArticleCostOffer, costChanges } from '../article-cost-offer/article-cost-offer';
import { ReceiptCorrection } from '../receipt-correction/receipt-correction';
import { Pagination } from '../../../../shared/components/pagination/pagination';
import { rememberedPageSize } from '../../../../shared/utils/page-size';

const MAX_REASON_LENGTH = 500;

/**
 * Réceptions fournisseur (STK-06), la plus récente d'abord, pour l'administrateur : une ligne se corrige (STK-07), ou
 * la réception s'annule avec un motif et le stock reçu ressort. Le serveur refuse si la marchandise
 * n'est plus en stock à cet emplacement.
 */
@Component({
  selector: 'vvs-recent-receipts',
  imports: [
    ReactiveFormsModule,
    TranslatePipe,
    AriaryPipe,
    ShortDatePipe,
    Pagination,
    ArticleCostOffer,
    ReceiptCorrection,
  ],
  templateUrl: './recent-receipts.html',
  styleUrl: './recent-receipts.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class RecentReceipts {
  private readonly stockService = inject(StockService);
  private readonly toast = inject(ToastService);

  protected readonly maxReason = MAX_REASON_LENGTH;
  protected readonly page = signal(1);
  protected readonly pageSize = rememberedPageSize('supplier-receipts', 10);
  protected readonly receipts = rxResource({
    params: () => ({ page: this.page(), size: this.pageSize() }),
    stream: ({ params }) => this.stockService.receipts(params),
  });
  protected readonly loadedReceipts = computed(() => loadedValue(this.receipts));
  protected readonly items = computed(() => this.loadedReceipts()?.items ?? []);
  /** Réception dont l'annulation est en cours de saisie. */
  protected readonly selectedId = signal<string | null>(null);
  /** Réception dont une ligne est en cours de correction (STK-07). */
  protected readonly correctedId = signal<string | null>(null);
  /** Réception corrigée dont un coût diffère de la fiche article. */
  protected readonly costOffer = signal<SupplierReceiptRDto | null>(null);
  protected readonly saving = signal(false);
  protected readonly reason = new FormControl('', {
    nonNullable: true,
    validators: [
      Validators.required,
      Validators.pattern(/\S/),
      Validators.maxLength(MAX_REASON_LENGTH),
    ],
  });

  /** Groupe nécessaire à `ngSubmit` : sans lui, le navigateur recharge la page à l'envoi. */
  protected readonly form = new FormGroup({ reason: this.reason });

  /** Jour de la réception à Madagascar : l'heure du serveur est en UTC, trois heures plus tôt. */
  protected receivedOn(receipt: SupplierReceiptRDto): string {
    return businessToday(new Date(receipt.createdAt));
  }

  protected summary(receipt: SupplierReceiptRDto): string {
    return receipt.lines.map((line) => `${line.articleName} × ${line.quantity}`).join(', ');
  }

  protected select(id: string | null): void {
    this.reason.reset();
    this.correctedId.set(null);
    this.selectedId.set(id);
  }

  protected correct(id: string): void {
    this.select(null);
    this.correctedId.set(id);
  }

  protected onCorrected(receipt: SupplierReceiptRDto | null): void {
    this.correctedId.set(null);
    if (receipt) {
      this.receipts.reload();
      this.costOffer.set(costChanges(receipt).length ? receipt : null);
    }
  }

  protected reverse(receipt: SupplierReceiptRDto): void {
    if (this.reason.invalid || this.saving()) {
      this.reason.markAsTouched();
      return;
    }
    this.saving.set(true);
    this.stockService
      .reverseReceipt(receipt.id, this.reason.value.trim())
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (result) => {
          this.select(null);
          if (!result.body) {
            this.toast.show('common.queuedSaved', {}, 'info');
            return;
          }
          this.toast.show('stocks.receipts.done', { number: receipt.number });
          this.receipts.reload();
        },
        error: (error: unknown) =>
          this.toast.show(
            'stocks.receipts.failed',
            { number: receipt.number, reason: errorMessage(error) },
            'danger',
          ),
      });
  }
}
