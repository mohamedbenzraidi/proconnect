# ProConnect

ProConnect helps students describe their experience, discover relevant jobs and internships, apply, and stay in touch with recruiters. Recruiters publish opportunities and review applications. The Android app consumes this Spring Boot backend through HTTP, receives live messages over STOMP, and can register devices for Firebase Cloud Messaging (FCM). The backend is at the repository root, the Android app in `android/`.

**Project status, next steps and technical decisions are tracked in a single file: [docs/PROGRESS.md](docs/PROGRESS.md).** Update it at the end of each step.

## Table of contents

| If you need to… | Start here |
|---|---|
| Run the backend locally | [Local setup](#local-setup) · [Configuration](#configuration) · [Troubleshooting](#troubleshooting) |
| Run or change the Android app | [Android app](#android-app) |
| Connect an Android client | [Android integration](#android-integration) · [REST API](#rest-api) · [Live messages and push notifications](#live-messages-and-push-notifications) |
| Change a feature | [Technology stack](#technology-stack) · [Architecture](#architecture) · [Security and errors](#security-and-errors) · [Events and caching](#events-and-caching) |
| Investigate a match | [Recommendation engine](#recommendation-engine) · [Gemini and resilience](#gemini-and-resilience) · [Database](#database) |
| Verify a change | [Testing](#testing) · [Limitations and next steps](#limitations-and-next-steps) |

## Local setup

### 1. Check out the backend

Install Git, a **JDK 21**, and Docker Desktop with Linux containers and Compose, or Docker Engine with the Compose plugin on Linux. Start Docker. The Maven wrapper downloads Maven on first use. Run commands from the repository root so Spring can find `.env`, Compose and Firebase credentials.

```sh
git clone https://github.com/mohamedbenzraidi/proconnect.git
cd proconnect
git switch ayoub_s_branch
java -version
docker version
docker compose version
```

Set `JAVA_HOME` to the JDK root and put its `bin` on your path. Check the Java version used by Maven with `.\mvnw.cmd -v` in PowerShell or `sh ./mvnw -v` on Linux/macOS. The Unix wrapper may lack the executable bit, so these examples invoke it with `sh`.

### 2. Prepare local configuration

If `.env` does not exist yet, use `Copy-Item .env.example .env` in PowerShell or `cp .env.example .env` on Linux/macOS, then replace the placeholders. Keep any existing local file. The main values are: Spring reads this as Java properties and Compose reads it for variable substitution. Use one unquoted `NAME=value` per line. Replace all angle-bracket placeholders.

```dotenv
POSTGRES_DB=proconnect_db
POSTGRES_USER=proconnect
POSTGRES_PASSWORD=<local-database-password>
PGADMIN_DEFAULT_EMAIL=developer@example.com
PGADMIN_DEFAULT_PASSWORD=<local-pgadmin-password>
JWT_SECRET=<base64-random-key>
GEMINI_API_KEY=<gemini-api-key>
GEMINI_MODEL=gemini-3.5-flash-lite
DEMO_PASSWORD=<private-development-login-password>
RECOMMENDATION_EMBEDDING_ENABLED=false
RECOMMENDATION_EMBEDDING_BACKFILL_ENABLED=false
```

Generate a new Base64 signing key locally and paste the result into `JWT_SECRET`. Keep it private. The following commands use 32 random bytes.

**Windows PowerShell**

```powershell
$bytes = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($bytes)
$rng.Dispose()
[Convert]::ToBase64String($bytes)
```

**Linux/macOS**

```sh
openssl rand -base64 32
```

- Obtain a Gemini API key and a generation model ID your project can use. Without them the application still starts and AI routes return 502. The embedding model is configured separately. Leave embeddings off until you intend to send profile and opportunity content to Gemini.
- In the matching Firebase project's service account settings, obtain a server service account JSON authorized to send FCM messages. Create `.secrets` and save it as `.secrets/firebase-service-account.json`. The application loads that file at startup, even if no devices have registered. Set `FIREBASE_ENABLED=false` in `.env` to run without Firebase; no push is sent.
- Both `.env` and `.secrets/` are ignored. Keep the server key, JWT secret and provider credentials out of Git, logs and Android resources.

### 3. Start PostgreSQL and check vector support

For a fresh setup, run the following commands in either shell. Wait until PostgreSQL accepts connections before querying it.

```sh
docker compose up -d
docker compose ps
docker compose exec postgres sh -c 'pg_isready -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
docker compose exec postgres sh -c 'psql -U "$POSTGRES_USER" -d "$POSTGRES_DB"'
```

At the `psql` prompt, check the selected database and extension, then exit with `\q`.

```sql
SELECT current_database(), extversion FROM pg_extension WHERE extname = 'vector';
```

Expect one row. The `pgvector/pgvector:pg16-bookworm` image supplies vector support. The [initialization script](docker/postgres/init/01-pgvector.sql) enables it on a new data directory **before Hibernate starts**. Both embedding entities map `vector(768)` even with generation off. If there is no row, follow [Existing databases](#existing-databases) before launching Java.

PostgreSQL is reachable from the host on `localhost:5432`, or on the port set as `POSTGRES_PORT` in `.env` when 5432 is already used. Open [pgAdmin](http://localhost:5050) with the `PGADMIN_DEFAULT_*` login. Register a server using host `postgres`, port `5432` and the `POSTGRES_*` database credentials. Inside pgAdmin's container, `localhost` refers to pgAdmin itself.

### 4. Run the dev profile

Choose one launch method. Spring Boot Compose integration is enabled in dev. Starting the services first lets you check vector support independently.

**Windows PowerShell**

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

**Linux/macOS**

```sh
sh ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

**IntelliJ IDEA** — Import `pom.xml` as Maven, select JDK 21 for the project and Maven runner, and allow Lombok annotation processing. Run `com.mohamedbenzraidi.proconnect.ProconnectBackendApplication` with the repository root as working directory and `dev` as the active profile, or pass `--spring.profiles.active=dev` as a program argument.

Check the active profile, Tomcat startup and seed completion in the logs. In another terminal, run the public checks below. In Windows PowerShell use `curl.exe` in place of `curl`.

```sh
curl -i http://localhost:8080/api/v1/auth/test
curl -i http://localhost:8080/api/v1/opportunities
```

Expect 200 with `API Auth opérationnelle !` and a JSON array of opportunities respectively. Stop the Java process with Ctrl+C. Use `docker compose stop` to stop the local services while retaining the database.

### Development data

`DatabaseSeeder` calls `SeedDataService` on dev startup. A fresh database receives 8 students, 3 recruiters, their profiles, 9 opportunities, pending and accepted connections, applications in different states, and conversations with messages. The seeder checks existing records before inserting. It does not reset passwords on existing accounts.

Use `adam@proconnect.example` (student) or `youssef@proconnect.example` (recruiter) with the `DEMO_PASSWORD` used at first creation. Adam has already applied to Java Backend Internship. It should be absent from his discovery feed while its match detail remains available.

## Configuration

[Base properties](src/main/resources/application.properties) bind HTTP to `0.0.0.0:8080`, import `optional:file:.env[.properties]`, point JDBC at `localhost:${POSTGRES_PORT:5432}`, disable Open Session in View, and configure weights, embedding settings and provider protections.

| Profile | Schema and SQL | Services and logging |
|---|---|---|
| Base | Hibernate `update`, SQL logging on | Seeding off, Compose on. Firebase path from `GOOGLE_APPLICATION_CREDENTIALS`, else `.secrets/firebase-service-account.json`. |
| [dev](src/main/resources/application-dev.properties) | `update`, SQL logging off | Compose and seeding on, application DEBUG, local Firebase path |
| [prod](src/main/resources/application-prod.properties) | `validate`, SQL logging off | Compose and seeding off, application INFO, Firebase path from configuration, error messages and traces suppressed in server error responses |

Use one profile at a time. Provision the production schema and extension before startup. The production properties inherit the base JDBC host and port.

| Variable | Required when | Example or default and purpose |
|---|---|---|
| `POSTGRES_DB` | Local Compose and JDBC | `proconnect_db`, database name |
| `POSTGRES_USER` | Local Compose and JDBC | `proconnect`, database role |
| `POSTGRES_PASSWORD` | Local Compose and JDBC | `<database-password>`, no project default |
| `POSTGRES_PORT` | Optional | `5432`, host port used by Compose and JDBC |
| `FIREBASE_ENABLED` | Optional | `true`. `false` starts without Firebase and sends no push. |
| `PGADMIN_DEFAULT_EMAIL` | Running pgAdmin, included in Compose | `developer@example.com`, web login |
| `PGADMIN_DEFAULT_PASSWORD` | Running pgAdmin | `<pgadmin-password>`, separate from PostgreSQL |
| `JWT_SECRET` | Application startup | Base64 HMAC key, at least 32 decoded bytes, no default |
| `GEMINI_API_KEY` | AI routes and embeddings | `<api-key>` for generation and embeddings |
| `GEMINI_MODEL` | AI routes | No default. `gemini-3.5-flash-lite` is recommended: it answered in 1 to 8 s in our trials. |
| `DEMO_PASSWORD` | Optional in dev | Password used for new demo accounts. An insecure development fallback exists. Set your own before seeding. |
| `GOOGLE_APPLICATION_CREDENTIALS` | prod | Server service account file path, e.g. `/run/secrets/firebase.json`. Optional in the base profile. Dev uses the fixed relative path instead. |
| `RECOMMENDATION_EMBEDDING_ENABLED` | Optional | `false`. Set `true` for vector refresh and semantic retrieval. |
| `RECOMMENDATION_EMBEDDING_BACKFILL_ENABLED` | Optional | `false`. Enable with embeddings for a dev demo backfill, then turn back off. |
| `PROCONNECT_QA_DB_URL` | Full database tests only | Exact process environment value in [Testing](#testing). JUnit checks the environment directly. |

## Technology stack

Versions come from [pom.xml](pom.xml), the [wrapper](.mvn/wrapper/maven-wrapper.properties), Compose and the resolved QA classpath. The repository does not pin a Docker Desktop or Compose release.

| Component | Purpose |
|---|---|
| Java 21, Maven 3.9.16, wrapper 3.3.4 | Build and run one Spring Boot application |
| Spring Boot 4.1.1, Spring Framework 7.0.9 | MVC, validation, REST clients, WebSocket/STOMP, caching and application events. Actuator is included. |
| Spring Security 7.1.1, JJWT 0.12.6 | Stateless bearer authentication and BCrypt password hashing |
| Spring Data JPA 4.1.1, Hibernate ORM and Vector 7.4.5.Final | Repositories, transactions, JSON and vector mappings |
| PostgreSQL 16, JDBC 42.7.13, pgvector | Relational state, JSONB and cosine distance. QA observed PostgreSQL 16.16 and vector 1.0.0. |
| Docker Compose, pgAdmin 4 | Local database and administration UI |
| Caffeine 3.2.4, Resilience4j 2.4.0 | Bounded local caches, rate counters and provider fault handling |
| Gemini `v1beta` REST API, Firebase Admin 9.12.0 | Generation, embeddings and FCM push delivery |
| Jackson Databind 3.1.5, Lombok 1.18.46 | JSON conversion and compile-time boilerplate generation |
| Spring Boot Test 4.1.1, JUnit Jupiter 6.0.3, Mockito 5.23.0, Awaitility 4.3.0 | MVC, unit, asynchronous and database regression tests |

## Architecture

This is a modular monolith. Features share a JVM, a transaction manager and PostgreSQL. A service can enforce ownership and persist a change in one transaction. Events let delivery and embedding work follow the commit without making the write depend on provider availability.

```mermaid
flowchart LR
    A[Android] -->|REST and JWT| B[Spring MVC and Security]
    A <-->|STOMP over WebSocket| W[Simple broker]
    B --> S[Feature services]
    S <--> C[Caffeine]
    S --> R[JPA repositories]
    R <--> D[(PostgreSQL and pgvector)]
    S --> E[Spring events]
    E --> W
    E --> N[Notification listeners]
    N --> F[Firebase Cloud Messaging]
    F --> A
    E --> H[Embedding worker]
    H --> R
    H --> G[Gemini API]
    S -->|AI requests| G
```

```text
src/main/java/com/mohamedbenzraidi/proconnect/
├── ProconnectBackendApplication.java     application entry point
├── auth/  security/  user/                credentials, filters, principal and roles
├── profile/                               profile fields and JSONB collections
├── connection/                            search, requests and accepted relationships
├── opportunity/                           listings, applications and decisions
├── messaging/                             conversations, messages and STOMP
├── notification/                          FCM devices, provider and listeners
├── ai/                                    generation prompts, client and rate limits
├── recommendation/
│   ├── controller/  dto/  service/        preferences, discovery and explanations
│   ├── scoring/  util/                    scoring, normalization and similarity
│   ├── embedding/  event/  listener/      snapshots, provider and refresh events
│   └── entity/  repository/  config/      storage, queries, weights and executor
└── common/                                cache, async config, errors and dev seed
src/main/resources/                        base and profile properties
src/test/java/com/mohamedbenzraidi/proconnect/  regression and integration tests
docker/postgres/init/                      first-start database SQL
```

Controllers bind validated request DTOs and the current principal. Services apply business rules and define transaction boundaries. Repositories load entities or projections. DTOs shape the public response independently of the stored relationships. Configuration classes wire filters, clients, executors and caches. Listeners handle effects such as sending an alert.

```mermaid
sequenceDiagram
    participant A as Android
    participant F as Security filter chain
    participant C as OpportunityController
    participant S as OpportunityServiceImpl
    participant R as Repositories
    participant D as PostgreSQL
    A->>F: POST opportunity application with JWT
    F->>C: Authenticated principal
    C->>S: apply(id, email)
    S->>R: Check opening, owner and prior applications
    R->>D: Read listing, user and applications
    D-->>R: Rows
    R-->>S: Domain objects
    S->>R: Save pending application
    R->>D: Insert and commit at transaction boundary
    S-->>C: ApplicationDTO
    C-->>A: 201 Created
```

## Security and errors

- **STUDENT** accounts can build profiles, discover and apply, connect and exchange messages.
- **RECRUITER** accounts also have publishing permission. Only the listing owner can review its applicants or decide their status.
- **ADMIN** exists in `Role`. Public signup rejects it and connection suggestions exclude admin candidates. There is no admin controller or blanket ownership override. Applying is available to authenticated non-owners, regardless of role.

`AuthService` trims names, normalizes registration email and checks duplicates case-insensitively. `BCryptPasswordEncoder` stores a one-way password hash. `JwtService` signs an HMAC token containing the user UUID as subject, email, issue time and expiration after 86,400,000 ms (24 hours). `JwtAuthenticator` reloads the account by UUID, so current authorities come from the database. The principal name is the email.

```mermaid
sequenceDiagram
    participant A as Android
    participant L as AuthService
    participant J as JwtService
    participant F as JwtAuthenticationFilter
    participant V as JwtAuthenticator
    participant U as UserRepository
    A->>L: Login through AuthController
    L->>U: Look up email
    L->>L: Verify BCrypt hash
    L->>J: Sign for user
    J-->>A: Token via AuthResponse
    A->>F: Protected request with Bearer token
    F->>V: Authenticate
    V->>J: Verify signature and expiration
    V->>U: Load subject and authorities
    V-->>F: Authenticated user
    F-->>A: Route response or access error
```

`SecurityConfig` uses stateless sessions. Form login, HTTP Basic, CSRF and Spring Security CORS integration are disabled. Public routes are listed below. The WebSocket handshake is open and STOMP authenticates separately. Internal error dispatch is permitted without making direct `/error` requests public. The backend has no refresh-token or logout route.

`GlobalExceptionHandler` maps `ApiException` and validation errors to `ErrorResponse` with `status`, `message`, nullable `fieldErrors` and `timestamp`. Handle 400 for invalid inputs, 401 for missing or invalid credentials, 403 for insufficient rights, 404 for absent resources and 409 for conflicts. Security responses can be empty. AI provider errors use `ProblemDetail`. Clients should branch on status and structured fields because messages can be in French or English.

## Android app

Kotlin + Jetpack Compose (Material 3) in `android/`. Done so far: login, registration, main navigation, home checklist, the full profile screen, offers (ranked "For you" list with compatibility, search preferences, apply and track for students; publish, edit, delete and review applicants for recruiters), the network tab (requests, suggestions, contacts, search), live messaging, push notifications that open the matching screen, profile photo, password change and account deletion, and AI help for students (profile analysis, opinion on an offer, career coach). See [docs/PROGRESS.md](docs/PROGRESS.md) for details and design choices.

### Run it

1. Start the backend from the repository root: `.\mvnw.cmd spring-boot:run`.
2. Open `android/` in Android Studio, start an emulator on Android 17 (API 37) and press **Run**, or run `.\gradlew.bat installDebug` from `android/`.
3. On first launch, **allow the "nearby devices" permission**. Android 17 requires it for an app targeting API 37 to reach the local backend.

If the app says it cannot reach the server: check http://localhost:8080/api/v1/auth/test on the PC and the app's permissions. On a physical device, add `proconnect.host=<PC LAN IP>` to `android/local.properties` (not tracked), reinstall the app, use the same Wi-Fi and allow Java or port 8080 in the Windows firewall.

From `android/`: `.\gradlew.bat assembleDebug`, `.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat lintDebug`.

### Code layout (`android/app/src/main/java/com/mohamedbenzraidi/proconnect/`)

| Folder / file | Role |
|---|---|
| `ProConnectApplication.kt`, `AppContainer.kt` | Creates each service once (session, API, repositories, image loader) |
| `MainActivity.kt` | Shows the auth flow or the main navigation depending on the stored session |
| `data/` | `ApiCall.kt` (error handling), `remote/` (Retrofit API, JSON objects, token interceptor), `session/`, `auth/`, `profile/`, `jobs/`, `network/`, `messages/`, `ai/` repositories (`MessageSocket` is the STOMP client) |
| `ui/auth`, `ui/login`, `ui/register` | Login and registration |
| `ui/main` | Bottom navigation and routes |
| `ui/home`, `ui/profile` | Home checklist; profile screen, its editors, and another member's read-only profile |
| `ui/jobs` | Recommended and full offer lists, search preferences, detail with compatibility, publish/edit sheet, applicants |
| `ui/ai` | Profile analysis, offer opinion, career coach |
| `ui/messages` | Conversations list and chat |
| `ui/network` | Requests, suggestions, contacts, member search, connection action on a profile |
| `ui/common` | Shared form components, avatar, status bar helper, local network and notification permissions |
| `push/` | FCM service, device registration, notification channels, screen to open from a notification |
| `ui/theme` | Colors, typography, shapes, header pattern |

## Android integration

| Client | HTTP base | STOMP endpoint |
|---|---|---|
| Development computer | `http://localhost:8080/api/v1/` | `ws://localhost:8080/ws` |
| Standard Android emulator | `http://10.0.2.2:8080/api/v1/` | `ws://10.0.2.2:8080/ws` |
| Physical device on the same network | `http://<host-LAN-IP>:8080/api/v1/` | `ws://<host-LAN-IP>:8080/ws` |

1. Use JSON and `Authorization: Bearer <JWT>` on protected HTTP calls. Keep the token in protected client storage. Sign in again on expiry. Use HTTPS/WSS outside local development.
2. Read `/profile/me` to obtain the role and profile ID. The authentication response contains the **user** ID. Connection requests and messages take user IDs, never profile or connection IDs.
3. Register the current FCM token after login and on token rotation. Unregister it while still authenticated at logout. Use the matching Firebase Android project configuration (`google-services.json`). The service account stays on the backend.
4. Open the [private subscription](#live-messages-and-push-notifications), deduplicate by message ID, and reload history after reconnecting. Refresh recommendations after edits because asynchronous embeddings can change a later response.
5. Treat timestamps as ISO-8601 instants, profile dates as strings, IDs as UUID strings except client-supplied profile entry IDs, and unavailable scores as nullable numbers.

## REST API

All application routes below are relative to `/api/v1`. **JWT** means any authenticated account. More specific access labels also require a JWT. Send `Content-Type: application/json` for request bodies. Examples use synthetic data. Each example is independent unless explicitly paired.

[Authentication](#authentication) · [Profiles](#professional-profiles) · [Connections](#search-and-connections) · [Opportunities and applications](#opportunities-and-applications) · [Messaging](#conversations-and-messaging) · [Devices and AI](#devices-and-ai) · [Preferences](#career-preferences) · [Recommendations](#recommendation-routes)

### Authentication

| Method | Route | Access | Input and result |
|---|---|---|---|
| POST | `/auth/register` | Public | Create account, 201 `AuthResponse`. Duplicate email yields 409. |
| POST | `/auth/login` | Public | Email and password, 200 `AuthResponse` or 401 |
| GET | `/auth/test` | Public | 200 plain-text smoke check |

Account routes require a JWT, so they live outside `/auth`:

| Method | Route | Access | Input and result |
|---|---|---|---|
| PUT | `/account/password` | JWT | `{"currentPassword","newPassword"}`, new one 8–72 characters. 204, or 400 if the current password is wrong. Tokens already issued stay valid until they expire. |
| POST | `/account/delete` | JWT | `{"password"}`. 204 after permanently deleting the user and all their data, including applications received on their listings. 400 if the password is wrong. |

`AuthController` accepts nonblank first and last names up to 100 characters, an email, `STUDENT` or `RECRUITER`, and a password of 8–72 characters. Registration signs the user in.

```json
{
  "firstName": "Mina",
  "lastName": "Idrissi",
  "email": "mina@example.test",
  "role": "STUDENT",
  "password": "<private-password>"
}
```

Login request and common response

```json
{"email":"mina@example.test","password":"<private-password>"}
```

```json
{
  "token": "<signed-jwt>",
  "userId": "10000000-0000-4000-8000-000000000001",
  "email": "mina@example.test",
  "firstName": "Mina",
  "lastName": "Idrissi"
}
```

### Professional profiles

`ProfileService` creates a missing profile on first access, locking the account and rechecking before insert. The four editable summary fields are replaced together. Send existing values you want to retain. Omitted fields can become null. The three collections have separate add, edit and remove operations. Editing account identity or replacing the collections through the summary PUT is unsupported.

| Method | Route | Access | Input and result |
|---|---|---|---|
| GET | `/profile/me` | JWT | 200 current `ProfileDto` |
| PUT | `/profile/me` | JWT | `headline`, `location`, `avatarUrl` up to 255 characters each and `bio` up to 5,000. Returns 200. |
| POST | `/profile/me/avatar` | JWT | Multipart part `photo`, JPEG or PNG up to 5 MB. Stored as a 512×512 JPEG. 200 updated profile, 400 if unreadable, 413 if too heavy. |
| DELETE | `/profile/me/avatar` | JWT | Remove the photo, 200 updated profile |
| GET | `/avatars/{userId}` | JWT | 200 `image/jpeg`, 404 without a photo. `avatarUrl` holds this path. |
| GET | `/profile/{userId}` | JWT | 200 another member's `ProfileDto`, read-only. 404 if the user is unknown. |
| POST | `/profile/skills` | JWT | Required `name` up to 100 characters, 200 updated profile |
| POST | `/profile/education` | JWT | Required `institution` and `degree`, optional `fieldOfStudy`, `startDate`, `endDate`. Returns 200. |
| POST | `/profile/experiences` | JWT | Required `company` and `position`, optional dates, `isCurrent` (defaults false), `description` up to 5,000. Returns 200. |
| PUT | `/profile/experiences/{id}`, `/profile/education/{id}` | JWT | Replace one entry, same body as POST. 404 if the id is unknown. |
| DELETE | `/profile/skills/{id}`, `/profile/experiences/{id}`, `/profile/education/{id}` | JWT | Remove one entry, 200 updated profile |

Education and experience names are limited to 255 characters. Dates allow up to 32 characters. Scoring accepts `YYYY-MM-DD` and `YYYY-MM` (the Android format: a start counts from the first day of the month, an end to the last). An omitted entry `id` gets a generated UUID string.

Example PUT, followed by the profile after posting `{"name":"Java"}` to the skills route

```json
{"headline":"Backend student","bio":"Building APIs","location":"Rabat","avatarUrl":null}
```

```json
{
  "id":"20000000-0000-4000-8000-000000000001",
  "userId":"10000000-0000-4000-8000-000000000001",
  "firstName":"Mina","lastName":"Idrissi","email":"mina@example.test","role":"STUDENT",
  "headline":"Backend student","bio":"Building APIs","location":"Rabat","avatarUrl":null,
  "skills":[{"id":"30000000-0000-4000-8000-000000000001","name":"Java"}],
  "experiences":[],"education":[]
}
```

### Search and connections

`ConnectionServiceImpl` joins user results with optional profiles and relationship status. Search excludes the caller and checks first name, last name, email or headline case-insensitively. `UserSearchDto` includes email and role. The people recommendation DTO deliberately exposes fewer fields.

| Method | Route | Access | Input and result |
|---|---|---|---|
| GET | `/users/search` | JWT | Required query parameter `query`, e.g. `?query=Java`. Returns 200 list with nullable `connectionStatus`. |
| GET | `/connections` | JWT | 200 incoming and outgoing pending or accepted relationships |
| POST | `/connections/request` | JWT | `{"receiverId":"<user-uuid>"}`, 201 `PENDING` |
| POST | `/connections/{id}/accept` | Receiver | Connection ID, no body, 200 `ACCEPTED` |
| DELETE | `/connections/{id}` | Either participant | Remove, decline or withdraw by connection ID, 204 |

Self-requests fail with 400. An existing edge in either direction gives 409. `ConnectionDto` includes `id`, `senderId`, `senderName`, `receiverId`, `receiverName`, `status` and `createdAt`. Use the IDs to distinguish incoming from outgoing requests.

### Opportunities and applications

`OpportunityServiceImpl` assigns the signed-in recruiter as owner. The public list includes all listings, newest first. Eligibility filtering belongs to recommendation discovery. Applications require an open opportunity, a different user from its owner, and no prior application by that user.

| Method | Route | Access | Input and result |
|---|---|---|---|
| GET | `/opportunities` | Public | 200 array of `OpportunityDto` |
| POST | `/opportunities` | RECRUITER | `CreateOpportunityRequest`, 201 created listing |
| GET | `/opportunities/{id}` | JWT | 200 `OpportunityDto`, 404 if unknown |
| GET | `/opportunities/mine` | JWT | 200 caller's listings with `applicationCount` and `pendingCount` |
| PUT | `/opportunities/{id}` | Listing owner | Full replacement, same body as POST. Omitted optional criteria become null. |
| DELETE | `/opportunities/{id}` | Listing owner | Delete the listing and its applications, 204 |
| POST | `/opportunities/{id}/apply` | JWT, non-owner | Opportunity ID, no body, 201 pending application |
| GET | `/opportunities/my-applications` | JWT | 200 caller's applications, latest first |
| GET | `/opportunities/{id}/applications` | Listing owner | Opportunity ID, 200 applicants, latest first |
| PATCH | `/opportunities/applications/{id}/status` | Listing owner | **Application ID**, `{"status":"ACCEPTED"}` or `{"status":"REJECTED"}`, 200 updated application |

Create a listing with the five required fields `title`, `organization`, `description`, `location` and `employmentType`. Use `STAGE`, `CDI` or `FREELANCE` for interoperability with preferences. Creation accepts a nonblank string for employment type. Optional `workArrangement` accepts `ON_SITE`, `REMOTE` or `HYBRID`. Experience must be nonnegative and expiration in the future. Description and preferred skills allow 1,000 characters each, other listing strings 255.

```json
{
  "title":"Java Developer","organization":"Example Lab","description":"Build internal APIs",
  "location":"Rabat","employmentType":"CDI","workArrangement":"HYBRID",
  "requiredSkills":"Java, Spring Boot","preferredSkills":"Docker",
  "minExperienceMonths":6,"requiredEducationLevel":"BACHELOR",
  "requiredFieldOfStudy":"Computer Science","expiresAt":"2099-01-01T00:00:00Z"
}
```

The created DTO returns these fields plus `id`, `recruiterId`, `recruiterName`, `createdAt` and `closedAt`. Example response excerpt

```json
{"id":"40000000-0000-4000-8000-000000000001","title":"Java Developer","createdAt":"2026-12-01T09:00:00Z","closedAt":null}
```

A different account posts to `/opportunities/40000000-0000-4000-8000-000000000001/apply` and receives

```json
{
  "id":"50000000-0000-4000-8000-000000000001",
  "opportunityId":"40000000-0000-4000-8000-000000000001",
  "opportunityTitle":"Java Developer","organization":"Example Lab",
  "applicantId":"10000000-0000-4000-8000-000000000001",
  "applicantName":"Mina Idrissi","applicantEmail":"mina@example.test",
  "status":"PENDING","appliedAt":"2026-12-02T10:00:00Z"
}
```

Self-application gives 400. Closed, expired and duplicate applications give 409. Repeating the same terminal decision returns the current DTO. Changing a terminal decision gives 409. Only the initial transition from `PENDING` triggers the status event.

### Conversations and messaging

`MessageService` sorts the two user UUIDs before looking up a conversation so both directions resolve to the same pair. Messaging checks recipient existence and prevents self-messaging. There is no accepted-connection prerequisite.

| Method | Route | Access | Input and result |
|---|---|---|---|
| GET | `/conversations` | JWT | 200 caller's conversations with peer `userId`, name, email, last message, time and unread count |
| POST | `/conversations` | JWT | `{"recipientId":"<user-uuid>"}`, 201 for a new or reused pair |
| GET | `/conversations/{id}/messages` | Participant | Conversation ID, 200 oldest first. Marks unread messages received by the caller as read. |
| POST | `/messages` | JWT | `{"recipientId":"<user-uuid>","content":"Hello"}`, 1–5,000 nonblank characters, 201 `MessageDto`. Creates the conversation if needed. |

`MessageDto` contains `id`, `conversationId`, `senderId`, `recipientId`, `content`, `createdAt` and `read`. REST and socket deliveries can contain the same message.

### Devices and AI

| Method | Route | Access | Input and result |
|---|---|---|---|
| POST | `/devices/register` | JWT | `{"token":"<fcm-token>"}`, register or reassign to current user, 204 |
| POST | `/devices/unregister` | JWT | Same body, remove only for current user, 204 |
| POST | `/ai/analyze-profile` | JWT | No body, 200 profile score, strengths, improvements, suggested headline and missing skills |
| GET | `/ai/match/{id}` | JWT | Opportunity ID, 200 `matchPercentage`, `summary`, `matchingSkills`, `missingSkills`, `recommendation` |
| POST | `/ai/chat` | JWT | `{"message":"How should I prepare for an interview?"}`, up to 5,000 nonblank characters. Optional `history`: up to 10 previous `{"question","reply"}` pairs, oldest first. Returns 200 `{"reply":"..."}`. |

FCM tokens must be nonblank and at most 2,048 characters. The two structured AI routes require an existing profile. The AI match route can invoke Gemini and has a different response and cost from a recommendation match.

### Career preferences

| Method | Route | Access | Input and result |
|---|---|---|---|
| GET | `/preferences/me` | JWT | 200 caller's five lists, initially empty |
| PUT | `/preferences/me` | JWT | Full replacement, 200 normalized `CareerPreferenceDto` |

`CareerPreferenceService` locks the owning user to serialize replacements, including concurrent first writes. All five arrays must be present. Use `[]` to clear a category. Strings are trimmed and duplicates removed. Free-text entries must be nonblank and at most 100 characters. Maximum list sizes in the order below are 20, 10, 3, 20 and 30. Employment types are restricted to `STAGE`, `CDI` and `FREELANCE`. Arrangements use the listing enum.

Example request and normalized response for already clean input

```json
{
  "preferredLocations":["Rabat","Casa"],
  "preferredEmploymentTypes":["CDI","STAGE"],
  "preferredWorkArrangements":["HYBRID","REMOTE"],
  "targetRoles":["Java Developer"],
  "areasOfInterest":["Backend","Cloud"]
}
```

### Recommendation routes

| Method | Route | Access | Input and result |
|---|---|---|---|
| GET | `/recommendations/opportunities` | JWT | `page` defaults to 0, `size` to 10. Returns 200 ranked page. |
| GET | `/recommendations/opportunities/{id}/match` | JWT | Opportunity ID, 200 one scored item even after application or closure |
| GET | `/recommendations/opportunities/{id}/similar` | JWT | Source ID and optional `limit`, 200 ranked listings |
| GET | `/recommendations/connections` | JWT | Optional `limit`, 200 ranked public profile summaries |

Both `limit` parameters default to 10 and clamp numeric values to 1–20. Invalid UUIDs and nonnumeric parameters give 400. Unknown source or match IDs give 404. The following responses are **excerpts**. They omit some nested DTO fields for readability.

Feed with `?page=0&size=1`

```json
{
  "items":[{
    "opportunity":{"id":"40000000-0000-4000-8000-000000000002","title":"Backend Internship"},
    "match":{"score":84.61538461538461,"coveragePercentage":65.0,"mode":"HYBRID"},
    "reasons":["Compétences correspondantes : java"]
  }],
  "page":0,"size":1,"totalElements":3,"totalPages":3,"hasNext":true
}
```

Match detail returns the same item shape without the page wrapper. The example assumes only Java is required, no other rule criteria are available, and the stored cosine is 0.6.

```json
{
  "opportunity":{"id":"40000000-0000-4000-8000-000000000002","title":"Backend Internship"},
  "match":{
    "score":84.61538461538461,"coveragePercentage":65.0,"mode":"HYBRID",
    "skills":{"score":100.0,"matchingSkills":["java"],"missingSkills":[],"matchingPreferredSkills":[],"missingPreferredSkills":[]},
    "experience":{"score":null,"requiredExperienceMonths":null,"totalExperienceMonths":0.0,"totalExperienceDays":0,"ignoredExperiences":0},
    "education":{"score":null},"preferences":{"score":null},
    "semantic":{"score":60.0,"cosineSimilarity":0.6}
  },
  "reasons":["Compétences correspondantes : java"]
}
```

Similar listings use a separate score

```json
[{
  "opportunity":{"id":"40000000-0000-4000-8000-000000000003","title":"Java API Engineer"},
  "similarityScore":56.0,"skillScore":50.0,"semanticScore":60.0,"mode":"HYBRID"
}]
```

Connection suggestions expose the user ID needed for `/connections/request`

```json
[{
  "userId":"10000000-0000-4000-8000-000000000002",
  "firstName":"Ali","lastName":"Alaoui","headline":"Software engineer",
  "avatarUrl":null,"location":"Rabat","score":60.0,"sharedSkills":["java"],
  "reasons":["Compétences en commun : java","Dans la même ville"]
}]
```

## Live messages and push notifications

`WebSocketConfig` exposes native STOMP over `/ws`. Authenticate in the STOMP `CONNECT` or `STOMP` frame. A successful HTTP upgrade alone does not authenticate the messaging session.

```text
CONNECT
accept-version:1.2
host:localhost
Authorization:Bearer <JWT>

^@
```

After `CONNECTED`, send

```text
SUBSCRIBE
id:messages
destination:/user/queue/messages

^@
```

Here `^@` represents a NUL byte. A STOMP library normally adds it. `WebSocketAuthInterceptor` only allows authenticated subscriptions to that exact destination. It rejects STOMP `SEND`. Use REST for writes. The broker prefix is `/queue`, the user prefix is `/user` and the application prefix is `/app`. The server sends to `/queue/messages` for each principal. The client never subscribes directly to another user's queue.

Maintain one authenticated connection per app session. Reconnect with valid credentials after token changes. Authentication occurs at connect time and the interceptor does not revalidate token expiration on every frame.

`DeviceTokenService` supports multiple devices per account, with a unique owner per token. `NotificationService` sends a notification and data payload, removes tokens reported as `UNREGISTERED` and logs other Firebase messaging errors. Use the IDs below to refresh state through REST. Push delivery is best effort.

Titles and texts are in French and name the person or the offer. The content of a private message is never included.

| Event | Recipient | FCM `type` | Data keys |
|---|---|---|---|
| `MessageSentEvent` | Recipient | `NEW_MESSAGE` | `conversationId`, `senderId`, `senderName` |
| `ConnectionRequestEvent` | Receiver | `CONNECTION_REQUEST` | `connectionId` |
| `ConnectionAcceptedEvent` | Original sender | `CONNECTION_ACCEPTED` | `connectionId` |
| `ApplicationSubmittedEvent` | Owner | `NEW_APPLICATION` | `applicationId`, `opportunityId` |
| `ApplicationStatusChangedEvent` | Applicant | `APPLICATION_ACCEPTED` or `APPLICATION_REJECTED` | `applicationId`, `opportunityId` |

## Recommendation engine

ProConnect uses **content-based hybrid scoring**. It compares a user's profile and explicit preferences with the content of each opportunity. Applications filter the discovery set. They do not train a behavioral model. There is no collaborative filtering, click-based learning or recruiter-facing ranking of applicants.

[Pipeline](#pipeline) · [Rule scores](#rule-scores) · [Semantic evidence](#semantic-evidence) · [Worked example and ranking](#hybrid-calculation-and-ordering) · [Embedding lifecycle](#embedding-lifecycle) · [Similar listings and people](#similar-listings-and-people)

### Pipeline

```mermaid
flowchart TD
    A[Profile, preference or listing write] --> B[Commit]
    B --> C[EmbeddingRefreshListener]
    P[Dev demo backfill] --> C
    C -->|Enabled| D[Build normalized text and fingerprint]
    D -->|Changed and nonempty| E[Gemini embedding request]
    E --> F[Lock parent and recheck fingerprint]
    F -->|Still current| G[(Stored vectors and metadata)]
    H[Personalized feed request] --> I[Eligible opportunities]
    J[Current profile and preferences] --> K[Rule scorers]
    I --> K
    J --> L[Check current hashes and compatibility]
    I --> L
    G --> L
    L -->|Compatible| M[pgvector cosine score]
    L -->|Disabled, missing or stale| N[Omit semantic weight]
    M --> O[Weighted score and coverage]
    N --> O
    K --> O
    O --> Q[Explanations and deterministic ordering]
    Q --> R[Requested page]
```

`OpportunityRecommendationService` loads the current profile if present and the caller's preferences. `OpportunityRepository.findEligibleOpportunities` requires `closedAt == null` and either no expiry or `expiresAt > now`. It excludes the caller's listings and any opportunity they have applied to, even after rejection. Match detail loads a specific existing listing directly. A good match does not authorize an application.

### Rule scores

All component scores use a 0–100 scale. `null` means unavailable. A genuine **0** participates in the weighted average.

| Criterion | Weight | Implementation |
|---|---:|---|
| Skills | 40 | `SkillMatchingScorer` |
| Experience | 15 | `ExperienceScorer` |
| Education | 10 | `EducationScorer` |
| Preferences | 10 | `PreferenceScorer` |
| Semantic similarity | 25 | `SemanticSimilarityScorer` when usable |

**Skills.** `SkillNormalizer` applies Unicode NFKC normalization, lowercase, whitespace cleanup and aliases such as `SpringBoot` → `spring boot`, `JS` → `javascript` and `K8s` → `kubernetes`. Listing skills split on commas, semicolons or line breaks. Distinct normalized names match exactly. Java and JavaScript are different skills. Remove required skills from the preferred set before scoring.

- With required skills, compute `min(100, 100 × requiredMatched / requiredCount + 5 × preferredMatched / preferredCount)`. The bonus is zero when no preferred skills remain.
- With only preferred skills, use `100 × preferredMatched / preferredCount`. With neither set, omit skills.
- A missing profile has no matching skills. A missing required skill lowers the score without removing the listing.

**Experience.** Parse ISO local dates or `YYYY-MM` months. Use today for ongoing work and cap future ends at today. Ignore malformed or reversed intervals and completed entries missing an end. Merge overlaps and adjacent intervals, counting both endpoints once. Months equal distinct days divided by 30. A positive requirement gives `min(100, 100 × months / requiredMonths)`. An explicit zero gives 100. An omitted requirement gives null. The response reports total days, months and ignored entries.

**Education.** `EducationNormalizer` resolves French and English aliases. Each qualification is evaluated independently and the best combined score wins. Future starts are ignored. An explicit requirement without usable education scores zero.

| Rank | Level |
|---:|---|
| 1 | `HIGH_SCHOOL` |
| 2 | `ASSOCIATE` |
| 3 | `BACHELOR` |
| 4 | `MASTER` or `ENGINEERING_DEGREE` |
| 5 | `DOCTORATE` |

Level score is `min(100, 100 × candidateRank / requiredRank)`, or zero for an unrecognized degree. In-progress degrees receive a 0.75 multiplier except for `STAGE`. Unknown completion status gets 0.50. The field scores 100 for an exact normalized match, 70 for a shared related-field group, otherwise zero. For example, software engineering and computer science share a group. Combine level and field at 60/40 when both are requested. A single requirement takes the full education weight. With neither, education is unavailable.

**Preferences.** Use the weighted average of available subcriteria. Location (25), employment type (25) and arrangement (20) score 100 or zero. Location aliases include Casa and Casablanca. Remote work drops location. Target roles (20) compare against the title. Interests (10) compare against title, description and both skill strings. For each text category, normalize accents and case, remove stop words, and take the best `100 × matching unique tokens / unique tokens in that preference`. Empty lists or unusable token sets contribute no weight.

### Semantic evidence

An embedding represents text as a numeric vector. Texts pointing in similar directions can match even when they use different vocabulary. `EmbeddingTextBuilder` builds version `v1` inputs from selected fields.

| Input | Included content |
|---|---|
| Profile | Normalized skill names, experience positions, education degrees and fields, target roles and areas of interest |
| Opportunity | Title, normalized required and preferred skills, description, required education level and field |

Names, contact details, profile bio, headline, employer names and location are not separate embedding fields. Free text can still include personal information. Review content before enabling external processing. A location-only preference edit can change rule scores without changing the embedding.

Text is normalized, lowercased and stripped of surplus whitespace. Collections are deduplicated, sorted and limited to 20 entries. Fields and list items are capped at 150 code points, descriptions at 1,000 and overall input at 3,000. `EmbeddingFingerprint` hashes the UTF-8 sequence `textVersion\nmodel\ndimensions\ntaskType\ntext` with SHA-256, yielding 64 lowercase hexadecimal characters.

`GeminiEmbeddingClient` requests `gemini-embedding-001` with `SEMANTIC_SIMILARITY` and 768 output dimensions. Empty, incorrectly sized, non-finite and zero-norm vectors are rejected. `BaseEmbedding` maps `vector(768)`. Mismatched configured dimensions fail the startup check.

The native query in `OpportunityEmbeddingRepository` computes `1 - (pe.embedding <=> oe.embedding)`. It checks profile fingerprint, model, dimension, task and text version. The scorer checks returned opportunity hashes against current text. Only compatible rows qualify. A finite cosine is bounded to [−1, 1] and converted to `100 × max(0, cosine)`. Negative similarity gives a real zero. Missing, stale or unusable evidence contributes no semantic score.

### Hybrid calculation and ordering

`WeightedRecommendationScorer` clamps finite scores to [0, 100] and skips unavailable or zero-weight criteria. `RecommendationProperties` binds `recommendation.weights.*`. Each weight is 0–100, and at least one rule weight must be positive.

```text
evaluatedWeight = sum of weights for available criteria
score = sum(componentScore × weight) / evaluatedWeight
coveragePercentage = 100 × evaluatedWeight / configuredWeightForMode
```

- `RULE_BASED` uses the four rule weights (75 by default). It applies when embeddings are disabled or unavailable, or semantic weight is zero.
- `HYBRID` adds the configured semantic weight (100 total by default) when a finite semantic score is available, including zero.
- With no evaluated weight the final score is null and coverage is zero. Coverage measures available criteria, not model confidence.

**Worked example.** A profile matches the only required skill. There is no experience, education or preference criterion. Vectors beginning with `(1, 0)` and `(3, 4)`, padded with zeros, have cosine `3 / 5 = 0.6`.

| Mode | Calculation | Score | Coverage |
|---|---|---:|---:|
| HYBRID | `(100 × 40 + 60 × 25) / 65` | 84.62 | 65% |
| RULE_BASED after removing a stale vector | `100 × 40 / 40` | 100 | 53.33% |

Rounded for display. A high score with limited coverage means only a few criteria were assessed. `RecommendationExplanationService` derives French reasons from matched and missing skills, experience, education, preferences and strong semantic matches (at least 80). Display these strings as explanations and use structured component scores for logic.

The feed sorts by score descending with nulls last, coverage descending, creation time descending with nulls last, then UUID ascending. Pagination follows sorting. Negative pages or sizes outside 1–50 return 400. Pages beyond the end are empty. Reads build hashes and compare stored vectors locally or in PostgreSQL. **No Gemini generation request occurs during recommendation retrieval.** A database outage or missing extension is an infrastructure fault, outside the missing-vector fallback.

### Embedding lifecycle

1. `ProfileService` publishes on profile creation and updates, including skill, experience and education additions, edits and removals. `CareerPreferenceService` publishes for the associated profile when present. `OpportunityServiceImpl` publishes on creation and on edit. Any new write path must publish `EmbeddingRefreshEvent` in its transaction.
2. `EmbeddingRefreshListener` runs after successful commit. When enabled it submits to `embeddingExecutor`, one worker with a queue of 100. A rollback schedules nothing. Rejected jobs and refresh errors are logged.
3. `EmbeddingPersistenceService.prepare` opens a separate read transaction for the snapshot. `EmbeddingService` skips missing entities and unchanged compatible content. Blank content removes obsolete vectors. Changed input goes to Gemini outside the persistence transaction.
4. A new write transaction locks the parent row, also locking the owner for profile preference consistency. It rebuilds the input and checks the fingerprint before inserting or replacing. A competing completed write can return `UNCHANGED`. A stale snapshot returns `STALE` and the listener retries the refresh once. Rows also have an optimistic version field.
5. For seeded records, set **both** embedding flags to `true` and restart in dev. `EmbeddingBackfill` runs on application readiness under `dev & !prod`. It selects up to 25 profile IDs and 25 opportunity IDs ordered by ID, using the owner's `@proconnect.example` email suffix. This can consume provider quota. After the initial run set backfill to `false` and restart with generation still enabled. There is no all-user backfill endpoint.

### Similar listings and people

`SimilarityUtils` computes Jaccard as `100 × |intersection| / |union|`. If either skill set is empty, skill evidence is unavailable. When one component is missing the other takes full weight. Both services discard null or nonpositive totals, round to two decimals, sort descending then by ascending UUID and apply the requested limit.

| Service | Calculation and filtering |
|---|---|
| `SimilarOpportunityService` | Load the source or return 404. Remove it from the caller's eligible candidates. Combine required and preferred skills into each normalized set. Use 40% Jaccard and 60% Java cosine score for two compatible stored vectors. A stale or missing vector leaves skills alone. A Jaccard of 50 and semantic score of 60 give 56. |
| `ConnectionRecommendationService` | Compare profile skill sets (80%) and location (20%). Nonblank locations score 100 for trimmed case-insensitive equality or zero otherwise. Missing locations are unavailable. Exclude self, admins and pending or accepted edges in either direction. Missing source profile returns an empty list. |

People results include sorted shared skill names and reasons. They omit email, role, password hash and private career preferences. An account with no skills can still match by location. Similar listings use `HYBRID` when semantic evidence exists, even if skill evidence is unavailable.

## Database

The schema is defined by JPA mappings. Each ordinary table has a generated UUID `id`. Embedding tables reuse the parent's UUID as both primary and foreign key with `@MapsId` and cascading deletion. Each relationship below corresponds to a foreign key.

```mermaid
erDiagram
    users ||--o| profiles : user_id
    users ||--o| career_preferences : user_id
    users ||--o{ device_tokens : user_id
    users ||--o{ opportunities : recruiter_id
    users ||--o{ applications : user_id
    opportunities ||--o{ applications : opportunity_id
    users ||--o{ connections : sender_id
    users ||--o{ connections : receiver_id
    users ||--o{ conversations : participant_one_id
    users ||--o{ conversations : participant_two_id
    conversations ||--o{ messages : conversation_id
    users ||--o{ messages : sender_id
    users ||--o{ messages : recipient_id
    profiles ||--o| profile_embeddings : profile_id
    opportunities ||--o| opportunity_embeddings : opportunity_id
```

| Tables | Constraints and storage |
|---|---|
| `users`, `profiles` | Unique email, unique profile `user_id`. Skills, education and experiences are JSONB arrays. |
| `career_preferences` | Unique `user_id`. All five preference arrays are JSONB. The preference UUID differs from the account UUID. |
| `opportunities`, `applications` | Non-null recruiter. `uk_opportunity_applicant` enforces uniqueness on `(opportunity_id, user_id)`. |
| `connections`, `conversations` | Unique ordered sender/receiver and participant-one/participant-two pairs. Services check reverse requests and canonicalize conversation order. |
| `messages`, `device_tokens` | Nullable `read_at` tracks unread messages. Unique device token and explicit `idx_device_token_user` on `user_id`. |
| `profile_embeddings`, `opportunity_embeddings` | `embedding`, `content_hash`, `model`, `dimensions`, `task_type`, `text_version`, `updated_at` and optimistic lock column `versions`. |

Primary keys and unique constraints provide indexes. No HNSW or IVFFlat approximate-nearest-neighbor index is declared. Current comparisons use eligible candidate IDs.

### Existing databases

The initialization SQL runs only when PostgreSQL initializes an empty data directory. Preserve the current database before changing images or volume mappings.

1. Inspect `docker compose ps` and `docker volume ls`. Compose now uses the logical volume `postgres_vector_data`. An older installation may use a different volume. An empty replacement database does not mean the old data was migrated.
2. Back up the original database and verify the backup before changing a server or volume. Connect to the intended application database using its existing credentials. Check `SELECT current_database(), current_user;` and `SELECT name, installed_version FROM pg_available_extensions WHERE name = 'vector';`.
3. If available, have an authorized database role run the following in that database, then start Spring.

```sql
CREATE EXTENSION IF NOT EXISTS vector;
SELECT extversion FROM pg_extension WHERE extname = 'vector';
```

4. If unavailable, the server needs pgvector binaries for its PostgreSQL major version. Install compatible support or restore a verified logical backup into a separate pgvector-enabled database, enabling the extension before restoring vector-dependent objects. Verify ownership, row counts and constraints before switching. Retain the original volume.
5. Older listings may lack `recruiter_id`. Plan an explicit migration with correct owners before enforcing non-null constraints. Hibernate `update` cannot determine ownership for you. Avoid deleting volumes to resolve schema errors.

## Events and caching

Services publish Spring application events during the transaction. `@TransactionalEventListener(AFTER_COMMIT)` keeps a rollback from generating live messages, notifications or embedding refreshes. The broker listener runs after commit, and provider work uses separate executors.

```mermaid
flowchart LR
    S[Transactional service] --> E[Application event]
    E --> T{Transaction outcome}
    T -->|Rollback| X[No listener work]
    T -->|Commit| L[After-commit listeners]
    L -->|MessageSentEvent| W[MessageWebSocketListener]
    W --> B[Sender and recipient sessions]
    L -->|Message, connection or application| N[notificationExecutor]
    N --> F[NotificationService and FCM]
    L -->|EmbeddingRefreshEvent| Q[embeddingExecutor]
    Q --> H[EmbeddingService]
```

`AsyncConfig` configures `notificationExecutor` with 2 core threads, up to 5 workers and a queue of 100. `EmbeddingAsyncConfig` gives vector refresh its own queue so slow embedding calls do not occupy notification workers. These events are local to one process. There is no durable event log or guaranteed replay.

`CacheConfig` wraps Caffeine in a transaction-aware cache manager. Each instance has its own bounded caches with expiration after write.

| Cache | Key | TTL | Max entries | Invalidation or use |
|---|---|---:|---:|---|
| `profiles` | Email | 10 min | 1,000 | Profile summary and collection writes evict that email |
| `opportunities` | `all` | 2 min | 100 | Creation, edit and deletion evict the list |
| `opportunity-details` | UUID | 5 min | 1,000 | Edit and deletion evict that listing |
| `ai-profile-reviews` | SHA-256 of version, email and prompt | 24 h | 500 | Changed input gives a different key |
| `ai-job-matches` | Same, including opportunity ID | 24 h | 2,000 | Changed job or profile prompt gives a different key |

`AiAnalysisCacheService` synchronizes loading for identical keys. Calls that throw can be retried later. Recommendation pages, chat replies, tokens, messages, application status and connection state are outside these caches. Stored embeddings persist in PostgreSQL.

## Gemini and resilience

`AiService` builds prompts. `AiClient` abstracts the provider and `GeminiClient` uses Spring `RestClient`, the `x-goog-api-key` header and Jackson for text and structured responses. Profile analysis includes summary fields and profile collections. Job matching includes job and candidate content. Chat sends the question with the optional history supplied by the client; nothing is stored. Structured calls send a `responseSchema` derived from the response record, so field names are reliable.

`AiRateLimiter` counts calls locally by user and action using a separate Caffeine cache of up to 10,000 counters expiring one minute after creation. Limits are 5 profile analyses, 10 job matches and 10 chats per user per window. Cache hits count. Local excess requests return 429.

| Resilience4j instance | Total attempts and delay | Concurrent calls | HTTP connect / read |
|---|---|---:|---|
| `gemini` | 2 attempts, 1 second between | 5 | 5 s / 30 s |
| `geminiEmbedding` | 2 attempts, 2 seconds between | 1 | 5 s / 30 s |

Both bulkheads reject immediately when full. Each circuit breaker has a 10-call window, minimum 5 calls, 50% failure threshold, 30 seconds open and 2 trial calls in half-open state. Only `gemini` explicitly enables automatic transition to half-open.

Network access failures and HTTP 500, 502, 503 and 504 become `AiTemporaryException`, the configured retry and breaker failure class. Other provider rejections, including provider 429, and malformed payloads are not retried by this policy. Synchronous AI routes return 502 for provider errors and 503 for temporary failures, an open circuit or a full bulkhead. An asynchronous embedding failure is logged. A later read can still use rules when no current vector is available.

## Testing

`.\mvnw.cmd test` needs neither Docker, `.env`, Firebase nor Gemini: API tests start a real HTTP server on in-memory H2 (its `Unknown data type: "VECTOR"` warnings are expected, embeddings are not covered there). The 34 tests that need a real pgvector database are skipped unless you follow [Reproduce the full suite](#reproduce-the-full-suite).

| Suite | Coverage |
|---|---|
| `ApiContractTests` and the `*ApiTests` classes, `WebSocketMessagingTests`, `CacheEvictionTests` | HTTP status codes, access rules, offers and applications, connections, messaging, AI errors, live STOMP and cache eviction on H2 |
| `BackendMvcTests`, `CoreServiceTests`, `ExternalBoundaryTests` | Request validation, auth and role checks, ownership, JWT expiry, STOMP authorization, AI caching, FCM and provider payload handling |
| Scoring tests and `RecommendationAuditTest` | Normalization, overlapping dates, education, preferences, missing criteria, bounds, weighting, cosine normalization and explanations |
| `EmbeddingTextBuilderTest`, `EmbeddingContractTest`, `GeminiEmbeddingClientTest` | Stable text and fingerprints, vector validation, disabled processing, mock HTTP, simulated timeouts, retry, bulkhead and breaker |
| `ProconnectBackendApplicationTests` (23) | Real dev startup, Tomcat, PostgreSQL/JSONB, seed, JWT, HTTP flows, security, concurrency, cache eviction, live loopback STOMP and mocked Firebase |
| `HybridDatabaseTests` (11) | Real pgvector persistence and cosine SQL, asynchronous commit/rollback, duplicate and stale refreshes, metadata compatibility, fallback and demo backfill with deterministic vectors |

**Maven can succeed with the database tests skipped.** Both database classes use `@EnabledIfEnvironmentVariable` with the exact URL below. A value in the Spring `.env` file alone does not satisfy JUnit. Gemini and Firebase were replaced by test doubles or mock transports. No live quotas, production API quality or device delivery were tested.

### Reproduce the full suite

Use a new terminal in the repository root. Ensure port **55432** and container name `pc-final-qa` are free. These tests create and modify rows. Never point them at a development or shared database. The commands read the disposable fixture password from the test source without printing it and use Docker's `-e POSTGRES_PASSWORD` pass-through. Use a dedicated shell so this process-local value cannot affect later Compose commands.

**PowerShell**

```powershell
$fixture = 'src/test/java/com/mohamedbenzraidi/proconnect/ProconnectBackendApplicationTests.java'
$env:POSTGRES_PASSWORD = [regex]::Match((Get-Content -Raw $fixture), 'spring\.datasource\.password=([^"]+)').Groups[1].Value
if (-not $env:POSTGRES_PASSWORD) { throw 'Missing QA fixture' }
docker run --rm -d --name pc-final-qa -p 127.0.0.1:55432:5432 -e POSTGRES_USER=proconnect_qa -e POSTGRES_DB=proconnect_qa -e POSTGRES_PASSWORD pgvector/pgvector:pg16-bookworm
if ($LASTEXITCODE -ne 0) { throw 'QA container failed to start' }
```

**Linux/macOS**

```sh
fixture=src/test/java/com/mohamedbenzraidi/proconnect/ProconnectBackendApplicationTests.java
export POSTGRES_PASSWORD="$(sed -n 's/.*spring\.datasource\.password=\([^"]*\)".*/\1/p' "$fixture")"
test -n "$POSTGRES_PASSWORD" || exit 1
docker run --rm -d --name pc-final-qa -p 127.0.0.1:55432:5432 -e POSTGRES_USER=proconnect_qa -e POSTGRES_DB=proconnect_qa -e POSTGRES_PASSWORD pgvector/pgvector:pg16-bookworm || exit 1
```

**Both shells** — Wait for the first command to report accepting connections over TCP. Run the second command only against the container just created. Confirm that the extension exists before starting Hibernate.

```sh
docker exec pc-final-qa pg_isready -h 127.0.0.1 -U proconnect_qa -d proconnect_qa
docker exec pc-final-qa psql -v ON_ERROR_STOP=1 -U proconnect_qa -d proconnect_qa -c "CREATE EXTENSION IF NOT EXISTS vector;" -c "SELECT extversion FROM pg_extension WHERE extname='vector';"
```

**PowerShell**

```powershell
$env:PROCONNECT_QA_DB_URL = 'jdbc:postgresql://127.0.0.1:55432/proconnect_qa'
.\mvnw.cmd clean verify
```

**Linux/macOS**

```sh
export PROCONNECT_QA_DB_URL=jdbc:postgresql://127.0.0.1:55432/proconnect_qa
sh ./mvnw clean verify
```

Check `target/surefire-reports/` for both database classes and zero skips. The test contexts disable Compose, supply their own datasource and provider settings, and explicitly select embedding behavior. Stop only your disposable container with `docker stop pc-final-qa`. Its `--rm` lifecycle removes it on stop. Close the dedicated terminal.

## Troubleshooting

| Symptom | What to check |
|---|---|
| PostgreSQL refuses connections or login | Check `docker compose ps`, `docker compose logs postgres` and port 5432. Verify the existing database name, role and password. Changing Compose variables does not reset an initialized cluster's credentials. |
| Hibernate reports missing type `vector` | Verify the extension in the actual JDBC database before startup. Follow [Existing databases](#existing-databases). |
| Firebase startup error | Verify the active profile, working directory, readable service account JSON and project. Dev reads `.secrets/firebase-service-account.json`. Prod resolves `GOOGLE_APPLICATION_CREDENTIALS`. |
| Invalid Gemini key or unavailable model | Confirm `GEMINI_API_KEY`, project access and `GEMINI_MODEL`. Embeddings require access to `gemini-embedding-001`. Restart after updating configuration. Avoid logging headers or raw prompts. |
| AI 429, 502 or 503 | Distinguish local per-action limits from upstream quota or invalid responses. Wait for the limit window or breaker recovery. Avoid repeated requests and disable unnecessary demo backfill. |
| Missing vectors or unexpected `RULE_BASED` | Check the enable flag, nonempty profile content, available quota and refresh logs. Compare model, dimension, task, version and hashes on both rows. Allow the queue to finish. Existing non-demo records need a relevant save or explicit maintenance refresh. |
| JWT 401 or STOMP rejection | Check the exact `Bearer ` prefix, expiration, consistent signing secret and account existence. Put the token in STOMP CONNECT, then subscribe only to `/user/queue/messages`. |
| Maven cannot resolve dependencies | Check wrapper Java version, Maven Central access, proxy and mirror settings, and IDE offline mode. Retry with `.\mvnw.cmd -U clean compile` or `sh ./mvnw -U clean compile`. |
| Android cannot reach the backend | Verify the host smoke check first. Use the emulator alias or host LAN address, port 8080, device network and firewall. Check Android's debug cleartext policy and distinguish `/ws` from `/api/v1`. |
| A test run reports skipped classes | Set the exact QA URL in the Maven process environment. For IDE runs add it to the test run configuration. Check port 55432 and vector support. |

## Limitations and next steps

- Discovery loads eligible candidates and ranks in memory before pagination. Similar listings load candidate vectors into Java. People suggestions scan candidate profiles. Production-scale latency, memory use and load behavior remain unmeasured.
- A listing can expire or be deleted, but there is no route to close or reopen it.
- Local caches, rate counters, the simple STOMP broker and asynchronous queues are instance-specific. Queue saturation or process loss can leave work unfinished. Durable retries and multi-instance delivery would require further design.
- Provider access, cost, latency, response quality and Android device delivery require separate live validation.
- Production schema migration scripts, collaborative filtering, behavioral learning and recruiter candidate recommendations remain outside the current implementation.
