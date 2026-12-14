# Journal d'avancement

Ce fichier suit l'état du projet étape par étape, pour que chacun (et la prochaine session de travail) sache où on en est. Ajoutez une entrée en haut à chaque étape terminée.

- Les **choix techniques** et leurs raisons sont dans [DECISIONS.md](DECISIONS.md).
- La **référence du backend** (API, configuration) est dans le [README](../README.md) principal.
- Le **démarrage de l'app Android** est dans [android/README.md](../android/README.md).
- Les **documents de conception** de chaque étape sont dans [design/](design/).

## État actuel (14/12/2026)

| Partie | État |
|---|---|
| Backend | Fonctionnel et testé (inscription, profil, réseau, offres, candidatures, messagerie, IA Gemini, notifications FCM). Il manque quelques endpoints pour l'app (voir plus bas). |
| App Android | Connexion, inscription et accueil provisoire, branchés au vrai backend. Les autres écrans restent à faire. |
| Firebase côté app | App enregistrée dans `proconnect-acca4`, `google-services.json` présent en local, pas encore intégré au code. |

## Prochaines étapes

1. **Navigation principale** après connexion (barre du bas), qui remplace l'accueil provisoire.
2. **Profil** : affichage et modification (compétences, expériences, formation).
3. **Offres et candidatures** : liste, publication (recruteur), candidature (étudiant), suivi.
4. **Réseau** : recherche d'utilisateurs, demandes de connexion.
5. **Messagerie** : conversations, envoi en REST, réception en temps réel (STOMP).
6. **IA** : analyse de profil, matching avec une offre, coach carrière.
7. **Notifications** : plugin `google-services`, Firebase Messaging, enregistrement du token après connexion.

Endpoints backend à ajouter au fil des écrans : profil d'un autre utilisateur, détail d'une offre, « mes offres publiées », modification et suppression des offres et des éléments du profil, pagination, envoi d'avatar.

## Historique

### 14/12/2026 — App Android : connexion, inscription, accueil
- Conception : [design/2026-12-14-android-auth.md](design/2026-12-14-android-auth.md), plan : [design/2026-12-14-android-auth-plan.md](design/2026-12-14-android-auth-plan.md).
- Couche réseau (Retrofit), session mémorisée (DataStore), écrans Compose, navigation, ViewModels.
- 16 tests unitaires (dépôt avec faux serveur, ViewModels).
- Essai réel dans l'émulateur avec le backend : inscription étudiant et recruteur, session gardée au redémarrage, déconnexion, mauvais mot de passe, champs vides, backend arrêté, compte supprimé (token refusé → retour à la connexion). Tout passe.
- Problème trouvé et corrigé : Android 17 bloque l'accès au réseau local pour les apps qui ciblent l'API 37. L'app debug demande maintenant la permission « appareils à proximité » au premier lancement (voir DECISIONS.md).

### 10/12/2026 — Backend : corrections et vérification de bout en bout
- Corrigé : faux 401 qui masquaient les vraies erreurs, profil jamais enregistré, champ `strengths`, types de notification de candidature, droits des rôles, secret JWT retiré du code, démarrage possible sans Gemini ni Firebase, délai Gemini mal géré (500 au lieu de 503).
- Ajouté : 18 tests d'API sur base H2 en mémoire, port PostgreSQL configurable (`POSTGRES_PORT`).
- Vérifié avec la vraie base, le vrai Gemini et Firebase.

### Avant le 10/12/2026 — Backend initial (a.gourstane)
Toute l'API décrite dans le README principal.
