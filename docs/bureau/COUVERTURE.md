# Bureau NexFleet : couverture de l'API

Ce document met en regard les **128 routes** de `services/nextfleet-api` (relevées le 29/12/2026 dans les contrôleurs `@RestController`) et l'application bureau `apps/desktop-javafx`.
Pour chaque route, il indique l'écran qui l'utilise et son état.
Aucune route serveur n'a été inventée : la dernière section liste les manques d'API constatés.

Légende :
- **✔** : utilisée par le bureau.
- **✚** : ajoutée dans cette passe.
- **◌** : non utilisée, volontairement (la raison est indiquée).

L'accès au client HTTP passe par `data/HttpFleetGateway.java` et `data/HttpParcGateway.java`.
La démonstration hors ligne (`DemoFleetGateway`, `DemoParc`, `DemoProduction`) applique les mêmes règles de validation que le serveur.

## Identité, administration, audit

| Route | Écran bureau | État |
|---|---|---|
| `POST /api/v1/auth/login`, `POST /api/v1/auth/logout` | Connexion, Déconnexion | ✔ |
| `POST /api/v1/me/password` | Changement de mot de passe (premier accès, Réglages) | ✔ |
| `GET /api/v1/me` | — | ◌ La session est rendue par `auth/login` ; aucun rafraîchissement de profil en cours de session. |
| `GET /api/v1/admin/roles`, `GET/POST /api/v1/admin/users`, `…/{id}/status`, `…/{id}/password-reset` | Réglages › Comptes et rôles | ✔ |
| `GET/POST /api/v1/admin/users/{id}/grants`, `…/grants/{grantId}/revoke` | Comptes et rôles › habilitations | ✔ |
| `POST /api/v1/admin/users/{id}/driver`, `…/driver/unlink` | Comptes et rôles › lien conducteur | ✔ |
| `GET /api/v1/org-units`, `POST /api/v1/admin/org-units` | Comptes et rôles › Nouvelle entité | ✔ |
| `GET /api/v1/admin/audit`, `GET /api/v1/admin/audit/verify` | Réglages › Journal d'audit (chaîne vérifiée) | ✔ |
| `GET /api/v1/app/update` | Mise à jour automatique (`Updater`) | ✔ |

## Parc : véhicules, conducteurs, documents, échéances

| Route | Écran bureau | État |
|---|---|---|
| `GET /api/v1/vehicles`, `GET /api/v1/vehicles/directions`, `GET /api/v1/vehicles/{id}` | Parc › Véhicules, fiche 360°, Ctrl K | ✔ |
| `POST /api/v1/vehicles`, `PATCH /api/v1/vehicles/{id}` | Nouveau véhicule, Corriger | ✔ |
| `POST /api/v1/vehicles/{id}/archive`, `…/restore` | Fiche véhicule | ✔ |
| `POST /api/v1/vehicles/{id}/assignment` | Fiche véhicule › Documents et affectation | ✔ |
| `GET /api/v1/vehicles/{id}/documents`, `POST …/documents`, `PUT/DELETE /api/v1/vehicle-documents/{id}` | Fiche véhicule › documents | ✔ |
| `POST /api/v1/files`, `GET /api/v1/files/{id}/content` | Pièces jointes (documents, sinistres, messages) | ✔ |
| `GET /api/v1/files/{id}` | — | ◌ Les métadonnées arrivent déjà avec l'objet parent. |
| `GET /api/v1/drivers`, `GET /api/v1/drivers/{id}`, `POST /api/v1/drivers`, `PATCH /api/v1/drivers/{id}` | Parc › Conducteurs | ✔ |
| `POST /api/v1/drivers/{id}/licenses`, `…/archive`, `GET /api/v1/drivers/accounts`, `POST /api/v1/drivers/from-account` | Conducteurs | ✔ |
| `GET /api/v1/due-dates`, `GET /api/v1/vehicles/{id}/due-dates` | Planning › Échéances, fiche 360°, « À traiter » | ✔ |
| `GET /api/v1/vehicles/{id}/consumption` | **Fiche 360° › carte « Consommation »** (plein-à-plein, explication si données insuffisantes) | ✚ |
| `GET /api/v1/vehicles/{id}/tires`, `POST /api/v1/tire-events` | **Fiche 360° › carte « Pneumatiques »** (positions et état ; montage, contrôle, permutation, démontage, remplacement) | ✚ |

## Atelier : interventions, vidanges, préventif, contrôles, magasin

