# RévisIA — Architecture

> Principe : **l'IA propose, l'enseignant décide.** Aucun contenu généré n'atteint un étudiant sans publication explicite.

## 1. Vue d'ensemble (backend + frontend)

```mermaid
flowchart LR
    subgraph FRONT["FRONTEND — Angular 22 + Angular Material (localhost:4200)"]
        direction TB
        P1["Pages étudiant<br/>catalogue · quiz · résultat · historique"]
        P2["Pages enseignant<br/>cours · quiz · relecture · tableau de bord"]
        C["Composants réutilisables<br/>QuizCard (Web Component &lt;revisia-quiz-card&gt;)<br/>QuestionEditor · StreamingExplanation<br/>ScoreChart · StatusBadge"]
    end

    subgraph TECH["BACKEND — services techniques"]
        GW["api-gateway :8080<br/>routage · CORS · vérif. JWT"]
        EU["discovery-server :8761<br/>Eureka"]
        CS["config-server :8888<br/>config-repo/*.yml"]
    end

    subgraph BIZ["BACKEND — services métier (Spring Boot 3.5)"]
        US["user-service :8081<br/>comptes · JWT · avatars"]
        CO["course-service :8082<br/>PDF (PDFBox) · couvertures"]
        QZ["quiz-service :8083<br/>workflow GENERATING→DRAFT→PUBLISHED"]
        AI["ai-service :8084<br/>Spring AI"]
        AT["attempt-service :8085<br/>tentatives · statistiques"]
    end

    subgraph DATA["Bases H2 (une par service, ~/.revisia/db)"]
        D1[(userdb)]
        D2[(coursedb)]
        D3[(quizdb)]
        D4[(attemptdb)]
    end

    OPENAI(["OpenAI gpt-4o-mini<br/>(ou profil mock hors ligne)"])

    FRONT -- "REST · GraphQL · SSE<br/>(JWT Bearer)" --> GW
    GW -- "lb://... via Eureka" --> US & CO & QZ & AI & AT
    US --- D1
    CO --- D2
    QZ --- D3
    AT --- D4
    QZ -- "REST interne /internal/courses (texte du PDF)" --> CO
    QZ -- "REST interne /internal/ai (@Async)" --> AI
    AT -- "gRPC :9093 GetAnswerKey" --> QZ
    AI -- "HTTPS" --> OPENAI
    BIZ -. "configuration" .-> CS
    BIZ -. "enregistrement" .-> EU
```

## 2. Choix des protocoles (justification)

| Protocole | Où | Pourquoi ici |
|---|---|---|
| **REST** | auth, dépôt de cours (multipart), lancement d'une génération (`202 Accepted`), publication, envoi d'une tentative | Actions simples sur une ressource ; upload de fichiers ; codes HTTP parlants (202, 409, 422). |
| **GraphQL** | quiz-service `/graphql` (relecture), attempt-service `/api/stats/graphql` (tableau de bord) | Données imbriquées (quiz › questions › choix ; stats › histogramme › questions ratées) : le front demande exactement les champs affichés, en une requête. |
| **gRPC** | attempt-service → quiz-service (`QuizAnswerKeyService`, port 9093) | Appel **interne** fréquent (chaque correction), contrat typé `.proto` partagé (`grpc-api`), binaire et rapide ; les bonnes réponses ne passent jamais par la gateway ni le navigateur. |
| **SSE** | notifications « brouillon prêt » (quiz-service) et explication IA mot à mot (ai-service) | Flux serveur → navigateur à sens unique, simple HTTP, traverse la gateway (Netty). |

## 3. Scénario clé : génération asynchrone d'un quiz

```mermaid
sequenceDiagram
    actor E as Enseignant (Angular)
    participant G as api-gateway
    participant Q as quiz-service
    participant C as course-service
    participant A as ai-service
    participant O as OpenAI

    E->>G: GET /api/quizzes/events (SSE, reste ouvert)
    E->>G: POST /api/quizzes {courseId, 10, MEDIUM}
    G->>Q: + X-User-Id / X-User-Role (JWT vérifié)
    Q->>C: GET /internal/courses/{id}/text
    Q-->>E: 202 Accepted (quiz GENERATING)
    Note over Q: après commit : @Async<br/>QuizGenerationWorker
    Q->>A: POST /internal/ai/quizzes/generate
    A->>O: prompt + sortie JSON structurée
    O-->>A: quiz JSON
    A-->>Q: questions validées (4 choix, 1 bonne réponse)
    Q-->>E: SSE "quiz-status" DRAFT → notification « Brouillon prêt »
    E->>G: GraphQL : quiz / updateQuestion / addQuestion / deleteQuestion
    E->>G: POST /api/quizzes/{id}/publish → PUBLISHED (visible étudiants)
```

## 4. Garanties côté backend

- **Identité** : seule la gateway vérifie le JWT ; elle supprime les en-têtes `X-User-*` envoyés par le client puis ajoute les siens.
- **Rôles et propriété** : vérifiés dans chaque service (`CurrentUser.requireTeacher()`, contrôle du propriétaire du quiz / du cours).
- **Contenu non validé invisible** : les routes étudiant ne renvoient que `PUBLISHED`, via un DTO **sans** `correct` ni `explanation`.
- **Une seule tentative** : contrainte `UNIQUE(quizId, studentId)` en base + 409.
- **Relecture** : modification possible uniquement en `DRAFT` ; règles de validité partagées (`QuestionRules`).
- **IA** : JSON validé, questions mal formées écartées, 2ᵉ essai automatique ; échec → `FAILED` + relance ; génération et résumé en `/internal/**` (non routés).

## 5. Organisation du code

```
revisia/
├── backend/                       BACKEND (Java 21, Maven multi-module)
│   ├── config-server/ discovery-server/ api-gateway/   services techniques
│   ├── common/                    bibliothèque partagée (utilisateur courant, erreurs, fichiers, GraphQL)
│   ├── grpc-api/                  contrat gRPC (.proto) + classes générées
│   └── user-service/ course-service/ quiz-service/ ai-service/ attempt-service/
│         └── src/main/java/dev/revisia/<service>/
│               domain/ repository/ service/ web/ (graphql/ grpc/ client/) dto/ seed/
├── config-repo/                   configuration centralisée (1 fichier .yml par service)
├── frontend/                      FRONTEND (Angular 22)
│   └── src/app/ core/ (auth, API REST/GraphQL/SSE) · shared/components/ · pages/{auth,student,teacher}/
├── scripts/                       start-all.ps1 / stop-all.ps1
└── docs/                          architecture.md · PLAN-IMPLEMENTATION.md
```
