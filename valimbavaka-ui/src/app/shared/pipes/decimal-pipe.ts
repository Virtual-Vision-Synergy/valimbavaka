import { Pipe, PipeTransform } from '@angular/core';

const DECIMAL = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 3 });

/** Quantité ou taux avec une virgule, au plus 3 décimales : 2.5 → « 2,5 ». */
@Pipe({ name: 'decimal' })
export class DecimalPipe implements PipeTransform {
  transform(value: number): string {
    return DECIMAL.format(value);
  }
}