| Route | Écran bureau | État |
|---|---|---|
| `GET /api/v1/maintenance/categories`, `GET/POST /api/v1/maintenance-orders`, `GET …/{id}` | Atelier › Interventions | ✔ |
| `POST /api/v1/maintenance-orders/{id}/transition`, `PATCH /api/v1/maintenance-orders/{id}` | Interventions (qualifier, planifier, clôturer, corriger) | ✔ |
| `GET /api/v1/oil-changes/status` | Atelier › Vidanges › état par véhicule (km restants ou dépassés, date, barre d'intervalle) | ✔ |
| `GET /api/v1/oil-changes` | Vidanges › historique, fiche 360° | ✔ |
| `POST /api/v1/oil-changes` | **Saisie complète** : filtres, huile de boîte, liquide de refroidissement, lave-glace, intervalles km et mois, coût, garage, **intervention liée** (le coût est alors porté par l'ordre, règle du serveur) | ✔ ✚ |
| `PUT /api/v1/oil-changes/{id}`, `DELETE /api/v1/oil-changes/{id}` | Historique › Corriger ou Supprimer (motif obligatoire) | ✔ |
| `GET/POST /api/v1/service-plans`, `GET …/templates`, `POST …/{id}/done` | Atelier › Préventif | ✔ |
| `POST /api/v1/service-plans/{id}/deactivate` | **Préventif › fiche programme › Désactiver** | ✚ |
| `GET /api/v1/inspection-points`, `GET/POST /api/v1/inspections` | **Atelier › Contrôles** : historique, détail point par point, saisie au bureau ; chaque défaut ouvre une demande d'intervention côté serveur | ✚ |
| `GET/POST /api/v1/parts`, `GET/POST /api/v1/parts/{id}/movements` | Atelier › Magasin | ✔ |

### Vidanges : ce que couvre le bureau

- **Planification au km et à la date.** L'intervalle en km et l'intervalle en mois sont saisis avec chaque vidange. Le serveur calcule la prochaine échéance (`nextDueKm`, `nextDueOn`), affichée en liste, dans la fiche et dans le message de confirmation.
- **Enregistrement complet.** Les cinq liquides et filtres prévus par la route, le coût, le garage et l'intervention liée. Le bouton « Saisir la vidange » est aussi disponible depuis chaque ligne en retard, à prévoir ou à renseigner (véhicule présélectionné).
- **Historique.** L'onglet Historique (filtrable par direction), la fiche 360° et les exports PDF et CSV (état des vidanges, historique de l'année) passent par `GET /api/v1/reports/{code}`.
- **Alertes de dépassement.** États `EN_RETARD` et `A_PREVOIR` (moins de 1 000 km ou 30 jours), en tuiles filtrantes. Ils remontent aussi dans les échéances de type Vidange et dans la tuile « À traiter » de l'accueil.
- **Coût.** La tuile « Coût des vidanges de l'année » indique la moyenne par vidange en infobulle. Le coût apparaît par vidange dans l'historique et entre dans les dépenses de la fiche 360° et l'écran Coûts.

## Carburant

| Route | Écran bureau | État |
|---|---|---|
| `GET/POST /api/v1/fuel-orders`, `…/{id}/submit`, `…/{id}/approve`, `…/{id}/cancel` | Parc › Carburant › bons (contrôle à quatre yeux : pas de validation de son propre bon) | ✔ |
| `GET/POST /api/v1/fuel-fills` | Carburant › pleins | ✔ |
| `GET/POST /api/v1/suppliers` | Carburant › Ajouter une station | ✔ |

## Missions, GPS, temps réel, écarts

| Route | Écran bureau | État |
|---|---|---|
| `GET/POST /api/v1/missions`, `…/{id}/authorize`, `…/{id}/cancel`, `…/{id}/finish`, `GET …/{id}/track` | Suivi › Missions, Mes missions | ✔ |
| `POST /api/v1/missions/{id}/start` | — | ◌ Volontaire : le démarrage se fait sur le téléphone de mission, après la notice d'information, car c'est lui qui collecte la position. Le bureau l'explique au conducteur. |
| `GET /api/v1/fleet/live` et la connexion temps réel `/api/v1/live` | Suivi en direct (2D et 3D), accueil | ✔ |
| `GET /api/v1/fleet/trackers`, `GET /api/v1/fleet/live/status` | **Réglages › Émetteurs GPS** : dernier point reçu, état Traccar, flux temps réel ; aucune position affichée | ✚ |
| `GET /api/v1/anomalies`, `POST /api/v1/anomalies/{id}/review` | **Suivi › Écarts** : liste par statut, fiche avec éléments et historique, instruction motivée (seulement les passages permis par le serveur) | ✚ |

## Planning, sinistres, amendes, coûts, analyses, rapports, messagerie, assistant

| Route | Écran bureau | État |
|---|---|---|
| `GET /api/v1/bookings`, `GET …/availability`, `POST /api/v1/bookings`, `…/{id}/decision`, `…/cancel`, `…/handover`, `…/return` | Planning › Réservations | ✔ |
| `GET/POST /api/v1/incidents`, `POST /api/v1/incidents/{id}` | Parc › Sinistres | ✔ |
| `GET/POST /api/v1/fines`, `GET …/driver-at`, `POST …/{id}/status` | Parc › Amendes | ✔ |
| `GET /api/v1/costs`, `GET /api/v1/costs/legacy`, `POST /api/v1/budget-lines/import` | Analyses › Coûts | ✔ |
| `GET /api/v1/budget-lines` | — | ◌ Le budget consolidé arrive déjà dans `GET /api/v1/costs` (tuile « Part du budget consommée »). |
| `GET /api/v1/analytics/utilization`, `…/costs`, `…/replacement`, `…/driving` | Analyses (Utilisation, Coût complet, Renouvellement, Conduite) | ✔ |
| `GET /api/v1/dashboard` | Accueil, Analyses › Consommation | ✔ |
| `GET /api/v1/reports`, `GET /api/v1/reports/{code}.pdf`, `GET /api/v1/reports/{code}.csv` | Analyses › Rapports, boutons Exporter des écrans | ✔ |
| `GET/POST /api/v1/conversations`, `GET …/contacts`, `GET/POST …/{id}/messages`, `POST …/{id}/read` | Messages | ✔ |
| `GET /api/v1/notifications`, `POST /api/v1/notifications/read` | Cloche, centre de notifications | ✔ |
| `GET/POST /api/v1/assistant/activation`, `POST /api/v1/assistant/ask` | Assistant, Comptes et rôles › Assistant IA | ✔ |

## Bilan

- **128 routes** au total.
- **124** utilisées, dont **12 ajoutées dans cette passe** :
  - consommation par véhicule ;
  - pneumatiques (2 routes) ;
  - contrôles (3 routes) ;
  - désactivation d'un programme préventif ;
  - émetteurs GPS et état du temps réel (2 routes) ;
  - écarts (2 routes).
- **4** non utilisées, volontairement : `GET /api/v1/me`, `GET /api/v1/files/{id}`, `GET /api/v1/budget-lines` et `POST /api/v1/missions/{id}/start`.

Droits appliqués côté bureau (le serveur revérifie chaque appel) :

| Écran | Droit requis |
|---|---|
| Écarts | `anomaly:read` pour voir, `anomaly:review` pour instruire |
| Contrôles | `maintenance:write`, ou `vehicle:read` avec `vehicle:write` ; saisie avec `maintenance:write` |
| Émetteurs GPS | `gps:read` avec `mission:manage` (le serveur l'ouvre aussi à `admin:settings`, mais la liste porte des immatriculations : le bureau ne la montre pas à l'administrateur technique, qui n'a accès à aucune donnée métier) |
| Pneumatiques | lecture avec `vehicle:read` ; opérations avec `maintenance:write` |

## Manques d'API constatés (non contournés)

1. **Vidange : planification sans vidange.** Aucune route ne fixe l'intervalle (km ou mois) d'un véhicule sans enregistrer une vidange. La première échéance d'un véhicule neuf passe donc par la saisie de sa dernière vidange connue, ou par un programme préventif « Vidange » (`service-plans`).
2. **Vidange : pas d'alerte dédiée.** Il n'existe pas de flux ni de notification propre aux vidanges dépassées. Elles remontent par `due-dates` (type `VIDANGE`) et par `oil-changes/status`.
3. **Pneumatiques : pas d'historique.** `GET /vehicles/{id}/tires` ne rend que les pneus montés. L'historique des opérations n'est pas exposé. L'état (`condition`) est un champ libre : le bureau utilise `BON`, `A_SURVEILLER` et `USE`, à normaliser au contrat.
4. **Contrôles : ni correction ni suppression.** Aucune route ne corrige ou ne supprime un contrôle enregistré.
5. **Écarts : pas d'attribution explicite.** L'instructeur est attribué automatiquement à la première instruction.
6. **Corrections absentes sur plusieurs objets :**
   - préventif : pas de modification d'un programme (désactivation puis recréation) ;
   - réservations : pas de modification (annulation puis nouvelle demande) ;
   - pleins : pas de correction ni d'annulation ;
   - stations : pas de modification ;
   - pièces : pas de modification d'une fiche (seulement des mouvements) ;
   - missions : pas de modification d'une mission autorisée.
