// =====================================================================================================================
// NexFleet — Guide d'utilisation (bureau et Android), version 0.13
// Mise en page Typst ; visuels 3D rendus avec Blender (docs/guide/blender/scenes.py) ; captures réelles de l'application
// en mode démonstration (données FICTIVES de formation).
// Compilation : python3 docs/guide/construire.py   →   docs/guide/NexFleet-Guide-utilisation-0.13.pdf
// =====================================================================================================================

#let version = "0.13"
#let ink = rgb("#0B1323")
#let muted = rgb("#5B6474")
#let faint = rgb("#8A94A6")
#let line-c = rgb("#E3E7ED")
#let surface = rgb("#F4F6F9")
#let blue = rgb("#0057B8")
#let cyan = rgb("#00AEEF")
#let red = rgb("#C4262E")
#let amber = rgb("#9A5B00")
#let green = rgb("#0E8A55")

#set document(title: "NexFleet — Guide d'utilisation", author: "Équipe NexFleet")
#set text(font: "Inter", size: 10pt, fill: ink, lang: "fr", region: "FR", hyphenate: true)
#set par(justify: false, leading: 0.72em, spacing: 1.15em)
#show heading: set text(font: "Inter Display", fill: ink)
#show heading.where(level: 1): it => none
#show heading.where(level: 2): it => block(above: 2.0em, below: 0.9em, text(size: 17pt, weight: "bold", it.body))
#show heading.where(level: 3): it => block(above: 1.5em, below: 0.6em, text(size: 12pt, weight: "semibold", it.body))
#show strong: set text(weight: "semibold")
#show link: set text(fill: blue)
#set list(marker: text(fill: cyan, "●"), indent: 2pt, body-indent: 8pt, spacing: 0.75em)
#set enum(numbering: n => text(fill: blue, weight: "bold", str(n) + "."), spacing: 0.8em)
#set table(stroke: none)

// ------------------------------------------------------------------ en-têtes et pieds de page rendus en 3D

#let chapter-name = state("chapitre", "")

#let page-bg = context {
  let n = counter(page).get().first()
  if n > 1 {
    place(top + left, image("rendus/entete.jpg", width: 100%, height: 17mm, fit: "cover"))
    place(bottom + left, image("rendus/pied.jpg", width: 100%, height: 11mm, fit: "cover"))
  }
}

#let page-head = context {
  let n = counter(page).get().first()
  if n > 1 {
    set text(size: 7.6pt, fill: white, tracking: 0.08em, weight: "semibold")
    // titre du chapitre de la page : celui qui commence sur cette page, sinon le dernier commencé avant
    let p = here().page()
    let hs = query(heading.where(level: 1))
    let on = hs.filter(h => h.location().page() == p)
    let before = hs.filter(h => h.location().page() < p)
    let name = if on.len() > 0 { on.first().body } else if before.len() > 0 { before.last().body } else { "Sommaire" }
    grid(columns: (1fr, auto), align: (left + horizon, right + horizon),
      upper(name),
      text(fill: rgb("#BFE9FB"))[NEXFLEET · GUIDE D'UTILISATION · #version])
  }
}

#let page-foot = context {
  let n = counter(page).get().first()
  if n > 1 {
    set text(size: 7.6pt, fill: muted)
    grid(columns: (1fr, auto, 1fr), align: (left + horizon, center + horizon, right + horizon),
      [#text(weight: "semibold", fill: ink)[NexFleet] · Une solution CAMTEL],
      text(weight: "bold", fill: ink, size: 8.5pt, str(n)),
      box(height: 6mm, image("images/camtel-logo.png", height: 6mm)))
  }
}

#set page(paper: "a4", margin: (top: 30mm, bottom: 24mm, x: 21mm),
  background: page-bg, header: page-head, header-ascent: 21mm, footer: page-foot, footer-descent: 17.2mm)

// ------------------------------------------------------------------ composants

#let lead(body) = block(below: 1.4em, text(size: 12.5pt, fill: muted, body))

#let screen(path, caption: none, width: 100%) = figure(
  block(width: width, radius: 7pt, clip: true, stroke: 0.6pt + line-c, image(path, width: 100%)),
  caption: if caption != none { text(size: 8.5pt, fill: muted, caption) },
  supplement: none, numbering: none, gap: 7pt)

#let phone(path, caption: none, width: 4.2cm) = figure(
  block(width: width, radius: 14pt, clip: true, stroke: 3.2pt + rgb("#1B2333"), image(path, width: 100%)),
  caption: if caption != none { text(size: 8.5pt, fill: muted, caption) },
  supplement: none, numbering: none, gap: 7pt)

#let render(path, height: auto) = block(width: 100%, radius: 10pt, clip: true, image(path, width: 100%, height: height, fit: "cover"))

