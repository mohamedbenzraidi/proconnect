# ProConnect — suivi du projet

Fichier unique de suivi : état du projet, prochaines étapes, choix techniques et historique. On le met à jour à la fin de chaque étape, au lieu de créer un document par étape. La référence technique (API, configuration, lancement) est dans le [README](../README.md).

## État actuel (28/12/2026)

| Partie | État |
|---|---|
| Backend | Fonctionnel et testé : inscription, profils, réseau, offres, candidatures, messagerie temps réel, IA Gemini, notifications FCM, photos de profil, compte (mot de passe, suppression), et **moteur de recommandations** (offres classées par compatibilité, offres proches, suggestions de contacts, préférences de recherche). |
| App Android | Connexion, inscription, accueil, profil. **Offres** : « Pour vous » avec note de compatibilité, critères de recherche, liste complète, candidatures ; côté recruteur, publication avec critères, candidats et réponses. **Réseau** : demandes, suggestions, contacts, recherche. **Messages** : conversations et discussion en direct. **IA** : analyse du profil, avis sur une offre, coach carrière (étudiants). **Notifications** push qui ouvrent le bon écran. **Compte** : photo, mot de passe, suppression. |
| Design | Identité visuelle propre à l'app, thèmes clair et sombre (voir « Design » plus bas). |
| Firebase côté app | Projet `proconnect-acca4`, notifications reçues et vérifiées dans l'émulateur. `google-services.json` est commité : il ne contient pas de secret, et l'app ne compile pas sans lui. |

## Prochaines étapes

1. **Essai sur un vrai téléphone** : mettre `proconnect.host=<IP du PC>` dans `android/local.properties`, même Wi-Fi, puis réinstaller l'app (voir « Run it » dans le README).
2. **Fusion dans `main`**, qui ne contient encore que le premier commit.

Facultatif : mot de passe oublié (demande un service d'envoi d'emails), pagination des listes, données de démo en français (attention : les tests vérifient les titres anglais, et une base déjà remplie aurait des doublons).

À régler en équipe :
- Modèle Gemini : chacun met `GEMINI_MODEL=gemini-3.5-flash-lite` dans son `.env` (réponses en 1 à 8 s). `gemini-4-hydrogen` mettait 50 s ou plus le 27/12, avec des échecs.
- Le nom du recruteur est visible sans connexion, car la liste des offres est publique. À confirmer.
- Activer ou non les recommandations sémantiques (`RECOMMENDATION_EMBEDDING_ENABLED`) : elles envoient le contenu des profils et des offres à Gemini. Sans elles, le classement repose sur les règles (compétences, expérience, formation, critères).

## Choix techniques

