# Android Auth Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Login, registration and a persisted JWT session in the Android app, wired to the real backend, ending on a provisional home screen.

**Architecture:** The UI is driven by the stored session. `MainActivity` observes the session from `SessionStore`: no session means the auth flow (Navigation Compose: login ↔ register), a session means home. Logging in or registering saves the session, logging out or any 401 clears it, and the UI switches by itself. ViewModels talk to an `AuthRepository` interface; the network goes through Retrofit with an OkHttp interceptor that adds the bearer token and clears the session on a 401.

**Tech Stack:** Kotlin 2.2.10, Jetpack Compose (Material 3), Retrofit 3 + kotlinx.serialization, OkHttp 5, DataStore Preferences, Navigation Compose, lifecycle ViewModel; tests with JUnit 4, MockWebServer 3, kotlinx-coroutines-test.

**Spec:** `docs/design/2026-12-14-android-auth.md`

## Global Constraints

- Package `com.mohamedbenzraidi.proconnect`; `minSdk` 26; `compileSdk` and `targetSdk` 37 (unchanged).
- Debug base URL `http://10.0.2.2:8080/api/v1/`, exposed as `BuildConfig.API_BASE_URL`; cleartext HTTP allowed **only** in the debug variant.
- UI copy in French. Backend `message` and `fieldErrors` are shown as returned.
- Password: 8 to 72 characters; names: up to 100 characters (backend `RegisterRequest` limits). Roles offered: `STUDENT` and `RECRUITER` only.
- New dependencies go through `gradle/libs.versions.toml`.

## Review Focus

- Backend unreachable (not started, wrong IP) → readable message « Impossible de joindre le serveur. Vérifiez votre connexion. », never a crash. Test: `AuthRepositoryTest.networkFailureGivesReadableMessage`.
- A stale token stored from a previous launch (expired after 24 h) → the home screen's `/profile/me` gets a 401, the session is cleared, and login shows. Test: `AuthRepositoryTest.unauthorizedClearsSession`.
- Error body that is not an `ErrorResponse` (HTML 502 from a proxy, empty 500) → generic « Erreur du serveur (code). ». Test: `AuthRepositoryTest.nonJsonErrorGivesGenericMessage`.
- Double tap on submit while a request is in flight → one request. Test: `LoginViewModelTest.submitIgnoredWhileLoading`.
- Email typed with spaces or capital letters → trimmed before sending (the backend lowercases it). Test: `AuthRepositoryTest.loginTrimsEmail`.

---

### Task 1: Network, session and repository layer