#let callout(title, body, color: blue, icon: "i") = block(width: 100%, breakable: false, inset: (x: 13pt, y: 11pt), radius: 9pt,
  fill: color.lighten(93%), stroke: (left: 2.6pt + color),
  grid(columns: (auto, 1fr), column-gutter: 10pt,
    box(width: 15pt, height: 15pt, radius: 50%, fill: color, align(center + horizon, text(fill: white, size: 8pt, weight: "bold", icon))),
    [#text(weight: "semibold", fill: color.darken(15%), title) \ #text(size: 9.4pt, body)]))

#let note(body) = callout("Bon à savoir", body)
#let rule(body) = callout("Règle garantie par NexFleet", body, color: green, icon: "✓")
#let warn(body) = callout("Attention", body, color: red, icon: "!")

#let steps(..items) = {
  let xs = items.pos()
  for (i, it) in xs.enumerate() {
    block(below: 0.8em, grid(columns: (20pt, 1fr), column-gutter: 9pt,
      box(width: 18pt, height: 18pt, radius: 50%, fill: blue, align(center + horizon, text(fill: white, weight: "bold", size: 8.5pt, str(i + 1)))),
      pad(top: 2.5pt, it)))
  }
}

#let card(title, body, accent: cyan) = block(width: 100%, inset: 12pt, radius: 10pt, fill: surface, stroke: 0.5pt + line-c,
  [#box(width: 18pt, height: 3pt, radius: 2pt, fill: accent) \ #v(2pt) #text(weight: "semibold", size: 10.5pt, title) \ #v(1pt) #text(size: 9.2pt, fill: muted, body)])

#let kbd(k) = box(inset: (x: 5pt, y: 2pt), radius: 4pt, fill: white, stroke: 0.6pt + rgb("#C9D3E0"),
  text(size: 8.4pt, weight: "semibold", k))

#let pill(t, c: blue) = box(inset: (x: 6pt, y: 2pt), radius: 4pt, fill: c.lighten(88%), text(size: 8pt, weight: "semibold", fill: c, t))

// Ouverture de chapitre : visuel pleine largeur, numéro et titre
#let chapter(num, title, subtitle, visual: none) = {
  pagebreak(weak: true)
  chapter-name.update(title)
  heading(level: 1, title)
  if visual != none {
    v(-2mm)
    render(visual, height: 8.4cm)
    v(8mm)
  } else { v(6mm) }
  text(font: "Inter Display", size: 11pt, weight: "bold", fill: cyan, tracking: 0.12em, "CHAPITRE " + num)
  v(-2mm)
  text(font: "Inter Display", size: 32pt, weight: "bold", title)
  v(-1mm)
  block(width: 88%, text(size: 13pt, fill: muted, subtitle))
  v(6mm)
}

// =====================================================================================================================
// COUVERTURE
// =====================================================================================================================

#page(margin: 0pt, header: none, footer: none, background: none)[
  #place(top + left, image("rendus/couverture.jpg", width: 100%, height: 100%, fit: "cover"))
  #place(bottom + left, rect(width: 100%, height: 30%, fill: gradient.linear(rgb("#050B1500"), rgb("#050B15E6"), angle: 90deg)))
  #place(top + left, dx: 22mm, dy: 24mm)[
    #box(image("images/nexfleet.png", height: 13mm)) #h(4mm)
    #box(baseline: -4mm, text(font: "Inter Display", size: 15pt, weight: "bold", fill: white, "NexFleet"))
    #v(9mm)
    #text(font: "Inter Display", size: 40pt, weight: "bold", fill: white, "Guide d'utilisation")
    #v(1mm)
    #text(size: 14pt, fill: rgb("#BFD7F2"), "Bureau et application conducteur · version " + version)
  ]
  #place(bottom + left, dx: 22mm, dy: -20mm)[
    #grid(columns: (auto, auto), column-gutter: 6mm, align: horizon,
      box(fill: white, radius: 3mm, inset: 2.5mm, image("images/camtel-logo.png", height: 13mm)),
      text(fill: white, size: 10pt)[*Une solution CAMTEL* \ #text(fill: rgb("#9FB3CC"))[Gestion de la flotte automobile · décembre 2026]])
  ]
  #place(bottom + right, dx: -12mm, dy: -8mm, text(size: 7pt, fill: rgb("#5F7290"), "Rendu 3D Blender : appareils génériques, captures réelles (démonstration)."))
]

// =====================================================================================================================
// SOMMAIRE
// =====================================================================================================================

