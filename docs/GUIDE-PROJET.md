# RévisIA : guide complet du projet

Ce document explique tout ce qui a été construit : ce que fait l'application, l'IA utilisée, le backend et le frontend, où se trouve chaque morceau de code, et comment ajouter une fonctionnalité le jour du test sur machine.

---

## Sommaire

1. [Ce que fait l'application](#1-ce-que-fait-lapplication)
2. [Ce qui a été fait, étape par étape](#2-ce-qui-a-été-fait-étape-par-étape)
3. [L'intelligence artificielle utilisée](#3-lintelligence-artificielle-utilisée)
4. [Architecture générale](#4-architecture-générale)
5. [Le backend, service par service](#5-le-backend-service-par-service)
6. [REST, GraphQL, gRPC, SSE : qui fait quoi et pourquoi](#6-rest-graphql-grpc-sse--qui-fait-quoi-et-pourquoi)
7. [Sécurité : comment marche la connexion (JWT)](#7-sécurité--comment-marche-la-connexion-jwt)
8. [Les bases de données](#8-les-bases-de-données)
9. [Le scénario clé : générer un quiz en arrière-plan](#9-le-scénario-clé--générer-un-quiz-en-arrière-plan)
10. [Le frontend Angular](#10-le-frontend-angular)
11. [Les données de test](#11-les-données-de-test)
12. [Lancer, tester, déboguer](#12-lancer-tester-déboguer)
13. [Préparer le test sur machine (ajouter une fonctionnalité)](#13-préparer-le-test-sur-machine-ajouter-une-fonctionnalité)
14. [Questions probables à l'oral](#14-questions-probables-à-loral)
15. [Limites connues](#15-limites-connues)

---

## 1. Ce que fait l'application

**RévisIA** transforme un cours PDF en quiz grâce à l'IA. Le principe central est : **l'IA propose, l'enseignant décide.** Un quiz généré n'est jamais visible par les étudiants tant que l'enseignant ne l'a pas relu et publié.

**Parcours enseignant**
1. Il dépose un cours PDF, avec une image de couverture facultative (page *Mes cours*).
2. Il choisit le cours, la difficulté et le nombre de questions (5 à 20), puis clique sur *Générer* (page *Mes quiz*).
3. L'application répond **immédiatement**. L'IA travaille en **arrière-plan**, et une notification « Brouillon prêt » apparaît quand elle a fini.
4. Il **relit** chaque question : il peut corriger l'énoncé, les réponses, la bonne réponse et l'explication, supprimer une question, en ajouter une ou ajouter une image.
5. Il **publie**. Le quiz devient alors visible pour les étudiants et n'est plus modifiable.
6. Il consulte le **tableau de bord** : nombre de tentatives, moyenne, histogramme des notes, questions les plus ratées.

**Parcours étudiant**
1. Il choisit un quiz dans la liste des quiz publiés, avec une recherche et un filtre par cours.
2. Il répond aux questions, puis valide. Il n'a droit qu'**une seule tentative** par quiz.
3. Il obtient tout de suite sa **note sur 20** et le détail : sa réponse, la bonne réponse, l'explication de l'enseignant.
4. Sur une question ratée, le bouton **« Expliquer avec l'IA »** affiche une explication qui s'écrit **mot après mot** (streaming).

---

## 2. Ce qui a été fait, étape par étape

Au départ, le projet ne contenait que l'infrastructure : config-server, Eureka, la gateway et un `docker-compose.yml` prévu pour Ollama. Aucun service métier n'existait.

| Étape | Ce qui a été fait |
|---|---|
| Choix de l'IA | Passage à **OpenAI** comme demandé, à la place d'Ollama, avec Spring AI. |
| Interview | Les choix ont été validés avec vous : découpage en services, JWT, une seule tentative, Angular Material, images, etc. Voir `docs/PLAN-IMPLEMENTATION.md`. |
| Environnement | JDK 21 (déjà installé) utilisé à la place de Java 8, Node.js mis à jour en version 26 pour Angular 22. |
| **Docker abandonné** | Docker est facultatif dans le sujet et ne démarrait pas sur votre PC. On l'a remplacé par des **bases H2** (fichiers, sans installation) et par **@Async** à la place de RabbitMQ. |
| Phase 1 | `user-service` (comptes, connexion, JWT, avatars) et le **filtre JWT** de la gateway. |
| Phase 2 | `course-service` : dépôt des PDF, extraction du texte (PDFBox), images de couverture. |
| Phase 3 | `quiz-service` : génération en arrière-plan, notifications SSE, relecture GraphQL, publication, serveur gRPC. |
| Phase 4 | `ai-service` : OpenAI, sortie JSON structurée, deuxième essai automatique, **mode hors ligne `mock`**. |
| Phase 5 | `attempt-service` : tentatives, correction par gRPC, statistiques GraphQL. |
| Phase 6 | Frontend **Angular 22** complet (11 écrans et composants). |
| Phase 7 | Scripts de lancement, README, schéma d'architecture, tests. |

**Vérifications** :
- les **18 tests unitaires** du backend passent ;
- deux scripts de test de bout en bout passent : workflow complet des quiz, puis tentatives et tableau de bord ;
- l'interface a été parcourue automatiquement dans le navigateur Edge, avec des captures d'écran de chaque page.

---

## 3. L'intelligence artificielle utilisée

### Le modèle
- **Fournisseur : OpenAI.**
- **Modèle : `gpt-4o-mini`**, qu'on peut changer avec la variable `OPENAI_MODEL`. Ce modèle est rapide, bon en français, sait renvoyer du JSON fiable et coûte très peu (quelques centimes pour des dizaines de quiz).
- **Bibliothèque : Spring AI 1.1.8** (`spring-ai-starter-model-openai`). C'est la bibliothèque officielle de Spring pour parler aux LLM. On ne fait aucun appel HTTP « à la main » vers OpenAI.
- **Pas d'entraînement de modèle** : on utilise un modèle existant, comme le demande le sujet.

> À ne pas confondre : le **code** du projet a été écrit avec l'aide de l'assistant Claude (Anthropic), mais l'**application RévisIA** n'utilise qu'OpenAI.

### Où est le code de l'IA ?
Tout est dans `backend/ai-service/src/main/java/dev/revisia/ai/` :

| Fichier | Rôle |
|---|---|
| `config/AiConfig.java` | Crée le `ChatClient` avec un **prompt système** : « Tu es l'assistant pédagogique de RévisIA… n'invente pas de faits… ». |
| `service/QuizGenerationService.java` | Construit le **prompt de génération** (nombre de questions, difficulté, langue, 4 propositions, une seule bonne réponse, texte du cours) puis appelle `chatClient.prompt().user(prompt).call().entity(GeneratedQuiz.class)`. |
| `service/TutorService.java` | Explication **en streaming** : `chatClient.prompt()...stream().content()` renvoie un `Flux<String>`, c'est-à-dire les morceaux de texte au fur et à mesure. Ce fichier gère aussi le résumé. |
| `service/TextLimiter.java` | Tronque les cours trop longs à 30 000 caractères, pour limiter le coût et la taille du contexte. |
| `dto/GeneratedQuiz.java`, `GeneratedQuestion.java` | La **forme du JSON** attendu en sortie de l'IA. |
| `config/MockChatModel.java` | Le **faux modèle hors ligne** (plan B). |
| `web/AiController.java` | `POST /api/ai/explain` (public, SSE), appelé par l'étudiant. |
| `web/InternalAiController.java` | `POST /internal/ai/quizzes/generate`, appelé **uniquement** par quiz-service. |

### La sortie structurée (JSON → objets Java)
`.entity(GeneratedQuiz.class)` demande à Spring AI de :
1. ajouter au prompt les instructions de format (le schéma JSON du record `GeneratedQuiz`) ;
2. convertir la réponse JSON du modèle en objet Java.

Le modèle peut quand même se tromper. Les protections sont donc les suivantes :
- `sanitize()` **écarte les questions mal formées** : moins de 4 choix, choix en double, index de bonne réponse invalide ;
- si la réponse est inexploitable, une **deuxième tentative** est faite automatiquement (`MAX_ATTEMPTS = 2`) ;
- quiz-service revérifie chaque question avec `QuestionRules` ;
- si rien n'est exploitable, le quiz passe en **FAILED** et l'enseignant peut cliquer sur *Relancer*.

### Le mode hors ligne (`mock`), votre plan B
Si aucune clé n'est définie, ou avec `.\scripts\start-all.ps1 -Mock`, ai-service démarre avec le profil Spring `mock`. Dans ce cas :
- `MockChatModel` remplace OpenAI. Il fabrique une question par phrase du cours et une explication générique, diffusée mot par mot.
- `config-repo/ai-service-mock.yml` désactive OpenAI (`spring.ai.model.chat: none`).
- **Le reste de l'application ne change pas** : même ChatClient, même JSON, même streaming.

C'est utile le jour du test s'il n'y a pas d'Internet ou si la clé ne fonctionne plus.

### Brancher la vraie clé OpenAI
1. Copiez `.env.example` en `.env`.
2. Remplissez `OPENAI_API_KEY=sk-...` (clé à créer sur https://platform.openai.com/api-keys, avec un peu de crédit).
3. Lancez `.\scripts\stop-all.ps1` puis `.\scripts\start-all.ps1`. Le script affiche « IA : OpenAI (gpt-4o-mini) ».

La clé n'est **jamais** écrite dans le code : `config-repo/ai-service.yml` contient `api-key: ${OPENAI_API_KEY:}`, et `.env` est dans `.gitignore`.

### Sécurité et coût de l'IA
- La génération est en `/internal/**`, un chemin que **la gateway ne route pas**. Un navigateur ne peut donc pas déclencher directement une génération, ce qui évite les coûts abusifs et le contournement de la relecture.
- Seule l'explication (`/api/ai/explain`) est publique, et il faut être connecté.

---

## 4. Architecture générale

Le schéma détaillé (Mermaid, affiché en image par GitHub) est dans **`docs/architecture.md`**.

```
 NAVIGATEUR ── Angular (localhost:4200)
     │  REST / GraphQL / SSE, avec le jeton JWT
     ▼
 api-gateway :8080  ── vérifie le JWT, route vers le bon service (via Eureka)
     │
     ├── user-service    :8081  ── userdb
     ├── course-service  :8082  ── coursedb
     ├── quiz-service    :8083  ── quizdb      ◄── gRPC :9093 ── attempt-service
     ├── attempt-service :8085  ── attemptdb
     └── ai-service      :8084  (sans base)    ──► OpenAI
 config-server :8888 (fournit la configuration)   discovery-server :8761 (Eureka, l'annuaire)
```

**Exigences du sujet** :
- **3 services techniques** : gateway, discovery, config.
- **5 services métier** : user, course, quiz, ai, attempt (le minimum demandé est 4).
- Un service métier **ne lit jamais la base d'un autre**. Il passe par son API (REST interne ou gRPC).

---

## 5. Le backend, service par service

Tout le backend est dans **`backend/`** : un projet Maven multi-module en Java 21, Spring Boot 3.5.16 et Spring Cloud 2025.0.3. Le `pom.xml` racine fixe toutes les versions.

**Chaque service métier suit la même organisation**, ce qui permet de vite retrouver le code :
```
backend/<service>/src/main/java/dev/revisia/<nom>/
├── <Nom>Application.java   point de démarrage
├── domain/        entités JPA (= tables)
├── repository/    accès à la base (Spring Data JPA)
├── service/       règles métier  ← le cœur
├── web/           contrôleurs REST
├── graphql/       contrôleurs GraphQL (si besoin)
├── grpc/          serveur ou client gRPC (si besoin)
├── client/        appels vers d'autres services
├── dto/           objets échangés avec le frontend
└── seed/          données de test
```
La configuration de chaque service est dans **`config-repo/<service>.yml`**. Le fichier local `src/main/resources/application.yml` donne seulement le nom du service et l'adresse du config-server.

### 5.1 Services techniques

| Service | Dossier | À retenir |
|---|---|---|
| **config-server** | `backend/config-server` | Sert les fichiers de `config-repo/`. `application.yml` est commun à tous : base H2, secret JWT, Eureka. |
| **discovery-server** | `backend/discovery-server` | Eureka, l'annuaire. Chaque service s'y inscrit, et la gateway trouve les services avec `lb://nom-du-service`. |
| **api-gateway** | `backend/api-gateway` | Point d'entrée unique. Les routes sont dans `config-repo/api-gateway.yml`. Le filtre de sécurité est `security/JwtAuthenticationFilter.java`. |

### 5.2 Modules partagés (ce ne sont pas des services)

| Module | Contenu |
|---|---|
| **`backend/common`** | Code commun à tous les services métier. `CurrentUser` donne l'utilisateur connecté, lu dans les en-têtes posés par la gateway. `ApiException` et `CommonExceptionHandler` produisent des erreurs propres (403, 404, 409…). `FileStorage` gère le stockage des fichiers déposés. `PlaceholderImages` génère les images de démo. `GraphQlSecurityConfig` place l'utilisateur dans le contexte GraphQL. |
| **`backend/grpc-api`** | Le **contrat gRPC** `src/main/proto/quiz_answer_key.proto`. À la compilation, Maven génère les classes Java utilisées par le serveur (quiz-service) et le client (attempt-service). |

### 5.3 user-service (port 8081)
Il gère les comptes, la connexion et les avatars.

| Fichier | Rôle |
|---|---|
| `domain/AppUser.java` | Table `users` : email unique, mot de passe **haché BCrypt**, nom, rôle `TEACHER`/`STUDENT`, avatar. |
| `service/UserService.java` | Inscription (toujours un compte ÉTUDIANT), connexion, avatar. |
| `security/JwtService.java` | **Crée le JWT** (signé HMAC-SHA256, valable 8 h, avec l'id, le rôle et le nom). |
| `web/AuthController.java` | `POST /api/auth/register`, `POST /api/auth/login`. |
| `web/UserController.java` | `GET /api/users/me`, `PUT /api/users/me/avatar`, `GET /api/media/avatars/{fichier}`. |
| `seed/UserSeeder.java` | 3 enseignants et 40 étudiants (Datafaker). |

### 5.4 course-service (port 8082)
Il gère les cours PDF et les images de couverture.

| Fichier | Rôle |
|---|---|
| `domain/Course.java` | Table `courses` : titre, enseignant, PDF, **texte extrait**, nombre de pages, couverture. |
| `service/PdfTextExtractor.java` | **PDFBox** extrait le texte au moment du dépôt. Un PDF scanné ou illisible renvoie une erreur 422 claire. |
| `service/CourseService.java` | Dépôt (réservé aux enseignants), vérification du propriétaire. |
| `web/CourseController.java` | `GET/POST /api/courses`, `/api/courses/mine`, `/api/courses/{id}/pdf`, `/api/media/covers/{fichier}`. |
| `web/InternalCourseController.java` | `GET /internal/courses/{id}/text`, appelé par quiz-service (non exposé). |
| `seed/CourseSeeder.java` | 6 vrais cours en français : photosynthèse, système solaire, Révolution française, second degré, réseaux, POO. Les PDF sont générés par `SimplePdfWriter`. |

### 5.5 quiz-service (port 8083, gRPC 9093) : le cœur
Il gère tout le workflow « l'IA propose, l'enseignant décide ».

| Fichier | Rôle |
|---|---|
| `domain/Quiz.java`, `Question.java`, `Choice.java` | Tables `quizzes`, `questions`, `choices`. `QuizStatus` vaut **GENERATING → DRAFT → PUBLISHED**, ou **FAILED**. |
| `domain/QuestionType.java` | `SINGLE_CHOICE`, avec de la place pour le vrai/faux. |
| `service/QuizService.java` | **Toutes les règles** : vérification des droits, modification seulement en DRAFT, publication, liste étudiant limitée à PUBLISHED. |
| `service/QuestionRules.java` | Une question est valide si elle a un énoncé, 2 à 6 réponses non vides et différentes, et **exactement une** bonne réponse. |
| `service/QuizGenerationWorker.java` | La génération **en arrière-plan** (`@Async` et `@TransactionalEventListener`). |
| `service/NotificationHub.java` | Les **notifications SSE** vers les enseignants. |
| `client/CourseClient.java`, `AiClient.java` | Appels REST internes vers course-service et ai-service. |
| `dto/QuizViews.java` | Les vues **enseignant** (avec les bonnes réponses) et **étudiant** (sans les bonnes réponses). |
| `web/QuizRestController.java` | REST : générer (202), publier, relancer, supprimer, image de question, flux SSE, liste et quiz à jouer pour l'étudiant. |
| `graphql/QuizGraphQlController.java` et `resources/graphql/quiz.graphqls` | GraphQL : `quiz`, `myQuizzes`, `updateQuestion`, `addQuestion`, `deleteQuestion`, `renameQuiz`. |
| `grpc/QuizAnswerKeyGrpcService.java` | **Serveur gRPC** : renvoie le corrigé d'un quiz. |
| `seed/QuizSeeder.java` | 6 quiz publiés et 1 brouillon à relire. |

### 5.6 ai-service (port 8084)
Voir la [partie 3](#3-lintelligence-artificielle-utilisée).

### 5.7 attempt-service (port 8085)
Il gère les tentatives, la correction et les statistiques.

| Fichier | Rôle |
|---|---|
| `domain/Attempt.java` | Table `attempts`, avec la contrainte **UNIQUE(quizId, studentId)** qui impose une seule tentative. `grade20()` calcule la note sur 20. |
| `domain/AttemptAnswer.java` | La réponse donnée à chaque question. `choiceId = null` signifie « sans réponse », compté faux. |
| `grpc/QuizAnswerKeyClient.java` | **Client gRPC** qui demande le corrigé à quiz-service. |
| `service/Grader.java` | **Correction** : une fonction simple, testée. |
| `service/AttemptService.java` | Envoi d'une tentative (409 si déjà passé, 404 si brouillon) et résultat détaillé. |
| `service/StatsService.java` | Statistiques : moyenne, meilleure et plus basse note, histogramme (tranches de 4 points), questions les plus ratées. |
| `web/AttemptController.java` | REST : `POST /api/attempts`, `GET /api/attempts/mine`, `GET /api/attempts/quiz/{id}`. |
| `graphql/StatsGraphQlController.java` et `resources/graphql/stats.graphqls` | GraphQL `/api/stats/graphql` : `quizStats`, `quizzesStats`. |
| `seed/AttemptSeeder.java` | Environ 180 tentatives réalistes. Le seeder attend que quiz-service réponde en gRPC. |

---

## 6. REST, GraphQL, gRPC, SSE : qui fait quoi et pourquoi

Le sujet impose ces trois technologies **là où elles sont pertinentes**. Voici leur place dans le projet, avec la justification à donner à l'oral :

| Technologie | Où | Pourquoi c'est le bon choix ici |
|---|---|---|
| **REST** | Connexion, dépôt de PDF, lancement d'une génération, publication, envoi d'une tentative | Ce sont des **actions simples** sur une ressource. REST gère bien l'**upload de fichiers** (multipart) et les codes HTTP ont un sens : **202** « demande acceptée, résultat plus tard », **409** « déjà passé », **422** « PDF illisible ». |
| **GraphQL** | La **relecture** (quiz-service) et le **tableau de bord** (attempt-service) | Les données sont **imbriquées** (quiz › questions › choix ; stats › histogramme › questions ratées). Le frontend demande **exactement les champs** qu'il affiche, en **une seule requête**, et chaque modification (mutation) renvoie l'objet à jour. Ajouter une statistique revient à ajouter un champ. |
| **gRPC** | attempt-service → quiz-service (récupérer le corrigé) | C'est un appel **interne entre services**, fréquent (à chaque correction). Le **contrat est typé** (`.proto`) et vérifié à la compilation, et le format est binaire et rapide. Les **bonnes réponses ne passent jamais par la gateway ni par le navigateur**. |
| **SSE** | Notification « brouillon prêt » et explication mot à mot | Le serveur pousse des données au navigateur **dans un seul sens**. C'est du HTTP simple, plus léger qu'un WebSocket. |

---

## 7. Sécurité : comment marche la connexion (JWT)

1. L'utilisateur se connecte avec `POST /api/auth/login`. user-service vérifie le mot de passe (BCrypt) et renvoie un **JWT** signé.
2. Angular stocke le jeton (`core/auth.service.ts`) et l'ajoute à **chaque requête** (`core/auth.interceptor.ts`, en-tête `Authorization: Bearer ...`).
3. La **gateway** (`JwtAuthenticationFilter.java`) vérifie la signature et la date d'expiration. Elle **supprime** les en-têtes `X-User-*` éventuellement envoyés par un pirate, puis ajoute les vrais : `X-User-Id`, `X-User-Role` et `X-User-Name`.
4. Chaque service lit ces en-têtes grâce à `CurrentUser` (dans `common`) et vérifie le rôle (`requireTeacher()`, `requireStudent()`) et le **propriétaire** (un enseignant ne voit que ses quiz).

Routes publiques (sans jeton) : `/api/auth/**` et les images `GET /api/media/**`, pour qu'elles puissent s'afficher dans les balises `<img>`.

Le secret JWT est défini **une seule fois** dans `config-repo/application.yml` (`revisia.jwt.secret`). user-service s'en sert pour signer, la gateway pour vérifier.

---

## 8. Les bases de données

- **H2 en mode fichier**, une base par service : `userdb`, `coursedb`, `quizdb`, `attemptdb`. H2 est une base SQL écrite en Java : **aucune installation** n'est nécessaire. Le sujet laisse le choix de la base.
- Les fichiers sont dans **`C:\Users\pc\.revisia\db\`**, et les fichiers déposés (PDF, images) dans **`C:\Users\pc\.revisia\storage\`**.
- Les tables sont créées automatiquement à partir des entités (`ddl-auto: update`).
- **Pour voir les tables** : ouvrez `http://localhost:8081/h2-console` (ou 8082, 8083, 8085 selon le service), avec l'URL JDBC `jdbc:h2:file:~/.revisia/db/userdb`, l'utilisateur `sa` et un mot de passe vide.
- Pour revenir aux données de test neuves : `.\scripts\start-all.ps1 -Reset`.

---

## 9. Le scénario clé : générer un quiz en arrière-plan

C'est la partie la plus technique. Il faut savoir l'expliquer :

1. Angular appelle `POST /api/quizzes` avec `{courseId, questionCount, difficulty}`.
2. `QuizService.requestGeneration()` effectue plusieurs étapes :
   - il vérifie que le cours appartient à l'enseignant, via course-service ;
   - il refuse un double clic avec une erreur **409** si une génération est déjà en cours ;
   - il enregistre un quiz **GENERATING** ;
   - il publie un **événement** `GenerationRequestedEvent` ;
   - il **répond tout de suite 202**.
3. `QuizGenerationWorker.onGenerationRequested()` est annoté :
   - `@TransactionalEventListener(AFTER_COMMIT)` : il ne démarre que lorsque le quiz est **bien enregistré** ;
   - `@Async` : il tourne sur **un autre thread**, donc l'enseignant n'attend pas.
4. Le worker appelle ai-service, qui appelle OpenAI. Cette étape peut durer de 10 à 60 secondes.
5. Le quiz passe en **DRAFT** (ou **FAILED**), puis `NotificationHub` envoie un événement SSE `quiz-status` à l'enseignant.
6. Dans Angular, `TeacherNotificationsService` reçoit l'événement, affiche « Brouillon prêt » et met à jour la liste sans recharger la page.

> Pourquoi pas RabbitMQ ? Il était prévu, mais il demandait Docker. `@Async` répond à l'exigence « génération en arrière-plan sans bloquer l'enseignant », avec moins de pièces à installer. Le sujet proposait d'ailleurs « RabbitMQ **ou** @Async ».

---

## 10. Le frontend Angular

Tout est dans **`frontend/`** : Angular **22.3**, Angular Material, ng2-charts (Chart.js) et Angular Elements.

```
frontend/src/
├── main.ts                    démarrage + enregistrement du Web Component <revisia-quiz-card>
├── styles.scss                thème Material + styles communs
└── app/
    ├── app.ts                 barre de navigation (selon le rôle) + avatar + déconnexion
    ├── app.routes.ts          les routes (/login, /student/..., /teacher/...)
    ├── app.config.ts          HttpClient + intercepteur JWT, graphiques, langue française
    ├── core/                  logique sans affichage
    │   ├── models.ts          types TypeScript (miroir des DTO Java)
    │   ├── auth.service.ts    session, JWT
    │   ├── auth.interceptor.ts  ajoute le JWT, gère le 401, messages d'erreur
    │   ├── guards.ts          protège les pages selon le rôle
    │   ├── api.ts             UN service Angular PAR microservice (UserApi, CourseApi, QuizApi, AttemptApi, AiApi)
    │   ├── graphql.service.ts client GraphQL minimal (un simple POST {query, variables})
    │   ├── sse.ts             lecture d'un flux SSE avec fetch (permet POST + JWT)
    │   └── teacher-notifications.service.ts  écoute les notifications SSE des enseignants
    ├── shared/components/     LES COMPOSANTS RÉUTILISABLES (exigence « au moins 4 composants web »)
    │   ├── quiz-card.component.ts             n°1 carte de quiz — AUSSI exportée en Web Component
    │   ├── question-editor.component.ts       n°2 éditeur de question (relecture)
    │   ├── streaming-explanation.component.ts n°3 explication IA mot à mot
    │   ├── score-chart.component.ts           n°4 histogramme des notes
    │   └── status-badge.component.ts          n°5 badge de statut
    └── pages/
        ├── auth/login.page.ts                 connexion / inscription
        ├── student/catalogue.page.ts          liste des quiz (utilise <revisia-quiz-card>)
        ├── student/play.page.ts               passer un quiz
        ├── student/result.page.ts             note + détail + explication IA
        ├── student/my-results.page.ts         historique
        ├── teacher/courses.page.ts            dépôt de cours PDF
        ├── teacher/quizzes.page.ts            générer + suivre ses quiz
        ├── teacher/review.page.ts             relecture + publication
        └── teacher/dashboard.page.ts          tableau de bord
```

**Les « composants web »** : le sujet ne précise pas s'il s'agit de composants Angular ou de vrais Web Components. Le projet couvre **les deux interprétations** :
- 5 composants Angular réutilisables ;
- `QuizCardComponent` est en plus transformé en **Web Component standard** `<revisia-quiz-card>` grâce à **Angular Elements** (`main.ts`), et utilisé sous cette forme dans le catalogue étudiant (`CUSTOM_ELEMENTS_SCHEMA`).

**Techniques Angular utilisées** :
- composants *standalone* ;
- **signals** (`signal`, `computed`, `effect`, `input()`, `output()`) ;
- nouveau contrôle de flux `@if` / `@for` ;
- chargement des pages à la demande (`loadComponent`) ;
- Angular 22 « zoneless » : la détection des changements se fait par les signals.

**Multimédia** (exigence du sujet) : images de couverture des cours, image facultative dans une question, avatars, aperçu du PDF du cours.

**Proxy de développement** : `frontend/proxy.conf.json` redirige `/api` et `/graphql` vers la gateway (8080). Les URL restent donc relatives et il n'y a pas de problème de CORS.

---

## 11. Les données de test

Elles sont créées **automatiquement au premier lancement**, ou après `-Reset` :

| Service | Données | Fichier |
|---|---|---|
| user-service | 3 enseignants (`prof1..3@revisia.dev`) et **40 étudiants** (Datafaker, noms français). Le premier étudiant est `etudiant@revisia.dev`. Tous ont le mot de passe `revisia123` et un avatar généré. | `seed/UserSeeder.java` |
| course-service | 6 cours avec PDF et couverture | `seed/CourseSeeder.java` |
| quiz-service | 6 quiz publiés (5 questions chacun) et 1 brouillon | `seed/QuizSeeder.java` |
| attempt-service | Environ 180 tentatives. Chaque étudiant a un « niveau » et chaque question une difficulté aléatoire, ce qui donne un tableau de bord réaliste. | `seed/AttemptSeeder.java` |

Les ids sont stables (enseignants 1 à 3, étudiants 4 à 43, cours 1 à 6), ce qui permet aux seeds des différents services de se correspondre.

---

## 12. Lancer, tester, déboguer

```powershell
.\scripts\start-all.ps1           # démarre tout (compile si besoin), puis http://localhost:4200
.\scripts\start-all.ps1 -Build    # après avoir modifié du code Java
.\scripts\start-all.ps1 -Reset    # données de test neuves
.\scripts\stop-all.ps1            # tout arrêter
```

- **Ordre de démarrage**, géré par le script : config-server → Eureka → services métier → gateway → Angular.
- **Journaux** : `C:\Users\pc\.revisia\logs\<service>.log`. En cas d'erreur, c'est le premier endroit à regarder.
- **Eureka** : http://localhost:8761 affiche les services inscrits.
- **GraphiQL** (tester GraphQL) : http://localhost:8083/graphiql. Il faut ajouter les en-têtes `X-User-Id: 1` et `X-User-Role: TEACHER`.
- **Tests** : `cd backend; .\mvnw.cmd test` (18 tests).

| Test | Ce qu'il vérifie |
|---|---|
| `QuestionRulesTest` | Les règles de validité d'une question et le fait que toutes les questions de démo sont valides. |
| `GraderAndStatsTest` | La correction (une réponse manquante compte faux, une réponse étrangère est refusée) et les statistiques. |
| `QuizGenerationServiceTest`, `MockChatModelTest` | La génération IA et le mode hors ligne. |
| `CourseSeedPdfTest` | La création et la lecture des PDF, accents compris. |
| `JwtAuthenticationFilterTest` | Les routes publiques et protégées de la gateway. |

Après une modification du frontend, Angular recharge la page tout seul. Après une modification Java, il faut arrêter, relancer avec `start-all.ps1 -Build`, puis attendre une trentaine de secondes que tout soit à nouveau inscrit dans Eureka.

---

## 13. Préparer le test sur machine (ajouter une fonctionnalité)

Le prof va vous demander d'**ajouter des fonctionnalités en direct**. Voici les fichiers à toucher pour les ajouts les plus probables.

### Ajouter les questions vrai/faux
1. `quiz-service/.../domain/QuestionType.java` : ajouter `TRUE_FALSE`.
2. `quiz-service/.../service/QuestionRules.java` : pour `TRUE_FALSE`, exiger exactement 2 choix, « Vrai » et « Faux ».
3. `quiz-service/.../dto/QuizInputs.java` (`QuestionInput`) et `resources/graphql/quiz.graphqls` : ajouter un champ `type`.
4. Frontend `question-editor.component.ts` : proposer le type et pré-remplir « Vrai » / « Faux ».

La correction (`Grader`) **ne change pas** : c'est toujours « une bonne réponse parmi les choix ».

### Ajouter un minuteur au quiz
Le minuteur est purement frontend. Dans `pages/student/play.page.ts`, ajoutez un signal `remaining` et un `setInterval` qui appelle `submit()` à zéro. Pour une durée par quiz, il faut en plus un champ `durationMinutes` dans `Quiz.java`, `QuizSummary` et `StudentQuiz`.

### Ajouter une statistique au tableau de bord
1. `attempt-service/.../service/StatsService.java` : calculer la nouvelle valeur dans `compute()` et l'ajouter au record `QuizStats`.
2. `attempt-service/.../resources/graphql/stats.graphqls` : ajouter le champ.
3. Frontend `core/api.ts` (requête `stats`) et `pages/teacher/dashboard.page.ts` : demander le champ et l'afficher.

C'est tout l'intérêt de GraphQL : aucune nouvelle route à créer.

### Ajouter un filtre (par difficulté, par exemple)
Dans `pages/student/catalogue.page.ts`, ajoutez un signal `difficultyFilter`, un `mat-select` et une condition dans le `computed` nommé `filtered`.

### Ajouter un nouvel écran
1. Créez `pages/.../xxx.page.ts` en copiant une page existante.
2. Ajoutez la route dans `app.routes.ts` et le lien dans la barre de navigation de `app.ts`.

### Règle générale
Pour **le backend**, travaillez dans l'ordre `domain` → `service` → `web`/`graphql` → `dto`. Pour **le frontend**, dans l'ordre `core/models.ts` → `core/api.ts` → page ou composant.

---

## 14. Questions probables à l'oral

**Pourquoi des microservices et ce découpage ?**
Chaque service correspond à un domaine (comptes, cours, quiz, IA, tentatives), possède sa base et peut évoluer seul. ai-service est isolé car il dépend d'un fournisseur externe : on peut changer de modèle sans toucher au reste.

**Comment garantissez-vous qu'un étudiant ne voit jamais un contenu non validé ?**
C'est garanti **côté backend**, pas seulement dans l'interface :
- la liste étudiant ne renvoie que les quiz `PUBLISHED` (`QuizRepository.findByStatus...`) ;
- `studentQuiz()` renvoie 404 pour un brouillon ;
- le DTO étudiant **ne contient pas** le champ `correct` ;
- une tentative sur un brouillon est refusée (attempt-service vérifie `published` dans le corrigé gRPC).

**Que se passe-t-il si l'IA renvoie n'importe quoi ?**
Le JSON est validé et les questions invalides sont écartées. Une deuxième tentative est faite automatiquement. Si l'échec persiste, le quiz passe en FAILED avec un message, et l'enseignant peut relancer. Et de toute façon, l'enseignant relit tout avant de publier.

**Et si OpenAI est indisponible le jour de la démo ?**
Le profil `mock` permet de travailler hors ligne avec le même code applicatif. Le script l'active automatiquement s'il n'y a pas de clé.

**Pourquoi H2 et pas PostgreSQL ?**
Le sujet laisse le choix de la base, et H2 ne demande aucune installation, ce qui est fiable pour le test sur machine. Grâce à JPA, passer à PostgreSQL revient à changer l'URL et le driver.

**Comment empêchez-vous deux tentatives ?**
Une vérification dans `AttemptService` renvoie 409, et la **contrainte UNIQUE** en base protège même en cas de double clic simultané.

**Que fait la gateway ?**
Elle est le point d'entrée unique, route via Eureka, vérifie le JWT et transmet l'identité. Les services n'ont pas besoin de connaître le JWT.

**Pourquoi SSE avec fetch plutôt qu'EventSource ?**
`EventSource` ne permet ni d'envoyer l'en-tête `Authorization` ni de faire un POST. `core/sse.ts` lit le flux avec `fetch` et `ReadableStream`.

---

## 15. Limites connues

- **La vraie IA OpenAI n'a pas encore été testée avec une clé.** Tout a été validé avec le mode `mock`, qui utilise exactement le même chemin de code. Faites un essai dès que vous avez une clé.
- Les services font confiance aux en-têtes `X-User-*`. C'est sûr tant qu'on passe par la gateway, mais un service appelé directement sur son port ne serait pas protégé. En production, on fermerait ces ports.
- La notification SSE est perdue si l'enseignant n'est pas connecté au moment où la génération se termine. Ce n'est pas grave : la liste « Mes quiz » affiche le bon statut au rechargement.
- Les fichiers `docker-compose.yml` et `docker/` ne servent plus (Docker abandonné) et peuvent être supprimés.
- Le code n'est pas encore enregistré dans git (pas de commit).
