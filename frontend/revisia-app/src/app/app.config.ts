import { registerLocaleData } from '@angular/common';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import localeFr from '@angular/common/locales/fr';
import { ApplicationConfig, inject, LOCALE_ID, provideAppInitializer, provideBrowserGlobalErrorListeners } from '@angular/core';
import { MatIconRegistry } from '@angular/material/icon';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { routes } from './app.routes';
import { authInterceptor } from './core/auth';

registerLocaleData(localeFr); // dates et nombres au format français (12,5)

// [EXPLICATION] Réglages globaux de l'application, lus au démarrage par main.ts. On les écrit une fois,
// toutes les pages en profitent.
export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    // [EXPLICATION] Active la navigation entre pages avec la table des routes (app.routes.ts).
    provideRouter(routes, withComponentInputBinding()), // paramètres d'URL (:id, ?quizId=) => input() des pages
    // [EXPLICATION] Active les appels HTTP vers le backend. L'intercepteur (core/auth.ts) ajoute le jeton JWT
    // à chaque requête.
    provideHttpClient(withInterceptors([authInterceptor])), // ajoute le JWT à chaque requête
    // [EXPLICATION] Format français pour les dates et les nombres (pipes date et number dans les templates).
    { provide: LOCALE_ID, useValue: 'fr-FR' },
    // <mat-icon> utilise la police « Material Symbols Rounded » (chargée dans index.html).
    provideAppInitializer(() => { inject(MatIconRegistry).setDefaultFontSetClass('material-symbols-rounded'); }),
  ],
};