#chapter-name.update("Sommaire")
#text(font: "Inter Display", size: 32pt, weight: "bold", "Sommaire")
#v(6mm)
#{
  let entries = (
    ("1", "Bienvenue dans NexFleet", "Ce que fait NexFleet, à qui il s'adresse, ses engagements"),
    ("2", "Prise en main", "Installation, connexion, profils, navigation, raccourcis"),
    ("3", "Piloter la flotte", "Tableau de bord, véhicules, conducteurs, échéances, notifications"),
    ("4", "Missions et suivi GPS", "Autorisation, suivi en direct 2D et 3D, relecture des trajets"),
    ("5", "Réservations de véhicules", "Planning du pool, validation, remise et retour des clés"),
    ("6", "Sinistres et contraventions", "Déclaration, instruction, coûts, conducteur identifié"),
    ("7", "Carburant, coûts et analyses", "Bons, pleins, budget, coût complet, renouvellement, conduite"),
    ("8", "Atelier et entretien", "Interventions, entretien préventif, vidanges, magasin de pièces"),
    ("9", "Échanger et se faire aider", "Messagerie de mission, assistant, rapports"),
    ("10", "Contrôle, audit et administration", "Trajets, journal d'audit, comptes et habilitations"),
    ("11", "Application conducteur", "Missions, conduite, GPS, pleins, messages sur Android"),
    ("12", "Confidentialité et bonnes pratiques", "Données personnelles, GPS limité aux missions, sécurité"),
    ("13", "Questions fréquentes", "Les réponses aux situations courantes"),
  )
  for (n, t, d) in entries {
    block(below: 0pt, inset: (y: 9pt), stroke: (bottom: 0.5pt + line-c), width: 100%,
      grid(columns: (14mm, 1fr), align: (left + horizon, left),
        text(font: "Inter Display", size: 20pt, weight: "bold", fill: cyan, n),
        [#text(size: 12pt, weight: "semibold", t) \ #text(size: 9pt, fill: muted, d)]))
  }
}

// =====================================================================================================================
#chapter("1", "Bienvenue dans NexFleet",
  "Une seule plateforme pour gérer les véhicules de CAMTEL : du bureau du gestionnaire au téléphone du conducteur.")

NexFleet réunit tout ce qu'il faut pour faire rouler une flotte d'entreprise : l'état de chaque véhicule, ses papiers,
ses missions, son carburant, son entretien, ses coûts. Les gestionnaires travaillent sur l'application *bureau*
(Windows ou Linux) ; les conducteurs utilisent l'application *Android*. Les deux échangent avec le même serveur
NexFleet, en temps réel.

#grid(columns: (1fr, 1fr, 1fr), column-gutter: 9pt, row-gutter: 9pt,
  card("Tout le parc, d'un coup d'œil", "Disponibilité, échéances, alertes et coûts du mois sur un seul écran."),
  card("Des missions tracées", "Autorisation, départ, arrivée, kilométrage et position GPS pendant la mission.", accent: blue),
  card("Des coûts maîtrisés", "Bons de carburant contrôlés, budget, coût complet au kilomètre.", accent: rgb("#F59E0B")),
  card("Un atelier organisé", "Interventions, entretien préventif, vidanges et magasin de pièces.", accent: rgb("#7C5CFF")),
  card("Une flotte bien utilisée", "Réservations du pool, taux d'utilisation, aide au renouvellement.", accent: green),
  card("Des échanges au bon endroit", "Une conversation par mission, un assistant qui cite ses sources.", accent: red),
)

== Nos engagements

- *Chacun voit ce qui le concerne.* Les droits dépendent du profil et de l'entité (direction, CTT). Un refus est
  expliqué et tracé.
- *Le GPS ne suit que les missions autorisées.* L'application conducteur n'envoie aucune position en dehors d'une
  mission démarrée ; elle s'arrête à la fin de la mission.
- *Rien n'est effacé en silence.* Les opérations importantes sont inscrites dans un journal d'audit chaîné ; un
  véhicule est archivé, jamais supprimé.
- *Les contrôles sont faits par un tiers.* Celui qui demande un bon de carburant ou une réservation ne peut pas la
  valider lui-même.

#note[Les captures de ce guide viennent du *mode démonstration* de NexFleet : les personnes, véhicules et montants
sont fictifs. Votre écran peut différer selon votre profil et les données de votre entité.]

// =====================================================================================================================
#chapter("2", "Prise en main",
  "Installer l'application, se connecter et trouver ses repères en quelques minutes.")

== Installer l'application bureau

NexFleet est livré pour *Windows* (installateur MSI ou version portable ZIP) et pour *Ubuntu / Debian* (paquet DEB).
Votre service informatique vous fournit le fichier de la version en vigueur.

#steps(
  [*Windows* — ouvrez l'installateur `.msi` et suivez les étapes. Sans droits d'administrateur, décompressez la
   version portable et lancez `NexFleet.exe`.],
  [*Ubuntu / Debian* — installez le paquet : `sudo apt install ./nexfleet_*.deb`, puis lancez NexFleet depuis le
   menu des applications.],
  [Au premier lancement, l'écran de démarrage présente NexFleet puis ouvre la connexion.],
)

