import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/** `@Digits(integer = 9, fraction = 3)` pour la quantité, `@Digits(integer = 12, fraction = 2)` pour le coût. */
export const QUANTITY_PATTERN = /^\d{1,9}([.,]\d{1,3})?$/;
export const COST_PATTERN = /^\d{1,12}([.,]\d{1,2})?$/;

/** Nombre saisi (« 2,5 » ou « 2.5 ») converti en nombre. */
export function toNumber(value: string): number {
  return Number(value.trim().replace(',', '.'));
}

/** Nombre au format du serveur, strictement positif si demandé ; le champ vide relève de `required`. */
export function numberValidator(pattern: RegExp, positive: boolean): ValidatorFn {
  return (control: AbstractControl<string>): ValidationErrors | null => {
    const value = control.value.trim();
    if (!value) {
      return null;
    }
    const valid = pattern.test(value) && (!positive || toNumber(value) > 0);
    return valid ? null : { number: true };
  };
}

/** Différence de deux quantités à 3 décimales, sans reste binaire (0.3 − 0.1 = 0.2). */
export function difference(after: number, before: number): number {
  return Math.round((after - before) * 1000) / 1000;
}
