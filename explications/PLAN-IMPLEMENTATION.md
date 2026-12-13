# RévisIA — Plan d'implémentation (rendu le 1er décembre 2026)

Principe : **l'IA propose, l'enseignant décide.** Chaque phase se termine par un état qui compile et se lance.

> Décision du 22/11 : **pas de Docker** (facultatif). Bases **H2 en mode fichier** (une par service, `~/.revisia/db`)
> et génération asynchrone par **@Async** dans quiz-service (au lieu de RabbitMQ). Lancement : `scripts/start-all.ps1`.

État : phases 0 à 5 terminées et testées de bout en bout (backend complet). Reste : frontend (6) et finitions (7).

## Ports et responsabilités

| Couche | Service | Port | Base | Protocoles exposés |
|---|---|---|---|---|
| technique | config-server | 8888 | – | – |
| technique | discovery-server (Eureka) | 8761 | – | – |
| technique | api-gateway | 8080 | – | point d'entrée unique, filtre JWT |
| métier | user-service | 8081 | userdb (H2) | REST `/api/auth/**`, `/api/users/**` |
| métier | course-service | 8082 | coursedb | REST `/api/courses/**`, `/api/media/**` |
| métier | quiz-service | 8083 (+ gRPC 9093) | quizdb | REST `/api/quizzes/**`, GraphQL `/graphql`, SSE, gRPC `QuizAnswerKey` |
| métier | ai-service | 8084 | – | SSE `/api/ai/explain` (public), REST `/internal/ai/**` (appelé par quiz-service) ; profil `mock` hors ligne |
| métier | attempt-service | 8085 | attemptdb | REST `/api/attempts/**`, GraphQL `/api/stats/graphql` (tableau de bord), client gRPC |
| front | Angular 22 + Material | 4200 | – | – |

## Phase 0 — Environnement
- JDK 21 Temurin ; Node 26 (Angular 22.3 exige ≥ 22.22.3).
- `scripts/start-all.ps1` : compile si besoin puis lance les services dans l'ordre (config → discovery → métier → gateway → Angular) ; `-Reset` recrée les données de test ; IA hors ligne automatique sans clé OpenAI.
- Module partagé `common` (utilisateur courant, erreurs, stockage) et `grpc-api` (contrat .proto).

## Phase 1 — user-service + JWT
- Entité `User` (email unique, BCrypt, rôle TEACHER|STUDENT, avatarUrl). `POST /api/auth/register` (crée un STUDENT), `POST /api/auth/login` → JWT (jjwt, HS256, 8 h), `GET /api/users/me`, upload d'avatar.
- Gateway : `JwtAuthFilter` (GlobalFilter) — routes publiques `/api/auth/**` et `/api/media/**` ; sinon vérifie le JWT et ajoute `X-User-Id`, `X-User-Role`, `X-User-Name`.
- Seed Datafaker : 3 enseignants + 40 étudiants (ids stables, mot de passe commun de démo).

## Phase 2 — course-service
- `Course(teacherId, title, description, pdfPath, coverUrl)` ; upload PDF (≤ 10 Mo) et image de couverture dans `storage/`.
- `GET /api/media/{fichier}` sert les images (multimédia). Seed : 6 cours avec couvertures.

## Phase 3 — quiz-service (cœur du workflow)
- Entités `Quiz(status GENERATING|DRAFT|PUBLISHED|FAILED)`, `Question(type, statement, imageUrl, explanation, position)`, `Choice(text, correct)`.
- `POST /api/quizzes` (enseignant, `courseId`, `difficulty`, `questionCount` 5..20) → **202** + quiz `GENERATING` ; événement après commit → `QuizGenerationWorker` (@Async) appelle ai-service.
- Brouillon prêt → `DRAFT` (ou `FAILED`, relançable) et notification de l'enseignant par **SSE** (`GET /api/quizzes/events`).
- Relecture : GraphQL `quiz(id)` + mutations `updateQuestion`, `deleteQuestion`, `addQuestion` (seulement en `DRAFT`, seulement par le propriétaire). `POST /api/quizzes/{id}/publish`.
- Garantie backend : les routes étudiant filtrent `status = PUBLISHED` et utilisent un DTO **sans** le champ `correct`.
- gRPC `QuizAnswerKey.GetAnswerKey(quizId)` (réservé aux appels internes).

## Phase 4 — ai-service asynchrone
- Endpoint interne `/internal/ai/quizzes/generate` appelé par quiz-service (via Eureka).
- 5 ≤ questionCount ≤ 20, 1 nouvelle tentative si la sortie est invalide.
- Profil `mock` : quiz et explication en streaming préenregistrés (démo sans Internet).

## Phase 5 — attempt-service
- `POST /api/attempts` (étudiant, une seule fois par quiz : contrainte UNIQUE) → correction via **gRPC** → note + détail.
- `GET /api/attempts/mine`, `GET /api/attempts/{id}`.
- GraphQL `quizStats(quizId)` : tentatives, moyenne, questions les plus ratées, distribution des notes.
- Seed : environ 200 tentatives réalistes sur les quiz publiés du seed.

## Phase 6 — Frontend Angular
- Écrans : connexion/inscription, liste des quiz (filtre par cours), passage du quiz, résultat + explication, espace enseignant (cours, dépôt PDF, relecture, tableau de bord).
- Composants réutilisables : `QuizCardComponent`, `QuestionEditorComponent`, `StreamingExplanationComponent`, `ScoreChartComponent` (ng2-charts) ; `QuizCardComponent` est aussi exporté en Web Component (Angular Elements).
- Intercepteur JWT, guards par rôle, services HTTP / GraphQL (Apollo Angular) / SSE.

## Phase 7 — Finitions
- README (lancement en 5 commandes), schéma d'architecture (`docs/architecture.md`), tests prioritaires (workflow des statuts, correction, filtre PUBLISHED), répétition de la démo.

## Préparation au test sur machine
Ajouts probables : vrai/faux (champ `type` déjà présent), minuteur, filtre, nouvelle statistique (requête GraphQL de plus). Chaque service suit la même structure `web/ service/ repository/ domain/ dto/`.
