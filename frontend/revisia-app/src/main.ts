import { createCustomElement } from '@angular/elements';
import { bootstrapApplication } from '@angular/platform-browser';
import { App } from './app/app';
import { appConfig } from './app/app.config';
import { QuizCardComponent } from './app/shared/components/quiz-card.component';

bootstrapApplication(App, appConfig)
  .then((appRef) => {
    // Angular Elements : QuizCardComponent devient un Web Component standard <revisia-quiz-card>,
    // utilisable dans n'importe quelle page HTML (et utilisé tel quel dans le catalogue étudiant).
    if (!customElements.get('revisia-quiz-card')) {
      customElements.define('revisia-quiz-card', createCustomElement(QuizCardComponent, { injector: appRef.injector }));
    }
  })
  .catch((err) => console.error(err));
