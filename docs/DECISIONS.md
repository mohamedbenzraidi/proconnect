# Choix techniques

Chaque choix est noté avec sa raison et ses alternatives, pour que toute l'équipe comprenne pourquoi le code est ainsi. Ajoutez une section quand vous faites un choix qui n'est pas évident.

## App Android

### Kotlin + Jetpack Compose (Material 3)
- **Pourquoi :** c'est le standard actuel recommandé par Google. Compose décrit l'interface en Kotlin, sans fichiers XML de layout.
- **Alternative écartée :** Java avec des vues XML, prévu à l'origine dans le README. Plus verbeux, et la documentation récente d'Android est écrite pour Kotlin et Compose.

### Retrofit + kotlinx.serialization pour appeler l'API
- **Pourquoi :** Retrofit est la bibliothèque HTTP la plus répandue sur Android. Une interface Kotlin suffit à décrire les routes (`data/remote/ApiService.kt`). kotlinx.serialization convertit le JSON sans réflexion.
- **Alternative écartée :** Ktor client, utile pour du multiplateforme, mais moins courant sur Android.

### OkHttp : un intercepteur pour le token
- `AuthInterceptor` ajoute `Authorization: Bearer <token>` à toutes les requêtes sauf `/auth/**`.
- Si le backend répond **401** à une requête qui portait un token (expiré après 24 h, compte supprimé), la session est effacée et l'app revient à la connexion. Il n'y a pas de route de renouvellement du token côté backend.

### DataStore pour la session
- **Pourquoi :** c'est le remplaçant officiel de `SharedPreferences`, asynchrone. On y garde le token, l'id, l'email, le prénom et le nom.
- **Limite connue :** le token n'est pas chiffré. Acceptable pour le développement ; à revoir avant une vraie publication.

### L'écran suit la session
- `MainActivity` observe la session : pas de session → écrans de connexion, session → accueil. Se connecter l'enregistre, se déconnecter ou un 401 l'efface, et l'écran change tout seul.
- **Pourquoi :** une seule source de vérité. Aucun écran n'a besoin de « naviguer vers l'accueil » après la connexion.

### Un ViewModel par écran, injection manuelle
- Chaque écran a son ViewModel (`ui/<écran>/`), qui garde l'état et survit à la rotation.
- Les services sont créés une seule fois dans `AppContainer`, lui-même créé par `ProConnectApplication`.
- **Alternative écartée pour l'instant :** Hilt. Trop de configuration pour quelques écrans ; à reconsidérer si `AppContainer` devient difficile à gérer.
- Les ViewModels dépendent de l'interface `AuthRepository`, ce qui permet de les tester avec un faux dépôt.

### Navigation Compose
- Pour le parcours connexion ↔ inscription (`ui/auth/AuthNavHost.kt`). La navigation principale après connexion viendra avec les prochains écrans.

### Configuration réseau en debug
- L'adresse du backend est dans `BuildConfig.API_BASE_URL` (`app/build.gradle.kts`) : `http://10.0.2.2:8080/api/v1/` en debug, c'est-à-dire le PC vu depuis l'émulateur. Pour un vrai téléphone, remplacez par l'IP locale du PC.
- Le HTTP non chiffré n'est autorisé qu'en debug (`src/debug/res/xml/network_security_config.xml`).
- **Android 17 (API 37)** bloque l'accès au réseau local (dont `10.0.2.2`) pour les apps qui ciblent l'API 37, sauf avec la permission `ACCESS_LOCAL_NETWORK`. Elle est déclarée dans le manifeste debug et demandée au premier lancement (`ui/common/LocalNetworkPermission.kt`). Le système l'affiche comme « trouver les appareils à proximité ». Si on la refuse, l'app affiche « Impossible de joindre le serveur » : réinstallez l'app ou accordez la permission dans les paramètres. La version release vise un backend public et n'en a pas besoin.

### Messages d'erreur
- Les messages du backend (`message`, `fieldErrors`) sont affichés tels quels, sous le champ concerné quand c'est une erreur de champ.
- Sinon, l'app affiche un message lisible : serveur injoignable, erreur du serveur avec son code, session expirée.
- Une validation simple est faite avant l'envoi (champs vides, mot de passe de 8 à 72 caractères, noms de 100 caractères max.), avec les mêmes limites que le backend.

### Tests
- Tests unitaires JVM, sans émulateur : `.\gradlew.bat testDebugUnitTest`.
- Le dépôt est testé contre un faux serveur HTTP (MockWebServer), les ViewModels avec un faux dépôt.

### Versions
- Toutes les versions sont dans `android/gradle/libs.versions.toml`. Kotlin est passé de 2.2.10 à 2.4.20 pour le plugin de sérialisation.
- Le lint signale que certaines bibliothèques du modèle Android Studio (core-ktx, activity-compose, Compose BOM, bibliothèques de test) ont des versions plus récentes. Pas encore mis à jour.

### `google-services.json`
- Il n'est pas secret, mais il n'est pas encore commité : à décider en équipe quand on intégrera les notifications.

## Backend
L'architecture du backend est décrite dans le [README](../README.md) principal. Choix faits lors de la reprise :
- **Tests d'API sur un vrai serveur HTTP** (`ApiContractTests`), pas MockMvc : MockMvc ne passe pas par la page d'erreur de Spring, et ne voyait donc pas les faux 401.
- **Base H2 en mémoire pour les tests** : ils tournent sans Docker, sans `.env`, sans Firebase ni Gemini.
- **Firebase et Gemini facultatifs en local** : `FIREBASE_ENABLED=false`, et les routes IA renvoient une erreur si `GEMINI_API_KEY` manque, sans empêcher le démarrage.
- **`JWT_SECRET` obligatoire**, sans valeur par défaut dans le code.
