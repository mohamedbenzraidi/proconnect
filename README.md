# ProConnect — Backend

ProConnect is a professional networking mobile application connecting students and recruiters through professional profiles, connections, job opportunities, private messaging and AI-assisted career guidance. This repository contains the REST API and real-time backend consumed by the Android application.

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
| `recommendation` | Private career preferences, rule-based opportunity rankings and match explanations |
| `messaging` | Private conversations, message history, unread counts and WebSocket delivery |
| `ai` | Profile analysis, opportunity matching, career assistant and provider abstraction |
| `notification` | Device registration, Firebase delivery and notification listeners |
| `common` | Cache configuration, asynchronous executor and exception handling |

### Authentication and networking

- Stateless JWT authentication with a shared `JwtAuthenticator` used by HTTP and STOMP authentication.
- User UUID in the JWT subject; authenticated principal name is the user's email.
- Public signup accepts `STUDENT` and `RECRUITER`. Only authenticated recruiters can publish opportunities.
- Enriched user search includes profile information and connection status.
- Connection acceptance is restricted to the receiver; removal is restricted to participants.
- Opportunities reference their creator through `recruiter_id`. Application management checks opportunity ownership, prevents duplicate applications and self-applications, and supports `PENDING`, `ACCEPTED`, `REJECTED` states. Accepted/rejected decisions are final in the current implementation.

### Rule-based recommendations

All three routes require a bearer token.

- `GET /api/v1/preferences/me` reads the signed-in user's career preferences. `PUT` on the same route replaces all five lists. Concurrent writes for one account are serialized.
- `GET /api/v1/recommendations/opportunities?page=0&size=10` ranks eligible listings before pagination. Discovery excludes owned, closed, expired and already-applied-to opportunities.
- `GET /api/v1/recommendations/opportunities/{id}/match` evaluates the signed-in user's compatibility with an existing listing. Users can intentionally revisit a match after applying or after closure or expiry. Application eligibility is checked independently.

A null score means no weighted evidence is available. A zero score means evaluated criteria did not match. Use `coveragePercentage` to distinguish broad evidence from a strong match on a single criterion.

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
| `ApplicationStatusChangedEvent` | Applicant | `NEW_APPLICATION` (known issue) | `applicationId` |

Status-change notifications have distinct titles and bodies, but the current listener sends `NEW_APPLICATION` instead of the computed accepted/rejected type. Fix this before Android notification routing. Delivery is best-effort; PostgreSQL remains the source of truth.

## Getting started

### Prerequisites

Java 21, Docker with Compose, a Gemini API key and supported model ID, and a Firebase project with a service account authorized for FCM. The Maven wrapper is included.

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
```

Set `JWT_SECRET` in the environment or the local `.env` file to a Base64-encoded secret generated from at least 32 random bytes. The backend requires this value at startup. JWTs expire after 24 hours.

Download a Firebase service account JSON from Firebase Console → Project settings → Service accounts. Keep it outside the repository or in an ignored local directory such as `.secrets/`. Set its absolute path as an OS environment variable (not just a Spring property).

Windows PowerShell, from the project root:

```powershell
$env:GOOGLE_APPLICATION_CREDENTIALS = "$PWD\.secrets\firebase-service-account.json"
Test-Path $env:GOOGLE_APPLICATION_CREDENTIALS
```

Linux/macOS:

```bash
export GOOGLE_APPLICATION_CREDENTIALS="$PWD/.secrets/firebase-service-account.json"
```

Never commit `.env`, service account JSON files or actual credentials. Add `/.secrets/` to `.gitignore` if using that directory. Configure the environment in the IDE run configuration if launching from an IDE.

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

Spring Boot also includes Docker Compose lifecycle integration. PostgreSQL is available on port 5432 and pgAdmin on port 5050. The backend listens on port 8080 and binds to `0.0.0.0`. Hibernate currently uses `ddl-auto=update`; use a fresh development database or migrate/backfill existing opportunities before enforcing the new non-null `recruiter_id` relationship. Do not delete existing data indiscriminately.

### 3. Verify

- Base URL: `http://localhost:8080/api/v1`
- Public smoke test: `GET /api/v1/auth/test`
- Compile: `./mvnw clean compile` (Windows: `.\mvnw.cmd clean compile`)
- Tests: `./mvnw test` (currently only a Spring context-load test; requires configured dependencies).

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
| GET | `/users/search?query=java` | Search users with profile/connection information |
| GET | `/connections` | List connections and requests |
| POST | `/connections/request` | `receiverId` |
| POST | `/connections/{id}/accept` | Accept request |
| DELETE | `/connections/{id}` | Remove or decline connection |
| GET | `/opportunities` | Public opportunity listing |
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

Registration/login return `token`, `userId`, `email`, `firstName` and `lastName`. IDs are UUIDs; consult the DTO classes for full response schemas. Profile analysis currently spells the response field `strenghts` in Java; align it with the prompt's `strengths` before client integration. Business/validation errors use `ErrorResponse`; AI provider errors use `ProblemDetail`.

Opportunity listings are public. Application routes require a JWT, and applicant lists and status changes are limited to the opportunity owner.

## Android integration

- Use `http://10.0.2.2:8080` from the standard Android emulator or the backend host's LAN IP from a physical device; configure HTTPS/WSS for deployment.
- Establish native STOMP over WebSocket at `ws://<host>:8080/ws`. Send `Authorization: Bearer <JWT>` in the STOMP `CONNECT` frame and subscribe to `/user/queue/messages`. STOMP `SEND` is disabled; use REST to send messages.
- Keep one authenticated socket per app session, reconnect on network changes, deduplicate messages by ID and fetch missed messages through REST.
- Add the Android Firebase Messaging SDK and the matching project's `google-services.json`. Register the FCM token after login and on refresh; unregister on logout. Configure notification permissions, channels and routing using the FCM data fields above. The Android Firebase integration is not part of this repository.

## Remaining work / handover checklist

- [ ] Add dev/prod configuration profiles and idempotent development seed data (users, profiles, opportunities, connections, applications and messages).
- [ ] Fix application status notification type and AI `strenghts` spelling; test the client-facing contracts.
- [ ] Review first-time profile creation inside the read-only profile transaction; test against an empty database.
- [ ] Add opportunity update/delete and detail endpoint as needed, with cache eviction; introduce pagination and concurrency controls for state changes.
- [ ] Add unit/integration tests for authorization, cache invalidation, AI failures, WebSocket and FCM; enforce JWT expiry on existing socket sessions.
- [ ] Remove the unused Compose Redis volume and explicit Hibernate dialect.
- [ ] Add schema migrations, OpenAPI documentation and deployment configuration.
- [ ] Continue Android Java migration, REST/STOMP/FCM integration and Room offline storage.

Implementation status is based on the backend source snapshot. End-to-end tests with live Gemini, Firebase and Android devices are still required before release.
