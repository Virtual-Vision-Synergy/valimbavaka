import { ClosingCashLineRDto } from './closing-cash-models';

/** Fond de caisse gardé pour demain, et ce que la clôture doit donc préparer pour le chef (JR-14). */
export interface ClosingFloat {
  /** Texte du champ : ce qui est tapé, sinon le fond du dernier soir où de l'argent a été préparé. */
  readonly floatText: string;
  /** Ce qui reste dans la caisse pour demain ; `null` tant qu'on ne le sait pas. */
  readonly kept: number | null;
  /** Compté − fond gardé, tant que rien n'est préparé ; 0 si tout reste dans la caisse. */
  readonly toPrepare: number;
  /** Fond illisible, ou plus grand que les espèces comptées. */
  readonly floatInvalid: boolean;
  /** Des espèces sont comptées, mais on ne sait pas combien restent. */
  readonly floatMissing: boolean;
}

/** Montant du serveur : 13 chiffres et 2 décimales au maximum, virgule ou point. */
const AMOUNT_PATTERN = /^\d{1,13}([.,]\d{1,2})?$/;

/** Montant saisi (« 485 000 », « 1200,5 ») en nombre ; `null` si le texte n'est pas un montant positif. */
export function toAmount(text: string): number | null {
  const compact = text.replace(/\s/g, '');
  return AMOUNT_PATTERN.test(compact) ? Number(compact.replace(',', '.')) : null;
}

/** Différence au centime près ; `null` si l'un des deux manque. */
export function minus(from: number | null, value: number | null): number | null {
  return from === null || value === null ? null : Math.round((from - value) * 100) / 100;
}

/** `typed` : texte tapé dans le champ, `null` si personne n'y a touché. */
export function floatOf(
  line: ClosingCashLineRDto,
  counted: number | null,
  typed: string | null,
): ClosingFloat {
  if (line.preparation) {
    const kept = minus(counted, line.prepared ?? 0);
    return { floatText: '', kept, toPrepare: 0, floatInvalid: false, floatMissing: false };
  }
  const floatText = typed ?? suggestedText(line, counted);
  const kept = toAmount(floatText);
  if (floatText.trim() === '') {
    const floatMissing = counted !== null && counted > 0;
    return { floatText, kept, toPrepare: 0, floatInvalid: false, floatMissing };
  }
  if (kept === null || (counted !== null && kept > counted)) {
    return { floatText, kept: null, toPrepare: 0, floatInvalid: true, floatMissing: false };
  }
  const toPrepare = minus(counted, kept) ?? 0;
  return { floatText, kept, toPrepare, floatInvalid: false, floatMissing: false };
}

/** Jamais plus que ce qui est compté : une caisse plus petite que le fond habituel reste entière. */
function suggestedText(line: ClosingCashLineRDto, counted: number | null): string {
  if (counted === 0) {
    return '0';
  }
  const usual = line.suggestedFloat;
  if (usual === null) {
    return '';
  }
  return String(counted === null ? usual : Math.min(usual, counted));
}
