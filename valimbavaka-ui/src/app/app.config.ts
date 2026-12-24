import {
  ApplicationConfig,
  inject,
  provideAppInitializer,
  provideBrowserGlobalErrorListeners,
  provideZonelessChangeDetection,
} from '@angular/core';
import { provideHttpClient, withFetch, withInterceptors } from '@angular/common/http';
import {
  PreloadAllModules,
  TitleStrategy,
  provideRouter,
  withComponentInputBinding,
  withNavigationErrorHandler,
  withPreloading,
} from '@angular/router';
import { provideTranslateParser, provideTranslateService } from '@ngx-translate/core';
import { provideTranslateHttpLoader } from '@ngx-translate/http-loader';
import { firstValueFrom } from 'rxjs';
import { routes } from './app.routes';
import { APP_VERSION } from './core/app-version';
import { authInterceptor } from './core/http/auth-interceptor';
import { errorInterceptor } from './core/http/error-interceptor';
import { sessionInterceptor } from './core/http/session-interceptor';
import { LanguageService } from './core/i18n/language-service';
import { PluralTranslateParser } from './core/i18n/plural-translate-parser';
import { TranslatedTitleStrategy } from './core/i18n/translated-title-strategy';
import { UiPreferencesService } from './core/layout/ui-preferences-service';
import { OutboxService } from './core/offline/outbox-service';
import { MissingPageService } from './core/update/missing-page-service';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideZonelessChangeDetection(),
    provideRouter(
      routes,
      withComponentInputBinding(),
      // Pages chargées en tâche de fond après la première : elles s'ouvrent même si le réseau tombe ensuite.
      withPreloading(PreloadAllModules),
      withNavigationErrorHandler((failure) => inject(MissingPageService).handle(failure)),
    ),
    { provide: TitleStrategy, useExisting: TranslatedTitleStrategy },
    provideTranslateService({
      fallbackLang: 'fr',
      parser: provideTranslateParser(PluralTranslateParser),
      // La version dans l'URL évite de relire les traductions d'une release précédente, gardées par le navigateur.
      loader: provideTranslateHttpLoader({
        prefix: '/i18n/',
        suffix: `.json?v=${APP_VERSION}`,
      }),
    }),
    provideAppInitializer(() => firstValueFrom(inject(LanguageService).init())),
    // Instancie la file d'attente hors ligne dès le démarrage : elle se synchronise seule (SYS-02).
    provideAppInitializer(() => void inject(OutboxService)),
    // Applique le thème mémorisé (ou celui du système) avant le premier rendu.
    provideAppInitializer(() => void inject(UiPreferencesService)),
    provideHttpClient(
      withFetch(),
      withInterceptors([authInterceptor, sessionInterceptor, errorInterceptor]),
    ),
  ],
};
