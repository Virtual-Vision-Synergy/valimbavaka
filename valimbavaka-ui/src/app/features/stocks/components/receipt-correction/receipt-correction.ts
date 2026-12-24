import {
  ChangeDetectionStrategy,
  Component,
  OnInit,
  computed,
  inject,
  input,
  output,
  signal,
} from '@angular/core';
import { rxResource, toSignal } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { errorMessage } from '../../../../core/http/problem-detail';
import { ToastService } from '../../../../shared/components/toast/toast-service';
import { loadedValue } from '../../../../shared/utils/loaded-value';
import {
  COST_PATTERN,
  QUANTITY_PATTERN,
  difference,
  numberValidator,
  toNumber,
} from '../../data-access/receipt-numbers';
import { SupplierReceiptRDto } from '../../data-access/stock-models';
import { StockService } from '../../data-access/stock-service';

const MAX_REASON_LENGTH = 500;

/**
 * Correction d'une ligne de réception (STK-07) : quantité ou coût réels, avec un motif. Seule la différence bouge,
 * dans l'emplacement qui la contient encore : celui de la réception, sinon le premier qui en a assez.
 */
@Component({
  selector: 'vvs-receipt-correction',
  imports: [ReactiveFormsModule, TranslatePipe],
  templateUrl: './receipt-correction.html',
  styleUrl: './receipt-correction.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ReceiptCorrection implements OnInit {
  readonly receipt = input.required<SupplierReceiptRDto>();
  /** Réception corrigée ; null si la correction attend le réseau. */
  readonly corrected = output<SupplierReceiptRDto | null>();
  readonly cancelled = output();

  private readonly stockService = inject(StockService);
  private readonly toast = inject(ToastService);

  protected readonly maxReason = MAX_REASON_LENGTH;
  protected readonly saving = signal(false);
  protected readonly form = inject(FormBuilder).nonNullable.group({
    articleId: [''],
    quantity: ['', [Validators.required, numberValidator(QUANTITY_PATTERN, false)]],
    unitCost: ['', [Validators.required, numberValidator(COST_PATTERN, false)]],
    reason: [
      '',
      [Validators.required, Validators.pattern(/\S/), Validators.maxLength(MAX_REASON_LENGTH)],
    ],
  });
  private readonly value = toSignal(this.form.valueChanges, {
    initialValue: this.form.getRawValue(),
  });
  protected readonly line = computed(() =>
    this.receipt().lines.find((item) => item.articleId === this.value().articleId),
  );
  private readonly stock = rxResource({
    params: () => this.value().articleId || undefined,
    stream: ({ params }) => this.stockService.stockOf(params),
  });
  protected readonly locations = computed(() => loadedValue(this.stock)?.locations ?? []);
  /** Ce qui entre (positif) ou sort (négatif) du stock. */
  protected readonly moved = computed(() => {
    const typed = this.value().quantity ?? '';
    const line = this.line();
    return line && QUANTITY_PATTERN.test(typed.trim())
      ? difference(toNumber(typed), line.quantity)
      : 0;
  });
  private readonly chosenLocation = signal('');
  protected readonly location = computed(() => {
    const here = this.receipt().locationId;
    const wanted = this.chosenLocation() || here;
    const locations = this.locations();
    const enough = (id: string): boolean =>
      (locations.find((item) => item.locationId === id)?.quantity ?? 0) + this.moved() >= 0;
    return this.chosenLocation() || enough(here)
      ? wanted
      : (locations.find((item) => enough(item.locationId))?.locationId ?? here);
  });
  /** Stock de l'emplacement choisi quand il ne suffit pas à la correction. */
  protected readonly tooLittle = computed(() => {
    const chosen = this.locations().find((item) => item.locationId === this.location());
    return chosen && chosen.quantity + this.moved() < 0 ? chosen : null;
  });
  protected readonly unchanged = computed(() => {
    const line = this.line();
    return !line || (!this.moved() && toNumber(this.value().unitCost ?? '') === line.unitCost);
  });

  ngOnInit(): void {
    this.fill(this.receipt().lines[0].articleId);
  }

  /** Reprend les valeurs enregistrées de l'article choisi. */
  protected fill(articleId: string): void {
    const line = this.receipt().lines.find((item) => item.articleId === articleId);
    this.chosenLocation.set('');
    this.form.patchValue({
      articleId,
      quantity: String(line?.quantity ?? ''),
      unitCost: String(line?.unitCost ?? ''),
    });
  }

  protected chooseLocation(locationId: string): void {
    this.chosenLocation.set(locationId);
  }

  protected save(): void {
    if (this.form.invalid || this.unchanged() || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    const { articleId, quantity, unitCost, reason } = this.form.getRawValue();
    this.saving.set(true);
    this.stockService
      .correctReceipt(this.receipt().id, {
        articleId,
        quantity: toNumber(quantity),
        unitCost: toNumber(unitCost),
        locationId: this.location(),
        reason: reason.trim(),
      })
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({
        next: (result) => {
          if (result.body) {
            this.toast.show('stocks.correction.saved', { number: result.body.number });
          } else {
            this.toast.show('common.queuedSaved', {}, 'info');
          }
          this.corrected.emit(result.body ?? null);
        },
        error: (error: unknown) =>
          this.toast.show('stocks.correction.failed', { reason: errorMessage(error) }, 'danger'),
      });
  }
}
