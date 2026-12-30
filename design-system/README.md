# Design system NexFleet

Ce dossier contient la source unique des jetons de design de NexFleet (Android Compose, bureau JavaFX, maquettes web), les générateurs qui produisent le code de chaque plateforme, et la batterie de tests qui garde l'accessibilité et la cohérence.

> **Direction active : « 03 · Haute tension »** (`directions/haute-tension/`), retenue pour Android et bureau. Elle n'utilise aucune couleur officielle CAMTEL : seul le logo porte la marque. Ses règles sont testées :
> - mandarine jamais en texte (aplat uniquement) ;
> - une seule surface citron par écran ;
> - écran de conduite forcé en « Nuit » ;
> - 7:1 en conduite.
>
> La direction `provisoire` (démonstration neutre) est conservée comme **référence de l'infrastructure**. Elle passe aussi les tests (`NF_DIRECTION_DIR=design-system/directions/provisoire`), ce qui prouve que l'outillage ne dépend d'aucune valeur.

## Architecture

```
design-system/
├── direction.json                 ← nom de la direction active (« provisoire »)
├── contrat/contrat.json           ← CE QUE TOUTE DIRECTION DOIT RESPECTER : jetons requis, paires de contraste,
│                                    seuils (WCAG, plein soleil, daltonisme, cibles, typo), groupes à distinguer
├── directions/
│   ├── haute-tension/             ← LES VALEURS de la direction retenue (format W3C DTCG 2025.10)
│   │   ├── base.tokens.json       palette (seules couleurs littérales), polices (+ faces embarquées), typographie,
│   │   │                          espacements, rayons, tailles/cibles, élévations, verre, mouvement, statuts (forme + libellé)
│   │   ├── clair.tokens.json      couleurs sémantiques claires (alias vers palette.*), aplats, conduite « Nuit »
│   │   ├── sombre.tokens.json     idem, thème sombre (conduite identique : Nuit forcée)
│   │   └── polices/               Inter + Bricolage Grotesque condensé, instances statiques OFL-1.1 (+ licences)
│   └── provisoire/                démonstration neutre (référence de l'infrastructure)
├── scripts/
│   ├── generer.mjs                ← génère build/ (Node ≥ 18, aucune dépendance)
│   ├── couleur.mjs                aide : hex → valeur DTCG, calcul de contraste
│   ├── instancier-polices.py      reproduit les TTF statiques depuis les polices variables (fontTools)
│   ├── lib/                       chargement/validation/résolution DTCG, calculs de couleur, analyses
│   └── gen/                       un générateur par cible (android, javafx, web, docs)
├── build/                         ← SORTIES GÉNÉRÉES, versionnées, ne jamais modifier à la main
│   ├── android/kotlin/cm/camtel/nextfleet/designsystem/NfTokens.kt, NfTheme.kt ; android/res/font/*.ttf
│   ├── javafx/nexfleet-jetons.css (+ @font-face), nexfleet-composants.css, polices/, cm/…/designsystem/NfJetons.java
│   ├── web/nexfleet-jetons.css (+ @font-face), polices/, catalogue.html (clair | sombre | conduite)
│   ├── docs/JETONS.md             référence lisible : valeurs, contrastes mesurés, daltonisme, correspondances M3
│   └── resolu/                    valeurs à plat, faces attendues, jetons « uniques » (comparés au rendu par les tests)
├── tests/                         jetons.test.mjs, mutations.mjs, javafx/, web/, android/
├── captures/                      PNG produits par les tests (catalogues JavaFX et web, daltonisme)
└── test.sh                        ← point d'entrée unique des tests
```

Flux : `directions/<active>/*.tokens.json` → validation DTCG, fusion base + thème, résolution des alias → générateurs → `build/`.

### Les jetons en trois couches

