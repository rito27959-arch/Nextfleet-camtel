# Application Android NexFleet

Depuis la 0.12 : interface **Jetpack Compose (Kotlin)**, reprise de l'application libre BikeTrackd (Higor Silva, licence MIT,
voir `THIRD_PARTY.md`) aux couleurs de CAMTEL ; la couche données (`data/`), la collecte GPS de mission (`tracking/`) et les
écrans terrain (bon carburant, plein, panne, contrôle, papiers) restent en Java. Module `domain` partagé avec le serveur
(`services/nextfleet-domain` : jeton de mission, règles de messagerie, profils).

## Construction

```bash
cd apps/android
gradle testDebugUnitTest lintDebug assembleDebug assembleRelease
```

Outils : AGP 9.3.1 (Kotlin intégré, KGP 2.2.10, compilateur Compose 2.2.10), Gradle 9.5.0, compileSdk 37, targetSdk 36,
minSdk 26, Java 17, Compose BOM 2025.06.00. Construit et testé à chaque push par la CI
(job « Android — APK ») ; le lint Android est bloquant.

## Parcours et écrans (0.12)

Lancement animé (emblème qui s'assemble, onde de lumière, reflet) → présentation au premier lancement (4 pages, dont la
promesse « le GPS ne s'allume qu'en mission ») → connexion → accueil à quatre onglets (barre flottante) :

| Onglet | Contenu |
|---|---|
| Missions | Mission en cours en grand (chrono, points envoyés, Conduite / Messages / Terminer), missions à démarrer, historique, actions terrain selon les droits |
| Conduite | Pendant une mission seulement : carte 3D « CAMTEL nuit » (bâtiments, relief, traînée) qui suit le véhicule, compteur à arc, voyants GPS / réseau / batterie, distance, durée, vitesse max. Hors mission : écran « Le GPS est éteint » |
| Messages | Conversations puis fil (bulles, états Envoyé / Distribué / Lu, renvoi sans doublon) |
| Profil | Compte, serveur, état de la collecte, mot de passe, présentation, licences, déconnexion |

Démarrage et clôture demandent le **compteur kilométrique** (facultatif) ; le serveur refuse un relevé qui recule.
Retirés de l'application Android en 0.12 : la carte de flotte des gestionnaires et le catalogue 3D (restent sur le bureau).

## Collecte GPS : quand et comment

1. Le conducteur ouvre une mission **autorisée** et appuie sur Démarrer.
2. La notice d'information (`NOTICE-GPS-v1`) s'affiche ; sans accord, rien ne démarre.
3. L'API vérifie que c'est le conducteur affecté, enregistre l'autorisation de collecte et renvoie un **jeton de mission**
   (HMAC-SHA256, lié à la mission et au téléphone, expire après 12 h par défaut).
4. Un service de premier plan (`foregroundServiceType=location`, notification permanente) collecte les positions GPS et réseau,
   ignore les positions simulées, les chiffre (AES-256-GCM, clé dans l'AndroidKeyStore) dans une base SQLite locale, et les
   envoie par lots toutes les 20 s à la passerelle (`POST /gps/android/fixes`, en-tête `Authorization: Mission <jeton>`).
5. À la clôture, le service s'arrête, le tampon est vidé puis purgé ; la base révoque l'autorisation : toute position
   postérieure est refusée par le serveur.

Hors réseau, les positions restent chiffrées dans le tampon (purge après 7 jours) et partent au retour de la connexion ;
un lot rejoué ne crée pas de doublon (identifiant client unique par position).

## Permissions déclarées

| Permission | Pourquoi |
|---|---|
| `INTERNET`, `ACCESS_NETWORK_STATE` | API et passerelle ; reprise des envois |
| `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` | Positions pendant une mission démarrée |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION` | Collecte visible par notification, uniquement en mission |
| `POST_NOTIFICATIONS` | Notification de collecte (Android 13+) |

Volontairement **absent** : `ACCESS_BACKGROUND_LOCATION`. Aucune collecte hors mission. Autres réglages :
`allowBackup=false`, trafic HTTPS uniquement (clair autorisé seulement vers l'émulateur `10.0.2.2` et `localhost`),
OpenGL ES 3 requis pour la vue 3D.

## Carte en direct

MapLibre Native 13.6.1, style vectoriel OpenFreeMap « liberty » (gratuit, sans clé, attribution OpenStreetMap affichée).
Positions poussées par le canal WebSocket du serveur (`/api/v1/live`, OkHttp, reconnexion progressive), états calculés
par le serveur : en mouvement (vert), à l'arrêt (bleu), signal ancien (gris), à vérifier (orange). Un serveur de tuiles
CAMTEL pourra remplacer OpenFreeMap (constante `MapPage.STYLE`).

## Modèles 3D

Rendu : Filament 1.77.1 (`filament-android`, `gltfio-android`, `filament-utils-android`), fichiers `.glb` non compressés dans l'APK.
Catalogue commun au bureau : `shared/assets3d/catalogue.json` ; licences : `shared/assets3d/LICENCES.md` ; ajout d'un
modèle : `tools/import-3d-model.md`. Seuls les modèles redistribuables sont chargés.

## Ce qui n'est pas encore prouvé

- Essai sur un téléphone physique avec la passerelle et Traccar réels (seuls les tests unitaires et la compilation sont exécutés en CI).
- Comportement des surcouches constructeurs qui arrêtent les services de premier plan (Tecno, Infinix, Xiaomi…) : à mesurer.
- Messagerie en temps réel : l'application interroge l'API REST (le temps réel GPS, lui, passe par WebSocket).
- Taille de l'APK : ~66 Mo (bibliothèques natives MapLibre et Filament pour ARM et x86_64) ; des APK par architecture la réduiraient de moitié.

## Mode production (0.6.0)

- **Serveur** : production par défaut (`https://api-production-a1d8.up.railway.app`), modifiable depuis la connexion ou
  Profil → Serveur. Démonstration hors ligne : sept appuis sur le logo de l'écran de connexion.
- **Mot de passe provisoire** : remplacement imposé à la première connexion (le serveur refuse tout le reste) ;
  changement volontaire depuis le profil.
- **Mon véhicule** (onglet Missions) : demander un bon de carburant, déclarer un plein avec photo du reçu, signaler une
  panne, faire le contrôle avant départ. Chaque saisie est revérifiée par le serveur (droits, solde du bon, compteur).
- **Messagerie** : nouvelle conversation, photos et PDF joints (5 max, 10 Mo chacun), messages reçus en temps réel ;
  les pièces jointes s'ouvrent dans une visionneuse interne et ne quittent pas le cache privé de l'application.
