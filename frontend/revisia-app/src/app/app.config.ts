import { registerLocaleData } from '@angular/common';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import localeFr from '@angular/common/locales/fr';
import { ApplicationConfig, inject, LOCALE_ID, provideAppInitializer, provideBrowserGlobalErrorListeners } from '@angular/core';
import { MatIconRegistry } from '@angular/material/icon';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { routes } from './app.routes';
import { authInterceptor } from './core/auth';

registerLocaleData(localeFr); // dates et nombres au format français (12,5)

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    provideRouter(routes, withComponentInputBinding()), // paramètres d'URL (:id, ?quizId=) => input() des pages
    provideHttpClient(withInterceptors([authInterceptor])), // ajoute le JWT à chaque requête
    { provide: LOCALE_ID, useValue: 'fr-FR' },
    // <mat-icon> utilise la police « Material Symbols Rounded » (chargée dans index.html).
    provideAppInitializer(() => { inject(MatIconRegistry).setDefaultFontSetClass('material-symbols-rounded'); }),
  ],
};
