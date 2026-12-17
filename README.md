# ProConnect

ProConnect is a professional networking mobile application connecting students and recruiters through professional profiles, connections, job opportunities, private messaging and AI-assisted career guidance. This repository contains the REST API and real-time backend (repository root) and the Android application (`android/`).

**Project status, next steps and technical decisions are tracked in a single file: [docs/PROGRESS.md](docs/PROGRESS.md).** Update it at the end of each step.

## Technology stack

- Java 21, Spring Boot 4.1.1, Maven
- Spring MVC, Spring Security, JWT (JJWT), BCrypt
- PostgreSQL 16, Spring Data JPA, Hibernate
- WebSocket / STOMP for real-time messaging
- Google Gemini API via Spring `RestClient` and Jackson 3
- Spring Cache / Caffeine, Resilience4j 2.4.0
- Firebase Admin SDK 9.12.0 / Firebase Cloud Messaging (FCM)
- Docker Compose, pgAdmin, Spring Boot Actuator

## Architecture and implemented changes

The backend is organized as a modular monolith under `com.mohamedbenzraidi.proconnect`. Controllers expose DTOs, services manage business logic and transactions, and repositories handle persistence.

| Package | Responsibility |
|---|---|
| `auth`, `security`, `user` | Registration, login, JWT validation, user identities and roles |
| `profile` | Profile editing, skills, education and professional experiences |
| `connection` | User search, connection requests, acceptance and removal |
| `opportunity` | Opportunity publishing, recruiter ownership and application management |
| `messaging` | Private conversations, message history, unread counts and WebSocket delivery |
| `ai` | Profile analysis, opportunity matching, career assistant and provider abstraction |
| `notification` | Device registration, Firebase delivery and notification listeners |
| `common` | Cache configuration, asynchronous executor and exception handling |

### Authentication and networking

- Stateless JWT authentication with a shared `JwtAuthenticator` used by HTTP and STOMP authentication.
- User UUID in the JWT subject; authenticated principal name is the user's email.
- Roles: `STUDENT`, `RECRUITER`, `ADMIN`. Public registration rejects `ADMIN`; only `RECRUITER` can publish opportunities.
- Enriched user search includes profile information and connection status.
- Connection acceptance is restricted to the receiver; removal is restricted to participants.
- Opportunities reference their creator through `recruiter_id`. Application management checks opportunity ownership, prevents duplicate applications and self-applications, and supports `PENDING`, `ACCEPTED`, `REJECTED` states. Accepted/rejected decisions are final in the current implementation.

### Real-time messaging and events

Messages are sent through REST, persisted in PostgreSQL and published as `MessageSentEvent`. The WebSocket listener delivers the message to both participants after transaction commit. Conversation history is restricted to participants; retrieving history marks received messages as read.

```
REST request -> Service -> PostgreSQL -> Spring event -> Commit
                                                       |-- WebSocket delivery
                                                       |-- Async FCM delivery
```

### AI integration and resilience

`AiService` prepares prompts; `AiClient` defines the provider contract; `GeminiClient` implements it. `AiAnalysisCacheService` caches structured analysis results. The Gemini model and key are configurable; the key is sent in an HTTP header.

- Profile analysis: score, strengths, improvements, headline and missing skills.
- Opportunity matching: compatibility percentage, matching/missing skills and recommendations.
- Career assistant: contextual career advice; responses are not cached.
- HTTP connection/read timeouts: 5/30 seconds.
- Retry: up to 2 attempts, 1-second delay, only for `AiTemporaryException` (network failures and selected HTTP 5xx responses).
- Circuit breaker: 10-call window, minimum 5 calls, 50% failure threshold, 30-second open period, 2 half-open calls.
- Bulkhead: at most 5 concurrent provider calls; no waiting for a permit.
- Local per-user rate limits per minute: profile analysis 5, matching 10, career chat 10. Cache hits count toward these limits.
- Provider errors return HTTP 502; transient failures/open circuit/full bulkhead return 503; rate limiting returns 429.

