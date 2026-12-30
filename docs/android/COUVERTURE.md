# Application Android NexFleet — couverture de l'API

État au 29 décembre 2026 (branche `refonte/haute-tension`). Source des routes : les contrôleurs de
`services/nextfleet-api` (`@GetMapping`, `@PostMapping`…). Source des droits : `services/nextfleet-domain`
(`Permission`, `Role`). **Aucune route n'a été inventée** : quand l'API ne permet pas une action, l'application ne la
simule pas avec le serveur, et c'est noté ici.

Le serveur reste le seul juge des droits. L'application masque seulement ce qu'il refuserait, d'après les permissions
de la session (`Session.can`). En mode démonstration, `DemoRepository` et `DemoOps` (`app/.../data/Ops.kt`) appliquent
les mêmes règles sur des données fictives.

## Profils de terrain

| Profil | Permissions utiles sur mobile |
|---|---|
| Conducteur (`DRIVER`) | `vehicle:read`, `mission:drive`, `fuel_order:create`, `fuel_fill:create`, `chat:use`, `booking:request`, `incident:declare` |
| Gestionnaire (`FLEET_MANAGER`) | `mission:manage`, `gps:read`, `fuel_order:approve`, `booking:request`, `booking:approve`, `incident:declare`, `incident:manage`, `fine:manage`, `cost:read`, `chat:use`, `assistant:use`… |
| Maintenance (`MAINTENANCE`) | `vehicle:read`, `maintenance:write`, `maintenance:validate`, `stock:write`, `incident:declare`, `chat:use` |

Légende : **✔** couvert · **◐** partiel · **—** non couvert sur mobile (motif indiqué).

## Session et compte

| Route | Mobile | Remarque |
|---|---|---|
| `POST /api/v1/auth/login` | ✔ | Connexion ; la session (jeton, rôles, jamais le mot de passe) est gardée chiffrée (Keystore, AES-GCM) |
| `GET /api/v1/me` | ✔ | Revalidation au lancement ; 401 → « Session expirée, reconnectez-vous » (identifiant prérempli) ; hors ligne → session gardée |
| `POST /api/v1/auth/logout` | ✔ | Déconnexion volontaire : effacement complet |
| `POST /api/v1/me/password` | ✔ | Après changement : effacement complet, reconnexion |
| `GET /api/v1/app/update` | ✔ | Mise à jour de l'APK |
| `/api/v1/admin/**`, `/api/v1/org-units` | — | Administration : bureau uniquement |

## Missions, suivi, messagerie, assistant

