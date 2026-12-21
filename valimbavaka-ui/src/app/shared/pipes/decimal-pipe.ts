import { Pipe, PipeTransform } from '@angular/core';

const DECIMAL = new Intl.NumberFormat('fr-FR', { maximumFractionDigits: 3 });

/** Même format que le tube `decimal`, pour un texte composé en TypeScript. */
export function formatDecimal(value: number): string {
  return DECIMAL.format(value);
}

/** Quantité ou taux avec une virgule, au plus 3 décimales : 2.5 → « 2,5 ». */
@Pipe({ name: 'decimal' })
export class DecimalPipe implements PipeTransform {
  transform(value: number): string {
    return formatDecimal(value);
  }
}
