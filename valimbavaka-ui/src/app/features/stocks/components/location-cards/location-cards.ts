import { ChangeDetectionStrategy, Component, computed, input, model } from '@angular/core';
import { TranslatePipe } from '@ngx-translate/core';
import { STOCK_LOCATIONS } from '../../../../shared/models/stock-location';
import { AriaryFormat, AriaryPipe } from '../../../../shared/pipes/ariary-pipe';
import { StockRowRDto } from '../../data-access/stock-models';
import { LocationFilter, levelAt, quantityAt } from '../../data-access/stock-levels';
import { LocationTotals } from '../../data-access/stock-mapping';

const MILLION = 1_000_000;

const FILTERS: readonly LocationFilter[] = ['ALL', ...STOCK_LOCATIONS];

/**
 * Cartes par emplacement (unités, valeur au coût, alertes) ; servent aussi de filtre. Avec `totals` (STK-03),
 * unités et valeur viennent du serveur et couvrent tout le stock ; sans, elles sont calculées sur les lignes.
 */
@Component({
  selector: 'vvs-location-cards',
  imports: [TranslatePipe, AriaryPipe],
  templateUrl: './location-cards.html',
  styleUrl: './location-cards.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class LocationCards {
  readonly rows = input.required<readonly StockRowRDto[]>();
  readonly selected = model.required<LocationFilter>();
  readonly totals = input<LocationTotals | null>(null);
  /** Faux pour une vendeuse : seules les unités sont affichées. */
  readonly showValue = input(true);

  protected readonly cards = computed(() =>
    FILTERS.map((location) => {
      const rows = this.rows();
      const total = this.totals()?.[location];
      const value =
        total?.value ??
        rows.reduce((sum, row) => sum + quantityAt(row, location) * row.unitCost, 0);
      return {
        location,
        units: total?.units ?? rows.reduce((sum, row) => sum + quantityAt(row, location), 0),
        value,
        // « 0,02 M Ar » ne dit rien : sous le million, le montant est écrit en entier.
        valueFormat: (value < MILLION ? 'plain' : 'compact') as AriaryFormat,
        unvaluedUnits: total?.unvaluedUnits ?? 0,
        // Ruptures locales d'articles vendables déjà gardés là : ce qu'il faut transférer en priorité.
        alerts:
          location === 'ALL'
            ? 0
            : rows.filter((row) => row.range !== null && levelAt(row, location) === 'OUT').length,
      };
    }),
  );
}
