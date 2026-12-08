# État réel d'avancement — version 0.13.0 (gestion de parc complète, console bureau)

**8 décembre 2026.** Ce document distingue ce qui a été exécuté et vérifié de ce qui est seulement écrit.
Aucune autorisation CAMTEL, aucun avis DSIR ou DS et aucune mise en production ne sont revendiqués.

## Ce qui fonctionne réellement (preuves exécutées)

Toutes les lignes marquées **CI** sont rejouées à chaque push par GitHub Actions (`.github/workflows/ci.yml`) ; les
résultats sont lisibles dans l'onglet Actions (annotations « bilan »).

| Élément | Où | Résultat obtenu |
|---|---|---|
| Migrations V1–V11 sur PostgreSQL 16 + PostGIS 3.4 | CI + `infra/db/tests/run_db_tests.sh` | Appliquées sur base vierge |
| Tests d'intégrité de la base | idem | **83 tests réussis** (V11 : réservations, sinistres, amendes, stock, plans) + concurrence CAR-01 (un seul plein accepté sur deux simultanés). V9 : fichiers privés, pièces jointes du chat (5 max, déposées par l'expéditeur), notifications lues, mot de passe provisoire |
| Noyau métier Java 21 | CI (Maven) + `tools/build-offline.sh` | **42 tests** |
| API Spring Boot | CI (Maven, Testcontainers PostGIS) | **9 tests d'intégration** : parcours de production sur instance vide, lot 1, scénario lot 2 ci-dessous, **temps réel** (point accepté → WebSocket filtré par droits, autre entité exclue, carte de flotte calculée par PostGIS) et **amorçage DEMO** (comptes fictifs, simulateur visible sur la carte) |
| Passerelle GPS Traccar | CI | **10 tests** dont 5 de bout en bout sur PostgreSQL ; l'écho d'un point relayé à Traccar n'est jamais stocké deux fois |
| Messagerie temps réel (WebSocket pilote) | CI | **4 tests** de bout en bout avec de vrais clients WebSocket |
| Client bureau JavaFX | CI + hors ligne | **24 tests** (client HTTP lot 2, catalogue 3D, projection Web Mercator de la carte) ; écran **Suivi GPS** en direct |
| Paquet **DEB** | CI (ubuntu-22.04) | Produit par jpackage (~38 Mo), **installé**, **application lancée** sous Xvfb (23 écrans du parcours de démonstration capturés par l'application installée), puis désinstallée proprement |
| Paquets **Windows** | CI (windows-2022) | MSI (recommandé), ZIP portable et EXE produits par jpackage + WiX. Non signés. **MSI installé, application installée lancée (26 écrans capturés) puis désinstallée ; version portable lancée sans installation**, à chaque exécution |
| Application **Android** | CI | Compilation, **lint bloquant**, **4 tests unitaires** ; APK ~66 Mo (MapLibre + Filament natifs) ; onglet **Carte** MapLibre en direct ; permissions vérifiées dans l'APK (aapt2) : pas de localisation en arrière-plan |
| **Pile d'hébergement complète** | CI (`tools/smoke-stack.sh`) | Les 3 images Docker démarrent avec PostGIS via le kit CAMTEL : carte de flotte alimentée, mission démarrée par le conducteur, lot Android accepté, relais Traccar **sans doublon**, téléphone **déclaré automatiquement dans Traccar**, position refusée après clôture |
| Images Docker | CI → GHCR | `ghcr.io/rito27959-arch/nexfleet-{api,gps-gateway,traccar}:<version>` et `:latest` publiées à chaque version |
| Contrats OpenAPI | CI | `openapi.yaml` et `openapi-lot2.yaml` (0.3.0, alignés sur l'implémentation) valides |
| **Refonte « Liquid Glass teinté » (iOS 26)** | CI + `docs/RECHERCHE_DESIGN_IOS26.md` | Bureau et Android redessinés écran par écran (verre teinté sur la navigation seulement, capsules, rayons concentriques, typographie iOS, alertes iOS 26, réglage « Réduire la transparence »). Contrastes du verre au pire cas vérifiés par `tools/check_contrast.py` ; captures bureau dans `docs/design-reference/captures-v2-ios26/` ; captures Android prises sur émulateur (Pixel 7, API 34) par la CI, branche `captures-android` |
| Captures | `tools/screenshots.sh` | Lot 2 : 22 captures + 2 GIF, dont `23-catalogue-3d.png` (rendu 3D JavaFX réel) |

### Refonte à la charte CAMTEL (0.12.0)

- **Bleu CAMTEL estimé** : CAMTEL ne publie ni valeur hexadécimale ni police. Le bleu `#0057B8` (vif `#1F7AE0`, cyan `#2BB3F3`, nuit `#0B2447`) est une estimation, réglable en un seul endroit par plateforme : bloc « CHARTE CAMTEL » de `nextfleet.css` + `ui/Brand.java` (bureau), `res/values/colors.xml` + `Ui.java` (Android). Aucune validation de la charte par CAMTEL n'est revendiquée.
- **Logo CAMTEL** : jamais redessiné. Emplacement prévu pour le fichier officiel (`brand/camtel-logo.png`, `camtel-logo-blanc.png` ; Android `res/drawable/camtel_logo_blanc.png`) ; tant qu'il manque, le mot « CAMTEL » s'affiche en texte. Voir `brand/LISEZMOI.txt`.
- Bureau : barre latérale bleu nuit avec sélection en gélule lumineuse, boutons en dégradé bleu, bandeau de marque sur le tableau de bord, écran de lancement et panneau de connexion animés (itinéraires et comètes lumineuses, `RouteField` : décoratif, aucune donnée réelle ; image fixe si « réduire les animations »), traces GPS lumineuses cyan → bleu, thème sombre bleu nuit. Vérifié par le parcours de captures (lots 1 et 2, 60 écrans) ; sélection dans `docs/design-reference/captures-v4-camtel/`.
- Android : palette, boutons principaux en dégradé, écran de lancement en dégradé, bandeau animé sur l'écran de connexion (`RouteFieldView`, fixe si les animations du système sont coupées). Compilé par la CI ; **pas de capture Android vérifiée dans cette version**.

### Cartes 3D, suivi GPS et messagerie redessinés, nouvelle application Android (0.12.0)

- **Carte 3D** (`shared/map3d`, MapLibre GL JS 5.24.1) : style original « CAMTEL nuit » — bâtiments extrudés, relief (Terrain
  Tiles AWS), ciel, routes lumineuses — sur les tuiles OpenFreeMap (OpenStreetMap), sans clé ni abonnement. Rendu **vérifié
  par captures réelles** dans la CI (workflow `carte-3d-captures`, branche `captures-3d` : Yaoundé, Douala, relief de l'Ouest).
- **Bureau** : Chromium intégré (JCEF via jcefmaven 152.0.6, rendu hors écran recopié dans JavaFX), bascule 2D / 3D sur le
  suivi GPS, vol de caméra vers le véhicule choisi ; bibliothèques Chromium embarquées dans l'installateur (plus lourd
  d'environ 100 à 150 Mo), aucun téléchargement au lancement ; si Chromium ne démarre pas, la carte 2D reste affichée.
  Carte 2D « nuit » avec fond vectoriel embarqué du Cameroun (Natural Earth, domaine public) utilisable hors ligne.
  Vérification : captures 21d/21f/21g du parcours lot 2 de l'application **installée** (DEB, CI) sur la branche
  `captures-bureau`. **Non vérifié** : rendu 3D sur un poste Windows réel et sur une carte graphique ancienne.
- **Messagerie** bureau : bulles groupées, avatars, saisie flottante, arrivée animée des messages.
- **API** : kilométrage facultatif au démarrage et à la clôture d'une mission (`odometerKm`), relevé `SAISIE` refusé s'il
  recule ; test d'intégration.
- **Android** : nouvelle interface Jetpack Compose (reprise de BikeTrackd, MIT) : lancement animé, présentation, connexion,
  missions (kilométrage), conduite (carte 3D + compteur, uniquement pendant une mission), messages, profil. La couche données
  et la collecte GPS de mission (service de premier plan, chiffrement, envoi par lots) sont inchangées. Retirés : carte de
  flotte des gestionnaires et catalogue 3D sur Android. Captures sur émulateur : branche `captures-android`.

### Mise à jour automatique et kilométrage (0.11.0)

- Kilométrage modifiable depuis « Modifier le véhicule » : `PATCH /vehicles/{id}` avec `odometerKm` ajoute un relevé `SAISIE` daté, motif en justification (l'ancien relevé reste). Test d'intégration.
- `GET /api/v1/app/update` (public) : version du serveur (build-info Maven) et liens des paquets de cette version (`NF_UPDATE_BASE_URL`, `NF_UPDATE_ANDROID_APK`). Test d'intégration.
- Bureau : vérification au démarrage et à la connexion ; Windows (MSI par utilisateur, `--win-upgrade-uuid` fixe) : `msiexec /i … /passive` puis relance ; Ubuntu : `pkexec apt-get install` puis relance ; version portable : lien de téléchargement. Tests unitaires (comparaison de versions, mode d'installation) ; fenêtre vérifiée en capture (36). **Non vérifié en conditions réelles** : l'installation MSI par-dessus une version installée sur un poste Windows CAMTEL, et `pkexec` sur un poste Ubuntu de bureau.
- Android : téléchargement de l'APK puis installateur système (`REQUEST_INSTALL_PACKAGES`, FileProvider limité au dossier des mises à jour). Inactif tant que `NF_UPDATE_ANDROID_APK` n'est pas renseigné : il faut des APK signés avec une clé stable (secrets `NF_KEYSTORE_*` de la CI).

### Corrections et suppressions (0.10.0)

- API : `PATCH /vehicles/{id}` accepte l'immatriculation (unicité vérifiée, 409 si doublon) ; `POST /vehicles/{id}/restore` ; `PUT` et `DELETE /oil-changes/{id}` (relevé kilométrique de la vidange corrigé ou supprimé avec elle) ; `PUT` et `DELETE /vehicle-documents/{id}` ; `PATCH /maintenance-orders/{id}` tant que l'intervention n'est ni clôturée ni annulée. Motif obligatoire, audit avant / après. Test d'intégration (droits, motifs, doublon, restauration, intervention clôturée refusée).
- Bureau : bouton « Modifier » de la fiche véhicule (et « Archiver ce véhicule… »), filtre « Archivés » et « Restaurer », vidanges cliquables (écran Vidanges, atelier, historique du véhicule), documents modifiables, conducteurs modifiables et archivables, interventions ouvertes modifiables. Captures 35g et 35h.
- Volontairement non supprimables : véhicule (archivage), plein de carburant (anti-fraude, déclencheur en base), journal d'audit.

### Directions, vidanges et exports PDF (0.9.0)

- **Direction et site** de chaque véhicule (colonne `vehicle.direction` déjà remplie par la reprise de `parc.db`) : lus, créés, corrigés avec motif (`PATCH /api/v1/vehicles/{id}`), liste `GET /api/v1/vehicles/directions`, filtre `?direction=` ; recherche aussi sur direction et site. Test d'intégration.
- **État des vidanges** `GET /api/v1/oil-changes/status` : en retard, à prévoir (≤ 1 000 km ou ≤ 30 j), à jour, aucune, intervalle non renseigné. Écran bureau « Vidanges » (filtre par direction et par état, barre d'usure de l'intervalle, historique, saisie). Vérifié par le parcours de captures (35-*).
- **Exports PDF** de tous les rapports (`/api/v1/reports/{code}.pdf`), sans bibliothèque externe (`PdfReport`, noyau métier) : A4 paysage, en-tête période / direction / auteur, totaux des montants et des litres, pagination. Filtres `direction` et `vehicleId`, format journalisé dans l'audit. Tests unitaires (structure, table xref, accents, coupure) et d'intégration (11 rapports).
- Non vérifié : rendu des PDF dans Adobe Reader sur un poste CAMTEL (vérifié avec poppler/qpdf ici).

### Refonte « NexFleet Pro » (0.8.0)

Fondée sur une recherche documentée (leaders du marché, apps iOS primées) : [`RECHERCHE_REFERENCE_MARCHE.md`](RECHERCHE_REFERENCE_MARCHE.md).

| Élément | Preuve |
|---|---|
| Bureau : accueil « À traiter » (documents expirés ou proches, permis, demandes d'atelier, véhicules immobilisés, bons à valider, missions à autoriser), classé par urgence, motif et action en un clic | Compilation, parcours de captures (clair et sombre) |
| Score de santé par véhicule (0–100) avec ses motifs ; santé de la flotte et véhicules les plus fragiles ; anneau dans la liste | Idem ; barème documenté dans `Health.java` |
| Fiche véhicule 360° pleine page : identité, santé, chiffres clés, échéances, historique unifié (interventions, vidanges, pleins) | Idem |
| Navigation regroupée Opérations · Parc · Pilotage ; palette neutre à un seul accent, texte renforcé | Idem ; contrastes vérifiés (`tools/check_contrast.py`) |
| Android : carte de mission selon la phase (compte à rebours, temps écoulé à la seconde, trajet animé, compteurs de positions en chiffres fixes), tuiles terrain, écran « Papiers du véhicule », 4 onglets pour le conducteur | Compilation, lint et recette émulateur en CI ; **à éprouver sur un vrai téléphone** |

### Performance et finitions (0.7.0)

| Élément | Preuve |
|---|---|
| Réponses JSON compressées (gzip) et revalidées par ETag (304 sans corps) | `tools/smoke-stack.sh` contre les vraies images Docker (en-tête `Content-Encoding: gzip`, 304 sur `If-None-Match`) ; test d'intégration : 304 sans corps, droits revérifiés (401 sans jeton malgré l'ETag), aucun ETag sur une écriture, `Cache-Control: no-store` conservé |
| Administrateur d'amorçage obligé de changer son mot de passe en PRODUCTION | `ProductionBootstrapIntegrationTest` (PostGIS réel) ; s'applique aussi au compte `admin` déjà créé sur Railway tant qu'il n'a pas choisi son mot de passe |
| Bureau : appels réseau en parallèle sur fils virtuels, réaffichage instantané des écrans déjà vus puis actualisation silencieuse, cache vidé à chaque modification et à la déconnexion | Compilation + parcours de captures |
| Bureau : recherche universelle Ctrl+K (écrans, véhicules, conducteurs, missions ; clavier ↑ ↓ ↵ Échap ; correspondance surlignée ; récents), fondu enchaîné entre écrans, défilement fluide à la molette, raccourcis Ctrl+1…9 / Ctrl+R / Ctrl+,, fenêtre et thème mémorisés | Captures `34-recherche-universelle*.png` |
| Android : transitions iOS (pages qui glissent, formulaires qui montent), capsule d'onglet qui glisse en ressort, appui qui enfonce, retours haptiques (onglet, succès, refus), secousse sur erreur, tirer pour actualiser, squelettes de chargement, états vides illustrés, bulles de message qui apparaissent comme iMessage | Compilation, lint et recette émulateur en CI ; **sensations haptiques non vérifiables sur émulateur** (vrai téléphone requis) |
| Android : dernières données affichées instantanément et consultables hors connexion (bandeau « Hors connexion · données du … ») ; stockage privé de l'application, effacé à la connexion et à la déconnexion | Compilation en CI ; **comportement hors connexion à essayer sur un vrai téléphone** |

### Mode production (0.6.0)

| Élément | Preuve |
|---|---|
| **Serveur de production en ligne** (Railway, projet `nexfleet-camtel`) | API `https://api-production-a1d8.up.railway.app` et passerelle GPS `https://gps-gateway-production.up.railway.app` répondent `{"status":"UP"}` ; journaux : migrations V1–V9 appliquées, « environnement déclaré PRODUCTION », administrateur technique `admin` créé, compte de service Traccar créé. Base PostGIS et Traccar sur volumes persistants. **Aucune donnée de démonstration en production** |
| Parcours complet sur instance vide (`ProductionFlowIntegrationTest`) | CI, PostGIS réel : admin → entité → comptes à mot de passe provisoire (toute autre route refusée tant qu'il n'est pas changé, code `PASSWORD_CHANGE_REQUIRED`) → droits (pas d'auto-attribution) → véhicule, conducteur, permis, affectation → document avec fichier privé (PDF/JPEG/PNG/WebP vérifiés par signature, 10 Mo max) → échéances et notifications → entretien (demande → qualification → clôture avec visa) → bon de carburant validé par un tiers, plein avec reçu → coûts / budget importé → rapports CSV (export tracé) → chat avec pièce jointe et poussée temps réel aux seuls participants |
| Bureau : tous les écrans branchés sur l'API | Entretiens (atelier et gestionnaire), Carburant, Coûts et budget, Rapports, Échéances, Conducteurs, Missions (créer, autoriser, annuler), Véhicules (fiche, documents, affectation), Comptes (création, droits, réinitialisation), Messages (nouvelle conversation, pièces jointes, temps réel), Mot de passe, choix du serveur. Plus aucun écran « À venir ». Démonstration seulement avec `--demo` |
| Android : terrain en production | Serveur de production par défaut ; démonstration cachée (7 appuis sur le logo). Mot de passe provisoire imposé, demande de bon et plein avec photo du reçu, signalement de panne, contrôle avant départ, messagerie avec pièces jointes (visionneuse photo/PDF intégrée) et temps réel |

Scénario lot 2 de l'API (`MissionChatAssistantIntegrationTest`), exécuté sur PostGIS réel :
création réservée au gestionnaire → autorisation par ce même gestionnaire (auditée) → refus aux autres profils et hors périmètre → cloisonnement Douala/Yaoundé →
démarrage refusé au gestionnaire et avec une notice inconnue → démarrage par le conducteur avec **jeton de mission
vérifié** (signature, mission) → second démarrage refusé → message envoyé deux fois sans doublon → états Envoyé, Distribué,
Lu → conversation refusée à un non-participant et à l'auditeur → clôture → assistant désactivé par défaut, activation refusée
au gestionnaire et avec un signataire identique, puis acceptée → question chiffrée, demande d'écriture refusée, conducteur
sans droit refusé → comptes réservés à l'admin, journal lisible par l'auditeur, **chaîne vérifiée intacte par le serveur**.

## Ce qui est écrit mais pas encore prouvé

| Élément | Statut | Condition pour le déclarer livré |
|---|---|---|
| Collecte GPS sur un vrai téléphone | Code compilé et testé unitairement ; jamais exécuté sur un appareil | Essai terrain : téléphone + passerelle + API, positions reçues pendant la mission et refusées après |
| Boîtier GPS véhicule via Traccar | Traccar 6.16 réel exécuté en CI (relais, déclaration d'appareil) ; aucun boîtier physique | Un boîtier configuré sur le port de son protocole, position reçue |
| Vue 3D (Filament) Android | Compilée, lint vert. **Carte MapLibre et tous les autres écrans observés sur émulateur** (Pixel 7, API 34, captures en CI). La vue 3D, elle, fige l'émulateur du runner : sans GPU, son rendu passe par SwiftShader et la capture revient vide | Capture sur un vrai téléphone OpenGL ES 3 |
| Fond de carte du bureau | Tuiles OpenStreetMap (usage modéré) ; non observé ici (réseau fermé), repères hors ligne affichés | Serveur de tuiles CAMTEL ou contrat d'usage |
| Poste Windows CAMTEL | Installation et lancement prouvés en CI (Windows Server 2022) | Connexion depuis un poste CAMTEL réel (antivirus, proxy) |
| Recette métier par CAMTEL | Routes prouvées par les tests d'intégration ; serveur de production joignable ; aucune recette par les utilisateurs CAMTEL | Saisie réelle d'une entité, de ses véhicules et comptes, puis une semaine d'usage |
| Kit CAMTEL avec HTTPS (Caddy) | Pile éprouvée en CI sans Caddy (ports locaux) | Installation sur un serveur CAMTEL avec ses noms DNS |

## Ce qui n'est pas commencé

Fédération des comptes (OIDC / annuaire RH : les comptes sont créés par l'administrateur), photo / détourage / reconnaissance
de véhicule, modèle de langage local pour l'assistant (moteur de règles `RULES_FR_V1`), envoi de notifications par SMS ou
courriel (elles sont affichées dans l'application), signature de code Windows, APK signé avec la clé CAMTEL, nom de
domaine CAMTEL pour le serveur.

## Décisions attendues

| Décision | Qui | Impact |
|---|---|---|
| Clé de signature Android et certificat de signature Windows | DSIR | APK et EXE de production |
| Serveur de tuiles (interne ou OpenStreetMap selon licence) | DSIR | Fond de carte des écrans Missions |
| Seuils GPS (précision, saut, arrêt, « en direct ») | Métier + DS | Remplacent `TrackPolicy.demoDefaults()` |
| Texte de la notice d'information GPS (`NOTICE-GPS-v1`) | DS + juridique | Affichée avant chaque démarrage de mission |
| Validation de sécurité de l'assistant | DS / RSSI | Référence exigée pour l'activer |
| Durée de vie du jeton de mission (12 h par défaut) | DS | `NF_MISSION_TOKEN_TTL` |

## Prochaines étapes proposées, dans l'ordre

1. L'administrateur se connecte avec le compte `admin`, change son mot de passe, crée les entités et les comptes.
2. Essai terrain : un téléphone Android démarre une mission et apparaît en direct sur le bureau et la carte mobile.
3. Boîtier GPS véhicule raccordé à Traccar.
4. Nom de domaine CAMTEL, sauvegardes de la base hors Railway, signature des paquets avec les clés CAMTEL.

### Autorisation des missions (0.7.2)

Le gestionnaire de flotte peut créer puis autoriser sa propre mission depuis sa fiche. La création reste un brouillon : le bouton **Autoriser** enregistre une décision explicite avec son auteur et sa date. Les autres profils ne peuvent ni créer ni autoriser une mission ; le périmètre organisationnel reste contrôlé. Seul le conducteur affecté démarre ensuite la mission et sa collecte GPS. Les brouillons déjà présents bénéficient du correctif serveur, sans migration ni réimport.
