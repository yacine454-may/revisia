# RévisIA : comprendre et présenter le backend

> Ce guide est écrit pour quelqu'un qui **ne connaît pas Spring Boot**.
> On commence par les notions de base (partie 1), puis on visite **chaque service, dossier par dossier**, avec le vrai code (parties 2 à 5).
> À la fin, il y a un **plan de présentation** et des **réponses aux questions probables** (parties 6 et 7).

---

## Sommaire

1. [Spring Boot en 10 minutes](#1-spring-boot-en-10-minutes)
2. [Les microservices de RévisIA : vue d'ensemble](#2-les-microservices-de-révisia--vue-densemble)
3. [L'anatomie d'un service : à quoi sert chaque dossier](#3-lanatomie-dun-service--à-quoi-sert-chaque-dossier)
4. [Les services techniques : config-server, discovery-server et api-gateway](#4-les-services-techniques)
5. [Les modules partagés et les services métier](#5-les-modules-partagés-et-les-services-métier)
   - 5.1 [common : la bibliothèque partagée](#51-common--la-bibliothèque-partagée)
   - 5.2 [grpc-api : le contrat gRPC](#52-grpc-api--le-contrat-grpc)
   - 5.3 [user-service : comptes et connexion](#53-user-service--comptes-et-connexion)
   - 5.4 [course-service : cours PDF](#54-course-service--cours-pdf)
   - 5.5 [quiz-service : le cœur de l'application](#55-quiz-service--le-cœur-de-lapplication)
   - 5.6 [ai-service : l'IA OpenAI](#56-ai-service--lia-openai)
   - 5.7 [attempt-service : tentatives, notes et statistiques](#57-attempt-service--tentatives-notes-statistiques)
6. [Deux requêtes suivies de bout en bout](#6-deux-requêtes-suivies-de-bout-en-bout)
7. [Plan de présentation et questions probables](#7-plan-de-présentation-et-questions-probables)
8. [Aide-mémoire des annotations](#8-aide-mémoire-des-annotations)

---

## 1. Spring Boot en 10 minutes

### 1.1 C'est quoi ?

**Spring Boot** est un framework Java qui sert à créer des **serveurs web**. Sans lui, il faudrait écrire soi-même le code qui :
- reçoit les requêtes HTTP ;
- convertit le JSON en objets Java ;
- se connecte à la base de données ;
- gère les erreurs.

Avec Spring Boot, on écrit **seulement la logique métier**. Le reste est fourni et configuré automatiquement : c'est l'« auto-configuration ».

Une application Spring Boot démarre avec une seule classe :

```java
@SpringBootApplication          // « ceci est une application Spring Boot »
public class UserServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(UserServiceApplication.class, args);   // démarre le serveur web
    }
}
```

Au démarrage, Spring :
1. lance un serveur web intégré (**Tomcat**) sur le port configuré (par exemple 8081) ;
2. **parcourt** toutes les classes du package et des sous-packages ;
3. **crée** les objets marqués `@Service`, `@RestController`, etc. Ces objets s'appellent des **beans** ;
4. les **relie** entre eux (injection de dépendances, voir 1.3).

### 1.2 Les annotations

Une **annotation** est une étiquette qui commence par `@`. Elle dit à Spring quoi faire d'une classe ou d'une méthode.

| Annotation | Signification simple |
|---|---|
| `@RestController` | « cette classe reçoit des requêtes HTTP et renvoie du JSON » |
| `@GetMapping("/api/x")` | « cette méthode répond à `GET /api/x` » |
| `@PostMapping`, `@PutMapping`, `@DeleteMapping` | pareil, pour POST, PUT et DELETE |
| `@Service` | « cette classe contient la logique métier » |
| `@Entity` | « cette classe correspond à une **table** de la base de données » |
| `@Transactional` | « tout ce que fait cette méthode en base réussit **ou** est annulé » |
| `@Configuration` + `@Bean` | « voici comment fabriquer un objet que Spring doit gérer » |

### 1.3 L'injection de dépendances

On ne fait **jamais** `new UserService()` soi-même. On **demande** l'objet dans le constructeur, et Spring le fournit :

```java
@RestController
public class AuthController {
    private final UserService userService;

    public AuthController(UserService userService) {   // Spring passe le UserService qu'il a créé
        this.userService = userService;
    }
}
```

**Pourquoi c'est utile :** les classes ne dépendent pas de la façon dont les autres sont créées. Dans un test, on peut aussi passer un faux objet.

### 1.4 L'architecture en couches

Chaque service métier est découpé en **couches**. Une requête traverse les couches de haut en bas :

```
Requête HTTP (JSON)
     │
     ▼
┌─────────────┐  web/          Contrôleur : reçoit la requête, lit les paramètres, appelle le service.
│ Controller  │                AUCUNE règle métier ici.
└─────┬───────┘
      ▼
┌─────────────┐  service/      Service : les RÈGLES (droits, état du quiz, calcul de la note...).
│  Service    │
└─────┬───────┘
      ▼
┌─────────────┐  repository/   Repository : lit et écrit en base (SQL généré automatiquement).
│ Repository  │
└─────┬───────┘
      ▼
┌─────────────┐  domain/       Entités : les classes qui SONT les tables.
│  Entités    │
└─────┬───────┘
      ▼
   Base H2
```

Les **DTO** (dossier `dto/`) sont les objets envoyés au navigateur ou reçus de lui. On n'envoie **jamais** une entité directement. Exemple : `UserDto` ne contient pas le hash du mot de passe.

### 1.5 JPA : la base de données sans écrire de SQL

**JPA/Hibernate** transforme les classes Java en tables.

```java
@Entity                       // → une table
@Table(name = "users")        //   nommée "users"
public class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;          // → colonne id, clé primaire auto-incrémentée

    @Column(nullable = false, unique = true)
    private String email;     // → colonne email NOT NULL UNIQUE
}
```

Le **repository** est une simple *interface*. On ne l'implémente pas : **Spring Data devine la requête SQL à partir du nom de la méthode**.

```java
public interface UserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByEmailIgnoreCase(String email);
    // → SELECT * FROM users WHERE LOWER(email) = LOWER(?)
}
```

`JpaRepository` fournit déjà `save()`, `findById()`, `findAll()` et `delete()`.

La ligne `ddl-auto: update` dans la configuration demande à Hibernate de **créer les tables automatiquement** à partir des entités.

### 1.6 Maven et le fichier `pom.xml`

**Maven** est l'outil qui télécharge les bibliothèques et compile le projet. Le fichier `pom.xml` liste les **dépendances**. Un « starter » est un paquet tout prêt :

| Starter | Ce qu'il apporte |
|---|---|
| `spring-boot-starter-web` | le serveur web et les contrôleurs REST |
| `spring-boot-starter-data-jpa` | JPA, Hibernate et les repositories |
| `spring-boot-starter-validation` | `@NotBlank`, `@Email` et `@Min` sur les données reçues |
| `spring-boot-starter-graphql` | GraphQL |
| `spring-ai-starter-model-openai` | le client OpenAI (Spring AI) |
| `spring-cloud-starter-netflix-eureka-client` | l'enregistrement dans l'annuaire Eureka |
| `spring-cloud-starter-config` | la lecture de la configuration sur le config-server |

### 1.7 Le fichier `application.yml`

C'est le fichier de **réglages** : port, adresse de la base, clés, etc. Dans RévisIA, chaque service n'a qu'un petit `application.yml` local qui dit « va chercher ta configuration sur le config-server ». La vraie configuration est dans le dossier `config-repo/`.

---

## 2. Les microservices de RévisIA : vue d'ensemble

### 2.1 Pourquoi des microservices ?

Au lieu d'**une** grosse application, on a **plusieurs petites applications indépendantes**. Chacune a :
- son rôle ;
- son port ;
- sa base de données.

Si l'IA plante, la connexion et les quiz déjà publiés continuent de marcher.

### 2.2 La liste

```
                         Navigateur (Angular, port 4200)
                                     │  toutes les requêtes
                                     ▼
                         ┌──────────────────────┐
                         │  api-gateway  :8080  │  vérifie le JWT, route
                         └──────────┬───────────┘
        ┌──────────────┬────────────┼─────────────┬───────────────┐
        ▼              ▼            ▼             ▼               ▼
  user-service   course-service  quiz-service   ai-service   attempt-service
     :8081           :8082         :8083          :8084          :8085
   (userdb)        (coursedb)     (quizdb)      (pas de BD)     (attemptdb)
                        ▲          │  ▲  │          ▲               │
                        └─REST─────┘  │  └──REST────┘               │
                         /internal    │   /internal                 │
                                      └───────── gRPC :9093 ────────┘

  config-server :8888 → donne la configuration à tout le monde
  discovery-server :8761 (Eureka) → annuaire : « où se trouve quiz-service ? »
```

| Type | Service | Port | Rôle en une phrase |
|---|---|---|---|
| Technique | **config-server** | 8888 | Distribue les fichiers de configuration du dossier `config-repo/`. |
| Technique | **discovery-server** | 8761 | Annuaire Eureka : chaque service s'y inscrit. |
| Technique | **api-gateway** | 8080 | Porte d'entrée unique : vérifie le JWT et envoie la requête au bon service. |
| Métier | **user-service** | 8081 | Comptes, connexion, création du JWT, avatars. |
| Métier | **course-service** | 8082 | Dépôt des cours PDF, extraction du texte, couvertures. |
| Métier | **quiz-service** | 8083 (+9093) | Quiz : génération par l'IA, relecture, publication. |
| Métier | **ai-service** | 8084 | Parle à OpenAI : génère les quiz et les explications. |
| Métier | **attempt-service** | 8085 | Réponses des étudiants, notes, statistiques. |
| Bibliothèque | **common** | — | Code partagé : utilisateur courant, erreurs, fichiers. |
| Bibliothèque | **grpc-api** | — | Contrat gRPC (`.proto`) partagé. |

Le sujet en demande au moins 3 techniques et au moins 4 métier : on en a **3 techniques et 5 métier**.

### 2.3 L'ordre de démarrage (script `scripts/start-all.ps1`)

1. **config-server** en premier : tout le monde lui demande sa configuration.
2. **discovery-server** : l'annuaire.
3. Les **5 services métier** : ils s'inscrivent dans Eureka.
4. **api-gateway**.
5. Le frontend Angular.

### 2.4 L'organisation du dossier `backend/`

```
backend/
├── pom.xml                ← POM « parent » : liste les modules et fixe les versions (Spring Boot 3.5, Java 21)
├── mvnw.cmd               ← Maven Wrapper : lance Maven sans l'installer
├── config-server/         ← technique
├── discovery-server/      ← technique
├── api-gateway/           ← technique
├── common/                ← bibliothèque partagée (pas un serveur)
├── grpc-api/              ← contrat gRPC (pas un serveur)
├── user-service/          ← métier
├── course-service/        ← métier
├── quiz-service/          ← métier
├── ai-service/            ← métier
└── attempt-service/       ← métier

config-repo/               ← (à côté de backend/) la configuration de tous les services
├── application.yml        ← commun à tous : Eureka, H2, secret JWT, dossier de données
├── api-gateway.yml        ← routes de la gateway
├── user-service.yml       ← port 8081, base userdb
├── course-service.yml     ← port 8082, base coursedb
├── quiz-service.yml       ← port 8083, gRPC 9093, GraphiQL
├── ai-service.yml         ← port 8084, OpenAI
├── ai-service-mock.yml    ← profil « mock » (IA hors ligne)
└── attempt-service.yml    ← port 8085, base attemptdb, canal gRPC vers quiz-service
```

---

## 3. L'anatomie d'un service : à quoi sert chaque dossier

**Tous les services métier ont la même structure.** Une fois qu'on en comprend un, on les comprend tous. Exemple avec `user-service` :

```
user-service/
├── pom.xml                                   ← dépendances de CE service
└── src/
    ├── main/
    │   ├── java/dev/revisia/user/            ← le code Java (package dev.revisia.user)
    │   │   ├── UserServiceApplication.java   ← point de démarrage (main)
    │   │   ├── domain/       ← ENTITÉS = tables de la base           (AppUser, Role)
    │   │   ├── repository/   ← accès à la base (interfaces JPA)       (UserRepository)
    │   │   ├── service/      ← RÈGLES MÉTIER                          (UserService)
    │   │   ├── web/          ← CONTRÔLEURS REST = les URL             (AuthController, UserController)
    │   │   ├── dto/          ← objets JSON entrée/sortie              (AuthDtos, UserDto)
    │   │   ├── security/     ← spécifique : JWT et mot de passe       (JwtService, PasswordConfig)
    │   │   └── seed/         ← DONNÉES DE TEST créées au 1er démarrage (UserSeeder)
    │   └── resources/
    │       └── application.yml   ← « mon nom est user-service, ma config est sur le config-server »
    └── test/java/...             ← tests automatiques (JUnit)
```

| Dossier | Question à laquelle il répond | Mot à dire à l'oral |
|---|---|---|
| `domain/` | « Que stocke-t-on ? » | les entités JPA, une classe = une table |
| `repository/` | « Comment lit-on et écrit-on en base ? » | Spring Data génère le SQL |
| `service/` | « Quelles sont les règles ? » | la logique métier, les vérifications de droits |
| `web/` | « Quelles URL existent ? » | les contrôleurs REST |
| `dto/` | « Quel JSON entre et sort ? » | on ne sort jamais une entité |
| `graphql/` | « Quelles requêtes GraphQL existent ? » | les contrôleurs GraphQL |
| `grpc/` | « Quels appels gRPC existent ? » | le serveur ou le client gRPC |
| `client/` | « Quels autres services appelle-t-on ? » | REST interne via Eureka |
| `config/` | « Quels objets spéciaux faut-il fabriquer ? » | `@Configuration` et `@Bean` |
| `seed/` | « Quelles données de démonstration ? » | les données de test (seed) |
| `resources/graphql/` | « Quel est le schéma GraphQL ? » | les fichiers `.graphqls` |

Certains services n'ont pas tous les dossiers. Par exemple, ai-service n'a ni `domain/` ni `repository/`, car il n'a pas de base de données.

---

## 4. Les services techniques

Les trois services techniques contiennent **très peu de code** : une annotation suffit à activer la fonctionnalité. C'est la force de Spring Cloud.

### 4.1 config-server : la configuration centralisée

```
config-server/
├── pom.xml                  ← dépendance spring-cloud-config-server
└── src/main/
    ├── java/dev/revisia/configserver/ConfigServerApplication.java
    └── resources/application.yml
```

**Le code tient en une classe :**

```java
@SpringBootApplication
@EnableConfigServer        // ← cette annotation transforme l'application en serveur de configuration
public class ConfigServerApplication { ... main ... }
```

**Sa configuration (`application.yml`) :**

```yaml
server:
  port: 8888
spring:
  profiles:
    active: native                 # lit un dossier local (pas de dépôt Git distant)
  cloud.config.server.native:
    search-locations: file:../../config-repo/
```

**Comment ça marche :** quand quiz-service démarre, il demande `GET http://localhost:8888/quiz-service/default`. Le config-server renvoie le contenu de `application.yml` (commun) fusionné avec `quiz-service.yml`.

**Ce qu'il faut dire à l'oral :** « Toute la configuration est au même endroit. Pour changer le port ou le modèle d'IA, on modifie un seul fichier dans `config-repo/`, sans recompiler. »

### 4.2 discovery-server : l'annuaire Eureka

```
discovery-server/
└── src/main/
    ├── java/dev/revisia/discovery/DiscoveryServerApplication.java
    └── resources/application.yml
```

```java
@SpringBootApplication
@EnableEurekaServer        // ← transforme l'application en annuaire
public class DiscoveryServerApplication { ... }
```

```yaml
server:
  port: 8761
eureka:
  client:
    register-with-eureka: false   # l'annuaire ne s'inscrit pas chez lui-même
    fetch-registry: false
```

**Comment ça marche :**
- Au démarrage, chaque service dit à Eureka : « je suis `quiz-service`, je suis sur localhost:8083 ».
- Quand un autre service veut appeler quiz-service, il écrit `http://quiz-service/...` ou `lb://quiz-service`. Eureka traduit ce nom en adresse.
- On ne code **aucune adresse en dur**.
- Avec deux instances de quiz-service, la charge serait répartie automatiquement : c'est le « load balancing » (`lb` = *load balancer*).

**Tableau de bord :** http://localhost:8761. On y voit tous les services inscrits. C'est **une bonne démonstration à faire pendant la présentation**.

### 4.3 api-gateway : la porte d'entrée et la sécurité

```
api-gateway/
├── pom.xml                         ← spring-cloud-starter-gateway (WebFlux) + jjwt
└── src/
    ├── main/java/dev/revisia/gateway/
    │   ├── ApiGatewayApplication.java
    │   └── security/
    │       └── JwtAuthenticationFilter.java   ← LE fichier important
    └── test/.../JwtAuthenticationFilterTest.java
```

**Les routes (`config-repo/api-gateway.yml`) :** selon le début de l'URL, la gateway choisit le service.

```yaml
routes:
  - id: user-service
    uri: lb://user-service                  # nom dans Eureka
    predicates:
      - Path=/api/auth/**,/api/users/**,/api/media/avatars/**
  - id: quiz-service
    uri: lb://quiz-service
    predicates:
      - Path=/graphql,/api/quizzes/**,/api/media/questions/**
  # ... course-service, ai-service, attempt-service
```

**Remarque importante :** aucune route ne commence par `/internal/**`. Les URL internes, utilisées seulement entre services, sont donc **inaccessibles depuis le navigateur**.

**Deux protections de sécurité dans le même fichier :**

```yaml
default-filters:
  - RemoveRequestHeader=X-User-Id      # supprime les en-têtes envoyés par un pirate
  - RemoveRequestHeader=X-User-Role
  - RemoveRequestHeader=X-User-Name
globalcors: ...                        # autorise le frontend localhost:4200 (CORS)
```

**Le filtre JWT (`security/JwtAuthenticationFilter.java`) :** il s'exécute sur **chaque requête**.

```java
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    static boolean isPublic(HttpMethod method, String path) {
        if (HttpMethod.OPTIONS.equals(method)) return true;       // pré-requête CORS
        if (path.startsWith("/api/auth/")) return true;            // connexion, inscription
        return HttpMethod.GET.equals(method) && path.startsWith("/api/media/"); // images
    }

    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        if (isPublic(...)) return chain.filter(exchange);           // 1. route publique : on laisse passer

        String header = request.getHeaders().getFirst("Authorization");
        if (header == null || !header.startsWith("Bearer ")) return reject(...);   // 2. pas de jeton → 401

        claims = Jwts.parser().verifyWith(key).build()
                     .parseSignedClaims(header.substring(7)).getPayload();      // 3. signature vérifiée

        request.mutate()                                            // 4. on ajoute l'identité
               .header("X-User-Id",   claims.getSubject())
               .header("X-User-Role", claims.get("role"))
               .header("X-User-Name", ...);
        return chain.filter(...);                                   // 5. on transmet au service
    }
}
```

**Ce qu'il faut dire à l'oral :** « Seule la gateway vérifie le JWT. Les services derrière lisent simplement les en-têtes `X-User-*`. Comme la gateway supprime d'abord ceux envoyés par le client, personne ne peut se faire passer pour un autre. »

**Détail technique :** la gateway utilise **WebFlux**, une programmation réactive (`Mono`, `Flux`). Elle ne bloque pas un thread par requête. C'est pour ça que le code utilise `Mono<Void>`.

---

## 5. Les modules partagés et les services métier

### 5.1 common : la bibliothèque partagée

Ce n'est **pas un serveur**. C'est un fichier `.jar` que les 5 services métier incluent. Il évite de copier le même code 5 fois.

```
common/src/main/
├── java/dev/revisia/common/
│   ├── RevisiaCommonAutoConfiguration.java    ← active tout automatiquement
│   ├── security/
│   │   ├── CurrentUser.java                   ← « qui fait la requête ? »
│   │   └── CurrentUserArgumentResolver.java   ← remplit CurrentUser depuis les en-têtes
│   ├── error/
│   │   ├── ApiException.java                  ← erreur métier avec code HTTP
│   │   └── CommonExceptionHandler.java        ← transforme les erreurs en JSON propre
│   ├── storage/
│   │   ├── FileStorage.java                   ← enregistre et lit les fichiers (images, PDF)
│   │   └── PlaceholderImages.java             ← images générées pour les données de test
│   └── graphql/
│       └── GraphQlSecurityConfig.java         ← identité et erreurs pour GraphQL
└── resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
```

**`security/CurrentUser.java` :** l'utilisateur connecté.

```java
public record CurrentUser(long id, String role, String name) {
    public CurrentUser requireTeacher() {
        if (!isTeacher()) throw ApiException.forbidden("Action réservée aux enseignants.");
        return this;
    }
}
```

Un `record` est une classe Java compacte qui contient seulement des données. Java génère automatiquement le constructeur, les getters, `equals` et `toString`.

**`security/CurrentUserArgumentResolver.java` :** il suffit d'écrire `CurrentUser user` en paramètre d'un contrôleur. Ce resolver lit les en-têtes `X-User-Id`, `X-User-Role` et `X-User-Name` posés par la gateway et construit l'objet. S'ils sont absents, il renvoie une erreur 401.

```java
@GetMapping("/api/users/me")
public UserDto me(CurrentUser user) {     // ← rempli automatiquement
    return userService.get(user.id());
}
```

**`error/ApiException.java` et `error/CommonExceptionHandler.java` :** dans un service, on écrit simplement :

```java
throw ApiException.notFound("Quiz introuvable.");
```

`CommonExceptionHandler` est un `@RestControllerAdvice`, c'est-à-dire un « attrape-erreurs global ». Il transforme l'erreur en réponse JSON standard (format **ProblemDetail, RFC 7807**), sans afficher la stacktrace :

```json
{ "title": "Not Found", "status": 404, "detail": "Quiz introuvable." }
```

**`storage/FileStorage.java` :** il enregistre les fichiers déposés dans `~/.revisia/storage/<dossier>/<uuid>.png`.
- Il vérifie le type du fichier (PNG, JPEG, WEBP, GIF ou PDF).
- Il **génère un nom aléatoire (UUID)**. On n'utilise jamais le nom donné par l'utilisateur, ce qui protège contre l'attaque par traversée de chemin (`../../`).

**`RevisiaCommonAutoConfiguration.java` et le fichier `.imports` :** grâce à ce fichier, Spring active tout cela **automatiquement** dans chaque service qui dépend de `common`. C'est le même mécanisme que celui des starters de Spring Boot.

### 5.2 grpc-api : le contrat gRPC

```
grpc-api/
├── pom.xml                         ← plugin qui génère les classes Java à partir du .proto
└── src/main/proto/quiz_answer_key.proto
```

**gRPC** est un protocole d'appel entre serveurs. Le contrat est écrit dans un fichier `.proto` (langage Protocol Buffers), et Maven **génère automatiquement** les classes Java correspondantes à la compilation.

```protobuf
service QuizAnswerKeyService {
  rpc GetAnswerKey (AnswerKeyRequest) returns (AnswerKey);              // corrigé d'un quiz
  rpc ListPublishedQuizzes (ListPublishedRequest) returns (PublishedQuizList);
}

message AnswerKey {
  int64 quiz_id = 1;
  string title = 2;
  int64 teacher_id = 3;
  bool published = 4;
  repeated QuestionKey questions = 5;      // repeated = liste
}

message QuestionKey {
  int64 question_id = 1;
  string statement = 2;
  string explanation = 3;
  int64 correct_choice_id = 4;             // ← la bonne réponse
  repeated ChoiceInfo choices = 5;
}
```

**Pourquoi un module à part ?** quiz-service (le serveur) et attempt-service (le client) utilisent **le même** contrat. S'il change, les deux services sont recompilés avec la nouvelle version, et les erreurs sont détectées à la compilation.

### 5.3 user-service : comptes et connexion

**Port 8081, base `userdb`, protocole REST.**

```
user-service/src/main/java/dev/revisia/user/
├── UserServiceApplication.java
├── domain/
│   ├── AppUser.java          ← table "users" : id, email, passwordHash, name, role, avatarFile, createdAt
│   └── Role.java             ← enum : TEACHER, STUDENT
├── repository/
│   └── UserRepository.java   ← findByEmailIgnoreCase, existsByEmailIgnoreCase
├── security/
│   ├── JwtService.java       ← FABRIQUE le jeton JWT
│   └── PasswordConfig.java   ← BCrypt (hachage des mots de passe)
├── service/
│   └── UserService.java      ← inscription, connexion, avatar
├── web/
│   ├── AuthController.java   ← POST /api/auth/register, POST /api/auth/login
│   └── UserController.java   ← GET /api/users/me, PUT /api/users/me/avatar, GET /api/media/avatars/{file}
├── dto/
│   ├── AuthDtos.java         ← RegisterRequest, LoginRequest, AuthResponse
│   └── UserDto.java          ← vue publique (SANS le mot de passe)
└── seed/
    └── UserSeeder.java       ← 3 enseignants + 40 étudiants (Datafaker)
```

**`domain/AppUser.java` :** le mot de passe n'est **jamais** stocké en clair.

```java
@Entity @Table(name = "users")
public class AppUser {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, unique = true) private String email;
    @Column(nullable = false) private String passwordHash;      // hash BCrypt
    @Enumerated(EnumType.STRING) private Role role;             // stocké en texte : "TEACHER"
    private String avatarFile;                                   // multimédia
}
```

**`dto/AuthDtos.java` : la validation automatique.**

```java
public record RegisterRequest(
        @NotBlank @Email String email,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank String name) { }
```

Dans le contrôleur, `@Valid @RequestBody RegisterRequest request` déclenche la vérification. Si l'e-mail est invalide, Spring renvoie **400** avant même d'entrer dans la méthode.

**`service/UserService.java` : la connexion.**

```java
public AuthResponse login(LoginRequest request) {
    AppUser user = users.findByEmailIgnoreCase(request.email())
            .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
            // même message dans les deux cas : on ne révèle pas si l'e-mail existe
            .orElseThrow(() -> ApiException.unauthorized("E-mail ou mot de passe incorrect."));
    return new AuthResponse(jwtService.createToken(user), ...);
}
```

L'inscription crée **toujours** un compte `STUDENT`. Les enseignants viennent des données de test, donc personne ne peut s'inscrire comme enseignant.

**`security/JwtService.java` : la fabrication du jeton.**

```java
return Jwts.builder()
        .subject(String.valueOf(user.getId()))     // qui
        .claim("role", user.getRole().name())      // rôle
        .claim("name", user.getName())
        .expiration(Date.from(now.plus(validity))) // valable 8 h
        .signWith(key)                             // signé HMAC-SHA256 avec le secret partagé
        .compact();
```

Un **JWT** est une chaîne de texte signée qui contient l'identité. Le navigateur la renvoie à chaque requête (`Authorization: Bearer ...`). La gateway vérifie la signature avec **le même secret**, défini une seule fois dans `config-repo/application.yml`.

**`seed/UserSeeder.java` :** c'est un `ApplicationRunner`, donc il s'exécute au démarrage. **Si la base est vide**, il crée :
- `prof1@revisia.dev`, `prof2@revisia.dev` et `prof3@revisia.dev` ;
- `etudiant@revisia.dev` et 39 étudiants aux noms générés par **Datafaker** ;
- un avatar généré pour chacun.

Tous les mots de passe sont `revisia123`. Le sujet demande au moins 30 étudiants aléatoires : il y en a **40**.

### 5.4 course-service : cours PDF

**Port 8082, base `coursedb`, protocole REST, upload multipart.**

```
course-service/src/main/java/dev/revisia/course/
├── CourseServiceApplication.java
├── domain/Course.java                 ← table "courses" : teacherId, title, pdfFile, pdfText, pageCount, coverFile
├── repository/CourseRepository.java   ← findAllByOrderByCreatedAtDesc, findByTeacherId...
├── service/
│   ├── CourseService.java             ← dépôt d'un cours, contrôle du propriétaire
│   └── PdfTextExtractor.java          ← extrait le texte du PDF (bibliothèque PDFBox)
├── web/
│   ├── CourseController.java          ← API publique /api/courses...
│   └── InternalCourseController.java  ← /internal/courses/{id}/text (pour quiz-service)
├── dto/CourseDto.java
└── seed/
    ├── CourseSeeder.java              ← 6 cours de démonstration
    └── SimplePdfWriter.java           ← fabrique de vrais PDF pour ces cours
```

**Les URL (`web/CourseController.java`) :**

| Méthode | URL | Qui | Effet |
|---|---|---|---|
| GET | `/api/courses` | tous | liste des cours |
| GET | `/api/courses/mine` | enseignant | ses cours |
| POST | `/api/courses` (multipart : `title`, `pdf`, `cover`) | enseignant | dépôt d'un cours → **201** |
| PUT | `/api/courses/{id}/cover` | enseignant propriétaire | change la couverture |
| GET | `/api/courses/{id}/pdf` | tous | affiche le PDF |
| GET | `/api/media/covers/{file}` | public | image de couverture |

**Le dépôt d'un cours (`service/CourseService.java`) :**

```java
public CourseDto create(CurrentUser teacher, String title, String description,
                        MultipartFile pdf, MultipartFile cover) {
    teacher.requireTeacher();                                         // 403 si étudiant
    if (!FileStorage.PDF_TYPES.contains(pdf.getContentType()))
        throw ApiException.badRequest("Le cours doit être un fichier PDF.");
    var extraction = extractor.extract(pdf.getBytes());               // texte extrait TOUT DE SUITE
    String pdfFile = storage.save("pdfs", pdf, FileStorage.PDF_TYPES);
    Course course = new Course(teacher.id(), title, description, pdfFile,
                               extraction.text(), extraction.pageCount());
    ...
    return CourseDto.from(courses.save(course));
}
```

**`service/PdfTextExtractor.java` :** il utilise **PDFBox**. Si le PDF ne contient aucun texte (document scanné) ou s'il est corrompu, il renvoie **422 Unprocessable Entity** avec un message clair.

**Pourquoi extraire le texte au dépôt ?** Pour le faire une seule fois. Ensuite, chaque génération de quiz réutilise ce texte stocké en base.

**`web/InternalCourseController.java` :** URL réservée aux autres services.

```java
@GetMapping("/internal/courses/{id}/text")
public CourseText text(@PathVariable long id) { ... }   // { id, teacherId, title, text }
```

`@PathVariable` lit le `{id}` de l'URL. Cette route n'est pas déclarée dans la gateway, donc le navigateur ne peut pas l'appeler.

**`teacherId` n'est pas une clé étrangère :** l'enseignant est dans une **autre base** (`userdb`). En microservices, chaque service a sa base, et on ne garde que l'identifiant.

### 5.5 quiz-service : le cœur de l'application

**Port 8083 (REST, GraphQL, SSE) et 9093 (serveur gRPC), base `quizdb`.**

C'est ici qu'est appliqué le principe du sujet : **« l'IA propose, l'enseignant décide ».**

```
quiz-service/src/main/
├── java/dev/revisia/quiz/
│   ├── QuizServiceApplication.java    ← @EnableAsync (arrière-plan) + @EnableScheduling (ping SSE)
│   ├── domain/
│   │   ├── Quiz.java                  ← table "quizzes"  (1 quiz → N questions)
│   │   ├── Question.java              ← table "questions" (1 question → N choix)
│   │   ├── Choice.java                ← table "choices" : text, correct
│   │   ├── QuizStatus.java            ← GENERATING, DRAFT, PUBLISHED, FAILED
│   │   ├── Difficulty.java            ← EASY, MEDIUM, HARD
│   │   └── QuestionType.java          ← SINGLE_CHOICE
│   ├── repository/
│   │   ├── QuizRepository.java
│   │   └── QuestionRepository.java
│   ├── service/
│   │   ├── QuizService.java           ← TOUTES les règles (droits, états, publication)
│   │   ├── QuestionRules.java         ← une question est-elle valide ?
│   │   ├── GenerationRequestedEvent.java ← « une génération a été demandée »
│   │   ├── QuizGenerationWorker.java  ← appelle l'IA EN ARRIÈRE-PLAN
│   │   └── NotificationHub.java       ← notifications temps réel (SSE)
│   ├── client/
│   │   ├── ClientConfig.java          ← RestClient relié à Eureka (@LoadBalanced)
│   │   ├── CourseClient.java          ← appelle course-service /internal/courses/{id}/text
│   │   └── AiClient.java              ← appelle ai-service /internal/ai/quizzes/generate
│   ├── web/QuizRestController.java    ← REST + SSE + images
│   ├── graphql/QuizGraphQlController.java ← GraphQL (relecture)
│   ├── grpc/QuizAnswerKeyGrpcService.java ← serveur gRPC (corrigé)
│   ├── dto/
│   │   ├── QuizInputs.java            ← ce que le front ENVOIE
│   │   └── QuizViews.java             ← ce que le front REÇOIT (vues enseignant ≠ étudiant)
│   └── seed/QuizSeeder.java           ← 6 quiz publiés + 1 brouillon
└── resources/graphql/quiz.graphqls    ← schéma GraphQL
```

#### Les entités et leurs relations (`domain/`)

```
Quiz (1) ──────< Question (N) ──────< Choice (N)
 id, courseId, teacherId,             id, statement,          id, text,
 title, difficulty, status,           explanation, imageFile, correct (bool)
 failureReason, publishedAt           aiGenerated (bool)
```

```java
// Quiz.java
@OneToMany(mappedBy = "quiz", cascade = CascadeType.ALL, orphanRemoval = true)
@OrderBy("position ASC")
private List<Question> questions = new ArrayList<>();
```

- `@OneToMany` : un quiz a plusieurs questions.
- `cascade = ALL` : sauvegarder ou supprimer le quiz sauvegarde ou supprime aussi ses questions.
- `orphanRemoval` : une question retirée de la liste est supprimée de la base.

Le champ `aiGenerated` indique si la question vient de l'IA ou de l'enseignant.

#### Le cycle de vie d'un quiz (`QuizStatus`)

```
         POST /api/quizzes
               │
               ▼
        ┌────────────┐   IA OK     ┌───────┐  POST /publish  ┌───────────┐
        │ GENERATING │ ──────────► │ DRAFT │ ──────────────► │ PUBLISHED │ ← seul état visible par les étudiants
        └────────────┘             └───────┘                 └───────────┘
               │ IA en échec          ▲  modifiable (GraphQL)
               ▼                      │
          ┌────────┐  POST /retry     │
          │ FAILED │ ─────────────────┘ (repasse par GENERATING)
          └────────┘
```

#### `service/QuizService.java` : les règles

Toutes les vérifications sont faites **côté backend**. On ne fait jamais confiance au frontend.

```java
private Quiz owned(CurrentUser teacher, long quizId) {          // propriétaire ?
    teacher.requireTeacher();
    Quiz quiz = quizzes.findById(quizId).orElseThrow(() -> ApiException.notFound("Quiz introuvable."));
    if (!quiz.isOwnedBy(teacher.id())) throw ApiException.forbidden("Ce quiz appartient à un autre enseignant.");
    return quiz;
}

private Quiz editable(CurrentUser teacher, long quizId) {       // modifiable ?
    Quiz quiz = owned(teacher, quizId);
    if (quiz.getStatus() != QuizStatus.DRAFT) throw ApiException.conflict("Seul un brouillon peut être modifié");
    return quiz;
}

/** L'enseignant DÉCIDE : seul ce passage rend le quiz visible aux étudiants. */
public QuizSummary publish(CurrentUser teacher, long quizId) {
    Quiz quiz = editable(teacher, quizId);
    quiz.setStatus(QuizStatus.PUBLISHED);
    quiz.setPublishedAt(Instant.now());
    return QuizSummary.from(quiz);
}
```

Il n'y a pas d'appel à `save()` après `setStatus`. Dans une méthode `@Transactional`, Hibernate **détecte la modification et l'écrit tout seul** à la fin de la méthode : c'est le « dirty checking ».

#### La génération en arrière-plan (la partie la plus intéressante)

L'IA peut mettre 30 à 60 secondes. On ne veut pas que l'enseignant attende devant une page figée. Voici comment c'est fait :

**Étape 1 : `QuizService.requestGeneration`, appelé par `POST /api/quizzes`.**

```java
@Transactional
public QuizSummary requestGeneration(CurrentUser teacher, GenerateQuizRequest request) {
    teacher.requireTeacher();
    CourseText course = courseClient.courseText(request.courseId());     // REST interne → course-service
    if (!course.teacherId().equals(teacher.id())) throw ApiException.forbidden(...);
    if (quizzes.existsByCourseIdAndTeacherIdAndStatus(..., GENERATING))
        throw ApiException.conflict("Une génération est déjà en cours");  // anti double-clic → 409
    Quiz quiz = quizzes.save(new Quiz(...));                              // statut GENERATING
    events.publishEvent(new GenerationRequestedEvent(quiz.getId(), ...)); // on « annonce » la demande
    return QuizSummary.from(quiz);                                        // → 202 Accepted, immédiatement
}
```

**Étape 2 : `QuizGenerationWorker`, qui écoute l'événement.**

```java
@Async                                                         // sur un AUTRE thread
@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)  // une fois le quiz BIEN enregistré
public void onGenerationRequested(GenerationRequestedEvent event) {
    try {
        GeneratedQuiz generated = aiClient.generate(event.courseText(), ...);   // REST interne → ai-service
        notifications.quizStatusChanged(event.teacherId(),
                quizService.completeGeneration(event.quizId(), generated));    // → DRAFT
    } catch (Exception e) {
        notifications.quizStatusChanged(event.teacherId(),
                quizService.failGeneration(event.quizId(), reason));           // → FAILED
    }
}
```

- `@Async` : la méthode s'exécute en parallèle. La requête HTTP de l'enseignant est déjà terminée.
- `AFTER_COMMIT` : on attend que le quiz soit **vraiment** enregistré en base avant de lancer l'IA. Sinon, le worker pourrait chercher un quiz qui n'existe pas encore.

**Étape 3 : `completeGeneration`, qui vérifie chaque question de l'IA.**

```java
for (GeneratedQuestion g : generated.questions()) {
    try { QuestionRules.validate(input); }
    catch (ApiException invalid) { continue; }   // question mal formée → écartée
    quiz.addQuestion(new Question(..., true));  // aiGenerated = true
}
quiz.setStatus(quiz.getQuestions().isEmpty() ? FAILED : DRAFT);
```

**Étape 4 : `NotificationHub`, qui prévient le navigateur (SSE).**

```java
// le navigateur de l'enseignant a ouvert GET /api/quizzes/events (connexion qui reste ouverte)
public SseEmitter subscribe(long teacherId) { ... }

public void quizStatusChanged(long teacherId, QuizSummary quiz) {
    for (SseEmitter emitter : emitters.get(teacherId))
        emitter.send(SseEmitter.event().name("quiz-status").data(quiz));   // « Brouillon prêt ! »
}

@Scheduled(fixedRate = 25_000) void heartbeat() { ... }   // un "ping" toutes les 25 s pour garder la connexion
```

#### `service/QuestionRules.java` : les règles d'une question

- Énoncé obligatoire.
- Entre **2 et 6** réponses.
- Aucune réponse vide ni deux réponses identiques.
- **Exactement une** bonne réponse.

Ces règles sont utilisées **à la fois** pour vérifier les questions de l'IA et celles de l'enseignant. Elles sont testées dans `QuestionRulesTest`.

#### Les DTO : ne jamais divulguer les bonnes réponses (`dto/QuizViews.java`)

```java
// ENSEIGNANT : avec la bonne réponse
public record TeacherChoice(Long id, String text, boolean correct) { }

// ÉTUDIANT : SANS le champ "correct" ni l'explication
public record StudentChoice(Long id, String text) { }
```

`GET /api/quizzes/{id}/play` renvoie la vue étudiant, **et seulement si le quiz est PUBLISHED**. Sinon, la réponse est 404.

#### Les URL REST (`web/QuizRestController.java`)

| Méthode | URL | Code | Rôle |
|---|---|---|---|
| POST | `/api/quizzes` `{courseId, questionCount 5..20, difficulty}` | **202** | lance la génération |
| GET | `/api/quizzes/mine` | 200 | quiz de l'enseignant |
| POST | `/api/quizzes/{id}/publish` | 200 | publie (DRAFT → PUBLISHED) |
| POST | `/api/quizzes/{id}/retry` | 202 | relance après un échec |
| DELETE | `/api/quizzes/{id}` | 204 | supprime (refusé si publié) |
| POST | `/api/quizzes/questions/{id}/image` | 200 | image d'une question (multimédia) |
| GET | `/api/quizzes/events` | flux SSE | notifications temps réel |
| GET | `/api/quizzes/published?courseId=` | 200 | catalogue des étudiants |
| GET | `/api/quizzes/{id}/play` | 200 | quiz à passer (sans réponses) |

#### GraphQL : la relecture (`graphql/QuizGraphQlController.java` + `resources/graphql/quiz.graphqls`)

Avec GraphQL, il y a **une seule URL** (`/graphql`). Le frontend écrit dans sa requête **exactement les champs qu'il veut**. Le schéma décrit ce qui est possible :

```graphql
type Query {
    quiz(id: ID!): Quiz!
    myQuizzes: [QuizSummary!]!
}
type Mutation {
    updateQuestion(id: ID!, input: QuestionInput!): Question!
    addQuestion(quizId: ID!, input: QuestionInput!): Question!
    deleteQuestion(id: ID!): Boolean!
    renameQuiz(id: ID!, title: String!): Quiz!
}
```

Chaque champ du schéma correspond à une méthode Java du même nom :

```java
@QueryMapping                                  // ↔ type Query { quiz(...) }
public TeacherQuiz quiz(@ContextValue CurrentUser currentUser, @Argument long id) {
    return quizService.teacherQuiz(currentUser, id);
}

@MutationMapping                               // ↔ type Mutation { updateQuestion(...) }
public TeacherQuestion updateQuestion(@ContextValue CurrentUser currentUser,
                                      @Argument long id, @Argument QuestionInput input) { ... }
```

- `@Argument` lit un argument de la requête GraphQL.
- `@ContextValue CurrentUser` récupère l'utilisateur, placé dans le contexte par `common/graphql/GraphQlSecurityConfig`.

Le **même `QuizService`** est utilisé par REST et par GraphQL : les règles ne sont écrites qu'une fois.

**Pour tester dans le navigateur :** http://localhost:8083/graphiql, avec les en-têtes `X-User-Id: 1` et `X-User-Role: TEACHER`.

#### gRPC : le serveur du corrigé (`grpc/QuizAnswerKeyGrpcService.java`)

```java
@Service
public class QuizAnswerKeyGrpcService extends QuizAnswerKeyServiceGrpc.QuizAnswerKeyServiceImplBase {
    // ↑ classe GÉNÉRÉE à partir du .proto (module grpc-api)

    @Override
    public void getAnswerKey(AnswerKeyRequest request, StreamObserver<AnswerKey> response) {
        Quiz quiz = quizService.quizWithAnswers(request.getQuizId());
        AnswerKey.Builder key = AnswerKey.newBuilder().setQuizId(quiz.getId()).setTitle(...)...;
        for (Question q : quiz.getQuestions()) {
            ... if (c.isCorrect()) qk.setCorrectChoiceId(c.getId());
        }
        response.onNext(key.build());     // envoie la réponse
        response.onCompleted();           // termine l'appel
    }
}
```

Il écoute sur le port **9093** (`spring.grpc.server.port` dans `quiz-service.yml`). Ce port n'est pas exposé par la gateway.

#### `client/ClientConfig.java` : appeler un autre service par son nom

```java
@Bean
@LoadBalanced                     // ← "http://course-service" sera traduit par Eureka en localhost:8082
RestClient.Builder loadBalancedRestClientBuilder() {
    factory.setReadTimeout(Duration.ofMinutes(3));   // l'IA peut être lente
    return RestClient.builder().requestFactory(factory);
}
```

```java
// CourseClient.java
http = builder.baseUrl("http://course-service").build();
http.get().uri("/internal/courses/{id}/text", courseId).retrieve().body(CourseText.class);
```

### 5.6 ai-service : l'IA OpenAI

**Port 8084, aucune base de données, protocoles SSE et REST interne.**

**Technologie :** Spring AI 1.1.8 et OpenAI, avec le modèle **`gpt-4o-mini`** (rapide et peu coûteux).

```
ai-service/src/main/java/dev/revisia/ai/
├── AiServiceApplication.java
├── config/
│   ├── AiConfig.java            ← crée le ChatClient + le « system prompt » (personnalité de l'IA)
│   ├── AiProperties.java        ← lit revisia.ai.max-input-chars (30 000)
│   └── MockChatModel.java       ← FAUSSE IA hors ligne (profil "mock"), plan B sans clé ni internet
├── service/
│   ├── QuizGenerationService.java ← prompt + JSON structuré + vérification + 2e essai
│   ├── TutorService.java        ← explication en streaming + résumé
│   ├── TextLimiter.java         ← coupe les cours trop longs (coût)
│   └── AiGenerationException.java
├── web/
│   ├── AiController.java        ← PUBLIC : POST /api/ai/explain (SSE, mot par mot)
│   ├── InternalAiController.java← INTERNE : /internal/ai/quizzes/generate, /internal/ai/summary
│   └── GlobalExceptionHandler.java ← erreurs OpenAI → 502 avec un message clair
└── dto/
    ├── QuizGenerationRequest.java ← text, questionCount (5..20), difficulty, language
    ├── GeneratedQuiz.java         ← title + liste de questions
    ├── GeneratedQuestion.java     ← statement, choices (4), correctIndex, explanation
    ├── ExplainRequest.java, SummaryRequest.java, SummaryResponse.java
    └── Difficulty.java
```

**La configuration (`config-repo/ai-service.yml`) :** la clé n'est **jamais** écrite dans le code. Elle vient du fichier `.env`, qui n'est pas versionné.

```yaml
spring:
  ai:
    openai:
      api-key: ${OPENAI_API_KEY:}                  # variable d'environnement
      chat.options:
        model: ${OPENAI_MODEL:gpt-4o-mini}
        temperature: 0.4                           # 0 = très prévisible, 1 = créatif
```

**`config/AiConfig.java` : le ChatClient.**

```java
@Bean
ChatClient chatClient(ChatClient.Builder builder) {
    return builder.defaultSystem("""
            Tu es l'assistant pédagogique de RévisIA...
            - Tu t'appuies uniquement sur le contenu fourni ; tu n'inventes pas de faits.
            """).build();
}
```

Le **ChatClient** est l'objet de Spring AI qui sert à parler au modèle. Le « system prompt » définit son comportement pour toutes les requêtes.

**`service/QuizGenerationService.java` : générer un quiz.**

```java
String prompt = """
        Génère un quiz de %d questions à choix multiple à partir du cours ci-dessous.
        - Chaque question a exactement 4 propositions distinctes et une seule bonne réponse.
        - correctIndex est l'index (0 à 3) de la bonne réponse dans choices.
        - N'utilise que les informations du cours.
        COURS : <<< %s >>>
        """.formatted(...);

GeneratedQuiz quiz = chatClient.prompt().user(prompt).call().entity(GeneratedQuiz.class);
```

**`.entity(GeneratedQuiz.class)` est la ligne clé.** Spring AI :
1. ajoute au prompt le **schéma JSON** attendu, déduit du record `GeneratedQuiz` ;
2. reçoit la réponse d'OpenAI ;
3. la **convertit automatiquement** en objet Java.

C'est ce qu'on appelle la **sortie structurée** (*structured output*).

**Les protections contre les erreurs de l'IA :**
1. `sanitize()` **écarte** chaque question mal formée : pas 4 choix, choix en double, ou `correctIndex` hors de 0 à 3.
2. Si la réponse est inexploitable, il y a un **deuxième essai automatique** (`MAX_ATTEMPTS = 2`).
3. Si OpenAI est en panne, si la clé est fausse ou si le quota est atteint, `GlobalExceptionHandler` renvoie **502** avec un message clair. Le quiz passe alors en `FAILED`, et l'enseignant peut le relancer.
4. quiz-service **revalide** les questions avec `QuestionRules`.
5. Enfin, **l'enseignant relit avant de publier**.

**`service/TutorService.java` : l'explication en streaming.**

```java
public Flux<String> explain(ExplainRequest request) {
    return chatClient.prompt().user(prompt).stream().content();   // .stream() au lieu de .call()
}
```

`Flux<String>` est un **flux** de morceaux de texte qui arrivent au fur et à mesure. `AiController` transforme chaque morceau en événement SSE `delta`, puis envoie `done` à la fin. L'étudiant voit l'explication **s'écrire mot par mot**, comme sur ChatGPT.

**Pourquoi la génération est sous `/internal/` :** un étudiant ne doit pas pouvoir générer de quiz lui-même. Ce serait un coût OpenAI, et cela contournerait la relecture par l'enseignant. Seul quiz-service peut l'appeler.

**`config/MockChatModel.java` : le plan B.** Il est annoté `@Profile("mock")`, donc il n'est actif que si le service démarre avec le profil `mock`. C'est le cas automatiquement quand il n'y a pas de clé dans `.env`. Il **imite** OpenAI : il fabrique un quiz à partir des phrases du cours et une explication mot par mot. **Le reste du code ne change pas**, car il passe par le même ChatClient. Il est utile pour faire une démonstration sans internet.

### 5.7 attempt-service : tentatives, notes, statistiques

**Port 8085, base `attemptdb`, protocoles REST et GraphQL. C'est aussi le client gRPC.**

```
attempt-service/src/main/
├── java/dev/revisia/attempt/
│   ├── AttemptServiceApplication.java
│   ├── domain/
│   │   ├── Attempt.java          ← table "attempts" : quizId, studentId, score, total  + UNIQUE(quizId, studentId)
│   │   └── AttemptAnswer.java    ← table "attempt_answers" : questionId, choiceId, correct
│   ├── repository/AttemptRepository.java
│   ├── grpc/QuizAnswerKeyClient.java ← CLIENT gRPC → quiz-service:9093
│   ├── service/
│   │   ├── AttemptService.java   ← envoi d'une tentative, résultats
│   │   ├── Grader.java           ← CORRECTION (fonction pure, testée)
│   │   └── StatsService.java     ← moyenne, histogramme, questions les plus ratées
│   ├── web/AttemptController.java       ← REST /api/attempts
│   ├── graphql/StatsGraphQlController.java ← GraphQL /api/stats/graphql
│   ├── dto/AttemptDtos.java
│   └── seed/AttemptSeeder.java   ← ~180 tentatives aléatoires pour les statistiques
└── resources/graphql/stats.graphqls
```

**`domain/Attempt.java` : une seule tentative par quiz, garantie par la base.**

```java
@Entity
@Table(name = "attempts",
       uniqueConstraints = @UniqueConstraint(columnNames = {"quizId", "studentId"}))
public class Attempt {
    ...
    public double grade20() {                  // note sur 20
        return total == 0 ? 0 : Math.round(score * 200.0 / total) / 10.0;
    }
}
```

**`grpc/QuizAnswerKeyClient.java` : l'appel gRPC.**

```java
public QuizAnswerKeyClient(GrpcChannelFactory channels) {
    this.stub = QuizAnswerKeyServiceGrpc.newBlockingStub(channels.createChannel("quiz"));
}                                         // "quiz" = canal défini dans attempt-service.yml (localhost:9093)

public AnswerKey answerKey(long quizId) {
    return stub.withDeadlineAfter(5, TimeUnit.SECONDS)        // délai max 5 s
               .getAnswerKey(AnswerKeyRequest.newBuilder().setQuizId(quizId).build());
}
```

Un « stub » est un objet généré qui donne l'impression d'appeler une méthode locale, alors que l'appel part sur le réseau.

**`service/AttemptService.java` : l'envoi d'une tentative.**

```java
@Transactional
public AttemptResult submit(CurrentUser student, SubmitAttemptRequest request) {
    student.requireStudent();
    if (attempts.existsByQuizIdAndStudentId(request.quizId(), student.id()))
        throw ApiException.conflict("Vous avez déjà passé ce quiz");           // 409
    AnswerKey key = answerKeys.answerKey(request.quizId());                   // gRPC → quiz-service
    if (!key.getPublished()) throw ApiException.notFound("Quiz introuvable."); // brouillon invisible
    Attempt attempt = new Attempt(...);
    Grader.grade(key, request.answers()).forEach(attempt::addAnswer);         // correction
    try { attempts.saveAndFlush(attempt); }
    catch (DataIntegrityViolationException e) { throw ApiException.conflict(...); } // double envoi simultané
    return toResult(attempt, key);       // note + détail + explications
}
```

**`service/Grader.java` : la correction.**
- Elle refuse les réponses à des questions qui n'appartiennent pas au quiz.
- Elle refuse un choix qui n'appartient pas à sa question.
- Une question sans réponse compte comme fausse.

C'est une **fonction pure** (pas de base de données), donc facile à tester : voir `GraderAndStatsTest`.

**`service/StatsService.java` et GraphQL : le tableau de bord.** Pour un quiz, il calcule :
- le nombre de tentatives ;
- la moyenne, la meilleure et la pire note ;
- la **répartition des notes** (0-4, 4-8, 8-12, 12-16 et 16-20), qui sert au graphique ;
- les **5 questions les plus ratées**.

```graphql
type Query {
    quizStats(quizId: ID!): QuizStats!
    quizzesStats(quizIds: [ID!]!): [QuizStats!]!
}
```

L'URL est `/api/stats/graphql` (et non `/graphql`) pour que la gateway la route vers attempt-service : `/graphql` est déjà pris par quiz-service.

**`seed/AttemptSeeder.java` :** il attend que quiz-service réponde en gRPC, puis il crée environ 180 tentatives réalistes. Chaque étudiant a un « niveau » aléatoire. Les tableaux de bord sont donc remplis dès le premier lancement.

**Les URL :**

| Méthode | URL | Rôle |
|---|---|---|
| POST | `/api/attempts` `{quizId, answers:[{questionId, choiceId}]}` | envoie et corrige → **201** |
| GET | `/api/attempts/mine` | historique de l'étudiant |
| GET | `/api/attempts/quiz/{quizId}` | mon résultat pour ce quiz |
| POST | `/api/stats/graphql` | statistiques (enseignant propriétaire) |

---

## 6. Deux requêtes suivies de bout en bout

### 6.1 Un étudiant se connecte

```
1. Angular        POST http://localhost:8080/api/auth/login  {email, password}
2. api-gateway    /api/auth/ est PUBLIC → pas de vérification de jeton
                  route Path=/api/auth/** → lb://user-service → Eureka → localhost:8081
3. user-service   AuthController.login()  (@Valid vérifie l'e-mail)
                  → UserService.login() → UserRepository.findByEmailIgnoreCase()
                  → BCrypt compare le mot de passe → JwtService.createToken()
4. Réponse        { token: "eyJhbGciOi...", expiresInSeconds: 28800, user: {...} }
5. Angular        garde le jeton et l'envoie ensuite à chaque requête : Authorization: Bearer eyJ...
```

### 6.2 L'étudiant envoie ses réponses

```
1. Angular          POST /api/attempts  { quizId: 3, answers: [...] }   + Authorization: Bearer ...
2. api-gateway      supprime d'éventuels X-User-* envoyés par le client
                    JwtAuthenticationFilter vérifie la signature → ajoute X-User-Id: 4, X-User-Role: STUDENT
                    route /api/attempts/** → attempt-service
3. attempt-service  CurrentUserArgumentResolver → CurrentUser(4, STUDENT)
                    AttemptController.submit() → AttemptService.submit()
                    ├─ déjà passé ? → 409
                    ├─ gRPC GetAnswerKey(3) ─────────► quiz-service :9093 (lit quizdb, renvoie le corrigé)
                    ├─ pas publié ? → 404
                    ├─ Grader.grade() → note
                    └─ enregistre dans attemptdb (UNIQUE quizId+studentId)
4. Réponse 201      { summary: { score: 7, total: 10, grade20: 14.0 }, questions: [ ...explications... ] }
```

---

## 7. Plan de présentation et questions probables

### 7.1 Plan conseillé (environ 10 à 15 minutes)

1. **Le but, en 30 secondes :** « L'enseignant dépose un cours PDF, l'IA propose un quiz, l'enseignant le relit et le publie, puis les étudiants s'entraînent. **L'IA propose, l'enseignant décide.** »
2. **L'architecture**, avec le schéma de la partie 2.2 :
   - 3 services techniques et 5 services métier ;
   - une base H2 par service.
   - **Démonstration :** ouvrir http://localhost:8761 (Eureka) pour montrer les services inscrits.
3. **Les services techniques :**
   - le config-server, qui centralise la configuration (montrer le dossier `config-repo/`) ;
   - Eureka ;
   - la gateway (montrer `JwtAuthenticationFilter`).
4. **La structure d'un service**, avec user-service comme exemple : `domain`, `repository`, `service`, `web` et `dto` (partie 3).
5. **Le cœur, quiz-service :**
   - le cycle GENERATING → DRAFT → PUBLISHED ;
   - la génération en arrière-plan (`@Async` + SSE) ;
   - les DTO étudiant sans les réponses.
6. **L'IA, ai-service :**
   - Spring AI et `gpt-4o-mini` ;
   - la sortie structurée `.entity()` et les protections ;
   - le streaming de l'explication ;
   - le mode mock.
7. **Les trois protocoles et leur justification** (tableau ci-dessous). **Démonstration :** GraphiQL sur http://localhost:8083/graphiql.
8. **attempt-service :**
   - la correction via gRPC ;
   - une seule tentative (contrainte UNIQUE) ;
   - les statistiques en GraphQL.
9. **Les tests :** `mvnw verify` lance les tests unitaires (règles des questions, correction, statistiques, IA mock, PDF, filtre JWT).

### 7.2 La justification des protocoles (à connaître par cœur)

| Protocole | Où | Pourquoi ce choix |
|---|---|---|
| **REST** | connexion, dépôt de PDF, lancement d'une génération, publication, envoi d'une tentative | Actions simples sur une ressource. Upload de fichiers (multipart). Codes HTTP parlants : 201, 202, 404, 409, 422. |
| **GraphQL** | relecture d'un quiz (quiz-service), tableau de bord (attempt-service) | Données **imbriquées** (quiz › questions › choix ; stats › histogramme › questions ratées). Le frontend demande **exactement** les champs affichés, en **une** requête. |
| **gRPC** | attempt-service → quiz-service (corrigé) | Appel **interne** et fréquent (à chaque correction). Contrat **typé** (`.proto`) vérifié à la compilation. Binaire, donc rapide. **Les bonnes réponses ne passent jamais par le navigateur.** |
| **SSE** | notification « brouillon prêt », explication mot par mot | Flux **à sens unique**, du serveur vers le navigateur. Plus simple qu'un WebSocket, en HTTP normal. |

### 7.3 Les questions probables et les réponses

**« C'est quoi Spring Boot ? »**
Un framework Java pour créer des serveurs web. Il configure automatiquement le serveur, la base de données et la conversion JSON. On écrit seulement la logique métier.

**« C'est quoi un bean et l'injection de dépendances ? »**
Un bean est un objet créé et géré par Spring. Au lieu de faire `new`, on le demande dans le constructeur, et Spring le fournit. Les classes sont ainsi indépendantes et faciles à tester.

**« Pourquoi une base par service ? »**
Chaque service est autonome : il peut évoluer et redémarrer sans toucher aux autres. Un service ne lit jamais la base d'un autre. Il passe par son API (REST interne ou gRPC). C'est pour ça que `teacherId` est un simple nombre et non une clé étrangère.

**« Pourquoi H2 et pas MySQL ou PostgreSQL ? »**
H2 est une base Java embarquée, en mode fichier : il n'y a rien à installer, et c'était plus simple sans Docker. Grâce à JPA, passer à PostgreSQL demanderait seulement de changer l'URL et le driver dans la configuration, sans toucher au code.

**« Comment est gérée la sécurité ? »**
- user-service crée un JWT signé (HMAC-SHA256).
- La gateway vérifie la signature sur chaque requête et transmet l'identité par les en-têtes `X-User-*`, après avoir supprimé ceux du client.
- Chaque service vérifie ensuite le rôle (`requireTeacher`) et le propriétaire (`isOwnedBy`).
- Les mots de passe sont hachés avec BCrypt.

**« Que se passe-t-il si l'IA se trompe ? »**
Il y a cinq barrières :
1. la sortie JSON structurée ;
2. `sanitize()` écarte les questions mal formées ;
3. un deuxième essai automatique ;
4. `QuestionRules` dans quiz-service ;
5. **la relecture humaine obligatoire** : rien n'est visible par les étudiants avant la publication.

**« Que se passe-t-il si OpenAI est en panne ? »**
Le quiz passe en `FAILED` avec un message, et l'enseignant clique sur « Relancer ». Le reste de l'application continue de fonctionner. Pour une démonstration sans internet, le profil `mock` remplace OpenAI.

**« Comment un étudiant pourrait-il tricher ? »**
- Le quiz qu'il reçoit ne contient pas les bonnes réponses (DTO étudiant).
- La correction est faite côté serveur.
- Le corrigé circule seulement en gRPC entre services.
- La contrainte UNIQUE empêche une deuxième tentative.

**« C'est quoi `@Transactional` ? »**
Toutes les opérations en base de la méthode forment un bloc. Si une erreur survient, tout est annulé (rollback). À la fin de la méthode, Hibernate enregistre automatiquement les entités modifiées.

**« Pourquoi `@Async` et pas RabbitMQ ou Kafka ? »**
`@Async` suffit pour ce projet : c'est un seul service et il n'y a pas d'infrastructure à installer. Avec RabbitMQ, la demande survivrait à un redémarrage du service : c'est une piste d'amélioration.

**« Comment ajouter une fonctionnalité ? »** (pour le test sur machine)
On suit les couches :
1. le champ dans l'**entité** (`domain/`) ;
2. si besoin, une méthode dans le **repository** ;
3. la règle dans le **service** ;
4. l'URL dans le **contrôleur** (`web/`) ou le champ dans le schéma `.graphqls` ;
5. le **DTO**.

Exemple pour ajouter une statistique : un champ dans `stats.graphqls`, un champ dans le record `QuizStats`, et le calcul dans `StatsService.compute()`.

---

## 8. Aide-mémoire des annotations

| Annotation | Où on la voit | Rôle |
|---|---|---|
| `@SpringBootApplication` | `*Application.java` | démarre l'application et scanne les classes |
| `@EnableConfigServer` | config-server | active le serveur de configuration |
| `@EnableEurekaServer` | discovery-server | active l'annuaire |
| `@EnableAsync` / `@Async` | quiz-service | exécution en arrière-plan |
| `@EnableScheduling` / `@Scheduled` | quiz-service (ping SSE) | tâche répétée |
| `@RestController` | `web/` | contrôleur REST (renvoie du JSON) |
| `@Controller` + `@QueryMapping` / `@MutationMapping` | `graphql/` | contrôleur GraphQL |
| `@GetMapping`, `@PostMapping`, `@PutMapping`, `@DeleteMapping` | `web/` | associe une URL à une méthode |
| `@RequestBody` | `web/` | le corps JSON → objet Java |
| `@PathVariable` | `web/` | `{id}` dans l'URL |
| `@RequestParam` / `@RequestPart` | `web/` | paramètre de formulaire ou fichier |
| `@Valid` + `@NotBlank`, `@Email`, `@Min`, `@Max` | `dto/` | validation automatique (400) |
| `@ResponseStatus(HttpStatus.CREATED)` | `web/` | code HTTP renvoyé |
| `@Service` | `service/` | classe de logique métier |
| `@Component` | divers | objet géré par Spring (générique) |
| `@Configuration` + `@Bean` | `config/`, `client/` | fabrique d'objets |
| `@Entity`, `@Table`, `@Id`, `@Column` | `domain/` | classe ↔ table |
| `@OneToMany` / `@ManyToOne` | `domain/` | relations entre tables |
| `@Enumerated(EnumType.STRING)` | `domain/` | enum stocké en texte |
| `@Transactional` | `service/` | bloc atomique en base |
| `@TransactionalEventListener(AFTER_COMMIT)` | `QuizGenerationWorker` | réagit à un événement après l'enregistrement |
| `@RestControllerAdvice` + `@ExceptionHandler` | `common/error/` | gestion globale des erreurs |
| `@LoadBalanced` | `ClientConfig` | URL `http://nom-du-service` résolue par Eureka |
| `@Profile("mock")` | `MockChatModel` | actif seulement avec ce profil |
| `@Value("${...}")` | divers | lit une valeur de la configuration |

### Les commandes utiles le jour J

```powershell
.\scripts\start-all.ps1          # tout démarrer (mock automatique sans clé OpenAI)
.\scripts\start-all.ps1 -Reset   # repartir de données de test propres
.\scripts\stop-all.ps1           # tout arrêter
cd backend; .\mvnw.cmd verify    # lancer les tests
```

| Outil | Adresse |
|---|---|
| Application | http://localhost:4200 |
| Eureka (services inscrits) | http://localhost:8761 |
| GraphiQL quiz | http://localhost:8083/graphiql |
| Console H2 (tables) | http://localhost:8081/h2-console, avec JDBC `jdbc:h2:file:~/.revisia/db/userdb` et l'utilisateur `sa` |
| Journaux | `%USERPROFILE%\.revisia\logs\` |

Comptes de démonstration (mot de passe `revisia123`) :
- enseignant : `prof1@revisia.dev` ;
- étudiant : `etudiant@revisia.dev`.