#grid(columns: (1fr, 1fr), column-gutter: 10pt,
  screen("images/b-lancement.jpg", caption: [L'écran de lancement, aux couleurs de CAMTEL.]),
  screen("images/b-connexion.jpg", caption: [La connexion : identifiant et mot de passe fournis par l'administrateur.]))

== Se connecter

Saisissez l'identifiant et le mot de passe remis par l'administrateur NexFleet de votre direction. Si vous avez reçu
un mot de passe provisoire, NexFleet vous demande d'en choisir un nouveau. Après une période d'inactivité, la session
expire : il suffit de se reconnecter.

#warn[Ne communiquez jamais votre mot de passe, y compris à un collègue ou au support. L'administrateur peut vous
attribuer un mot de passe provisoire ; il ne connaît jamais le vôtre.]

== Les six profils

#table(columns: (auto, 1fr), inset: (x: 8pt, y: 7pt), stroke: (bottom: 0.5pt + line-c),
  table.header(text(weight: "bold", fill: muted, size: 8.5pt, "PROFIL"), text(weight: "bold", fill: muted, size: 8.5pt, "CE QU'IL PERMET")),
  [*Gestionnaire de flotte*], [Véhicules, conducteurs, missions, réservations, sinistres, contraventions, carburant, coûts, analyses.],
  [*Conducteur*], [Ses missions, la conduite avec GPS en mission, les bons et pleins, les messages, les déclarations.],
  [*Maintenance*], [Interventions de l'atelier, entretien préventif, vidanges, magasin de pièces.],
  [*Contrôleur*], [Lecture des trajets, des coûts et des analyses, sans modification.],
  [*Administrateur*], [Comptes, rôles et habilitations ; aucun pouvoir sur les opérations du parc.],
  [*Auditeur*], [Journal d'audit et preuves, en lecture seule.],
)

== Se repérer

#screen("images/b-tableau.jpg", caption: [La console NexFleet : navigation à gauche, fil d'Ariane et outils en haut, contenu au centre.], width: 80%)

- *La barre latérale* regroupe les modules en quatre familles : Opérations, Parc, Atelier, Pilotage. Seuls les
  modules autorisés pour votre profil apparaissent.
- *Le fil d'Ariane* rappelle où vous êtes (par exemple « Parc › Véhicules »).
- *La recherche universelle* trouve un véhicule, un conducteur, une mission ou un écran.
- *La cloche* ouvre le centre de notifications ; *la lune* bascule entre thème clair et sombre.

== Raccourcis clavier

#table(columns: (auto, 1fr, auto, 1fr), inset: (x: 6pt, y: 6pt), align: (left + horizon,) * 4,
  [#kbd("Ctrl") #kbd("K")], [Recherche universelle], [#kbd("Ctrl") #kbd("R")], [Actualiser l'écran],
  [#kbd("Ctrl") #kbd("1") … #kbd("9")], [Aller aux premiers modules], [#kbd("Ctrl") #kbd(",")], [Réglages],
  [#kbd("Échap")], [Fermer un panneau], [#kbd("Ctrl") #kbd("F")], [Rechercher],
)

// =====================================================================================================================
#chapter("3", "Piloter la flotte",
  "Le tableau de bord dit ce qui demande votre attention ; les fiches disent tout le reste.",
  visual: "rendus/portable-tableau-de-bord.jpg")

== Le tableau de bord

En haut, la *bande d'indicateurs* : disponibilité du parc, éléments à traiter, consommation moyenne, coûts du mois,
utilisation sur 30 jours et sinistres ouverts. Les variations sont en vert quand la tendance est bonne, en rouge
sinon.

En dessous, la liste *À traiter* est classée par urgence : papiers expirés, bons à valider, missions à autoriser,
demandes d'intervention. Chaque ligne porte l'action utile : un clic, et vous êtes au bon endroit.

#screen("images/b-tableau-sombre.jpg", caption: [Le thème sombre, pour les salles de contrôle et le travail de nuit.])

== Les véhicules

#grid(columns: (1fr, 1fr), column-gutter: 10pt,
  screen("images/b-vehicules.jpg", caption: [La liste filtrable par statut, direction et recherche.]),
  screen("images/b-fiche.jpg", caption: [La fiche véhicule : identité, papiers, entretiens, missions.]))

- *Ajouter un véhicule* : l'immatriculation est vérifiée et ne peut pas exister deux fois.
- *Archiver* un véhicule le retire du parc actif sans effacer son historique.
- La fiche rassemble les échéances, le kilométrage, les interventions et les coûts.

#screen("images/b-ajout.jpg", caption: [Les erreurs de saisie sont signalées champ par champ, avant l'envoi.], width: 82%)

== Conducteurs et échéances

#grid(columns: (1fr, 1fr), column-gutter: 10pt,
  screen("images/b-conducteurs.jpg", caption: [Conducteurs : permis, pièces et véhicule attribué.]),
  screen("images/b-echeances.jpg", caption: [Échéances : expirées, sous 30 jours, à jour.]))

L'écran *Échéances* regroupe les papiers des véhicules (assurance, visite technique, vignette) et des conducteurs
(permis, carte d'identité). Une échéance expirée est en rouge ; à moins de 30 jours, en orange.

#rule[Un conducteur dont le permis est expiré est signalé avant toute nouvelle mission.]

== Notifications et recherche

#grid(columns: (1fr, 1fr), column-gutter: 10pt,
  screen("images/b-notifications.jpg", caption: [Le centre de notifications.]),
  screen("images/b-recherche.jpg", caption: [La recherche universelle (Ctrl K).]))

// =====================================================================================================================
#chapter("4", "Missions et suivi GPS",
  "Une mission autorisée ouvre le suivi ; sa fin le referme. Rien entre les deux n'échappe à la trace, rien en dehors n'est suivi.",
  visual: "rendus/couverture-pickup.jpg")

== Le cycle d'une mission

#steps(
  [*Le gestionnaire crée et autorise la mission* : conducteur, véhicule, destination, horaires.],
  [*Le conducteur la démarre* depuis son téléphone et saisit le kilométrage de départ. Le suivi GPS s'active.],
  [*Pendant la mission*, la position du véhicule apparaît en direct sur la carte du gestionnaire.],
  [*À l'arrivée*, le conducteur termine la mission avec le kilométrage final. Le suivi s'arrête aussitôt.],
)

#rule[Le compteur ne peut jamais reculer : un kilométrage inférieur au dernier relevé est refusé, et un écart
de plus de 5 000 km doit être vérifié.]

== Le suivi en direct

#screen("images/b-suivi.jpg", caption: [Suivi de la flotte en mission : carte de nuit, compteurs, traînées de trajet.])

La carte affiche chaque véhicule en mission avec sa direction et sa vitesse. Cliquez sur un véhicule pour suivre son
trajet ; le bouton *3D* bascule sur une vue en relief avec les bâtiments.

#screen("images/b-suivi-3d.jpg", caption: [La vue 3D : relief et bâtiments (cartes libres OpenFreeMap et relief AWS).])

== Relire un trajet

#screen("images/b-relecture.jpg", caption: [La relecture d'une mission terminée, point par point.], width: 78%)

#note[Seuls les profils autorisés (gestionnaire, contrôleur) voient les positions, et uniquement celles des
missions de leur entité.]

