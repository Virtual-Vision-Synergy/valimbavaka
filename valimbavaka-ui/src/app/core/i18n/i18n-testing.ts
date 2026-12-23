import { Provider } from '@angular/core';
import {
  provideTranslateLoader,
  provideTranslateParser,
  provideTranslateService,
} from '@ngx-translate/core';
import { of } from 'rxjs';
import { PluralTranslateParser } from './plural-translate-parser';
import fr from '../../../../public/i18n/fr.json';

/** Traductions françaises chargées sans HTTP : à n'utiliser que dans les tests. */
export function provideTestTranslations(): Provider[] {
  return provideTranslateService({
    lang: 'fr',
    fallbackLang: 'fr',
    parser: provideTranslateParser(PluralTranslateParser),
    loader: provideTranslateLoader(() => ({ getTranslation: () => of(fr) })),
  });
}
