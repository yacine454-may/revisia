import { createCustomElement } from '@angular/elements';
import { bootstrapApplication } from '@angular/platform-browser';
import { App } from './app/app';
import { appConfig } from './app/app.config';
import { QuizCardComponent } from './app/shared/components/quiz-card.component';

// [EXPLICATION] POINT DE DÉPART du front : Angular démarre ici.
// bootstrapApplication affiche le composant App (app.ts) à la place de <app-root> dans index.html, avec les
// réglages d'app.config.ts.
bootstrapApplication(App, appConfig)
  .then((appRef) => {
    // Angular Elements : QuizCardComponent devient un Web Component standard <revisia-quiz-card>,
    // utilisable dans n'importe quelle page HTML (et utilisé tel quel dans le catalogue étudiant).
    // [EXPLICATION] Transforme la carte de quiz (shared/components/quiz-card) en balise HTML standard
    // <revisia-quiz-card>. Le catalogue étudiant l'utilise ainsi.
    if (!customElements.get('revisia-quiz-card')) {
      customElements.define('revisia-quiz-card', createCustomElement(QuizCardComponent, { injector: appRef.injector }));
    }
  })
  .catch((err) => console.error(err));