// =====================================================================================================================
#chapter("5", "Réservations de véhicules",
  "Le pool de véhicules se réserve comme une salle de réunion : on choisit un créneau, un tiers valide, les clés sont remises contre un relevé du compteur.")

== Le planning

#screen("images/b-resa.jpg", caption: [Le planning de la semaine : une ligne par véhicule, la plage ouvrée de 7 h à 19 h.])

Chaque barre est une réservation : #pill("Demandée", c: amber) en attente de validation, #pill("Validée") confirmée,
#pill("Clés remises", c: blue) véhicule en circulation, #pill("Rendue", c: muted) terminée. Le trait rouge marque
l'instant présent. Les véhicules à l'atelier ou hors service sont signalés.

== Réserver

#grid(columns: (1.05fr, 1fr), column-gutter: 12pt,
  [
    #steps(
      [Cliquez sur *Nouvelle réservation* ou sur une case libre du planning.],
      [Choisissez le jour et l'heure de départ et de retour.],
      [NexFleet affiche *les véhicules libres* sur ce créneau ; les autres sont grisés avec la raison.],
      [Indiquez l'objet du déplacement, la destination et le nombre de passagers, puis *Demander*.],
    )
  ],
  screen("images/b-resa-nouvelle.jpg", caption: [Seuls les véhicules libres peuvent être choisis.]))

== Valider, remettre les clés, enregistrer le retour

#screen("images/b-resa-valider.jpg", caption: [L'onglet « À valider » : une action par ligne.], width: 78%)

- *Valider ou refuser* : un refus exige un motif, que le demandeur verra.
- *Remettre les clés* : relevez le compteur et la jauge devant le conducteur.
- *Enregistrer le retour* : kilométrage, carburant, remarques ; cochez « dommage constaté » pour ouvrir ensuite un
  sinistre.

#rule[Une réservation est toujours validée par une autre personne que son demandeur, et un même véhicule ne peut
pas être engagé deux fois sur le même créneau, ni pendant une mission autorisée.]

#note[L'objet et la destination d'une réservation ne sont visibles que de son demandeur et des valideurs. Les
autres voient seulement « Réservé ».]

// =====================================================================================================================
#chapter("6", "Sinistres et contraventions",
  "Déclarer vite, instruire proprement, connaître le coût réel — et savoir qui conduisait.")

== Le tableau des sinistres

#screen("images/b-sinistres.jpg", caption: [Les sinistres classés par étape, la gravité en couleur sur le bord de chaque carte.])

Un sinistre passe par quatre étapes : *déclaré*, *en expertise*, *en réparation*, *clos* (ou classé sans suite).
La bande d'indicateurs donne le nombre de dossiers ouverts, les véhicules immobilisés, le reste à charge et la part
remboursée par l'assureur.

=== Déclarer un sinistre

#steps(
  [Cliquez sur *Déclarer un sinistre* et choisissez le véhicule.],
  [Indiquez la nature (accident, dommage, bris de glace, vol, vandalisme) et la gravité.],
  [Décrivez les faits, le lieu ; signalez les blessés et le tiers éventuel (nom, immatriculation, assureur).],
  [Joignez une photo des dégâts. Décochez « le véhicule peut rouler » s'il est immobilisé.],
)

