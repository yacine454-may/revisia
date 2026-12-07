# revisia-app : frontend Angular de RévisIA

Application Angular 22 (composants autonomes, signaux, Angular Material 3). Le lancement complet de l'application est décrit dans le
[README à la racine du dépôt](../../README.md).

```powershell
npm install     # la première fois
npm start       # http://localhost:4200 ; /api et /graphql sont relayés vers la gateway (proxy.conf.json)
npx ng build    # compilation de production (dist/)
```

- `src/app/core/` : appels aux API (REST, GraphQL, SSE), session et modèles.
- `src/app/pages/` : un écran par route (`student/`, `teacher/`, connexion, profil, administration).
- `src/app/shared/components/` : composants réutilisés (carte de quiz en Web Component, éditeur de question, graphique, badge, explication de l'IA).