**Files:**
- Modify: `gradle/libs.versions.toml`, `build.gradle.kts`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`
- Create: `app/src/debug/res/xml/network_security_config.xml`, `app/src/debug/AndroidManifest.xml`
- Create in `app/src/main/java/com/mohamedbenzraidi/proconnect/`: `data/remote/ApiService.kt`, `data/remote/Dtos.kt`, `data/remote/AuthInterceptor.kt`, `data/remote/NetworkFactory.kt`, `data/session/SessionStore.kt`, `data/auth/AuthRepository.kt`, `data/ApiResult.kt`
- Test: `app/src/test/java/com/mohamedbenzraidi/proconnect/data/AuthRepositoryTest.kt`

**Interfaces (produces):**
- `data class Session(val token: String, val userId: String, val email: String, val firstName: String, val lastName: String)`
- `class SessionStore(dataStore: DataStore<Preferences>) { val session: Flow<Session?>; suspend fun save(session: Session); suspend fun clear() }`
- `sealed interface ApiResult<out T> { data class Success<T>(val value: T); data class Failure(val message: String, val fieldErrors: Map<String, String> = emptyMap()) }`
- `enum class Role { STUDENT, RECRUITER }`
- `data class ProfileSummary(val firstName: String, val lastName: String, val role: String)`
- `interface AuthRepository { suspend fun login(email: String, password: String): ApiResult<Unit>; suspend fun register(firstName: String, lastName: String, email: String, password: String, role: Role): ApiResult<Unit>; suspend fun currentProfile(): ApiResult<ProfileSummary>; suspend fun logout() }`, implemented by `DefaultAuthRepository(api: ApiService, sessionStore: SessionStore)`
- `fun createApiService(baseUrl: String, sessionStore: SessionStore): ApiService` (OkHttp + `AuthInterceptor` + kotlinx converter with `ignoreUnknownKeys = true`)

- [ ] **Step 1:** Add dependencies (Retrofit, converter-kotlinx-serialization, OkHttp, kotlinx-serialization-json, DataStore Preferences, Navigation Compose, lifecycle-viewmodel-compose; test: MockWebServer3, coroutines-test) and the `org.jetbrains.kotlin.plugin.serialization` plugin (version = Kotlin). Enable `buildConfig`, add `API_BASE_URL` for debug and release, `INTERNET` permission, and a debug-only `network_security_config` that allows cleartext. Run `.\gradlew.bat assembleDebug` → BUILD SUCCESSFUL.
- [ ] **Step 2: Write the failing tests** in `AuthRepositoryTest`. They use `MockWebServer` and a `SessionStore` backed by `PreferenceDataStoreFactory.create` on a temporary file:
  - `loginSavesSession`: 200 with `AuthResponse` JSON → `Success`, and `sessionStore.session.first()` equals the returned fields.
  - `loginTrimsEmail`: the email `"  Sara@Example.com "` is sent as `"sara@example.com"`.
  - `loginErrorShowsBackendMessage`: 401 with body `{"status":401,"message":"Email ou mot de passe incorrect","fieldErrors":null,"timestamp":"…"}` → `Failure("Email ou mot de passe incorrect")`.
  - `registerFieldErrorsAreMapped`: 400 with `fieldErrors {"email":"doit être une adresse électronique syntaxiquement correcte"}` → `Failure.fieldErrors["email"]` holds that text.
  - `authenticatedCallSendsBearer`: after the session is saved, `currentProfile()` sends `Authorization: Bearer <token>`.
  - `unauthorizedClearsSession`: `/profile/me` returns 401 → `Failure`, and the session becomes `null`.
  - `nonJsonErrorGivesGenericMessage`: 502 with an HTML body → `Failure("Erreur du serveur (502).")`.
  - `networkFailureGivesReadableMessage`: server shut down → `Failure("Impossible de joindre le serveur. Vérifiez votre connexion.")`.
- [ ] **Step 3:** Run `.\gradlew.bat testDebugUnitTest --tests "*AuthRepositoryTest"` → the tests fail (no implementation yet).
- [ ] **Step 4:** Implement the interfaces above. `AuthInterceptor` reads the token with `runBlocking { sessionStore.session.first() }`, skips `auth/*` paths, and on a 401 response to a request that carried a token calls `sessionStore.clear()`. `DefaultAuthRepository` maps `HttpException` (parse `ErrorResponse`, otherwise the generic message), `IOException` (the network message) and `SerializationException`.
- [ ] **Step 5:** Re-run the tests → PASS.
- [ ] **Step 6: Commit** — "Add Android network, session and auth repository".

### Task 2: Screens, ViewModels and navigation

**Files:**
- Create: `ProConnectApplication.kt`, `AppContainer.kt`, `ui/auth/AuthNavHost.kt`, `ui/login/LoginScreen.kt`, `ui/login/LoginViewModel.kt`, `ui/register/RegisterScreen.kt`, `ui/register/RegisterViewModel.kt`, `ui/home/HomeScreen.kt`, `ui/home/HomeViewModel.kt`
- Modify: `MainActivity.kt` (template greeting removed), `AndroidManifest.xml` (`android:name=".ProConnectApplication"`)
- Test: `app/src/test/.../ui/LoginViewModelTest.kt`, `RegisterViewModelTest.kt`, `HomeViewModelTest.kt`, all against a `FakeAuthRepository`

**Interfaces:**
- Consumes Task 1's `AuthRepository`, `SessionStore`, `Role`, `ProfileSummary`, `ApiResult`.
- `LoginUiState(email, password, isLoading, error: String?, fieldErrors: Map<String,String>)`; `LoginViewModel.onEmailChange / onPasswordChange / submit()`.
- `RegisterUiState(firstName, lastName, email, password, role: Role = Role.STUDENT, isLoading, error, fieldErrors)`; `RegisterViewModel.submit()`.
- `HomeUiState(isLoading, profile: ProfileSummary?, error: String?)`; `HomeViewModel.logout()`.
- Role labels: `STUDENT` → « Étudiant », `RECRUITER` → « Recruteur ».

- [ ] **Step 1: Write the failing tests**
  - `LoginViewModelTest.blankFieldsShowErrorsWithoutCall`: an empty email and password → `fieldErrors` contains `email` and `password`, and the repository is never called.
  - `LoginViewModelTest.submitIgnoredWhileLoading`: two `submit()` calls while the fake suspends → one repository call.
  - `LoginViewModelTest.failureShowsMessage`: the fake returns `Failure("Email ou mot de passe incorrect")` → `error` equals it, and `isLoading` is false.
  - `RegisterViewModelTest.shortPasswordRejectedLocally`: password `"1234567"` → `fieldErrors["password"]` is set, with no call.
  - `RegisterViewModelTest.sendsSelectedRole`: role set to `RECRUITER` → the fake receives `Role.RECRUITER`.
  - `HomeViewModelTest.loadsProfile`: the fake profile `("Sara","Test","STUDENT")` → state with that profile.
  - `HomeViewModelTest.logoutCallsRepository`.
- [ ] **Step 2:** Run `.\gradlew.bat testDebugUnitTest` → the new tests fail.
- [ ] **Step 3:** Implement the ViewModels (with `viewModelFactory` initializers that read `AppContainer` from the `Application`), the Compose screens (Material 3, `OutlinedTextField`, password masked, `RadioButton` role selection, loading indicator on the button, error text under fields), and `MainActivity`: collect `sessionStore.session` → show a splash while unknown, `AuthNavHost` (routes `login`, `register`) when `null`, `HomeScreen` otherwise.
- [ ] **Step 4:** `.\gradlew.bat testDebugUnitTest assembleDebug lintDebug` → all pass, with no new lint errors.
- [ ] **Step 5: Commit** — "Add login, register and home screens".

### Task 3: End-to-end check and documentation

- [ ] **Step 1:** With the backend running (`.\mvnw.cmd spring-boot:run`), install on the emulator (`.\gradlew.bat installDebug`). Check: register as a student → home shows « Bonjour {prénom} » and « Étudiant »; restart the app → still on home; log out → login; wrong password → backend message; backend stopped → network message.
- [ ] **Step 2:** Update the docs (`docs/PROGRESS.md`, `docs/DECISIONS.md`, `android/README.md`, `CLAUDE.md` Android section).
- [ ] **Step 3: Commit** — "Document Android auth and project progress".