#grid(columns: (1fr, 1fr), column-gutter: 10pt,
  [
    === Instruire le dossier
    Le gestionnaire fait avancer l'étape, renseigne le dossier de l'assureur, l'estimation, le coût final et le
    remboursement, la responsabilité. Il peut créer d'un clic *l'ordre de réparation* à l'atelier.

    #rule[Un véhicule déclaré non roulant est mis hors service jusqu'à la clôture. Un sinistre ne se clôt
    qu'avec son coût final, et le remboursement ne peut pas le dépasser.]
  ],
  screen("images/b-sinistre.jpg", caption: [La fiche d'un sinistre.]))

== Les contraventions

#screen("images/b-amendes.jpg", caption: [Les avis à traiter, le conducteur identifié et l'échéance de paiement.])

Saisissez l'avis reçu : véhicule, date et heure, infraction, montant. *NexFleet retrouve qui conduisait* à cet
instant : d'après la mission en cours, sinon la réservation, sinon l'affectation du véhicule. Suivez ensuite le
paiement, la contestation ou l'imputation au conducteur.

#rule[Un même avis ne peut pas être saisi deux fois. Une contravention n'est imputée qu'à un conducteur identifié,
qui la voit dans son propre espace.]

// =====================================================================================================================
#chapter("7", "Carburant, coûts et analyses",
  "Chaque litre est justifié, chaque franc rattaché à un véhicule, chaque décision appuyée sur des chiffres réels.",
  visual: "rendus/portable-analyses.jpg")

== Bons et pleins de carburant

#screen("images/b-carburant.jpg", caption: [Les bons de carburant et leur solde.])

#steps(
  [Le conducteur (ou le gestionnaire) *demande un bon* : véhicule, station, litres autorisés.],
  [*Un autre gestionnaire valide* le bon.],
  [À la pompe, le conducteur *saisit le plein* : litres, prix, compteur et photo du reçu.],
)

#rule[Le solde d'un bon ne peut jamais être dépassé, un même reçu ne peut pas être saisi deux fois, et le
demandeur ne valide jamais son propre bon.]

== Coûts et budget

#screen("images/b-couts.jpg", caption: [Dépenses par mois et par catégorie, comparées au budget de l'exercice.])

== Les analyses

L'écran *Analyses* rassemble quatre lectures du parc, calculées sur les données réelles :

#grid(columns: (1fr, 1fr), column-gutter: 10pt, row-gutter: 10pt,
  card("Utilisation", "Jours d'usage sur 30 jours, véhicules sous-utilisés ou en usage intensif."),
  card("Coût complet", "Carburant, atelier, sinistres, amendes et pièces ; coût au kilomètre comparé à la médiane du parc.", accent: blue),
  card("Renouvellement", "Âge, kilométrage, coût au km, immobilisation et sinistres graves : un score et ses raisons.", accent: rgb("#F59E0B")),
  card("Conduite", "Excès de vitesse, freinages et accélérations brusques, calculés seulement pendant les missions.", accent: green),
)

#v(4mm)
#screen("images/b-tco.jpg", caption: [Coût complet sur 12 mois : répartition des dépenses et composition par véhicule.])

#grid(columns: (1fr, 1fr), column-gutter: 10pt,
  screen("images/b-util.jpg", caption: [Classement par taux d'utilisation.]),
  screen("images/b-renouv.jpg", caption: [Aide au renouvellement : score et raisons.]))

#note[Un indicateur sans données suffisantes est affiché comme tel, jamais estimé. Le barème de renouvellement et
les seuils de conduite sont *indicatifs* : ils sont à valider par la direction du parc.]

#screen("images/b-conduite.jpg", caption: [Conduite : le score sert à accompagner les conducteurs, pas à les sanctionner automatiquement.])

// =====================================================================================================================
#chapter("8", "Atelier et entretien",
  "Prévenir plutôt que réparer : chaque intervention est planifiée, suivie et chiffrée.")

== Les interventions

#screen("images/b-atelier.jpg", caption: [L'atelier : demandes, interventions en cours et à valider.])

Une demande d'intervention (signalée par un conducteur ou un gestionnaire) est qualifiée par l'atelier, réalisée,
puis validée. Les immobilisations sont comptées pour les analyses.

== L'entretien préventif

#screen("images/b-preventif.jpg", caption: [Les programmes d'entretien : usure de l'intervalle et prochaine échéance.])

Un *programme* dit qu'une tâche revient tous les N kilomètres ou tous les N mois (par exemple « courroie tous les
100 000 km ou 60 mois »). NexFleet calcule l'échéance suivante à partir de la dernière réalisation et du compteur :
#pill("En retard", c: red), #pill("À prévoir", c: amber) (moins de 1 000 km ou 30 jours), #pill("À jour", c: green).
Des modèles courants sont proposés à la création ; adaptez-les au carnet du constructeur.