1. **Primitives** (`palette.*`, dans `base.tokens.json`). C'est le seul endroit où une couleur est écrite en littéral, et chaque valeur y est unique. Elles ne sont pas exposées aux apps.
2. **Sémantiques** (`color.*`, dans `clair`/`sombre`). Ce sont uniquement des alias vers la palette, et c'est ce que les écrans consomment : `background`, `surface`, `surface-elevated`, `surface-sunken`, `text.primary/secondary/tertiary`, `separator`, `border.control`, `focus`, `action.*`, `status.{success,warning,danger,info}.{content,container,on-container}`, `inverse.*`, `scrim`, `shadow`, `material.glass`, `map.*`, `driving.*`.
3. **Fondations communes** : `font.*`, `typography.*` (échelle `display-large` → `caption`, puis `numeric` en chiffres tabulaires, `plate` en mono pour les plaques, `driving`), `space.*` (base 4), `radius.*`, `size.target.{standard 48, field 56, driving 76}`, `size.icon.*`, `size.border.*`, `elevation.0–3` (ombres DTCG dont la couleur vient du thème), `material.glass.blur`, `motion.duration/easing/spring`.

Jetons propres à une direction : une direction peut **ajouter** des jetons au-delà du contrat (Haute tension ajoute `color.expressive.{mandarine,citron,rose,indigo}` + leurs `on-…`, `radius.tile.*` pour les coins asymétriques 28/28/80/28, `typography.hero` 96 px et `typography.speed` 150 px). Les générateurs les propagent aux trois plateformes, et les règles implicites du contrat s'y appliquent :
- tout `on-X` doit être lisible sur `X` : 4,5:1, ou 7:1 sous `color.driving` ;
- un jeton marqué `usage: "aplat"` ne porte jamais de texte ;
- un aplat marqué `unique: true` n'apparaît qu'une fois par écran ;
- chaque graisse utilisée doit avoir sa face embarquée.

La forme des API générées est **structurelle** : un jeton déclaré dans un fichier de thème reste dans `NfThemeValues`, même si ses valeurs claire et sombre sont égales. Changer des valeurs ne change donc jamais les signatures.

Écarts assumés par rapport à DTCG :
- DTCG n'a pas de type « chaîne ». Sont donc rangés dans `$extensions["cm.camtel.nexfleet"]`, comme le recommande la spécification :
  - la forme, le libellé, le glyphe et le chemin SVG des statuts ;
  - les correspondances de polices par plateforme et les faces embarquées (`faces` : graisse, fichier, nom de ressource Android, famille JavaFX) ;
  - les `fontFeatures` (`tnum`) ;
  - le rôle `usage: "aplat"` / `unique`.
- Les ressorts sont exprimés par deux jetons `number` (`damping-ratio`, `stiffness`), faute de type dédié.
- Les pointeurs `$ref` ne sont pas pris en charge (refusés explicitement). Seuls les alias `{…}` le sont.

## Changer de direction artistique

Aucun code, aucun générateur et aucun test ne change : seules les valeurs changent.

1. Copier une direction existante (`directions/haute-tension/`, ou `directions/provisoire/` pour partir de valeurs neutres sans polices) vers `directions/<nom>/`.
2. Y modifier les valeurs :
   - la palette, les polices et toutes les fondations dans `base.tokens.json` ;
   - les alias sémantiques et l'opacité du verre dans `clair.tokens.json` et `sombre.tokens.json` ;
   - dans `base.tokens.json`, `$extensions["cm.camtel.nexfleet"]` : `direction: "<nom>"`, `statut: "retenue"`.
   Pour convertir une couleur : `node design-system/scripts/couleur.mjs "#RRGGBB"`.
3. Mettre `"active": "<nom>"` dans `direction.json`.
4. Lancer `node design-system/scripts/generer.mjs`, puis `design-system/test.sh`.
5. Si un test échoue, c'est la direction qui ne respecte pas le contrat (contraste, daltonisme, cibles…). On corrige les valeurs, pas le contrat. Le contrat ne change que par décision explicite de l'équipe (par exemple pour ajouter un jeton requis).

Si une direction apporte des polices embarquées, il faut aussi :
- mettre à jour `$extensions.android` / `javafx` de `font.family.*` ;
- côté Android, passer les `FontFamily` (issues de `R.font`) à `NfTheme(fonts = NfFonts(...))` ;
- côté JavaFX, charger les fichiers de police avec `Font.loadFont` avant d'appliquer la feuille.

Un nouveau jeton sémantique (par exemple `color.map.traffic`) s'ajoute dans les deux thèmes et, s'il est requis, dans `contrat.json` avec ses paires de contraste. Les générateurs le propagent tout seuls aux trois plateformes.

## Lancer les tests

```bash
design-system/test.sh                  # tout
design-system/test.sh --regenerer      # régénère build/ puis teste
NF_ETAPES="jetons mutations" design-system/test.sh   # sous-ensemble : jetons mutations javafx web android
```

