export const CSV_TEMPLATE_FILENAME = 'modele-import-articles.csv';

/** Colonnes lues par le serveur (`ArticleCsvParser.COLUMNS`, ART-07), dans le même ordre. */
const COLUMNS = [
  'code',
  'name',
  'barcode',
  'type',
  'rangeId',
  'unit',
  'cost',
  'price',
  'threshold',
  'supplierId',
] as const;

type Row = Partial<Record<(typeof COLUMNS)[number], string>>;

/** Marque UTF-8 acceptée par le serveur : Excel affiche alors correctement les accents. */
const BOM = '\uFEFF';

/**
 * Modèle CSV de l'import (ART-07) avec une ligne d'exemple valide, à remplacer. Un produit fini demande une gamme
 * existante : sans gamme lue, l'exemple est une matière première, qui n'en a pas.
 */
export function articleCsvTemplate(rangeId: string | null): string {
  const example: Row = rangeId
    ? {
        name: 'Exemple à remplacer - Savon noir 100 g',
        type: 'FINISHED',
        rangeId,
        unit: 'PIECE',
        cost: '3000',
        price: '8500',
        threshold: '40',
      }
    : {
        name: 'Exemple à remplacer - Beurre de karité brut',
        type: 'RAW_MATERIAL',
        unit: 'KILOGRAM',
        cost: '12000',
        threshold: '5',
      };
  const lines = [COLUMNS.join(';'), COLUMNS.map((column) => example[column] ?? '').join(';')];
  return `${BOM}${lines.join('\r\n')}\r\n`;
}
