# Hush

Une télécommande pour Spotify sur Android, avec son propre design.
Spotify joue la musique en fond ; Hush affiche le lecteur, tes playlists, la recherche,
les paroles et un mode voiture, et ajoute un booster de basses et des notes en étoiles.

## Ce qu'il faut

- Un téléphone Android 8 ou plus avec l'appli Spotify (compte **Premium**).
- Une appli Spotify « développeur » à toi (gratuite) : [developer.spotify.com/dashboard](https://developer.spotify.com/dashboard)
  - Redirect URI : `http://127.0.0.1:8888/callback`
  - API : **Web API**
  - En mode développement, Spotify limite l'appli à 5 comptes, à ajouter dans *User Management*.

## Compiler

1. Mets l'identifiant de ton appli Spotify dans `local.properties` (jamais partagé) :
   ```
   spotify.clientId=TON_CLIENT_ID
   ```
2. Ouvre le projet dans Android Studio et lance-le, ou `./gradlew assembleDebug`.

Sur GitHub, la compilation lit l'identifiant dans le secret `SPOTIFY_CLIENT_ID` et publie l'APK
dans les *Releases* à chaque envoi sur `main`.

## Comment ça marche

- **Lecture** : l'API web officielle de Spotify (lancer une playlist au bon son, file d'attente,
  aléatoire, titres likés) + la session média Android de Spotify (lecture, pause, suivant, pochette).
- **Connexion** : OAuth « Authorization Code + PKCE » sur la vraie page de Spotify. Hush ne voit
  jamais ton mot de passe et ne garde que les jetons, sur le téléphone.
- **Basses** : un effet audio Android posé sur la session audio de Spotify.

## Fichiers principaux

- `Player.kt` : le pont vers la session média de Spotify (état, commandes, suivant / précédent).
- `SpotifyApi.kt`, `SpotifyAuth.kt`, `SpotifyPlay.kt` : l'API web, la connexion et la lecture.
- `MusicApi.kt` : les objets communs (sons, playlists, albums) et le cache.
- `ui/` : les écrans (Compose).
