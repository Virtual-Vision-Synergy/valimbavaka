import { agree, PluralTranslateParser } from './plural-translate-parser';

describe('PluralTranslateParser', () => {
  it('écrit le singulier à 0 et 1, le pluriel à partir de 2', () => {
    expect(agree('{{count}} vente(s)', { count: 0 })).toBe('{{count}} vente');
    expect(agree('{{count}} vente(s)', { count: 1 })).toBe('{{count}} vente');
    expect(agree('{{count}} vente(s)', { count: 2 })).toBe('{{count}} ventes');
  });

  it('accorde chaque mot avec le dernier nombre qui le précède', () => {
    const text = '{{created}} créé(s), {{updated}} remplacé(s)';

    expect(agree(text, { created: 1, updated: 3 })).toBe('{{created}} créé, {{updated}} remplacés');
  });

  it('ignore les noms et les numéros placés entre le nombre et le mot', () => {
    const text = '{{count}} commission(s) de {{name}} validée(s).';

    expect(agree(text, { count: 1, name: 'Miora' })).toBe(
      '{{count}} commission de {{name}} validée.',
    );
  });

  it('lit un nombre déjà mis en forme', () => {
    expect(agree('dont {{count}} article(s)', { count: '1 200' })).toBe('dont {{count}} articles');
  });

  it('remplace le paramètre après accord', () => {
    expect(new PluralTranslateParser().interpolate('{{count}} lot(s)', { count: 3 })).toBe(
      '3 lots',
    );
  });
});
