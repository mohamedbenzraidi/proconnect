# Android — Connexion, inscription et session

Statut : validé le 2026-12-14.

## Pourquoi
Première version utilisable de l'app : un utilisateur s'inscrit ou se connecte avec le vrai backend et arrive sur un écran d'accueil. Les écrans suivants (profil, offres, réseau, messagerie, IA) s'appuieront sur ce socle : client HTTP, session JWT et navigation.

## Objectifs
- Écran **Connexion** : email et mot de passe → `POST /api/v1/auth/login`.
- Écran **Inscription** : prénom, nom, email, mot de passe (8 caractères minimum), rôle Étudiant ou Recruteur → `POST /api/v1/auth/register`.
- Écran **Accueil** provisoire : « Bonjour {prénom} », le rôle (lu par `GET /api/v1/profile/me`, car le login ne le renvoie pas), et un bouton **Se déconnecter**.
- La session est mémorisée : au lancement suivant, l'app ouvre directement l'accueil.
- Un 401 sur un appel authentifié (token expiré au bout de 24 h, ou invalide) vide la session et ramène à la connexion.
- Les erreurs du backend sont affichées : le `message` de `ErrorResponse`, et les `fieldErrors` sous le champ concerné. Les erreurs réseau ont un message clair.
- Interface en français.

## Hors périmètre
Firebase et les notifications, les autres écrans, le rafraîchissement du token (le backend ne le permet pas), le mode hors ligne.

## Approches envisagées
| Approche | Pour | Contre |
|---|---|---|
| **Retrofit + kotlinx.serialization, DataStore, Navigation Compose, ViewModel par écran, injection manuelle** (retenue) | Standard Android actuel, peu de dépendances, facile à lire pour l'équipe | L'injection manuelle devra peut-être évoluer vers Hilt quand les écrans se multiplieront |
| Même pile avec Hilt | Injection automatique, adaptée à une grosse app | Configuration et concepts en plus, disproportionnés pour 3 écrans |
| Ktor client à la place de Retrofit | Multiplateforme | Moins répandu sur Android, l'équipe aura moins de ressources |

## Décisions
- **Configuration réseau** : l'URL du backend est un champ `BuildConfig` (`http://10.0.2.2:8080/api/v1/` en debug). Le HTTP non chiffré n'est autorisé que pour le debug, via une configuration de sécurité réseau propre à la variante debug. La permission `INTERNET` est ajoutée.
- **Session** : le token, l'id, l'email, le prénom et le nom sont stockés dans DataStore (Preferences). Un intercepteur OkHttp ajoute `Authorization: Bearer` ; sur un 401 d'une requête authentifiée, la session est effacée et la navigation revient à la connexion.
- **Structure** : `data/` (API, DTO, dépôts, session), `ui/<écran>/` (Screen + ViewModel), `navigation/`, et un `AppContainer` créé dans une classe `Application`.
- **Tests** : tests unitaires JVM des ViewModels (fakes) et du dépôt/API avec MockWebServer.

## Laissé à l'implémentation
Mise en page détaillée, validation locale simple avant l'envoi (champs vides, format d'email), libellés exacts.