| Route | Mobile | Remarque |
|---|---|---|
| `GET /api/v1/missions` | ✔ | Accueil, Missions |
| `POST /api/v1/missions/{id}/start` · `/finish` | ✔ | Notice GPS, compteur, autorisations Android ; le GPS ne tourne qu'entre les deux |
| `POST /api/v1/missions/{id}/authorize` | ✔ | Gestionnaire (« À valider ») |
| `POST /api/v1/missions` · `/{id}/cancel` | — | Création et annulation de mission : bureau |
| `GET /api/v1/missions/{id}/track` | — | Trajet complet : bureau |
| `GET /api/v1/fleet/live` (+ WebSocket `/api/v1/live`) | ✔ | Vue flotte du gestionnaire |
| `GET /api/v1/fleet/live/status`, `/fleet/trackers` | — | Supervision technique : bureau |
| `/api/v1/conversations/**` | ✔ | Liste, fil, envoi idempotent, lu ; création de conversation non proposée en démonstration |
| `POST /api/v1/files`, `GET /api/v1/files/{id}/content` | ✔ | Reçus, photos de sinistre, justificatifs d'atelier, pièces jointes |
| `POST /api/v1/assistant/ask` | ✔ | Lecture seule |
| `GET/POST /api/v1/assistant/activation` | — | Réglage : bureau |
| `GET /api/v1/notifications`, `POST …/read` | — | Centre de notifications du bureau ; l'app n'émet aucune notification de message (rien n'est promis) |

## Carburant

| Route | Mobile | Remarque |
|---|---|---|
| `GET /api/v1/vehicles`, `GET /api/v1/suppliers` | ✔ | Listes des formulaires |
| `GET /api/v1/fuel-orders` | ✔ | Bon actif, ticket, « À valider » |
| `POST /api/v1/fuel-orders` (+ `/submit`) | ✔ | Demande de bon |
| `POST /api/v1/fuel-orders/{id}/approve` | ✔ | Gestionnaire, valideur distinct du demandeur |
| `POST /api/v1/fuel-fills` | ✔ | Plein, compteur, photo du reçu, clé d'idempotence |
| `POST /api/v1/fuel-orders/{id}/cancel` | — | Annulation de bon : bureau |
| `GET /api/v1/fuel-fills`, `GET /api/v1/vehicles/{id}/consumption` | — | Historique et consommation : bureau (analyses) |
| `POST /api/v1/suppliers` | — | Référentiel : bureau |

## Véhicule : vidange, entretiens, échéances, papiers (nouveau)

| Route | Mobile | Remarque |
|---|---|---|
| `GET /api/v1/oil-changes/status` | ✔ | Prochaine vidange : km restants, date, état (en retard, à prévoir, à jour) |
| `GET /api/v1/oil-changes?vehicleId=` | ✔ | Historique des vidanges |
| `POST /api/v1/oil-changes` | ✔ | « Déclarer une vidange faite » (compteur, huile, litres, filtres, intervalle, montant, garage) — profil **maintenance** (`maintenance:write`) |
| `PUT/DELETE /api/v1/oil-changes/{id}` | — | Correction et suppression motivées : bureau |
| `GET /api/v1/service-plans?vehicleId=` | ✔ | Entretiens prévus (lecture) |
| `POST /api/v1/service-plans`, `/{id}/done`, `/{id}/deactivate`, `/templates` | — | Gestion des plans : bureau |
| `GET /api/v1/vehicles/{id}/due-dates` | ✔ | Échéances (assurance, vignette, visite technique) |
| `GET /api/v1/vehicles/{id}/documents` | ✔ | Papiers du véhicule (lecture) |
| `POST /api/v1/vehicles/{id}/documents` | — | Ajout de papier : bureau (`vehicle:write`) |
| `GET /api/v1/due-dates` | — | Échéancier global : bureau |
| `GET /api/v1/vehicles/{id}/tires`, `POST /api/v1/tire-events` | — | Pneumatiques : bureau |

**Limite de l'API** : la vidange (`OilChangeCreate`) n'a **pas de champ de pièce jointe**. La photo de facture n'est donc
pas proposée sur la vidange seule ; elle se joint à l'ordre d'intervention (`proofFileId`, à la clôture). Ce n'est pas
simulé.

## Atelier : demandes et interventions (nouveau)

| Route | Mobile | Remarque |
|---|---|---|
| `GET /api/v1/maintenance/categories` | ✔ | Types de panne |
| `POST /api/v1/maintenance-orders` | ✔ | « Signaler une panne » (conducteur via `mission:drive`, atelier) — remplace l'ancien écran Java |
| `GET /api/v1/maintenance-orders?open=true` | ✔ | « Mes interventions » (profil maintenance) |
| `POST /api/v1/maintenance-orders/{id}/transition` (+ `If-Match`) | ✔ | Qualifier, démarrer, clôturer (compteur, travaux, coût, justificatif photo ; `maintenance:validate`) |
| `PATCH /api/v1/maintenance-orders/{id}`, planification, garage, annulation | — | Bureau |
| `GET /api/v1/inspection-points`, `POST /api/v1/inspections` | ✔ | Contrôle avant départ (écran Java existant) |
| `GET /api/v1/inspections` | — | Historique des contrôles : bureau |
| `/api/v1/parts/**` | — | Magasin de pièces : bureau |

**Limite de l'API** : `GET /maintenance-orders` renvoie les interventions du périmètre, sans filtre « affectées à moi ».
« Mes interventions » liste donc les interventions **ouvertes** du périmètre de l'atelier.

## Sinistres, amendes, réservations (nouveau)

| Route | Mobile | Remarque |
|---|---|---|
| `GET /api/v1/incidents` | ✔ | Le conducteur voit ce qu'il a déclaré ou ce qui le concerne ; le gestionnaire, le périmètre |
| `POST /api/v1/incidents` | ✔ | Déclaration : nature, gravité, lieu, récit, blessés, tiers, constat, véhicule roulant, jusqu'à 6 photos (`purpose=INCIDENT`) |
| `POST /api/v1/incidents/{id}` | — | Instruction (expertise, assurance, clôture) : bureau (`incident:manage`) |
| `GET /api/v1/fines` | ✔ | Conducteur : ses contraventions ; gestionnaire : le parc. Reste à payer, échéances, retards |
| `POST /api/v1/fines`, `/{id}/status`, `GET /fines/driver-at` | — | Enregistrement et suivi : bureau (`fine:manage`). Le paiement ne se fait pas dans l'app |
| `GET /api/v1/bookings?mine=true` | ✔ | Mes réservations et leur décision |
| `GET /api/v1/bookings/availability` | ✔ | Véhicules libres sur le créneau choisi |
| `POST /api/v1/bookings` | ✔ | Demande de réservation (`booking:request`) |
| `POST /api/v1/bookings/{id}/cancel` | ✔ | Annulation motivée de sa demande |
| `POST /api/v1/bookings/{id}/decision`, `/handover`, `/return` | — | Validation et remise des clés : bureau (`booking:approve`) |

## Pilotage (bureau uniquement)

`/api/v1/dashboard`, `/api/v1/costs/**`, `/api/v1/budget-lines/**`, `/api/v1/analytics/**`, `/api/v1/reports/**`,
`/api/v1/anomalies/**`, `/api/v1/drivers/**`, `POST/PATCH /api/v1/vehicles/**`, `/api/v1/admin/**` : non couverts sur
mobile (tableaux, exports, référentiels et administration).
