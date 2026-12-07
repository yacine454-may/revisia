# Guide de lancement de RévisIA

Ce guide explique comment installer, lancer, vérifier et arrêter l'application, sous **Windows (PowerShell)**.
Toutes les commandes se lancent depuis le dossier du projet (celui qui contient `backend/`, `frontend/` et `scripts/`).

## 1. Prérequis (à installer une fois)

| Outil | Version | Vérifier |
|---|---|---|
| JDK (Java) | 21 ou plus | `java -version` |
| Node.js | 22.22 ou plus (testé avec 26) | `node -v` |
| Connexion Internet | — | premier téléchargement des dépendances et appels à l'IA |

Maven n'a pas besoin d'être installé : le projet contient `backend\mvnw.cmd`. Docker n'est pas utilisé.

## 2. La clé d'IA (obligatoire)

L'IA génère les quiz et les explications. Il faut une clé d'un fournisseur compatible avec l'API OpenAI. **Groq** est gratuit :

1. Créer une clé sur https://console.groq.com/keys.
2. Copier le modèle de configuration : `copy .env.example .env`
3. Dans `.env`, écrire (sans guillemets) :

```ini
OPENAI_API_KEY=gsk_...votre_clé...
OPENAI_BASE_URL=https://api.groq.com/openai
OPENAI_MODEL=openai/gpt-oss-120b
```

Le fichier `.env` n'est jamais versionné. Avec OpenAI (payant), on ne met que `OPENAI_API_KEY` et `OPENAI_MODEL=gpt-4o-mini`.

> Sans clé, on peut faire une démonstration en **mode hors ligne** (quiz et explications simulés) : `.\scripts\start-all.ps1 -Mock`.

## 3. Méthode rapide : un seul script

```powershell
.\scripts\start-all.ps1
```

Le script trouve le JDK, lit `.env`, compile le backend au premier lancement (1 à 2 minutes), démarre les 8 programmes du backend dans l'ordre,
installe les dépendances du frontend si besoin et lance Angular. Ensuite, ouvrir **http://localhost:4200**.

| Commande | Effet |
|---|---|
| `.\scripts\start-all.ps1 -Build` | recompile le backend avant de démarrer (après une modification du code) |
| `.\scripts\start-all.ps1 -Reset` | efface toutes les données : les données de démonstration sont recréées |
| `.\scripts\start-all.ps1 -Mock` | IA hors ligne (sans clé) |
| `.\scripts\start-all.ps1 -BackendOnly` | backend seulement, sans le frontend |
| `.\scripts\stop-all.ps1` | arrête tout |

Journaux de chaque service : `%USERPROFILE%\.revisia\logs\<service>.log`.

## 4. Comptes pour se connecter

| Rôle | Identifiants |
|---|---|
| Enseignant | `prof1@revisia.dev`, `prof2@revisia.dev`, `prof3@revisia.dev` (mot de passe `revisia123`) |
| Étudiant | `etudiant@revisia.dev` (mot de passe `revisia123`), et 39 autres étudiants générés |
| Administrateur | e-mail et mot de passe de `config-repo/user-service.yml` (`revisia.admin.email`, `revisia.admin.password`), modifiables par les variables `ADMIN_EMAIL` et `ADMIN_PASSWORD` |
| Nouveau compte | « Pas encore de compte ? S'inscrire » sur la page de connexion, en choisissant **Étudiant** ou **Enseignant** |

Un nouveau compte **enseignant** ne peut pas se connecter tout de suite : l'administrateur doit l'accepter dans la page **Administration**.

## 5. Lancer chaque service à la main (facultatif)

Utile pour voir les journaux d'un service en direct. Une fenêtre PowerShell par service, **dans cet ordre**, en attendant à chaque fois la ligne
`Started … in X seconds`. Si l'application tourne déjà, l'arrêter d'abord : `.\scripts\stop-all.ps1`.

**Compiler** (une fois, ou après une modification) :

```powershell
cd backend
.\mvnw.cmd -B package -DskipTests                       # tout le backend
.\mvnw.cmd -B package -DskipTests -pl quiz-service -am  # un seul service (et ce dont il dépend)
```

**Lancer** (chaque commande dans sa propre fenêtre, depuis le dossier `backend`) :

| # | Service | Commande |
|---|---|---|
| 1 | config-server (8888) | `$env:CONFIG_REPO_PATH = "file:///$((Resolve-Path ..\config-repo) -replace '\\','/')/"; java -jar config-server\target\config-server-1.0.0.jar` |
| 2 | discovery-server (8761) | `java -jar discovery-server\target\discovery-server-1.0.0.jar` |
| 3 | user-service (8081) | `java -jar user-service\target\user-service-1.0.0.jar` |
| 4 | course-service (8082) | `java -jar course-service\target\course-service-1.0.0.jar` |
| 5 | quiz-service (8083, gRPC 9093) | `java -jar quiz-service\target\quiz-service-1.0.0.jar` |
| 6 | ai-service (8084) | voir ci-dessous |
| 7 | attempt-service (8085) | `java -jar attempt-service\target\attempt-service-1.0.0.jar` |
| 8 | api-gateway (8080) | `java -jar api-gateway\target\api-gateway-1.0.0.jar` |

