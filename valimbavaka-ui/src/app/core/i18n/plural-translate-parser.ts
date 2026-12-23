import { Injectable } from '@angular/core';
import {
  InterpolateFunction,
  InterpolationParameters,
  TranslateDefaultParser,
} from '@ngx-translate/core';

const PLACEHOLDER = /(\{\{\s*[\w.]+\s*\}\})/;
const OPTIONAL_ENDING = /\((s|es)\)/g;

/** « 1 200 » ou « 2,5 » (montants déjà mis en forme) deviennent un nombre ; un nom ou un numéro donne `null`. */
function toCount(value: unknown): number | null {
  const text = String(value ?? '')
    .replace(/\s/g, '')
    .replace(',', '.');
  return text !== '' && Number.isFinite(Number(text)) ? Number(text) : null;
}

/**
 * Accorde « {{count}} vente(s) » avec le dernier nombre écrit avant le mot : « 1 vente », « 2 ventes ».
 * En français, le pluriel commence à 2. Sans nombre avant lui, le mot reste au pluriel.
 */
export function agree(text: string, params: InterpolationParameters): string {
  let count: number | null = null;
  return text
    .split(PLACEHOLDER)
    .map((part) => {
      if (PLACEHOLDER.test(part)) {
        count = toCount(params[part.replace(/[{}\s]/g, '')]) ?? count;
        return part;
      }
      return part.replace(OPTIONAL_ENDING, count !== null && Math.abs(count) < 2 ? '' : '$1');
    })
    .join('');
}

@Injectable()
export class PluralTranslateParser extends TranslateDefaultParser {
  override interpolate(
    expr: InterpolateFunction | string,
    params?: InterpolationParameters,
  ): string | undefined {
    const agreed = typeof expr === 'string' && params ? agree(expr, params) : expr;
    return super.interpolate(agreed, params);
  }
}
