import {
  ChangeDetectionStrategy,
  Component,
  computed,
  inject,
  input,
  model,
  signal,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { TranslatePipe } from '@ngx-translate/core';
import { ChipOption, FilterChips } from '../../../../shared/components/filter-chips/filter-chips';
import { DecimalPipe, formatDecimal } from '../../../../shared/pipes/decimal-pipe';
import { ClosingRow, ClosingState } from '../../data-access/closing-state';
import { ClosingLineRDto, DispatchDestination } from '../../data-access/day-models';

export type ClosingView = 'ALL' | 'TO_COUNT' | 'GAPS';

interface CalculationTerm {
  readonly key: string;
  readonly quantity: string;
}

/** Mouvements de la journée et leur sens, dans l'ordre du calcul du théorique. */
const MOVEMENTS = [
  ['opening', 1],
  ['received', 1],
  ['transferred', 1],
  ['returned', 1],
  ['sold', -1],
  ['delivered', -1],
  ['salon', -1],
  ['shooting', -1],
] as const;

/**
 * Comptage des articles d'un emplacement (JR-05, JR-09) : ce qui est compté, ce que cela donne et l'explication d'un
 * écart. Le champ part vide et l'attendu reste caché à la vendeuse jusqu'au second comptage.
 */
@Component({
  selector: 'vvs-closing-count-table',
  imports: [RouterLink, TranslatePipe, DecimalPipe, FilterChips],
  templateUrl: './closing-count-table.html',
  styleUrl: './closing-count-table.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class ClosingCountTable {
  readonly location = input.required<DispatchDestination>();
  readonly locked = input(false);
  readonly saving = input(false);
  /** Journée du jour encore ouverte : une vente oubliée peut encore se saisir à la caisse. */
  readonly canSell = input(false);
  readonly view = model<ClosingView>('ALL');

  /** Fourni par la page : le stock et la caisse s'enregistrent ensemble. */
  protected readonly state = inject(ClosingState);
  protected readonly showDetail = signal(false);
  /** Le calcul donne la quantité attendue : caché à qui compte à l'aveugle. */
  protected readonly canDetail = computed(() => this.locked() || !this.state.blind);
  protected readonly detail = computed(() => this.canDetail() && this.showDetail());

  protected readonly rows = computed(() =>
    this.state.rows().filter((row) => row.location === this.location()),
  );
  protected readonly toCount = computed(() => this.rows().filter(isWaiting).length);
  protected readonly views = computed<readonly ChipOption<ClosingView>[]>(() => [
    { value: 'ALL', labelKey: 'day.close.view.ALL', count: this.rows().length },
    { value: 'TO_COUNT', labelKey: 'day.close.view.TO_COUNT', count: this.toCount() },
    {
      value: 'GAPS',
      labelKey: 'day.close.view.GAPS',
      count: this.rows().filter((row) => row.gap).length,
    },
  ]);
  /** Une ligne en cours de saisie reste dans « À compter » : elle ne part qu'à l'enregistrement. */
  protected readonly visible = computed(() =>
    this.rows().filter(
      (row) =>
        this.view() === 'ALL' ||
        (this.view() === 'GAPS' ? !!row.gap : isWaiting(row) || row.unsaved),
    ),
  );

  /** Ce qui a bougé dans la journée, avec son signe ; le report de la veille est toujours dit. */
  protected calculation(line: ClosingLineRDto): readonly CalculationTerm[] {
    return MOVEMENTS.flatMap(([key, direction]): CalculationTerm[] => {
      const quantity = (line[key] ?? 0) * direction;
      if (key === 'opening') {
        return [{ key, quantity: formatDecimal(quantity) }];
      }
      return quantity
        ? [{ key, quantity: this.sign(quantity) + formatDecimal(Math.abs(quantity)) }]
        : [];
    });
  }

  protected sign(gap: number): string {
    return gap > 0 ? '+' : '−';
  }

  protected abs(gap: number): number {
    return Math.abs(gap);
  }

  /** Entrée passe à l'article suivant, comme sur la grille d'ouverture. */
  protected next(event: Event): void {
    event.preventDefault();
    const field = event.target as HTMLElement;
    const fields = Array.from(
      field.closest('tbody')?.querySelectorAll<HTMLInputElement>('.qty') ?? [],
    );
    fields[fields.indexOf(field as HTMLInputElement) + 1]?.focus();
  }
}

function isWaiting(row: ClosingRow): boolean {
  return ['TO_COUNT', 'RECOUNT', 'MOVED', 'INVALID'].includes(row.state);
}