Prérequis :
- **jetons, mutations** : Node ≥ 18.
- **javafx** : JDK 21, JavaFX (`JAVAFX_LIB`, par défaut `/usr/share/openjfx/lib`) et `xvfb-run`.
- **web** : Python 3, `pip install playwright` et Google Chrome (`channel="chrome"`).
- **android** : Gradle ≥ 9 (`GRADLE`, ou détection automatique), SDK Android avec la plateforme 36 (`ANDROID_HOME`) et le réseau pour Maven Google/Central au premier lancement.

Un outil absent fait échouer l'étape. `NF_AUTORISER_SAUT=1` la marque SAUTÉE au lieu d'ÉCHEC, et elle n'est jamais comptée comme réussie. Le script sort avec le code 1 si au moins une étape échoue.

| Étape | Ce qui est vérifié |
|:--|:--|
| `jetons` (19 tests `node:test`) | Format DTCG valide (types, unités, cohérence hex/components), références résolues et absence de cycle. Jetons requis présents et typés dans les deux thèmes. Parité clair/sombre. Pas de couleur littérale hors palette, pas de doublon dans la palette ni dans un groupe de dimensions. Contraste WCAG 2.2 de chaque paire déclarée, dans les deux thèmes : 4,5:1 pour le texte, 3:1 pour l'interface, et le verre est composé sur le pire fond de carte. Plein soleil ≥ 7:1 pour les textes et actions de conduite. Statuts : forme, libellé, glyphe et SVG distincts, couleurs présentes. Daltonisme : deutéranopie, protanopie et tritanopie simulées (Machado 2009) ; deux couleurs d'un même groupe (contenus de statut, conteneurs, tracés de carte) doivent avoir un ΔE2000 ≥ 10 **ou** un rapport de luminance ≥ 1,5. Cibles ≥ 48/56/76. Échelle typographique strictement décroissante, taille ≥ 12 px, interlignes bornés, `tnum` présent, plaque en mono. Espacements en base 4 et croissants. Durées croissantes, opacité du verre ≥ 0,6. **`build/` identique à une régénération.** Chaque couleur exposée en Kotlin, en CSS JavaFX (clair et sombre) et en CSS web. **Aplats** : jamais en texte (contrat, CSS JavaFX, catalogue web, rôles `on*` de Material 3), toujours un `on-…`. **Polices** : fichiers TrueType présents, licence OFL jointe, une face par graisse utilisée. Courbes compatibles avec `Interpolator.SPLINE` (points dans [0, 1]). |
| `mutations` | 17 régressions volontaires, génériques (valables pour toute direction), appliquées à une copie : texte illisible, conduite sous 7:1, jeton manquant, alias cassé, couleur en dur, doublon, statut sans libellé ou de même forme, danger confondu avec attention, cible à 64 px, typo non monotone, espacement de 10 px, courbe refusée par JavaFX, texte marqué aplat, `on-X` ajouté illisible, face de police manquante, `build/` retouché. Chacune doit faire échouer **le test attendu**. |
| `javafx` | Les deux feuilles générées sont analysées sans erreur (`CssParser.errorsProperty`), et aucun avertissement CSS n'apparaît à l'application (variables non résolues…). Chaque `-nf-color-*` résolue par JavaFX doit égaler la source, dans les deux thèmes. Hauteurs rendues des boutons (standard, terrain, conduite) et des champs ≥ jetons. Formes de statut appliquées. **Chaque style typographique est rendu avec la face embarquée attendue** (aucun repli système). Troisième rendu « Conduite » (pilules ≥ 76 px, vitesse en Bricolage). `NfJetons.java` est compilé. Capture : `captures/javafx-catalogue.png` (clair, sombre, conduite). |
| `web` | Chrome sans erreur console. Chaque `--nf-color-*` calculée doit égaler la source dans les deux thèmes. Toutes les `@font-face` sont chargées. **Au plus une surface `unique` (citron) par écran.** 16 cibles mesurées ≥ jetons. Captures : `captures/web-catalogue.png` et `captures/web-daltonisme.png` (statuts et carte sous filtres de simulation). |
| `android` | Module Android de vérification `tests/android` avec les mêmes versions que l'app (AGP 9.3.1, Kotlin/Compose 2.2.10, BOM Compose 2025.06.00) : compile le Kotlin généré, les polices `res/font` (`R.font.nf_*`) et un petit catalogue Compose qui utilise l'API générée. Trois tests JVM comparent ensuite les valeurs **compilées** aux valeurs source (toutes les couleurs, cibles, statuts). |

