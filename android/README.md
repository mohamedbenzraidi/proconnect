# ProConnect — App Android

App Kotlin + Jetpack Compose. Elle parle au backend de ce dépôt (voir le [README](../README.md) principal).

- Avancement : [docs/PROGRESS.md](../docs/PROGRESS.md)
- Choix techniques : [docs/DECISIONS.md](../docs/DECISIONS.md)

## Prérequis
- **Android Studio** récent, avec un émulateur en Android 17 (API 37), par exemple `Medium_Phone_API_37.0`.
- **Le backend lancé** sur le PC, port 8080 (voir le README principal).

## Lancer l'app
1. Démarrez le backend à la racine du dépôt : `.\mvnw.cmd spring-boot:run`.
2. Ouvrez le dossier `android/` dans Android Studio, démarrez l'émulateur et cliquez sur **Run**. En ligne de commande, depuis `android/` : `.\gradlew.bat installDebug`.
3. Au premier lancement, **acceptez la permission « appareils à proximité »** : c'est elle qui autorise l'app à joindre le backend local sur Android 17.

Si l'app affiche « Impossible de joindre le serveur » :
- vérifiez que http://localhost:8080/api/v1/auth/test répond sur le PC ;
- vérifiez la permission : Paramètres → Applications → ProConnect → Autorisations ;
- sur un vrai téléphone, remplacez `10.0.2.2` par l'IP locale du PC dans `app/build.gradle.kts`, connectez le téléphone au même Wi-Fi et autorisez le port 8080 dans le pare-feu Windows.

## Commandes (depuis `android/`)
```powershell
.\gradlew.bat assembleDebug        # compiler
.\gradlew.bat testDebugUnitTest    # tests unitaires, sans émulateur
.\gradlew.bat lintDebug            # analyse statique
.\gradlew.bat installDebug         # installer sur l'émulateur ou le téléphone
```

## Organisation du code
`app/src/main/java/com/mohamedbenzraidi/proconnect/` :

| Dossier / fichier | Rôle |
|---|---|
| `ProConnectApplication.kt`, `AppContainer.kt` | Création unique des services (session, API, dépôts) |
| `MainActivity.kt` | Affiche la connexion ou l'accueil selon la session |
| `data/remote/` | API Retrofit, objets JSON, intercepteur du token |
| `data/session/` | Session stockée dans DataStore |
| `data/auth/` | `AuthRepository` : connexion, inscription, profil, déconnexion |
| `ui/auth/` | Navigation connexion ↔ inscription |
| `ui/login/`, `ui/register/`, `ui/home/` | Un écran Compose et son ViewModel par dossier |
| `ui/common/` | Composants de formulaire partagés, permission réseau local |
| `ui/theme/` | Couleurs et typographie |

Les tests sont dans `app/src/test/` : `data/AuthRepositoryTest.kt` (faux serveur HTTP) et `ui/*ViewModelTest.kt` (faux dépôt).

## Ajouter un écran
1. Ajoutez les routes dans `data/remote/ApiService.kt` et les objets JSON dans `Dtos.kt`.
2. Ajoutez un dépôt dans `data/<fonctionnalité>/`, créé dans `AppContainer`.
3. Créez `ui/<écran>/` avec le ViewModel (et sa `Factory`) et l'écran Compose.
4. Testez le ViewModel avec un faux dépôt.