#grid(columns: (1fr, 1fr), column-gutter: 10pt,
  [
    == Les vidanges
    L'écran *Vidanges* suit la prochaine vidange de chaque véhicule, au kilomètre ou à la date, la plus proche
    d'abord, et produit des états PDF par direction.
  ],
  screen("images/b-vidanges.jpg", caption: [L'état des vidanges.]))

== Le magasin de pièces

#screen("images/b-magasin.jpg", caption: [Le magasin : stock, valeur, seuil d'alerte et sorties sur 90 jours.])

- *Entrée en stock* : quantité et prix unitaire d'achat.
- *Sortie* vers un véhicule ou une intervention.
- *Ajustement d'inventaire* : quantité signée et motif obligatoire.

#rule[Le stock ne devient jamais négatif, même si deux sorties sont saisies au même instant, et un mouvement
enregistré ne se modifie plus.]

// =====================================================================================================================
#chapter("9", "Échanger et se faire aider",
  "Une conversation par mission, un assistant qui répond chiffres à l'appui et des rapports prêts à imprimer.")

== La messagerie

#screen("images/b-messages.jpg", caption: [Le fil d'une mission : gestionnaire, conducteur et contrôleur au même endroit.])

Chaque mission a sa conversation ; l'atelier et les échanges directs ont les leurs. On y joint des photos et des
documents (cinq au plus par message). Les messages non envoyés restent visibles et peuvent être renvoyés.

== L'assistant

#grid(columns: (1fr, 1fr), column-gutter: 10pt,
  screen("images/b-assistant.jpg", caption: [Une réponse chiffrée, avec sa période et ses sources.]),
  [
    Posez une question en français : « Combien de véhicules sont disponibles ? », « Quelles vignettes expirent ce
    mois-ci ? ». L'assistant répond à partir des données de NexFleet et *cite ses sources*.

    #rule[L'assistant est en lecture seule : il ne modifie jamais NexFleet. Il est activé par l'administrateur.]
  ])

== Les rapports

#screen("images/b-rapports.jpg", caption: [Les rapports exportables.], width: 86%)

// =====================================================================================================================
#chapter("10", "Contrôle, audit et administration",
  "Voir sans modifier, prouver sans douter, attribuer chaque droit à la bonne personne.")

== Contrôleur

#screen("images/b-trajets.jpg", caption: [Le contrôleur consulte les trajets des missions, sans pouvoir les modifier.])

== Auditeur : le journal chaîné

#screen("images/b-audit.jpg", caption: [Le journal d'audit : qui a fait quoi, quand, avec l'état avant et après.])

Chaque enregistrement est relié au précédent : une modification a posteriori serait détectée.

== Administrateur : comptes et habilitations

#grid(columns: (1fr, 1fr), column-gutter: 10pt,
  screen("images/b-admin.jpg", caption: [Comptes et rôles.]),
  screen("images/b-habilitations.jpg", caption: [La matrice des habilitations.]))

L'administrateur crée les comptes, attribue les profils par entité et peut remettre un mot de passe provisoire. Il
n'a aucun pouvoir sur les opérations du parc : séparer l'administration technique et le métier protège les deux.

// =====================================================================================================================
#chapter("11", "Application conducteur",
  "Tout ce dont le conducteur a besoin, dans la poche : ses missions, la route, le plein, les messages.",
  visual: "rendus/telephones-conducteur.jpg")

== Installer et se connecter

#grid(columns: (1fr, 4.2cm, 4.2cm), column-gutter: 10pt,
  [
    #steps(
      [Installez l'application NexFleet (fichier APK fourni par votre service informatique).],
      [Au premier lancement, une courte présentation explique l'application et l'usage du GPS.],
      [Connectez-vous avec l'identifiant et le mot de passe remis par votre gestionnaire.],
    )
    #note[La localisation n'est demandée qu'au démarrage d'une mission, et utilisée seulement pendant celle-ci.]
  ],
  phone("images/a-02b-presentation-gps.jpg", caption: [La présentation.]),
  phone("images/a-03-connexion.jpg", caption: [La connexion.]))

== Mes missions

#grid(columns: (4.2cm, 1fr, 4.2cm), column-gutter: 10pt,
  phone("images/a-04-conducteur-missions.jpg", caption: [Mission à démarrer.]),
  [
    L'écran *Missions* liste les missions autorisées. *Démarrer* demande le kilométrage au compteur : le suivi GPS
    commence. Pendant la mission, la carte en haut de l'écran indique la durée et le nombre de positions envoyées.

    Les tuiles *Sur le terrain* donnent accès au bon de carburant, à la saisie d'un plein, au signalement d'une
    panne, au contrôle avant départ et aux papiers du véhicule.

    *Terminer* demande le kilométrage d'arrivée et arrête le GPS.
  ],
  phone("images/a-11-mission-demarree.jpg", caption: [Mission en cours.]))

== La conduite

