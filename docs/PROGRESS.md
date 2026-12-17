# ProConnect — suivi du projet

Fichier unique de suivi : état du projet, prochaines étapes, choix techniques et historique. On le met à jour à la fin de chaque étape, au lieu de créer un document par étape. La référence technique (API, configuration, lancement) est dans le [README](../README.md).

## État actuel (17/12/2026)

| Partie | État |
|---|---|
| Backend | Fonctionnel et testé (59 tests) : inscription, profil (le sien et celui des autres membres), réseau, offres (détail, modification, suppression, offres du recruteur), candidatures, messagerie temps réel, IA Gemini, notifications FCM. |
| App Android | Connexion, inscription, navigation à 5 onglets, accueil, profil complet. **Offres** : l'étudiant cherche, filtre, postule et suit ses candidatures ; le recruteur publie, modifie et supprime ses offres, voit les candidats et leur profil, accepte ou refuse. Réseau et Messages affichent un écran d'attente. |
| Design | Identité visuelle propre à l'app, thèmes clair et sombre (voir « Design » plus bas). |
| Firebase côté app | App enregistrée dans `proconnect-acca4`, `google-services.json` en local, non commité, pas encore utilisé par le code. |

## Prochaines étapes

1. **Réseau** : recherche de profils, demandes de mise en relation (l'écran de profil d'un autre membre existe déjà).
2. **Messagerie** : conversations, envoi en REST, réception en temps réel (STOMP). Bouton « Envoyer un message » sur le profil d'un candidat.
3. **IA** : analyse du profil, compatibilité avec une offre (sur le détail de l'offre), coach carrière.
4. **Notifications** : plugin `google-services`, Firebase Messaging, enregistrement du token après connexion.

Endpoints backend à ajouter au fil des écrans : pagination des listes, envoi d'une photo de profil, nom du recruteur dans une offre.

À régler en équipe :
- Commiter ou non `google-services.json` avant l'étape des notifications.
- L'app n'a pas encore de tests unitaires pour le profil et les offres (vérification faite à la main dans l'émulateur).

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
- **Profil d'un autre membre** (`GET /profile/{userId}`) : lisible par tout membre connecté, comme la recherche de profils.
- **Éléments du profil** (compétences, expériences, formations) : chacun a un `id`. Les routes de modification et de suppression remplacent la liste entière, pour que Hibernate détecte le changement de la colonne `jsonb`. Un `id` inconnu renvoie 404.

## Historique

### 17/12/2026 — Offres et candidatures
- Fusion des 34 tests backend écrits dans une session parallèle (52 tests).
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