### Cache layer

Caffeine is local to each backend instance. Cache entries are bounded and expire after write. The cache manager is transaction-aware; profile writes evict the corresponding profile, and opportunity creation evicts the listing.

| Cache | Key | TTL | Max entries |
|---|---|---:|---:|
| `profiles` | Email | 10 min | 1,000 |
| `opportunities` | `all` | 2 min | 100 |
| `opportunity-details` | Opportunity UUID | 5 min | 1,000 |
| `ai-profile-reviews` | User + prompt fingerprint | 24 h | 500 |
| `ai-job-matches` | User + opportunity + prompt fingerprint | 24 h | 2,000 |

AI keys use SHA-256 fingerprints of the input, so changed prompt content causes a cache miss. Identical concurrent analyses use synchronized cache loading. Messages, applications, connection states and authentication are not cached. The opportunity-details service exists but is not currently exposed as a dedicated REST endpoint.

### Push notifications

FCM is used only for push delivery, not authentication or database storage. Users may register multiple devices. Invalid/unregistered tokens are removed. Notification listeners run asynchronously after successful transaction commit using `notificationExecutor` (2 core threads, 5 maximum, queue 100).

| Event | Recipient | Current FCM `type` | Data field |
|---|---|---|---|
| `MessageSentEvent` | Message recipient | `NEW_MESSAGE` | `conversationId` |
| `ConnectionRequestEvent` | Requested user | `CONNECTION_REQUEST` | `connectionId` |
| `ConnectionAcceptedEvent` | Original requester | `CONNECTION_ACCEPTED` | `connectionId` |
| `ApplicationSubmittedEvent` | Opportunity owner | `NEW_APPLICATION` | `applicationId` |
| `ApplicationStatusChangedEvent` | Applicant | `APPLICATION_ACCEPTED` / `APPLICATION_REJECTED` | `applicationId` |

Delivery is best-effort; PostgreSQL remains the source of truth.

## Getting started

### Prerequisites

Java 21 and Docker with Compose. Optional for local development: a Gemini API key and supported model ID (without them, AI endpoints return 502), and a Firebase project with a service account authorized for FCM (without it, set `FIREBASE_ENABLED=false`; no push is sent). The Maven wrapper is included.

### 1. Configure the environment

Clone the repository and switch to the branch containing the backend changes. Create a root `.env` file (Spring imports it as properties and Docker Compose reads it). Example placeholders:

```dotenv
POSTGRES_DB=proconnect_db
POSTGRES_USER=proconnect
POSTGRES_PASSWORD=replace_with_local_password
PGADMIN_DEFAULT_EMAIL=admin@example.com
PGADMIN_DEFAULT_PASSWORD=replace_with_local_password
JWT_SECRET=replace_with_base64_encoded_random_secret
GEMINI_API_KEY=replace_with_your_api_key
GEMINI_MODEL=replace_with_supported_model_id
FIREBASE_ENABLED=true
```

Generate a strong Base64-encoded JWT signing secret (at least 32 random bytes); the application does not start without `JWT_SECRET`. JWT validity is configured to 24 hours.

If Firebase is enabled, download a Firebase service account JSON from Firebase Console → Project settings → Service accounts. Keep it outside the repository or in an ignored local directory such as `secrets/`. Set its absolute path as an OS environment variable (not just a Spring property).

Windows PowerShell, from the project root:

```powershell
$env:GOOGLE_APPLICATION_CREDENTIALS = "$PWD\secrets\firebase-service-account.json"
Test-Path $env:GOOGLE_APPLICATION_CREDENTIALS
```

Linux/macOS:

```bash
export GOOGLE_APPLICATION_CREDENTIALS="$PWD/secrets/firebase-service-account.json"
```

Never commit `.env`, service account JSON files or actual credentials. Configure the environment in the IDE run configuration if launching from an IDE.

### 2. Start PostgreSQL and the backend

```bash
docker compose up -d
```

Windows:

```powershell
.\mvnw.cmd spring-boot:run
```