## Ce que chaque plateforme reçoit

- **Compose**, paquet `cm.camtel.nextfleet.designsystem` :
  - `NfTokens` : `Light`/`Dark` (`NfThemeValues` : `NfColors`, ombres, opacité du verre), `Space.s4`, `Radius.lg`, `Size.Target.driving`, `Motion.Duration/Easing/Spring`, `Status.all` ;
  - `NfTheme(dark, fonts) { … }` : le `MaterialTheme` (ColorScheme M3 clair/sombre complet, sans couleur de repli de la palette violette M3), `nfTypography()` et `NfShapes` ;
  - `Nf.colors` / `Nf.type` / `Nf.values` pour ce que M3 ne porte pas (statuts, carte, conduite, verre), et `NfStatusMeta.toPath()`.
  Les correspondances M3 sont documentées dans `build/docs/JETONS.md`.
- **JavaFX** :
  - `nexfleet-jetons.css` : couleurs « looked-up » `-nf-color-*` dans `.root`, et thème sombre via la classe `dark` sur la racine (même convention que l'app actuelle) ;
  - `nexfleet-composants.css` : `.nf-bouton`, `-secondaire`, `-terrain`, `-conduite`, `.nf-champ`, `.nf-puce.nf-statut-*`, `.nf-carte`, `.nf-verre`, `.nf-plaque`, `.nf-type-*`, `.nf-conduite` ;
  - `NfJetons.java` : dimensions, `Duration`, `Interpolator.SPLINE`, enums `Statut` et `Couleur`.
- **Web** : custom properties `--nf-*` (clair par défaut, `[data-theme="dark"]` et `prefers-color-scheme`), classes `.nf-typography-*`, et `catalogue.html`.

## Limites connues (constatées, pas supposées)

- **JavaFX ne résout que des couleurs** comme variables. Les dimensions sont donc recopiées en dur dans `nexfleet-composants.css` à la génération, ce qui reste sûr tant que personne ne retouche le fichier (le test de fraîcheur le garantit). Le CSS JavaFX ne gère ni l'interlettrage, ni les fonctionnalités OpenType (`tnum`), ni le flou d'arrière-plan : le verre JavaFX est une teinte translucide sans flou. L'interligne est approché par `-fx-line-spacing`.
- **Graisses JavaFX** : JavaFX ne distingue que normal/gras dans une famille (constaté). Les faces 500, 600 et 800 sont donc des familles distinctes (« NF Inter Medium »…), que le générateur cible directement, et le test vérifie la face réellement rendue. Sans police embarquée (direction provisoire), 500 et 600 retombent sur 400.
- **Haute tension** :
  - la mandarine #FF5A1F ne fait que 5,96:1 avec l'encre. La pilule de **conduite** utilise donc une mandarine éclaircie #FF8048 (7,47:1), et la mandarine d'origine reste l'aplat des écrans à l'arrêt ;
  - le focus est indigo en clair (le citron sur crème ne fait que 1,03:1) et citron en sombre et en conduite ;
  - les teintes de statut hors palette (vert #127D61, brun #3F2101, conteneurs rose #F3B9CE et bleuet #B5BAF5, et leurs équivalents sombres) ont été **calculées** pour passer contraste et daltonisme. Le texte « Attention » en brun très foncé est peu distinct de l'encre : la puce mandarine et le losange portent l'information ;
  - les plaques restent en chasse fixe **système**, la direction ne fournissant pas de police mono ;
  - pas de verre (opacité 1, flou 0) ;
  - les interlignes des styles d'affiche sont à 1,1 au lieu d'environ 0,9 sur la planche, parce que le contrat impose ≥ 1,1.
- **États de flotte** : les invariants de la recherche (● mission, ■ arrêt, ◆ attention, ▲ alerte, ○ hors zone) ne sont pas encore des jetons du contrat. Seuls les 4 statuts conforme / attention / alerte / information le sont. À ajouter au contrat avant l'intégration des écrans de flotte.
- **Ombres** : la traduction est approchée. JavaFX utilise `dropshadow(gaussian)` avec rayon = flou et sans `spread`, et Compose expose `NfShadow.elevation` = flou / 2.
- **JavaFX testé en 11** (`/usr/share/openjfx`, seule version installée ici). L'app déclare sa propre version dans son `pom.xml`. Les fonctions CSS utilisées existent depuis JavaFX 8, mais le chargement n'a pas été rejoué avec la version de l'app.
- **Android** : compilé avec `compileSdk 36` (plateforme installée ici) alors que l'app vise 37. Il n'y a pas de capture d'écran Compose : le catalogue Compose est compilé mais pas rendu (ni Robolectric/Roborazzi, ni émulateur dans ce lot). Le rendu visuel n'est vérifié que pour JavaFX et le web.
- **Daltonisme** : c'est une simulation (Machado 2009, dichromatie complète) et non un test utilisateur. Les seuils ΔE2000 ≥ 10 / luminance ≥ 1,5 sont un choix d'équipe inscrit au contrat. Le sens repose d'abord sur la forme et le libellé.
- **Plein soleil** : vérifié par un rapport de contraste ≥ 7:1 (WCAG AAA), ce qui est un indicateur, pas une mesure en luminance réelle d'écran.
- Les valeurs `provisoire` ont été ajustées par recherche numérique pour passer le contrat. Elles n'ont aucune valeur de recommandation visuelle.
- **Mouvement** : la règle « aucune animation en conduite / si animations réduites » est documentée dans les jetons mais n'est pas testable statiquement. Elle relève de l'intégration.

## Intégration dans les apps (à faire ensuite, non réalisée)

Rien n'a été branché dans `apps/` : les écrans actuels gardent leur thème (`apps/android/.../app/Theme.kt`, `apps/desktop-javafx/.../nextfleet.css`).

**Android** (`apps/android`) :
1. Créer un module `:designsystem` (namespace `cm.camtel.nextfleet.designsystem`, comme `tests/android/build.gradle`) avec `kotlin.srcDirs += build/android/kotlin` et `res.srcDirs += build/android/res`. Les polices y sont référencées par `R.font.nf_*`.
2. Faire déléguer `NexFleetTheme` à `NfTheme()` : les polices embarquées sont déjà les valeurs par défaut de `NfFonts`. Retirer ensuite les polices Inter de l'app. Il faudra lever l'homonymie `object Nf` (l'app en a déjà un dans `cm.camtel.nextfleet.mobile.app`) par import aliasé ou renommage.
3. Remplacer écran par écran les `Nf.Blue`, `Color(0xFF…)` et tailles en dur par `MaterialTheme.colorScheme.*`, `Nf.colors.*` et `NfTokens.*`. Ajouter une règle lint ou un test qui interdit `Color(0x` hors de `designsystem`.
4. Mode conduite : `Nf.colors.driving*` (Nuit, quel que soit le thème), `NfTokens.Size.Target.driving`, `Nf.type.driving` / `Nf.type.speed`. Ressorts coupés en conduite et si `Settings.Global.ANIMATOR_DURATION_SCALE == 0`.
5. Ajouter `design-system/test.sh` (étapes `jetons mutations android`) au job CI Android.

**Bureau** (`apps/desktop-javafx`) :
1. Copier ou référencer `build/javafx/*.css` **et `build/javafx/polices/`** (chemins relatifs aux feuilles via `@font-face`) comme ressources, et `NfJetons.java` dans les sources (par exemple via `build-helper-maven-plugin` ou une copie en `generate-sources`).
2. Charger `nexfleet-jetons.css` puis `nexfleet-composants.css` **avant** `nextfleet.css`.
3. Réécrire les variables existantes de `nextfleet.css` (`-nf-bg`, `-nf-text`, `-nf-accent`, `-nf-red-text`…) en alias des nouvelles (`-nf-bg: -nf-color-background;`). Les noms générés commencent tous par `-nf-color-` et n'entrent donc pas en collision. Retirer ensuite les alias au fil des écrans.
4. La classe `dark` sur la racine bascule déjà les deux feuilles.
5. Ajouter les étapes `jetons mutations javafx` à la CI bureau.

**Les deux** : une capture de recette par écran (émulateur et `xvfb`) contre la nouvelle direction, une fois celle-ci choisie.
