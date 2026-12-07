# RévisIA

**Projet Ingénierie Web, thème 1 : Mehdi Ahmed Yacine, groupe G1.**

RévisIA est une plateforme web de révision fondée sur un principe : **« l'IA propose, l'enseignant décide »**.
L'enseignant dépose un cours en PDF. Une IA en tire un quiz en arrière-plan. L'enseignant relit, corrige puis publie ce quiz.
Les étudiants passent les quiz publiés, obtiennent tout de suite leur note et la correction, et peuvent demander à l'IA une explication qui s'affiche mot après mot.

- **Lancer l'application** : voir le guide [docs/README.md](docs/README.md).
- **Rapport du projet** : [docs/Mehdi Ahmed Yacine G1.pdf](docs/Mehdi%20Ahmed%20Yacine%20G1.pdf).

## Fonctionnalités

| Rôle | Ce qu'il peut faire |
|---|---|
| **Enseignant** | Déposer, modifier et supprimer ses cours (PDF et image de couverture). Générer un quiz avec l'IA (5 à 20 questions, 3 niveaux). Relire le brouillon : corriger, supprimer ou ajouter des questions à **choix unique**, à **plusieurs bonnes réponses** ou **Vrai/Faux**. Publier. Suivre les résultats dans un **tableau de bord** et consulter le **bulletin** de chaque étudiant. |
| **Étudiant** | Parcourir les quiz publiés, en passer chacun **une fois**, voir sa note sur 20 et la correction. Demander une **explication à l'IA** sur une question ratée. Consulter **Mes cours**, **Mes résultats** et **Mon bulletin** (notes par cours, moyennes, appréciation, impression). |
| **Administrateur** | **Valider ou refuser** les demandes de comptes enseignants (un enseignant ne peut se connecter qu'après son accord). Gérer tous les comptes : rôle, nouveau mot de passe, suppression. |
| **Tous** | Modifier son profil (photo, nom, e-mail, mot de passe) et supprimer son compte. |

## Architecture

```mermaid
flowchart TB
    subgraph FE["Frontend Angular 22 (port 4200)"]
        UI["Pages par rôle<br/>étudiant · enseignant · administrateur"]
    end

    GW["api-gateway :8080<br/>routage, CORS, vérification du JWT"]
    CFG["config-server :8888<br/>config-repo/"]
    EUR["discovery-server :8761<br/>Eureka"]

    subgraph MS["Services métier (une base H2 chacun)"]
        US["user-service :8081<br/>comptes, JWT, administration"]
        CS["course-service :8082<br/>cours PDF, extraction du texte"]
        QS["quiz-service :8083<br/>quiz, relecture GraphQL, SSE<br/>serveur gRPC :9093"]
        AI["ai-service :8084<br/>Spring AI (Groq / OpenAI)"]
        AS["attempt-service :8085<br/>tentatives, correction,<br/>statistiques, bulletins"]
    end

    UI -- "REST · GraphQL · SSE<br/>Authorization: Bearer JWT" --> GW
    GW --> US & CS & QS & AI & AS
    QS -- "REST interne : texte du cours" --> CS
    QS -- "REST interne : génération" --> AI
    CS -- "REST interne : nombre de quiz" --> QS
    AS -- "gRPC : corrigé du quiz" --> QS
    AI -- HTTPS --> LLM[("Modèle d'IA<br/>gpt-oss-120b")]
    MS -. "configuration" .-> CFG
    MS -. "inscription / découverte" .-> EUR
```

| Service | Port | Rôle | Protocoles | Base |
|---|---|---|---|---|
| config-server | 8888 | configuration centralisée (dossier `config-repo/`) | — | — |
| discovery-server | 8761 | annuaire Eureka : les services s'y trouvent par leur nom | — | — |
| api-gateway | 8080 | seul point d'entrée du navigateur : routage, CORS, premier contrôle du JWT | — | — |
| user-service | 8081 | inscription, connexion (émet le JWT), profil, avatars, administration des comptes | REST | `userdb` |
| course-service | 8082 | cours PDF (texte extrait une fois au dépôt), couvertures | REST | `coursedb` |
| quiz-service | 8083 + 9093 | génération en arrière-plan, relecture, publication, quiz sans réponses pour l'étudiant | REST, GraphQL, SSE, serveur gRPC | `quizdb` |
| ai-service | 8084 | génération d'un quiz et explication en streaming (Spring AI) | REST interne, SSE | — |
| attempt-service | 8085 | tentatives, correction, statistiques, bulletins | REST, GraphQL, client gRPC | `attemptdb` |

**Technologies** : Java 21, Spring Boot 3.5, Spring Cloud 2025.0 (Config, Eureka, Gateway), Spring AI 1.1, Spring gRPC, Spring GraphQL,
JPA/Hibernate, H2 (fichiers), PDFBox. Frontend : Angular 22 (composants autonomes, signaux, `httpResource`), Angular Material 3,
Angular Elements (Web Component `<revisia-quiz-card>`).

## La logique de l'application

### 1. Génération d'un quiz par l'IA (asynchrone)
1. L'enseignant clique « Générer » : `POST /api/quizzes`. quiz-service récupère le texte du cours auprès de course-service, crée le quiz au statut
   `GENERATING` et répond tout de suite **202 Accepted**.
2. Après la validation de la transaction, un écouteur `@Async` appelle ai-service, qui interroge le modèle d'IA et renvoie un JSON structuré.
3. Chaque question est vérifiée par les mêmes règles que celles de l'enseignant (`QuestionRules`). Le quiz passe en `DRAFT`, ou en `FAILED` avec un bouton « Relancer ».
4. quiz-service pousse un événement **SSE** : le navigateur affiche « Brouillon prêt » sans recharger la page.

### 2. Relecture et publication
- La relecture passe par **GraphQL** : le frontend demande exactement les champs affichés, et chaque mutation renvoie la question modifiée.
- Seul un brouillon est modifiable, et seul son propriétaire peut le publier. Les routes étudiant ne renvoient que les quiz `PUBLISHED`, **sans les bonnes réponses** :
  aucun contenu de l'IA n'arrive à un étudiant sans validation.

### 3. Passage et correction
- L'étudiant envoie ses réponses (`POST /api/attempts`). attempt-service demande le **corrigé à quiz-service en gRPC**, corrige et enregistre.
- Une question est juste si l'étudiant a coché **exactement** les bonnes réponses (toutes les bonnes et aucune fausse pour une question à plusieurs réponses).
- Une contrainte `UNIQUE(quiz_id, student_id)` en base garantit une seule tentative par quiz.
- L'explication de l'IA est diffusée en **SSE**, mot après mot. Elle s'appuie sur l'explication validée par l'enseignant.

### 4. Statistiques et bulletins
- **Tableau de bord** (enseignant) : GraphQL `quizStats` (moyenne, histogramme, questions les plus ratées) et `quizzesStats` (vue d'ensemble).
- **Bulletins** (enseignant) : GraphQL `bulletins(quizIds)` donne les notes de chaque étudiant à ses quiz. Les noms viennent de user-service.
- **Mon bulletin** (étudiant) : ses tentatives, regroupées par cours, avec la moyenne de chaque cours et la moyenne générale.

### 5. Comptes et administration
- Un étudiant qui s'inscrit est connecté tout de suite (201 + JWT). Un enseignant reçoit **202 sans jeton** : son compte attend l'accord de l'administrateur.
- Le compte administrateur est créé au démarrage de user-service (identifiants dans `config-repo/user-service.yml`, modifiables par `ADMIN_EMAIL` / `ADMIN_PASSWORD`).

### 6. Sécurité
- user-service signe un **JWT** (HMAC, 8 h). La gateway le vérifie, puis **chaque service le vérifie à nouveau** (`ServiceSecurityFilter`, module `common`) :
  appeler un service directement sur son port sans jeton valide renvoie 401.
- Les routes `/internal/**` et le port gRPC exigent un **secret partagé** entre services (`X-Internal-Token`), sinon 403 / `PERMISSION_DENIED`.
- Rôles (`STUDENT`, `TEACHER`, `ADMIN`) et propriété (un enseignant n'agit que sur ses cours et ses quiz) sont vérifiés par le backend ; les gardes Angular
  ne servent qu'à guider l'utilisateur.
- Mots de passe hachés en BCrypt ; clé d'IA et secrets dans un fichier `.env` jamais versionné.

### 7. Données
Chaque service métier a sa propre base **H2 en mode fichier** (`~/.revisia/db/`) et n'accède jamais à celle d'un autre : il passe par son API.
Au premier lancement, des données de démonstration sont créées (3 enseignants, 40 étudiants, 6 cours, 7 quiz, environ 180 tentatives).
Docker n'est pas utilisé : H2 remplace PostgreSQL et `@Async` remplace une file de messages.

## Organisation du dépôt

```
backend/            projet Maven multi-modules
  common/           sécurité (JWT, secret interne), erreurs, stockage de fichiers : partagé par les services
  grpc-api/         contrat gRPC (quiz_answer_key.proto)
  config-server/  discovery-server/  api-gateway/
  user-service/  course-service/  quiz-service/  ai-service/  attempt-service/
config-repo/        configuration YAML de chaque service
frontend/           application Angular (core/ : API et session, pages/ : écrans, shared/ : composants)
scripts/            start-all.ps1, stop-all.ps1, test-backend.ps1
docs/               rapport du projet et guide de lancement
```