ai-service a besoin des variables du fichier `.env` :

```powershell
cd backend
Get-Content ..\.env | Where-Object { $_ -match '^[A-Z_]+=.+' } | ForEach-Object { $k, $v = $_ -split '=', 2; Set-Item "Env:$k" $v.Trim() }
java -Djavax.net.ssl.trustStoreType=Windows-ROOT -jar ai-service\target\ai-service-1.0.0.jar
# sans clé : java -jar ai-service\target\ai-service-1.0.0.jar --spring.profiles.active=mock
```

**Frontend** (fenêtre 9, une fois la gateway démarrée) :

```powershell
cd frontend
npm install     # la première fois seulement
npm start       # serveur de développement : http://localhost:4200
```

Le serveur Angular relaie `/api` et `/graphql` vers la gateway (`proxy.conf.json`). Après le démarrage de la gateway, compter une dizaine de
secondes avant qu'elle connaisse tous les services (sinon : erreur 503 passagère).

## 6. Vérifier que tout fonctionne

| Adresse | Ce qu'on doit voir |
|---|---|
| http://localhost:4200 | la page de connexion |
| http://localhost:8761 | Eureka : USER-SERVICE, COURSE-SERVICE, QUIZ-SERVICE, AI-SERVICE, ATTEMPT-SERVICE, API-GATEWAY |
| http://localhost:8888/user-service/default | la configuration de user-service (JSON) |
| `http://localhost:<port>/actuator/health` | `{"status":"UP"}` pour chaque service |

Test complet du backend à travers la gateway (connexion, cours, génération, relecture, publication, tentative, statistiques) :

```powershell
.\scripts\test-backend.ps1
```

Ce test ajoute des données (un compte étudiant, un cours, un quiz) dans la base. Tests unitaires : `cd backend; .\mvnw.cmd verify`.

### Appeler un service directement (sans la gateway)

Chaque service vérifie lui-même le JWT. On se connecte d'abord, puis on envoie le jeton :

```powershell
$login = Invoke-RestMethod -Method Post http://localhost:8081/api/auth/login -ContentType "application/json" `
           -Body '{"email":"prof1@revisia.dev","password":"revisia123"}'
Invoke-RestMethod http://localhost:8083/api/quizzes/mine -Headers @{ Authorization = "Bearer $($login.token)" }
```

Sans jeton : 401. Les routes `/internal/**` et le port gRPC 9093 sont réservés aux services (en-tête `X-Internal-Token`) : 403 sinon.

## 7. Arrêter

- Tout : `.\scripts\stop-all.ps1` (arrête ce qui écoute sur les ports 4200, 8080 à 8085, 8761, 8888 et 9093).
- Un service lancé à la main : `Ctrl+C` dans sa fenêtre.

Les données restent dans `%USERPROFILE%\.revisia` (bases H2 dans `db\`, fichiers déposés dans `storage\`) et sont retrouvées au prochain lancement.
Pour repartir de zéro : `.\scripts\start-all.ps1 -Reset`.

## 8. Variables d'environnement

Toutes ont une valeur par défaut qui convient en local, sauf la clé d'IA. On peut les mettre dans `.env` (lu par `start-all.ps1`).

| Variable | Rôle |
|---|---|
| `OPENAI_API_KEY`, `OPENAI_BASE_URL`, `OPENAI_MODEL` | fournisseur et modèle d'IA (ai-service) |
| `JWT_SECRET` | secret de signature des jetons (même valeur pour tous les services) |
| `INTERNAL_SECRET` | secret partagé entre services (routes internes et gRPC) |
| `ADMIN_EMAIL`, `ADMIN_PASSWORD` | compte administrateur créé au démarrage |
| `REVISIA_DATA_DIR` | dossier des données (par défaut `%USERPROFILE%\.revisia`) |
| `FRONTEND_URL` | origine autorisée par la gateway (CORS), par défaut `http://localhost:4200` |

## 9. Problèmes fréquents

| Symptôme | Solution |
|---|---|
| Maven ou l'IA : « PKIX path building failed » | Un antivirus (Avast) ou un proxy intercepte HTTPS. Avant de compiler : `$env:MAVEN_OPTS = "-Djavax.net.ssl.trustStoreType=Windows-ROOT"`. `start-all.ps1` ajoute déjà cette option aux services. |
| « Aucune clé d'IA » au lancement | Remplir `OPENAI_API_KEY` dans `.env`, ou lancer avec `-Mock`. |
| Une génération passe en « Échec » | Clé invalide, ou limite de l'offre gratuite de Groq atteinte (erreur 429) : attendre une minute puis « Relancer ». |
| « Port … already in use » | L'application tourne déjà : `.\scripts\stop-all.ps1`. |
| La gateway répond 503 | Le service n'est pas encore inscrit dans Eureka : attendre une dizaine de secondes. |
| « Votre compte enseignant attend la validation de l'administrateur » | Se connecter en administrateur, page Administration, « Accepter ». |
| Mot de passe oublié | L'administrateur en définit un nouveau (icône clé dans la page Administration). |
