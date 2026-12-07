# RévisIA : plateforme de révision avec des quiz générés par l'IA

| | |
|---|---|
| **Nom** | MEHDI |
| **Prénom** | Ahmed Yacine |
| **Groupe** | G1 |
| **Projet** | Ingénierie Web, thème 1 |
| **Rapport** | [docs/MEHDI_AhmedYacine_G1_Pjt_IW.pdf](docs/MEHDI_AhmedYacine_G1_Pjt_IW.pdf) |

RévisIA repose sur un principe : **« l'IA propose, l'enseignant décide »**.
L'enseignant dépose un cours en PDF. Une IA en tire un quiz en arrière-plan. L'enseignant relit, corrige puis publie ce quiz.
Les étudiants passent les quiz publiés, obtiennent tout de suite leur note et la correction, et peuvent demander à l'IA une explication qui s'affiche mot après mot.

**Sommaire** : [Lancer l'application](#lancer-lapplication) · [Scénario de démonstration](#scénario-de-démonstration) ·
[Fonctionnalités](#fonctionnalités) · [Architecture](#architecture) · [La logique de l'application](#la-logique-de-lapplication) ·
[Organisation du dépôt](#organisation-du-dépôt)

---

## Lancer l'application

Sous **Windows (PowerShell)**. Toutes les commandes se lancent depuis la racine du dépôt (le dossier qui contient `backend/` et `frontend/`).
Les scripts sont dans `backend\scripts\`, la configuration des services dans `backend/config-service/src/main/resources/config-repo/`.

### 1. Prérequis (à installer une fois)

| Outil | Version | Vérifier |
|---|---|---|
| JDK (Java) | 21 ou plus | `java -version` |
| Node.js | 22.22 ou plus (testé avec 26) | `node -v` |
| Connexion Internet | — | premier téléchargement des dépendances et appels à l'IA |

Maven n'a pas besoin d'être installé : le projet contient `backend\mvnw.cmd`. Docker n'est pas utilisé.

### 2. La clé d'IA

L'IA génère les quiz et les explications. Il faut une clé d'un fournisseur compatible avec l'API OpenAI. **Groq** est gratuit :

1. Créer une clé sur https://console.groq.com/keys.
2. Copier le modèle de configuration : `copy backend\.env.example backend\.env`
3. Dans `backend\.env`, écrire (sans guillemets) :

```ini
OPENAI_API_KEY=gsk_...votre_clé...
OPENAI_BASE_URL=https://api.groq.com/openai
OPENAI_MODEL=openai/gpt-oss-120b
```

Le fichier `backend\.env` n'est jamais versionné. Avec OpenAI (payant), on ne met que `OPENAI_API_KEY` et `OPENAI_MODEL=gpt-4o-mini`.

> Sans clé, on peut faire une démonstration en **mode hors ligne** (quiz et explications simulés) : `.\backend\scripts\start-all.ps1 -Mock`.

### 3. Méthode rapide : un seul script

```powershell
.\backend\scripts\start-all.ps1
```

Le script trouve le JDK, lit `backend\.env`, compile le backend au premier lancement (1 à 2 minutes), démarre les 8 programmes du backend dans l'ordre,
installe les dépendances du frontend si besoin et lance Angular. Ensuite, ouvrir **http://localhost:4200**.

| Commande | Effet |
|---|---|
| `.\backend\scripts\start-all.ps1 -Build` | recompile le backend avant de démarrer (après une modification du code ou de la configuration) |
| `.\backend\scripts\start-all.ps1 -Reset` | efface toutes les données : les données de démonstration sont recréées |
| `.\backend\scripts\start-all.ps1 -Mock` | IA hors ligne (sans clé) |
| `.\backend\scripts\start-all.ps1 -BackendOnly` | backend seulement, sans le frontend |
| `.\backend\scripts\stop-all.ps1` | arrête tout |

Journaux de chaque service : `%USERPROFILE%\.revisia\logs\<service>.log`.

### 4. Comptes pour se connecter

| Rôle | Identifiants |
|---|---|
| Enseignant | `prof1@revisia.dev`, `prof2@revisia.dev`, `prof3@revisia.dev` (mot de passe `revisia123`) |
| Étudiant | `etudiant@revisia.dev` (mot de passe `revisia123`), et 39 autres étudiants générés |
| Administrateur | e-mail et mot de passe de `backend/config-service/src/main/resources/config-repo/user-service.yml` (`revisia.admin.email`, `revisia.admin.password`), modifiables par les variables `ADMIN_EMAIL` et `ADMIN_PASSWORD` |
| Nouveau compte | « Pas encore de compte ? S'inscrire » sur la page de connexion, en choisissant **Étudiant** ou **Enseignant** |

Un nouveau compte **enseignant** ne peut pas se connecter tout de suite : l'administrateur doit l'accepter dans la page **Administration**.

### 5. Lancer chaque service à la main (facultatif)

Utile pour voir les journaux d'un service en direct. Une fenêtre PowerShell par service, **dans cet ordre**, en attendant à chaque fois la ligne
`Started … in X seconds`. Si l'application tourne déjà, l'arrêter d'abord : `.\backend\scripts\stop-all.ps1`.

**Compiler** (une fois, ou après une modification) :

```powershell
cd backend
.\mvnw.cmd -B package -DskipTests                       # tout le backend
.\mvnw.cmd -B package -DskipTests -pl quiz-service -am  # un seul service (et ce dont il dépend)
```

**Lancer** (chaque commande dans sa propre fenêtre, depuis le dossier `backend`) :

| # | Service | Commande |
|---|---|---|
| 1 | config-service (8888) | `java -jar config-service\target\config-service-1.0.0.jar` (la configuration est dans son jar) |
| 2 | discovery-service (8761) | `java -jar discovery-service\target\discovery-service-1.0.0.jar` |
| 3 | user-service (8081) | `java -jar user-service\target\user-service-1.0.0.jar` |
| 4 | course-service (8082) | `java -jar course-service\target\course-service-1.0.0.jar` |
| 5 | quiz-service (8083, gRPC 9093) | `java -jar quiz-service\target\quiz-service-1.0.0.jar` |
| 6 | ai-service (8084) | voir ci-dessous |
| 7 | attempt-service (8085) | `java -jar attempt-service\target\attempt-service-1.0.0.jar` |
| 8 | gateway-service (8080) | `java -jar gateway-service\target\gateway-service-1.0.0.jar` |

ai-service a besoin des variables du fichier `backend\.env` :

```powershell
cd backend
Get-Content .env | Where-Object { $_ -match '^[A-Z_]+=.+' } | ForEach-Object { $k, $v = $_ -split '=', 2; Set-Item "Env:$k" $v.Trim() }
java -Djavax.net.ssl.trustStoreType=Windows-ROOT -jar ai-service\target\ai-service-1.0.0.jar
# sans clé : java -jar ai-service\target\ai-service-1.0.0.jar --spring.profiles.active=mock
```

**Frontend** (fenêtre 9, une fois la gateway démarrée) :

```powershell
cd frontend\revisia-app
npm install     # la première fois seulement
npm start       # serveur de développement : http://localhost:4200
```

Le serveur Angular relaie `/api` et `/graphql` vers la gateway (`proxy.conf.json`). Après le démarrage de la gateway, compter une dizaine de
secondes avant qu'elle connaisse tous les services (sinon : erreur 503 passagère).

### 6. Vérifier que tout fonctionne

| Adresse | Ce qu'on doit voir |
|---|---|
| http://localhost:4200 | la page de connexion |
| http://localhost:8761 | Eureka : USER-SERVICE, COURSE-SERVICE, QUIZ-SERVICE, AI-SERVICE, ATTEMPT-SERVICE, GATEWAY-SERVICE |
| http://localhost:8888/user-service/default | la configuration de user-service (JSON) |
| `http://localhost:<port>/actuator/health` | `{"status":"UP"}` pour chaque service |

Test complet du backend à travers la gateway (connexion, sécurité, cours, génération, relecture, publication, tentative, statistiques) :

```powershell
.\backend\scripts\test-backend.ps1
```

Ce test ajoute des données (un compte étudiant, un cours, un quiz) dans la base. Tests unitaires : `cd backend; .\mvnw.cmd verify`.

**Appeler un service directement (sans la gateway).** Chaque service vérifie lui-même le JWT. On se connecte d'abord, puis on envoie le jeton :

```powershell
$login = Invoke-RestMethod -Method Post http://localhost:8081/api/auth/login -ContentType "application/json" `
           -Body '{"email":"prof1@revisia.dev","password":"revisia123"}'
Invoke-RestMethod http://localhost:8083/api/quizzes/mine -Headers @{ Authorization = "Bearer $($login.token)" }
```

Sans jeton : 401. Les routes `/internal/**` et le port gRPC 9093 sont réservés aux services (en-tête `X-Internal-Token`) : 403 sinon.

### 7. Arrêter

- Tout : `.\backend\scripts\stop-all.ps1` (arrête ce qui écoute sur les ports 4200, 8080 à 8085, 8761, 8888 et 9093).
- Un service lancé à la main : `Ctrl+C` dans sa fenêtre.

Les données restent dans `%USERPROFILE%\.revisia` (bases H2 dans `db\`, fichiers déposés dans `storage\`) et sont retrouvées au prochain lancement.
Pour repartir de zéro : `.\backend\scripts\start-all.ps1 -Reset`.

### 8. Variables d'environnement

Toutes ont une valeur par défaut qui convient en local, sauf la clé d'IA. On peut les mettre dans `backend\.env` (lu par `start-all.ps1`).

| Variable | Rôle |
|---|---|
| `OPENAI_API_KEY`, `OPENAI_BASE_URL`, `OPENAI_MODEL` | fournisseur et modèle d'IA (ai-service) |
| `JWT_SECRET` | secret de signature des jetons (même valeur pour tous les services) |
| `INTERNAL_SECRET` | secret partagé entre services (routes internes et gRPC) |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | compte administrateur créé au démarrage |
| `REVISIA_DATA_DIR` | dossier des données (par défaut `%USERPROFILE%\.revisia`) |
| `FRONTEND_URL` | origine autorisée par la gateway (CORS), par défaut `http://localhost:4200` |

### 9. Problèmes fréquents

| Symptôme | Solution |
|---|---|
| Maven ou l'IA : « PKIX path building failed » | Un antivirus (Avast) ou un proxy intercepte HTTPS. Avant de compiler : `$env:MAVEN_OPTS = "-Djavax.net.ssl.trustStoreType=Windows-ROOT"`. `start-all.ps1` ajoute déjà cette option aux services. |
| « Aucune clé d'IA » au lancement | Remplir `OPENAI_API_KEY` dans `backend\.env`, ou lancer avec `-Mock`. |
| Une génération passe en « Échec » | Clé invalide, ou limite de l'offre gratuite de Groq atteinte (erreur 429) : attendre une minute puis « Relancer ». |
| « Port … already in use » | L'application tourne déjà : `.\backend\scripts\stop-all.ps1`. |
| La gateway répond 503 | Le service n'est pas encore inscrit dans Eureka : attendre une dizaine de secondes. |
| « Votre compte enseignant attend la validation de l'administrateur » | Se connecter en administrateur, page Administration, « Accepter ». |
| Mot de passe oublié | L'administrateur en définit un nouveau (icône clé dans la page Administration). |

---

## Scénario de démonstration

Ce scénario parcourt toute l'application, du dépôt d'un cours au bulletin de l'étudiant. Il suffit de l'application lancée
(`.\backend\scripts\start-all.ps1`), d'un fichier PDF de cours et de deux onglets de navigateur (ou une fenêtre privée) pour être connecté avec deux comptes à la fois.

### Acte 1 : l'enseignant prépare un quiz avec l'IA

1. Se connecter avec `prof1@revisia.dev` / `revisia123`.
2. **Mes cours** → « Nouveau cours » : titre, description, le fichier PDF et, si l'on veut, une image de couverture → « Enregistrer ».
   *course-service stocke le PDF et en extrait le texte une seule fois.*
3. **Mes quiz** → « Générer un quiz » : choisir le cours, le nombre de questions (5 à 20) et la difficulté.
   Le quiz apparaît aussitôt avec le statut **« Génération en cours »** : la page reste utilisable.
   *quiz-service répond 202 et appelle ai-service en arrière-plan.*
4. Quelques secondes plus tard, une notification **« Brouillon prêt »** s'affiche sans recharger la page (*événement SSE*).
5. « Relire » : corriger l'énoncé d'une question, changer la bonne réponse, supprimer une question faible, puis **ajouter** une question
   « Plusieurs bonnes réponses » et une question « Vrai / Faux ». *Chaque modification est une mutation GraphQL.*
6. « Publier » : le quiz devient visible pour les étudiants et ne peut plus être modifié.

### Acte 2 : l'étudiant s'entraîne

7. Dans le second onglet, se connecter avec `etudiant@revisia.dev` / `revisia123`.
8. **Quiz** : le nouveau quiz figure dans le catalogue (recherche par titre, filtre par cours). « Commencer » → répondre aux questions → « Valider ma tentative ».
   *Le navigateur n'a jamais reçu les bonnes réponses : attempt-service demande le corrigé à quiz-service en gRPC.*
9. La page de résultat affiche la **note sur 20** et la correction de chaque question.
   Sur une question ratée, « Expliquer avec l'IA » : l'explication s'écrit **mot après mot** (*SSE*).
10. Revenir au catalogue : le quiz est marqué « Terminé » et son bouton devient « Voir mon résultat » : une seule tentative est permise.
11. **Mes cours** (le cours et ses quiz, le PDF à lire), **Mes résultats** (toutes les tentatives),
    **Mon bulletin** : les notes regroupées par cours, la moyenne de chaque cours, la moyenne générale avec une appréciation, et le bouton « Imprimer / PDF ».

### Acte 3 : l'enseignant suit ses étudiants

12. Revenir sur l'onglet de `prof1` : **Tableau de bord** → la moyenne du quiz, l'histogramme des notes et les questions les plus ratées sont à jour.
13. **Bulletins** : rechercher l'étudiant, voir sa note à chacun des quiz de l'enseignant et sa moyenne, puis l'imprimer.

### Acte 4 : un nouvel enseignant et l'administrateur

14. Se déconnecter, puis « S'inscrire » en choisissant **Enseignant**. Le message indique que la demande est **en attente** ;
    une tentative de connexion est refusée.
15. Se connecter avec le compte **administrateur** (voir [Comptes](#4-comptes-pour-se-connecter)) → **Administration** :
    la demande apparaît dans « Demandes de comptes enseignants » → « Accepter ». On peut aussi changer un rôle, définir un nouveau mot de passe ou supprimer un compte.
16. Le nouvel enseignant peut maintenant se connecter et déposer son premier cours.

### Acte 5 : la sécurité, vue de l'extérieur (facultatif)

17. Appeler un service sans passer par la gateway et sans jeton → **401** ; appeler une route `/internal/**` sans le secret des services → **403**
    (voir [Appeler un service directement](#6-vérifier-que-tout-fonctionne)).
18. Les actes 1 à 3, rejoués sans navigateur à travers la gateway : `.\backend\scripts\test-backend.ps1`.

---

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

    GW["gateway-service :8080<br/>routage, CORS, vérification du JWT"]
    CFG["config-service :8888<br/>config-repo/"]
    EUR["discovery-service :8761<br/>Eureka"]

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
| config-service | 8888 | configuration centralisée (dossier `config-repo/`) | — | — |
| discovery-service | 8761 | annuaire Eureka : les services s'y trouvent par leur nom | — | — |
| gateway-service | 8080 | seul point d'entrée du navigateur : routage, CORS, premier contrôle du JWT | — | — |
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
- Le compte administrateur est créé au démarrage de user-service (identifiants dans `config-repo/user-service.yml` du config-service, modifiables par `ADMIN_EMAIL` / `ADMIN_PASSWORD`).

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
MEHDI_AHMED_YACINE_projet_wi_theme1_revisai/
├── README.md                     ce fichier : nom, prénom, groupe, lancement, scénario, architecture
├── .gitignore                    exclut node_modules/, target/, dist/, .angular/ et .env
├── docs/
│   └── MEHDI_AhmedYacine_G1_Pjt_IW.pdf   rapport du projet
├── backend/                      projet Maven multi-modules
│   ├── gateway-service/          Spring Cloud Gateway : point d'entrée, JWT, CORS
│   ├── discovery-service/        Eureka
│   ├── config-service/           Spring Cloud Config
│   │   └── src/main/resources/config-repo/   configuration YAML de chaque service
│   ├── user-service/             comptes, connexion, administration
│   ├── course-service/           cours PDF
│   ├── quiz-service/             quiz, GraphQL, SSE, serveur gRPC
│   ├── ai-service/               Spring AI
│   ├── attempt-service/          tentatives, statistiques, bulletins
│   ├── common/                   bibliothèque partagée : sécurité (JWT, secret interne), erreurs, stockage
│   ├── grpc-api/                 contrat gRPC (quiz_answer_key.proto)
│   ├── scripts/                  start-all.ps1, stop-all.ps1, test-backend.ps1
│   └── .env.example              modèle du fichier backend/.env (clé d'IA, secrets)
└── frontend/
    └── revisia-app/              application Angular (core/ : API et session, pages/ : écrans, shared/ : composants)
```