Linux/macOS:

```bash
./mvnw spring-boot:run
```

Spring Boot also includes Docker Compose lifecycle integration. PostgreSQL is available on port 5432 (set `POSTGRES_PORT` in `.env` if that port is already used) and pgAdmin on port 5050. The backend listens on port 8080 and binds to `0.0.0.0`. Hibernate currently uses `ddl-auto=update`; use a fresh development database or migrate/backfill existing opportunities before enforcing the new non-null `recruiter_id` relationship. Do not delete existing data indiscriminately.

### 3. Verify

- Base URL: `http://localhost:8080/api/v1`
- Public smoke test: `GET /api/v1/auth/test`
- Compile: `./mvnw clean compile` (Windows: `.\mvnw.cmd clean compile`)
- Tests: `./mvnw test` (API contract, access rules for messaging/connections/applications, cache eviction, AI error responses, STOMP WebSocket, notification type and context-load tests; runs on in-memory H2, without Docker, Firebase or Gemini).

## API reference

All paths below are relative to `/api/v1`. Use `Authorization: Bearer <JWT>` for protected requests and `Content-Type: application/json` for JSON bodies.

| Method | Path | Purpose / body |
|---|---|---|
| POST | `/auth/register` | `firstName`, `lastName`, `email`, `role`, `password` |
| POST | `/auth/login` | `email`, `password` |
| GET | `/auth/test` | Public smoke test |
| GET | `/profile/me` | Current profile |
| PUT | `/profile/me` | Update headline, bio, location, avatarUrl |
| POST | `/profile/skills` | Add skill DTO |
| POST | `/profile/experiences` | Add experience DTO |
| POST | `/profile/education` | Add education DTO |
| PUT | `/profile/experiences/{id}` | Replace an experience (404 if the id is unknown) |
| PUT | `/profile/education/{id}` | Replace an education entry |
| DELETE | `/profile/skills/{id}` | Remove a skill; returns the updated profile |
| DELETE | `/profile/experiences/{id}` | Remove an experience |
| DELETE | `/profile/education/{id}` | Remove an education entry |
| GET | `/profile/{userId}` | Another member's profile (read-only, any signed-in user) |
| GET | `/users/search?query=java` | Search users with profile/connection information |
| GET | `/connections` | List connections and requests |
| POST | `/connections/request` | `receiverId` |
| POST | `/connections/{id}/accept` | Accept request |
| DELETE | `/connections/{id}` | Remove or decline connection |
| GET | `/opportunities` | Public opportunity listing |
| GET | `/opportunities/{id}` | Opportunity detail, including `recruiterId` |
| GET | `/opportunities/mine` | Current recruiter's opportunities with `applicationCount` and `pendingCount` |
| PUT | `/opportunities/{id}` | Replace an opportunity (owner only, same body as POST) |
| DELETE | `/opportunities/{id}` | Delete an opportunity and its applications (owner only, 204) |
| POST | `/opportunities` | `title`, `organization`, `description`, `location`, `employmentType`, `requiredSkills` |
| POST | `/opportunities/{id}/apply` | Apply to opportunity |
| GET | `/opportunities/my-applications` | Current user's applications |
| GET | `/opportunities/{id}/applications` | Owner's applicant list |
| PATCH | `/opportunities/applications/{id}/status` | `status`: `ACCEPTED` or `REJECTED` |
| GET | `/conversations` | Conversations with last message and unread count |
| POST | `/conversations` | `recipientId` |
| GET | `/conversations/{id}/messages` | Message history; marks received messages read |
| POST | `/messages` | `recipientId`, `content` (max 5,000 characters) |
| POST | `/ai/analyze-profile` | Analyze current profile |
| GET | `/ai/match/{id}` | Match profile to opportunity |
| POST | `/ai/chat` | `message` |
| POST | `/devices/register` | `token` (FCM registration token) |
| POST | `/devices/unregister` | `token` |

