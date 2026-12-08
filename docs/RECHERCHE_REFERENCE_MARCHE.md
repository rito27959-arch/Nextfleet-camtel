# Recherche : référence du marché et des meilleures apps iOS (octobre 2026)

Objectif : faire de NexFleet la référence en usage, esthétique et professionnalisme. Ce document résume ce que font les
leaders de la gestion de flotte et les apps iOS primées, puis ce que NexFleet en retient (et ce qu'il écarte).

## 1. Ce que font les leaders de la gestion de flotte

| Acteur | Points forts reconnus |
|---|---|
| **Samsara** | Plateforme unique (GPS, caméras IA, coaching, maintenance). 2025-26 : coaching priorisé par IA, accueil de l'app conducteur repensé (mode sombre, mise en page personnalisable), **reçu de carburant pré-rempli depuis une photo**, contrôles avant départ avec notes vocales, **contrôle défectueux → ordre de travail** en un geste, véhicule mis hors service si contrôle dangereux, **qualifications conducteur et véhicule avec alertes d'expiration**, bouton SOS conducteur. « App Designer » : l'entreprise choisit ce que le conducteur voit, pour supprimer le superflu. |
| **Motive** | Sécurité (caméras IA), conformité, dépenses et maintenance dans un même flux. |
| **Fleetio** (Go : 4,6/5, ~24 000 avis) | Le meilleur en **maintenance** : contrôles, rappels de service et de renouvellement, ordres de travail mobiles, pleins, photos et documents, **accueil personnalisé**, notifications utiles. Critiques : contrôle perdu en cours de saisie, session expirée à chaque lancement. |
| **Whip Around** | Contrôles conducteur rapides, photo des dégâts (preuve), **documents du véhicule consultables au contrôle routier**, messagerie avec l'atelier. |
| **Geotab / Verizon Connect** | Données véhicule détaillées, relecture de trajets, intégrations. |

Critères qui départagent les apps mobiles (classements 2026) : **hors connexion**, rapidité du contrôle, flux d'ordre de
travail entièrement mobile, documents de conformité, vues adaptées au rôle.

## 2. Ce qui fait la référence en design (apps iOS primées)

- **Flighty** (« Behind the Design » d'Apple) : **états selon la phase** (n'afficher que ce qui compte à l'instant),
  densité « tableau des départs » (une ligne, l'essentiel), **chiffres à chasse fixe** pour les heures et compteurs,
  **un seul accent** sur une base neutre, statuts colorés doublés d'un libellé, **données interprétées** plutôt que brutes,
  mouvement qui sert l'information (progression continue), hors connexion d'abord.
- **Apple Design Awards 2026** : Tide Guide (animations sur mesure, Liquid Glass soigné, thème cohérent), Moonlitt
  (interface élégante, prise en main immédiate), Guitar Wiz (inclusivité : grand texte, contraste, repères non colorés).
- **Liquid Glass (iOS 26)** : le contenu d'abord ; le verre réservé aux commandes qui flottent au-dessus ; hiérarchie par
  l'espace, la taille et le comportement (pas par la couleur seule) ; formes concentriques ; cohérence entre tailles d'écran.
- **Conduite (Google Design for Driving)** : lisible d'un coup d'œil, cibles ≥ 76 dp en véhicule, contraste ≥ 4,5:1,
  textes courts, fonctions « à l'arrêt » masquées en roulant.
- **Tableaux de bord opérationnels** : remplacer le mur d'indicateurs par une **file d'éléments à traiter**, classés par
  urgence, chacun disant *pourquoi il est là*, *sur quelle preuve*, *qui agit* et *quelle action* (accepter, assigner…).

## 3. Diagnostic de NexFleet 0.7 (note de l'utilisateur : 2/10)

- Allure « modèle SaaS » générique : texte trop petit et trop pâle, teintes pastel partout, aucune hiérarchie qui guide l'œil.
- Navigation bureau : 15 entrées à plat, sans regroupement.
- Tableau de bord qui montre des chiffres au lieu de décisions.
- Fiche véhicule : panneau étroit, dessin générique, ni historique ni état de santé.
- Android : cartes de texte, aucun état « en direct » de la mission, onglets peu utiles au premier plan (3D).

## 4. Ce que NexFleet retient (0.8)

1. **File « À traiter »** en ouverture du bureau : documents expirés, permis, entretiens dus, bons à valider, demandes
   d'atelier, véhicules immobilisés, missions à autoriser — classés par urgence, avec le motif et l'action en un clic.
2. **Score de santé du véhicule** (0–100, expliqué) : échéances, entretien, statut ; visible sur la liste et la fiche.
3. **Fiche véhicule 360°** pleine page : identité, santé, chiffres clés et **historique unifié** (interventions, vidanges,
   pleins, contrôles, documents).
4. **Nouveau langage visuel commun** : base neutre et un seul accent, échelle typographique affirmée, chiffres à chasse
   fixe, statuts doublés d'un libellé, navigation regroupée (Opérations · Parc · Pilotage).
5. **Android « Aujourd'hui »** façon Flighty : la mission selon sa phase (à venir → démarrage → en cours avec temps écoulé,
   progression et positions envoyées → terminée), actions terrain en grandes tuiles, **papiers du véhicule** pour un
   contrôle routier, onglets réduits à l'essentiel.

Écarté pour l'instant (dépend de matériel ou de services absents) : caméras IA, coaching vidéo, lecture automatique des
reçus par IA, navigation poids lourds.

## 5. Écarts fonctionnels relevés en décembre 2026 (et ce que NexFleet 0.13 intègre)

Comparaison des modules publiés par Fleetio (liste officielle de fonctions), fleetster (gestion de pool), Samsara et
Geotab (FAQ et comparatifs), Webfleet, et projets libres (Fleetbase, fleet-manager-php sur Traccar).

| Fonction chez les leaders | NexFleet avant | NexFleet 0.13 |
|---|---|---|
| Motor pool / autopartage : calendrier, validation, remise de clés (fleetster, Fleetio) | Absent | **Réservations** avec planning, validation par un tiers, remise et retour des clés |
| Issues / Incident Center : sinistres, photos, assurance (Fleetio, Samsara) | Absent | **Sinistres** : étapes, photos, tiers, assureur, ordre de réparation |
| Amendes rattachées au conducteur (Fleetio, Webfleet) | Absent | **Contraventions** avec conducteur retrouvé automatiquement |
| Parts & Inventory, bons de commande (Fleetio) | Absent | **Magasin** : stock, valeur, sorties, seuils (bons de commande : non) |
| Preventive Maintenance / Service Reminders (Fleetio) | Vidanges seulement | **Entretien préventif** par programmes km / mois |
| Utilisation et véhicules dormants (Samsara, Geotab) | Absent | **Analyse d'utilisation** sur 30 jours |
| Coût complet et coût au km, cycle de vie (Fleetio Analytics) | Coûts par catégorie | **Coût complet** (carburant, atelier, sinistres, amendes, pièces) et **aide au renouvellement** |
| Score de conduite (Samsara Safety Score) | Absent | **Conduite** : vitesse, freinages et accélérations brusques — points GPS de mission seulement |
| Inspections, pneus, anomalies | En base et API | Inchangé (écrans dédiés à prévoir) |

Écartés (matériel ou services absents) : caméras IA, diagnostics moteur OBD, cartes carburant connectées, IFTA/ELD
(réglementation nord-américaine), géorepérage avec alertes (table présente, éditeur à prévoir).

Sources : [Fleetio — fonctions](https://www.fleetio.com/features), [fleetster — gestion de pool](https://www.fleetster.net/fleet-software/pool-car-management),
[Samsara — FAQ flotte](https://www.samsara.com/guides/fleet-faq), [Fleetbase (GitHub)](https://github.com/fleetbase/fleetbase),
[fleet-manager-php (GitHub)](https://www.github.com/zeustd/fleet-manager-php).

## Sources

- [StackBriefly — Samsara vs Geotab vs Verizon Connect vs Motive vs Fleetio (2026)](https://stackbriefly.com/blog/fleet-management-software-2026-samsara-geotab-verizon-connect-motive-fleetio)
- [Samsara — mises à jour produit T3 2025](https://www.samsara.com/ca/blog/q3-2025-product-updates)
- [FreightWaves — Samsara Driver App : Workflow Builder et App Designer](https://www.freightwaves.com/news/samsara-driver-app-gets-customization-upgrades)
- [Fleetio Go sur l'App Store](https://apps.apple.com/us/app/-/id1100421418)
- [Oxmaint — classement des apps de flotte 2026 (classement publié par un concurrent)](https://oxmaint.com/industries/fleet-management/best-fleet-management-apps-android-ios-2026)
- [Whip Around — app conducteur](https://whiparound.com/driver)
- [Apple — lauréats des Apple Design Awards 2026](https://www.apple.com/newsroom/2026/06/apple-reveals-winners-of-the-2026-apple-design-awards/)
- [Guide de design Flighty](https://blakecrosley.com/de/guides/design/flighty)
- [Create with Swift — Liquid Glass : hiérarchie, harmonie, cohérence](https://www.createwithswift.com/liquid-glass-redefining-design-through-hierarchy-harmony-and-consistency/)
- [Google — principes visuels Design for Driving](https://developers.google.com/cars/design/design-foundations/visual-principles?hl=en)
- [A. Buteau — du tableau de bord aux flux d'exceptions](https://www.antoinebuteau.com/the-end-of-the-dashboard-series-6-from-monitoring-to-exception-workflows/)
