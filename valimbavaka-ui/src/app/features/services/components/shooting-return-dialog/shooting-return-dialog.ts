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
import { DecimalPipe } from '../../../../shared/pipes/decimal-pipe';
import { ShootingRowRDto } from '../../data-access/service-models';
import { roundQuantity } from '../../data-access/shooting-mapping';
import { ShootingService } from '../../data-access/shooting-service';

type Outcome = 'returned' | 'broken' | 'lost';

const OUTCOMES: readonly Outcome[] = ['returned', 'broken', 'lost'];

interface ReturnLine {
  readonly articleId: string;
  readonly name: string;
  readonly remaining: number;
  readonly returned: number;
  readonly broken: number;
  readonly lost: number;
  /** Quantité rendue tapée à la main : elle ne suit plus le cassé et le perdu. */
  readonly typed: boolean;
}

/** Ce que la page doit savoir d'un retour accepté : en file hors ligne ou non, et s'il reste des articles dehors. */
export interface ShootingReturned {
  readonly queued: boolean;
  readonly settled: boolean;
}

/**
 * Retour d'une sortie shooting article par article (SRV-05, administrateur) dans un <dialog> modal natif. Tout est
 * rendu par défaut ; ce qui est saisi en cassé ou perdu se retire du rendu. Un refus du serveur reste dans le
 * dialogue, avec la saisie.
 */
@Component({
  selector: 'vvs-shooting-return-dialog',
  imports: [DecimalPipe, TranslatePipe],
  templateUrl: './shooting-return-dialog.html',
  styleUrl: './shooting-return-dialog.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ShootingReturnDialog {
  private readonly shootingService = inject(ShootingService);
  private readonly destroyRef = inject(DestroyRef);
  private readonly dialog = viewChild.required<ElementRef<HTMLDialogElement>>('dialog');

  readonly shooting = input.required<ShootingRowRDto>();
  readonly confirmed = output<ShootingReturned>();
  readonly cancelled = output();

  protected readonly outcomes = OUTCOMES;
  protected readonly submitting = signal(false);
  protected readonly failure = signal<string | null>(null);
  private readonly lines = linkedSignal<readonly ReturnLine[]>(() =>
    this.shooting()
      .items.filter((item) => item.remaining > 0)
      .map((item) => ({
        articleId: item.articleId,
        name: item.name,
        remaining: item.remaining,
        returned: item.remaining,
        broken: 0,
        lost: 0,
        typed: false,
      })),
  );
  protected readonly rows = computed(() =>
    this.lines().map((line) => ({
      line,
      left: roundQuantity(line.remaining - line.returned - line.broken - line.lost),
    })),
  );
  protected readonly tooMany = computed(() => this.rows().some((row) => row.left < 0));
  protected readonly nothing = computed(() =>
    this.rows().every((row) => row.left === row.line.remaining),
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

  protected setQuantity(articleId: string, outcome: Outcome, field: HTMLInputElement): void {
    const quantity = roundQuantity(Math.max(0, Number(field.value.replace(',', '.')) || 0));
    field.value = String(quantity); // une saisie illisible ou négative ne reste pas à l'écran
    this.lines.update((lines) =>
      lines.map((line) => (line.articleId === articleId ? edited(line, outcome, quantity) : line)),
    );
  }

  protected cancel(): void {
    if (!this.submitting()) {
      this.cancelled.emit();
    }
  }

  protected submit(): void {
    if (this.submitting() || this.tooMany() || this.nothing()) {
      return;
    }
    const settled = this.rows().every((row) => row.left === 0);
    const items = this.lines()
      .filter((line) => line.returned + line.broken + line.lost > 0)
      .map(({ articleId, returned, broken, lost }) => ({ articleId, returned, broken, lost }));
    this.failure.set(null);
    this.submitting.set(true);
    this.shootingService
      .returnShooting(this.shooting().id, { items })
      .pipe(
        takeUntilDestroyed(this.destroyRef),
        finalize(() => this.submitting.set(false)),
      )
      .subscribe({
        next: ({ queued }) => this.confirmed.emit({ queued, settled }),
        error: (error: unknown) => this.failure.set(errorMessage(error)),
      });
  }
}

function edited(line: ReturnLine, outcome: Outcome, quantity: number): ReturnLine {
  if (outcome === 'returned') {
    return { ...line, returned: quantity, typed: true };
  }
  const next = { ...line, [outcome]: quantity };
  const rest = Math.max(0, roundQuantity(line.remaining - next.broken - next.lost));
  return line.typed ? next : { ...next, returned: rest };
}
