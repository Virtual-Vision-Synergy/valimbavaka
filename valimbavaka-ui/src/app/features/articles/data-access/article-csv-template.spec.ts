import { articleCsvTemplate } from './article-csv-template';

const HEADER = 'code;name;barcode;type;rangeId;unit;cost;price;threshold;supplierId';

const linesOf = (csv: string): string[] => csv.replace('\uFEFF', '').trimEnd().split('\r\n');

/** Modèle de l'import ART-07 : colonnes du serveur et une ligne d'exemple qu'il accepte. */
describe('articleCsvTemplate', () => {
  it('donne les colonnes du serveur et un produit fini avec une vraie gamme, son prix et son seuil', () => {
    const [header, example, ...others] = linesOf(articleCsvTemplate('range-1'));

    expect(header).toBe(HEADER);
    expect(others).toEqual([]);
    const cells = Object.fromEntries(
      header.split(';').map((column, i) => [column, example.split(';')[i]]),
    );
    expect(example.split(';')).toHaveLength(10);
    expect(cells).toMatchObject({
      code: '',
      type: 'FINISHED',
      rangeId: 'range-1',
      unit: 'PIECE',
      price: '8500',
      threshold: '40',
    });
  });

  it('propose une matière première quand aucune gamme n’est connue', () => {
    const example = linesOf(articleCsvTemplate(null))[1].split(';');

    expect(example).toHaveLength(10);
    expect(example[3]).toBe('RAW_MATERIAL');
    expect(example[4]).toBe('');
  });

  it('commence par la marque UTF-8 pour qu’Excel lise les accents', () => {
    expect(articleCsvTemplate(null).charCodeAt(0)).toBe(0xfeff);
  });
});
