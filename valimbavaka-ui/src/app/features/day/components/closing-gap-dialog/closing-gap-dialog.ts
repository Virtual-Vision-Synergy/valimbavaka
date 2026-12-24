import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  afterNextRender,
  computed,
  inject,
  input,
  linkedSignal,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { TranslatePipe } from '@ngx-translate/core';
import { finalize } from 'rxjs';
import { errorMessage } from '../../../../core/http/problem-detail';
import { formatSignedAmount } from '../../data-access/closing-cash-state';
import { ClosingGapEntryRDto } from '../../data-access/closing-gap-models';
import { ClosingGapService } from '../../data-access/closing-gap-service';
import { DISCREPANCY_REASONS, DiscrepancyReason } from '../../data-access/day-models';

/**
 * Décision de l'administrateur sur un écart (JR-09) : le motif part de celui de la vendeuse, il se confirme ou se
 * change. Le parent l'affiche avec `@if` : il s'ouvre à la création.
 */
@Component({
  selector: 'vvs-closing-gap-dialog',
  imports: [TranslatePipe],
  templateUrl: './closing-gap-dialog.html',
  styleUrl: './closing-gap-dialog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ClosingGapDialog {
  private readonly gapService = inject(ClosingGapService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  readonly gap = input.required<ClosingGapEntryRDto>();
  readonly reviewed = output();
  readonly cancelled = output();

  protected readonly reasons = DISCREPANCY_REASONS;
  protected readonly isCash = computed(() => this.gap().articleId === null);
  protected readonly amount = computed(() => formatSignedAmount(this.gap().value));
  protected readonly reason = linkedSignal<DiscrepancyReason | null>(
    () => this.gap().finalReason ?? this.gap().reason,
  );
  protected readonly note = linkedSignal(() => this.gap().reviewNote ?? '');
  protected readonly submitting = signal(false);
  protected readonly failure = signal<string | null>(null);
  /** Un article garde toujours un motif ; la caisse se décide avec ou sans. */
  protected readonly ready = computed(
    () => !this.submitting() && (this.isCash() || this.reason() !== null),
  );

  constructor() {
    afterNextRender(() => {
      const element = this.dialog().nativeElement;
      if (typeof element.showModal === 'function') {
        element.showModal();
      } else {
        element.setAttribute('open', '');
      }
    });
  }

  protected choose(reason: string): void {
    this.reason.set((reason || null) as DiscrepancyReason | null);
  }

  protected submit(event: Event): void {
    event.preventDefault();
    if (!this.ready()) {
      return;
    }
    this.failure.set(null);
    this.submitting.set(true);
    this.gapService
      .review(this.gap().id, { reason: this.reason(), note: this.note().trim() || null })
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.submitting.set(false)),
      )
      .subscribe({
        next: () => this.reviewed.emit(),
        error: (error: unknown) => this.failure.set(errorMessage(error)),
      });
  }
}