### App Android
- **Kotlin et Jetpack Compose (Material 3)**, plutôt que Java et des vues XML : c'est le standard actuel, et la documentation récente d'Android est écrite pour eux.
- **Retrofit et kotlinx.serialization** pour l'API. Toutes les routes sont décrites dans `data/remote/ApiService.kt`.
- **`safeApiCall`** (`data/ApiCall.kt`) enveloppe chaque appel : les dépôts renvoient `ApiResult.Success` ou `ApiResult.Failure(message, fieldErrors)` et ne lancent jamais d'exception. Les messages du backend sont affichés tels quels ; sinon un message lisible (serveur injoignable, erreur avec son code, session expirée).
- **Intercepteur OkHttp** : il ajoute `Authorization: Bearer` sauf sur `/auth/**`. Sur un 401, il efface la session et l'app revient à la connexion. Il n'y a pas de renouvellement du token (24 h).
- **DataStore** garde la session (token, id, email, prénom, nom). Le token n'est pas chiffré : à revoir avant une vraie publication.
- **L'écran suit la session** : `MainActivity` affiche la connexion sans session, la navigation principale avec. Aucun écran ne navigue vers l'accueil « à la main ».
- **Un ViewModel par écran, injection manuelle** dans `AppContainer`. Hilt est écarté pour l'instant (trop de configuration pour la taille de l'app).
- **Un seul `ProfileViewModel`** pour les onglets Accueil et Profil : le profil est chargé une fois. Il est lié à l'utilisateur connecté, donc un autre compte ne voit jamais l'ancien profil.
- **Un seul `JobsViewModel`** pour la liste, le détail et le formulaire des offres : il charge en parallèle toutes les offres, mes candidatures et mes offres publiées. L'écran choisit quoi montrer selon le rôle, lu dans le profil.
- **Recherche des offres dans l'app**, sans appel au backend : mots-clés sans tenir compte des accents ni des majuscules, filtre par type de contrat. À déplacer côté serveur quand il y aura la pagination.
- **« Pour vous » n'affiche que les offres qui ont un point commun avec le profil** (note supérieure à 0) ; les autres restent dans « Toutes ». La liste se recharge à chaque affichage, car le classement change avec le profil.
- **Un seul `NetworkViewModel`** pour l'onglet Réseau et le bouton en bas du profil d'un membre : l'état du lien (aucun, demande reçue, envoyée, contact) est le même partout.
- **Messagerie** : envoi par l'API REST, réception par un petit client STOMP écrit sur le WebSocket d'OkHttp (`data/messages/MessageSocket.kt`), sans bibliothèque de plus. Connexion ouverte seulement quand l'app est au premier plan ; après une coupure, nouvel essai après 1 s, 2 s… jusqu'à 30 s, puis rattrapage des messages manqués par l'API.
- **Une discussion est désignée par l'autre personne**, pas par l'identifiant de conversation : la conversation est créée au premier message, jamais à la simple ouverture. Le nombre de non lus vient toujours du serveur.
- **Un message non envoyé reste dans le champ**, avec la raison de l'échec.
- **IA à la demande seulement** : rien n'est envoyé à Gemini sans un appui, et l'écran dit quelles données partent chez Google. L'avis sur une offre n'affiche pas la note de Gemini, pour ne pas contredire la compatibilité calculée par le backend.
- **La discussion avec le coach n'est pas enregistrée** : l'app garde les échanges en mémoire et envoie les 6 derniers avec chaque question.
- **Les ViewModels sont liés à la connexion** (utilisateur et token), pas seulement à l'utilisateur : après une session expirée, une reconnexion repart de données neuves.
- **Notifications** (`push/`) : le backend envoie titre, texte et données ; l'app choisit l'écran d'après les données (`NotificationTarget`), dont elle vérifie les identifiants. Rien ne s'affiche si la discussion concernée est déjà ouverte. Le téléphone est enregistré à la connexion et oublié à la déconnexion.
- **Photos** : chargées avec Coil, avec le token, et gardées en mémoire seulement. Les initiales restent affichées sans photo. Coil est en 3.6.3, car la 3.7 demande un SDK plus récent.
- **Adresse du backend réglable** par `proconnect.host` dans `android/local.properties`, fichier local à chaque PC.
- **Confirmation avant les actions définitives** : postuler, accepter ou refuser une candidature (boîte de dialogue), supprimer une offre (deux appuis).
- **Formulaires du profil en feuilles qui montent du bas.** Les dates se saisissent en « MM/AAAA » et sont envoyées en « AAAA-MM » (le backend les stocke en texte libre). Expériences et formations sont triées de la plus récente à la plus ancienne, le poste actuel en premier.
- **Debug et réseau local** : l'adresse du backend est `BuildConfig.API_BASE_URL` (`http://10.0.2.2:8080/api/v1/`). Le HTTP non chiffré n'est autorisé qu'en debug. Android 17 bloque le réseau local pour les apps qui ciblent l'API 37 : la version debug déclare `ACCESS_LOCAL_NETWORK` et la demande au lancement (« appareils à proximité »).
- **Versions** dans `android/gradle/libs.versions.toml`. Kotlin est en 2.4.20. Le lint signale des versions plus récentes pour quelques bibliothèques du modèle Android Studio ; pas encore mises à jour.

