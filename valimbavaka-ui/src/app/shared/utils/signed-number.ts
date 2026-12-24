/** Nombre avec un vrai signe (plus, ou moins typographique U+2212), au plus 2 décimales ; 0 sans signe. */
export function signed(value: number): string {
  const text = Math.abs(value).toLocaleString('fr-FR', { maximumFractionDigits: 2 });
  return value > 0 ? `+${text}` : value < 0 ? `−${text}` : '0';
}