#grid(columns: (1fr, 4.2cm), column-gutter: 12pt,
  [
    L'écran *Conduite* affiche la vitesse, la distance parcourue, la durée et la vitesse maximale de la mission, sur
    une carte en relief. Hors mission, il l'indique clairement et n'enregistre rien.

    #rule[Sans mission démarrée, l'application n'envoie aucune position. Le suivi s'arrête dès la fin de la
    mission.]

    #warn[Ne manipulez pas le téléphone en conduisant : arrêtez-vous pour saisir un plein ou répondre à un message.]
  ],
  phone("images/a-12-conduite-gps-reel.jpg", caption: [La conduite en mission.]))

== Messages, plein et assistant

#grid(columns: (1fr, 1fr, 1fr), column-gutter: 10pt,
  phone("images/a-07-fil-de-mission.jpg", caption: [Le fil de la mission.], width: 100%),
  phone("images/a-08b-saisie-plein.jpg", caption: [Saisir un plein avec le reçu.], width: 100%),
  phone("images/a-13b-assistant-reponse.jpg", caption: [L'assistant, avec ses sources.], width: 100%))

// =====================================================================================================================
#chapter("12", "Confidentialité et bonnes pratiques",
  "Des données utiles, protégées, et limitées à ce qui sert la gestion du parc.")

#grid(columns: (1fr, 1fr), column-gutter: 10pt, row-gutter: 10pt,
  card("GPS limité aux missions", "Aucune position hors mission autorisée et démarrée. Les positions ne sont visibles que des profils habilités de l'entité.", accent: green),
  card("Droits par profil et par entité", "Chacun voit ce dont il a besoin, dans sa direction. Les refus sont tracés.", accent: blue),
  card("Conversations protégées", "Une conversation n'est lisible que de ses participants. Les pièces jointes sont privées.", accent: cyan),
  card("Traçabilité", "Les opérations sensibles sont inscrites dans un journal chaîné, consultable par l'auditeur.", accent: rgb("#7C5CFF")),
)

== Les bons réflexes

- Verrouillez votre poste (#kbd("Windows") #kbd("L")) quand vous vous absentez.
- Saisissez le kilométrage en lisant le compteur, pas de mémoire : il ne peut pas être corrigé à la baisse.
- Joignez toujours la photo du reçu de carburant et des dégâts d'un sinistre.
- Motivez clairement un refus ou une annulation : le motif est lu par votre collègue et conservé.
- Signalez à votre administrateur tout accès que vous n'auriez pas dû avoir.

// =====================================================================================================================
#chapter("13", "Questions fréquentes",
  "Les situations les plus courantes, et comment s'en sortir.")

#let faq(q, a) = block(below: 1.1em, breakable: false)[#text(weight: "semibold", size: 10.5pt, q) \ #text(fill: muted, a)]

#faq("Un module n'apparaît pas dans ma barre latérale.",
  "Il n'est pas autorisé pour votre profil. Demandez à votre administrateur si votre rôle doit évoluer.")
#faq("« Vous n'avez pas les droits nécessaires pour cette action ».",
  "L'action concerne une autre entité ou un autre profil. Le refus est tracé ; adressez-vous à votre gestionnaire.")
#faq("Je ne peux pas valider ma propre demande.",
  "C'est voulu : bons de carburant et réservations sont validés par une autre personne que le demandeur.")
#faq("Le kilométrage est refusé.",
  "Il est inférieur au dernier relevé, ou trop éloigné (plus de 5 000 km d'écart). Relisez le compteur.")
#faq("Le véhicule que je veux réserver est grisé.",
  "Il est déjà réservé, en mission autorisée, à l'atelier ou hors service sur ce créneau. La raison est indiquée.")
#faq("Le conducteur n'apparaît pas sur la carte.",
  "Sa mission n'est pas démarrée, son téléphone est hors réseau (les positions partiront au retour du réseau) ou la localisation est désactivée.")
#faq("Une valeur d'analyse affiche « données insuffisantes ».",
  "Le véhicule n'a pas assez de relevés (par exemple moins de 100 km sur la période). NexFleet n'invente pas de valeur.")
#faq("Ma session a expiré.",
  "Par sécurité, une session inactive se ferme. Reconnectez-vous avec vos identifiants.")

#v(1fr)
#block(width: 100%, inset: 14pt, radius: 10pt, fill: surface, stroke: 0.5pt + line-c)[
  #text(weight: "semibold")[À propos de ce guide] \
  #text(size: 8.6pt, fill: muted)[NexFleet #version — décembre 2026. Captures réalisées sur l'application en mode
  démonstration (données fictives). Visuels 3D de synthèse rendus avec Blender (Cycles) : ordinateur, téléphone et
  véhicule génériques, sans marque. Cartes : © OpenStreetMap (contributeurs), OpenFreeMap ; relief : AWS Terrain
  Tiles. Police : Inter (SIL Open Font License). Le logo CAMTEL est la propriété de CAMTEL et figure tel que publié
  par CAMTEL. Ce guide décrit le fonctionnement du logiciel ; il ne vaut pas validation ni mise en production par
  CAMTEL.]
]
