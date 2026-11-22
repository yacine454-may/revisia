# RévisIA

Application web de révision : l'enseignant dépose un cours (PDF), **l'IA propose un quiz**, **l'enseignant le relit et le publie**, les étudiants s'entraînent et peuvent demander une explication à l'IA, affichée mot après mot.

- **Backend** : microservices Spring Boot 3.5 / Spring Cloud 2025.0 (Java 21). 3 services techniques + 5 services métier.
- **Frontend** : Angular 22 + Angular Material.
- **IA** : OpenAI (`gpt-4o-mini`) via Spring AI 1.1, avec un mode hors ligne (`mock`) en secours.
- **Services web** : REST, GraphQL, gRPC (+ SSE).
- **Données** : H2 (une base par service), remplie au premier lancement avec 3 enseignants, 40 étudiants, 6 cours, 7 quiz et ~180 tentatives.

Architecture détaillée et justification des choix : [docs/architecture.md](docs/architecture.md).

## Lancer l'application

Prérequis : **JDK 21** et **Node.js ≥ 22.22** (testé avec Node 26). Docker n'est pas nécessaire.

```powershell
# 1. (facultatif) clé OpenAI : sans clé, l'IA fonctionne en mode hors ligne
copy .env.example .env      # puis renseigner OPENAI_API_KEY dans .env

# 2. tout démarrer (compile au premier lancement, ~1-2 min)
.\scripts\start-all.ps1

# 3. ouvrir http://localhost:4200
```

| Commande | Effet |
|---|---|
| `.\scripts\start-all.ps1 -Build` | recompile le backend avant de démarrer |
| `.\scripts\start-all.ps1 -Reset` | efface les données : les données de test sont recréées |
| `.\scripts\start-all.ps1 -Mock` | force l'IA hors ligne, même avec une clé |
| `.\scripts\stop-all.ps1` | arrête tout |

Journaux : `%USERPROFILE%\.revisia\logs\`.

### Comptes de démonstration (mot de passe `revisia123`)

| Rôle | E-mail |
|---|---|
| Enseignant | `prof1@revisia.dev`, `prof2@revisia.dev`, `prof3@revisia.dev` |
| Étudiant | `etudiant@revisia.dev` (+ 39 autres étudiants générés) ; l'onglet *Inscription* crée un nouveau compte étudiant |

## Services et ports

| Service | Port | Rôle | Protocoles |
|---|---|---|---|
| config-server | 8888 | configuration centralisée (`config-repo/`) | — |
| discovery-server | 8761 | annuaire Eureka | — |
| api-gateway | 8080 | point d'entrée unique, vérification du JWT | — |
| user-service | 8081 | comptes, connexion, avatars | REST |
| course-service | 8082 | cours PDF, images de couverture | REST |
| quiz-service | 8083 (+ gRPC 9093) | génération en arrière-plan, relecture, publication | REST, GraphQL, SSE, serveur gRPC |
| ai-service | 8084 | IA (OpenAI / mock) | SSE, REST interne |
| attempt-service | 8085 | tentatives, correction, statistiques | REST, GraphQL, client gRPC |
| frontend | 4200 | Angular (proxy `/api` et `/graphql` vers la gateway) | — |

Outils utiles : Eureka sur http://localhost:8761, GraphiQL sur http://localhost:8083/graphiql, console H2 sur `http://localhost:<port>/h2-console` (JDBC `jdbc:h2:file:~/.revisia/db/<base>`, utilisateur `sa`).

## Tests

```powershell
cd backend; .\mvnw.cmd verify     # tests unitaires (règles des questions, correction, statistiques, IA mock, PDF...)
cd frontend; npx ng build         # compilation du frontend
```