### Design
- **Idée** : le profil se lit comme un CV bien composé, et l'app a une identité marocaine discrète plutôt que le bleu des réseaux professionnels habituels.
- **Couleurs** (`ui/theme/Color.kt`) : vert zellige `#1D5C4D` pour la marque, fond papier gris-vert `#F2F4F0`, encre `#17201D`, et safran `#D9971C` réservé à ce qui est « actuel » (rôle, poste en cours). Pas de couleurs dynamiques Material You, pour que l'app garde son identité. Thème sombre complet.
- **Typographie** (`ui/theme/Type.kt`) : IBM Plex Serif pour les noms et les titres, IBM Plex Sans pour le reste. Polices sous licence OFL, fichiers dans `res/font`, licence dans `assets/licenses`.
- **Un seul élément décoratif** : le motif d'étoiles à huit branches du bandeau vert (`ui/theme/ZelligePattern.kt`), sur la connexion, l'inscription et le profil. Tout le reste est sobre.
- **Mise en page** : textes alignés à gauche, parcours en ligne du temps (c'est une vraie suite chronologique), arrondis selon le niveau d'élément (étiquettes 6–8 dp, champs et boutons 12 dp, feuilles 28 dp).
- **Textes** : phrases simples, à la deuxième personne du pluriel, sans majuscules décoratives. Un état vide dit quoi faire (« Ajoutez votre première expérience »).
- **Barre d'état** : chaque écran indique si elle est sur fond foncé (`StatusBarOverDarkContent`). Sur le profil, elle repasse sur fond papier quand le bandeau sort de l'écran.

### Backend
- **Tests d'API sur un vrai serveur HTTP** (`ApiContractTests`), pas MockMvc, qui ne voyait pas les faux 401.
- **Base H2 en mémoire pour les tests** : sans Docker, sans `.env`, sans Firebase ni Gemini.
- **Firebase et Gemini facultatifs en local**, **`JWT_SECRET` obligatoire** sans valeur par défaut dans le code.
- **Offres** : seul le recruteur qui a publié une offre peut la modifier, la supprimer ou voir ses candidatures (403 sinon). Supprimer une offre supprime ses candidatures. `GET /opportunities/mine` renvoie aussi le nombre de candidatures et celles en attente.
- **Photos de profil** en base (table `avatars`), sans service de stockage à configurer. Chaque image est redessinée en JPEG de 512 px : un autre type de fichier est refusé et les données cachées, comme la position GPS, disparaissent.
- **Mot de passe redemandé** pour le changer ou supprimer le compte. Changer le mot de passe ne coupe pas les sessions déjà ouvertes, qui expirent en 24 h au plus.
- **Suppression du compte** en une transaction (`AccountDeletionService`). Toute nouvelle table liée à un utilisateur doit y être ajoutée.
- **Réponses JSON de Gemini** : le backend impose un schéma tiré du record de réponse. Sans lui, le modèle se trompait parfois dans le nom d'un champ, et le titre proposé était perdu.
- **Recommandations** : toute écriture sur un profil ou une offre doit publier `EmbeddingRefreshEvent`. Le calcul accepte les dates `AAAA-MM-JJ` et `AAAA-MM` (format de l'app).
- **Base de données** : image `pgvector/pgvector:pg16-bookworm` et nouveau volume `postgres_vector_data`. L'ancien volume `postgres_data` n'est pas supprimé ; ses données se transfèrent par `pg_dump` (voir « Existing databases » dans le README).
- **Clé Firebase** : lue dans `.secrets/firebase-service-account.json` par défaut ; `GOOGLE_APPLICATION_CREDENTIALS` permet un autre chemin.
- **Profil d'un autre membre** (`GET /profile/{userId}`) : lisible par tout membre connecté, comme la recherche de profils.
- **Éléments du profil** (compétences, expériences, formations) : chacun a un `id`. Les routes de modification et de suppression remplacent la liste entière, pour que Hibernate détecte le changement de la colonne `jsonb`. Un `id` inconnu renvoie 404.

## Historique

### 28/12/2026 — Notifications, photo et compte
- Notifications en français, avec le nom de la personne et le titre de l'offre. Vérifiées dans l'émulateur avec le vrai Firebase, app ouverte, en arrière-plan et fermée.
- App : icône ProConnect, nom du recruteur dans une offre avec accès à son profil, photo de profil, changement de mot de passe, suppression du compte.
- Vérifié dans l'émulateur ; fichiers refusés (pas une image, plus de 5 Mo) testés sur l'API ; suppression d'un compte avec offre, candidature et messages vérifiée sur PostgreSQL.
- Corrigé pendant la vérification : un onglet rouvert sur un détail n'était pas allumé, et l'onglet précédent ne répondait plus.
- Tests : 304 côté backend (dont 34 sur une vraie base pgvector) et 162 côté app, notifications comprises. Les écrans photo, mot de passe et suppression n'ont pas de test côté app.

### 27/12/2026 — Écrans IA
- App : analyse du profil avec titre applicable en un appui, avis de Gemini dans le détail d'une offre, coach carrière avec questions proposées. Accès depuis l'accueil et le menu du profil.
- Backend : historique facultatif pour le coach, schéma JSON imposé à Gemini, consignes qui s'adressent directement à l'étudiant, message de limite en français.
- Vérifié dans l'émulateur avec de vraies réponses de Gemini, limite d'appels comprise.
- Tests : 280 côté backend (dont 34 sur une vraie base pgvector) et 151 côté app, pour toutes les parties actuelles.
- Bugs trouvés par les tests et corrigés : une actualisation lente effaçait une action récente (demande de contact, dernier message) ; une réponse très longue bloquait le coach ; une question proposée effaçait le texte en cours.

### 27/12/2026 — Messagerie en temps réel
- App : liste des conversations avec non lus, discussion en direct, « Envoyer un message » sur le profil d'un membre, pastille sur l'onglet et rappel sur l'accueil. Aucun changement côté backend.
- Vérifié dans l'émulateur, thèmes clair et sombre : réception en direct, lecture, envoi, coupure réseau et rattrapage, premier message à une personne.

### 27/12/2026 — Recommandations et réseau
- Fusion du moteur de recommandations d'Ayoub Gourstane. 13 fichiers en conflit ; les deux versions sont conservées. `ADMIN` à l'inscription renvoie maintenant 400, et le champ de l'analyse IA reste `strengths`.
- Reliés à la fusion : modifier ou supprimer un élément du profil, ou modifier une offre, met à jour les recommandations ; les critères des offres sont gérés à la modification ; les expériences saisies dans l'app sont comptées.
- App : onglet « Pour vous », critères de recherche, compatibilité et offres proches dans le détail, critères facultatifs dans la publication, onglet Réseau complet, demandes et meilleures offres sur l'accueil.
- Vérifié dans l'émulateur, thèmes clair et sombre, avec un étudiant et un recruteur.
- Tests : recommandations, critères des offres, dates du profil (271 tests backend, dont 34 sur une vraie base pgvector) ; Profil, Offres et Candidats côté app (61 tests).
- Corrigé pendant la vérification : après une session expirée, la reconnexion affichait encore l'erreur.

### 17/12/2026 — Offres et candidatures
- Fusion des 34 tests backend écrits sur une branche séparée (52 tests).
- Backend : détail d'une offre, offres du recruteur avec le nombre de candidatures, modification et suppression d'une offre, profil d'un autre membre ; 7 nouveaux tests (59 au total, tous verts).
- App : onglet Offres pour l'étudiant (recherche, filtre, détail, candidature, suivi) et pour le recruteur (ses offres, publication, modification, suppression, candidats, profil d'un candidat, accepter ou refuser).
- Vérifié dans l'émulateur, thèmes clair et sombre, avec un étudiant et un recruteur de test.
- Corrigé pendant la vérification : couleur de l'onglet non sélectionné, alignement des dates, erreurs de formulaire qui restaient affichées après correction.

### 14/12/2026 — Navigation, profil et nouveau design
- Backend : modification (`PUT`) des expériences et formations, suppression (`DELETE`) des compétences, expériences et formations. Les 18 tests existants passent toujours ; pas de nouveaux tests pour cette étape (choix de l'équipe).
- App : design refait sur toute l'app (connexion et inscription comprises), barre du bas à 5 onglets, accueil avec la liste de ce qu'il reste à remplir dans le profil, écran Profil complet avec ajout, modification et suppression.
- Vérifié dans l'émulateur, thèmes clair et sombre : inscription, accueil, profil, modification et suppression d'une expérience, dates invalides refusées, compétence en double refusée, retrait d'une compétence avec confirmation, déconnexion.
- Corrigé pendant la vérification : motif du bandeau mal dimensionné, icônes de la barre d'état illisibles, couleur de texte par défaut en thème sombre.

### 14/12/2026 — App Android : connexion, inscription, accueil
- Couche réseau, session mémorisée, écrans Compose, navigation, ViewModels ; 16 tests unitaires.
- Essai réel avec le backend : inscription étudiant et recruteur, session gardée au redémarrage, déconnexion, mauvais mot de passe, backend arrêté, token refusé.
- Problème trouvé et corrigé : Android 17 bloque le réseau local pour les apps qui ciblent l'API 37.

### 10/12/2026 — Backend : corrections et vérification de bout en bout
- Corrigé : faux 401 qui masquaient les vraies erreurs, profil jamais enregistré, champ `strengths`, types de notification de candidature, droits des rôles, secret JWT retiré du code, démarrage possible sans Gemini ni Firebase, délai Gemini mal géré.
- Ajouté : 18 tests d'API sur base H2, port PostgreSQL configurable (`POSTGRES_PORT`).

### Avant le 10/12/2026 — Backend initial (a.gourstane)
Toute l'API décrite dans le README.