Registration/login return `token`, `userId`, `email`, `firstName` and `lastName`. IDs are UUIDs; consult the DTO classes for full response schemas. Business/validation errors use `ErrorResponse`; AI provider errors use `ProblemDetail`.

**Security note:** Only `/auth/**` and `GET /opportunities` are public; every other REST route requires a JWT.

## Android app

Kotlin + Jetpack Compose (Material 3) in `android/`. Done so far: login, registration, main navigation, home checklist, the full profile screen, and offers (search, apply and track for students; publish, edit, delete and review applicants for recruiters). See [docs/PROGRESS.md](docs/PROGRESS.md) for details and design choices.

### Run it

1. Start the backend from the repository root: `.\mvnw.cmd spring-boot:run`.
2. Open `android/` in Android Studio, start an emulator on Android 17 (API 37) and press **Run**, or run `.\gradlew.bat installDebug` from `android/`.
3. On first launch, **allow the "nearby devices" permission**. Android 17 requires it for an app targeting API 37 to reach the local backend.

If the app says it cannot reach the server: check http://localhost:8080/api/v1/auth/test on the PC and the app's permissions. On a physical device, replace `10.0.2.2` with the PC's LAN IP in `android/app/build.gradle.kts`, use the same Wi-Fi and allow port 8080 in the Windows firewall.

From `android/`: `.\gradlew.bat assembleDebug`, `.\gradlew.bat testDebugUnitTest`, `.\gradlew.bat lintDebug`.

### Code layout (`android/app/src/main/java/com/mohamedbenzraidi/proconnect/`)

| Folder / file | Role |
|---|---|
| `ProConnectApplication.kt`, `AppContainer.kt` | Creates each service once (session, API, repositories) |
| `MainActivity.kt` | Shows the auth flow or the main navigation depending on the stored session |
| `data/` | `ApiCall.kt` (error handling), `remote/` (Retrofit API, JSON objects, token interceptor), `session/`, `auth/`, `profile/`, `jobs/` repositories |
| `ui/auth`, `ui/login`, `ui/register` | Login and registration |
| `ui/main` | Bottom navigation and placeholder tabs |
| `ui/home`, `ui/profile` | Home checklist; profile screen, its editors, and another member's read-only profile |
| `ui/jobs` | Offers list, detail, publish/edit sheet, applicants |
| `ui/common` | Shared form components, status bar helper, local network permission |
| `ui/theme` | Colors, typography, shapes, header pattern |

### Integration notes for the next screens

- Use `http://10.0.2.2:8080` from the standard Android emulator or the backend host's LAN IP from a physical device; configure HTTPS/WSS for deployment.
- Establish native STOMP over WebSocket at `ws://<host>:8080/ws`. Send `Authorization: Bearer <JWT>` in the STOMP `CONNECT` frame and subscribe to `/user/queue/messages`. STOMP `SEND` is disabled; use REST to send messages.
- Keep one authenticated socket per app session, reconnect on network changes, deduplicate messages by ID and fetch missed messages through REST.
- Add the Android Firebase Messaging SDK and apply the `google-services` plugin (`android/app/google-services.json` exists locally). Register the FCM token after login and on refresh; unregister on logout. Configure notification permissions, channels and routing using the FCM data fields above.

## Remaining work / handover checklist

- [ ] Add dev/prod configuration profiles and idempotent development seed data (users, profiles, opportunities, connections, applications and messages).
- [ ] Introduce pagination and concurrency controls for state changes.
- [ ] Test FCM delivery against Firebase and the Resilience4j retry/circuit-breaker/bulkhead behaviour of `GeminiClient`; enforce JWT expiry on existing socket sessions.
- [ ] Remove redundant web starter, unused Compose Redis volume and explicit Hibernate dialect.
- [ ] Add schema migrations, OpenAPI documentation and deployment configuration.
- [ ] Android screens still to build (network, messaging, AI, notifications): see [docs/PROGRESS.md](docs/PROGRESS.md).

Implementation status is based on the backend source snapshot. End-to-end tests with live Gemini, Firebase and Android devices are still required before release.
