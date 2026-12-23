<!-- FICHIER GÉNÉRÉ — NE PAS MODIFIER. Source : design-system/directions/haute-tension/ — node design-system/scripts/generer.mjs -->
# NexFleet — référence des jetons (direction « haute-tension »)

Noms de plateforme : Compose `NfTokens.Light.colors.<camelCase>` / `Nf.colors.<camelCase>` ; JavaFX `-nf-color-…` ; web `--nf-color-…`.

## Couleurs sémantiques

| Jeton | Clair | Sombre | Compose | Description |
|:--|:--|:--|:--|:--|
| `color.background` | `#FBF4E8` ← `palette.papier.creme` | `#17120E` ← `palette.encre.1000` | `background` |  |
| `color.surface` | `#FFFFFF` ← `palette.papier.blanc` | `#221B16` ← `palette.encre.surface-nuit` | `surface` |  |
| `color.surface-elevated` | `#FFFFFF` ← `palette.papier.blanc` | `#2D251F` ← `palette.encre.elevee-nuit` | `surfaceElevated` |  |
| `color.surface-sunken` | `#F2E8D6` ← `palette.papier.creme-fonce` | `#0E0B08` ← `palette.encre.profond` | `surfaceSunken` |  |
| `color.text.primary` | `#17120E` ← `palette.encre.1000` | `#FBF4E8` ← `palette.papier.creme` | `textPrimary` |  |
| `color.text.secondary` | `#5E554C` ← `palette.encre.700` | `#CFC4B6` ← `palette.encre.sable` | `textSecondary` |  |
| `color.text.tertiary` | `#6A6056` ← `palette.encre.600` | `#A3978A` ← `palette.encre.sable-2` | `textTertiary` |  |
| `color.separator` | `rgba(23, 18, 14, 0.12)` ← `palette.alpha.encre-12` | `rgba(251, 244, 232, 0.14)` ← `palette.alpha.creme-14` | `separator` |  |
| `color.border.control` | `#5E554C` ← `palette.encre.700` | `#A3978A` ← `palette.encre.sable-2` | `borderControl` |  |
| `color.focus` | `#3A1FD1` ← `palette.indigo.500` | `#E3FF3B` ← `palette.citron.500` | `focus` | Anneau de focus (le citron sur crème ne fait que 1,05:1). |
| `color.action.accent` | `#3A1FD1` ← `palette.indigo.500` | `#A99CFF` ← `palette.indigo.lavande` | `actionAccent` |  |
| `color.action.accent-pressed` | `#2A12A8` ← `palette.indigo.600` | `#C9C0FF` ← `palette.indigo.lavande-pale` | `actionAccentPressed` |  |
| `color.action.on-accent` | `#FFFFFF` ← `palette.papier.blanc` | `#17120E` ← `palette.encre.1000` | `actionOnAccent` |  |
| `color.action.accent-container` | `#E4DEFF` ← `palette.indigo.pale` | `#3A1FD1` ← `palette.indigo.500` | `actionAccentContainer` |  |
| `color.action.on-accent-container` | `#120A3D` ← `palette.nuit.fond` | `#FFFFFF` ← `palette.papier.blanc` | `actionOnAccentContainer` |  |
| `color.status.success.content` | `#127D61` ← `palette.statut.vert` | `#74ECBA` ← `palette.statut.menthe` | `statusSuccessContent` |  |
| `color.status.success.container` | `#B2E8AD` ← `palette.statut.vert-pale` | `#1E4E42` ← `palette.statut.vert-nuit` | `statusSuccessContainer` |  |
| `color.status.success.on-container` | `#17120E` ← `palette.encre.1000` | `#FBF4E8` ← `palette.papier.creme` | `statusSuccessOnContainer` |  |
| `color.status.warning.content` | `#3F2101` ← `palette.statut.brun` | `#FEB37A` ← `palette.statut.abricot` | `statusWarningContent` |  |
| `color.status.warning.container` | `#FF5A1F` ← `palette.mandarine.500` | `#733C12` ← `palette.statut.brun-nuit` | `statusWarningContainer` | Mandarine en aplat ; texte en encre. |
| `color.status.warning.on-container` | `#17120E` ← `palette.encre.1000` | `#FBF4E8` ← `palette.papier.creme` | `statusWarningOnContainer` |  |
| `color.status.danger.content` | `#C41E3A` ← `palette.alerte.500` | `#F66D7B` ← `palette.alerte.corail` | `statusDangerContent` |  |
| `color.status.danger.container` | `#F3B9CE` ← `palette.rose.alerte` | `#44071C` ← `palette.alerte.bordeaux` | `statusDangerContainer` |  |
| `color.status.danger.on-container` | `#17120E` ← `palette.encre.1000` | `#FBF4E8` ← `palette.papier.creme` | `statusDangerOnContainer` |  |
| `color.status.info.content` | `#3A1FD1` ← `palette.indigo.500` | `#A097F4` ← `palette.statut.pervenche` | `statusInfoContent` |  |
| `color.status.info.container` | `#B5BAF5` ← `palette.statut.bleuet` | `#352980` ← `palette.statut.indigo-nuit` | `statusInfoContainer` |  |
| `color.status.info.on-container` | `#17120E` ← `palette.encre.1000` | `#FBF4E8` ← `palette.papier.creme` | `statusInfoOnContainer` |  |
| `color.inverse.surface` | `#17120E` ← `palette.encre.1000` | `#FBF4E8` ← `palette.papier.creme` | `inverseSurface` |  |
| `color.inverse.text` | `#FBF4E8` ← `palette.papier.creme` | `#17120E` ← `palette.encre.1000` | `inverseText` |  |
| `color.inverse.accent` | `#A99CFF` ← `palette.indigo.lavande` | `#3A1FD1` ← `palette.indigo.500` | `inverseAccent` |  |
| `color.scrim` | `rgba(23, 18, 14, 0.5)` ← `palette.alpha.encre-50` | `rgba(0, 0, 0, 0.6)` ← `palette.alpha.noir-60` | `scrim` |  |
| `color.shadow` | `rgba(23, 18, 14, 0.1)` ← `palette.alpha.encre-10` | `rgba(0, 0, 0, 0.5)` ← `palette.alpha.noir-50` | `shadow` |  |
| `color.material.glass` | `#FFFFFF` ← `palette.papier.blanc` | `#221B16` ← `palette.encre.surface-nuit` | `materialGlass` |  |
| `color.map.land` | `#ECE8FF` ← `palette.carte.terre-clair` | `#1F1838` ← `palette.carte.terre-sombre` | `mapLand` |  |
| `color.map.water` | `#BFE6F0` ← `palette.carte.eau-clair` | `#12304A` ← `palette.carte.eau-sombre` | `mapWater` |  |
| `color.map.road` | `#FFFFFF` ← `palette.papier.blanc` | `#3A3058` ← `palette.carte.route-sombre` | `mapRoad` |  |
| `color.map.label` | `#5E554C` ← `palette.encre.700` | `#CFC4B6` ← `palette.encre.sable` | `mapLabel` |  |
| `color.map.route` | `#3A1FD1` ← `palette.indigo.500` | `#A99CFF` ← `palette.indigo.lavande` | `mapRoute` |  |
| `color.map.vehicle` | `#17120E` ← `palette.encre.1000` | `#FBF4E8` ← `palette.papier.creme` | `mapVehicle` |  |
| `color.map.vehicle-outline` | `#FFFFFF` ← `palette.papier.blanc` | `#17120E` ← `palette.encre.1000` | `mapVehicleOutline` |  |
| `color.map.geofence` | `#C41E3A` ← `palette.alerte.500` | `#F66D7B` ← `palette.alerte.corail` | `mapGeofence` |  |
| `color.driving.background` | `#120A3D` ← `palette.nuit.fond` | `#120A3D` ← `palette.nuit.fond` | `drivingBackground` | Nuit forcée, quel que soit le thème. |
| `color.driving.surface` | `#1B104B` ← `palette.nuit.surface` | `#1B104B` ← `palette.nuit.surface` | `drivingSurface` |  |
| `color.driving.text` | `#FBF4E8` ← `palette.papier.creme` | `#FBF4E8` ← `palette.papier.creme` | `drivingText` |  |
| `color.driving.text-secondary` | `#A99CFF` ← `palette.indigo.lavande` | `#A99CFF` ← `palette.indigo.lavande` | `drivingTextSecondary` |  |
| `color.driving.action` | `#FF8048` ← `palette.mandarine.nuit` | `#FF8048` ← `palette.mandarine.nuit` | `drivingAction` | Pilule d’action de conduite (aplat). |
| `color.driving.on-action` | `#17120E` ← `palette.encre.1000` | `#17120E` ← `palette.encre.1000` | `drivingOnAction` |  |
| `color.driving.highlight` | `#E3FF3B` ← `palette.citron.500` | `#E3FF3B` ← `palette.citron.500` | `drivingHighlight` | La seule surface citron de l’écran : l’instruction. |
| `color.driving.on-highlight` | `#17120E` ← `palette.encre.1000` | `#17120E` ← `palette.encre.1000` | `drivingOnHighlight` |  |
| `color.driving.map-land` | `#2A1C8A` ← `palette.nuit.carte` | `#2A1C8A` ← `palette.nuit.carte` | `drivingMapLand` |  |
| `color.driving.map-route` | `#E3FF3B` ← `palette.citron.500` | `#E3FF3B` ← `palette.citron.500` | `drivingMapRoute` |  |
| `color.expressive.mandarine` | `#FF5A1F` ← `palette.mandarine.500` | `#FF5A1F` ← `palette.mandarine.500` | `expressiveMandarine` | Aplat d’action. Jamais porteur de texte sur crème. |
| `color.expressive.on-mandarine` | `#17120E` ← `palette.encre.1000` | `#17120E` ← `palette.encre.1000` | `expressiveOnMandarine` |  |
| `color.expressive.citron` | `#E3FF3B` ← `palette.citron.500` | `#E3FF3B` ← `palette.citron.500` | `expressiveCitron` | Une seule surface citron par écran. |
| `color.expressive.on-citron` | `#17120E` ← `palette.encre.1000` | `#17120E` ← `palette.encre.1000` | `expressiveOnCitron` |  |
| `color.expressive.rose` | `#FFB3D9` ← `palette.rose.500` | `#FFB3D9` ← `palette.rose.500` | `expressiveRose` | Aplat secondaire (bon carburant, « ! »). |
| `color.expressive.on-rose` | `#17120E` ← `palette.encre.1000` | `#17120E` ← `palette.encre.1000` | `expressiveOnRose` |  |
| `color.expressive.indigo` | `#3A1FD1` ← `palette.indigo.500` | `#3A1FD1` ← `palette.indigo.500` | `expressiveIndigo` | Aplat de tuile. |
| `color.expressive.on-indigo` | `#FFFFFF` ← `palette.papier.blanc` | `#FFFFFF` ← `palette.papier.blanc` | `expressiveOnIndigo` |  |

Opacité du verre : clair 1, sombre 1 ; flou 0 px (non reproductible en JavaFX).

## Aplats — jamais porteurs de texte

Un aplat est une surface de couleur ; le texte posé dessus est toujours son frère « on-… ». L’usage en texte est interdit par rôle (règle testée), quel que soit le rapport affiché en dernière colonne.

| Aplat | Unique par écran | Texte dessus | Rapport (clair / sombre) | Aplat sur le fond, pour information (clair / sombre) |
|:--|:--|:--|--:|--:|
| `color.status.warning.container` | non | `color.status.warning.on-container` | 5,96 / 8,06 | 2,85 / 2,11 |
| `color.driving.action` | non | `color.driving.on-action` | 7,47 / 7,47 | 7,42 / 7,42 |
| `color.driving.highlight` | oui | `color.driving.on-highlight` | 16,50 / 16,50 | 16,40 / 16,40 |
| `color.expressive.mandarine` | non | `color.expressive.on-mandarine` | 5,96 / 5,96 | 2,85 / 5,96 |
| `color.expressive.citron` | oui | `color.expressive.on-citron` | 16,50 / 16,50 | 1,03 / 16,50 |
| `color.expressive.rose` | non | `color.expressive.on-rose` | 11,25 / 11,25 | 1,51 / 11,25 |
| `color.expressive.indigo` | non | `color.expressive.on-indigo` | 9,14 / 9,14 | 8,36 / 2,03 |

## Polices embarquées (OFL-1.1)

| Fichier | Graisse | Android (`R.font`) | JavaFX (famille CSS) |
|:--|--:|:--|:--|
| `polices/nf_inter_regular.ttf` | 400 | `nf_inter_regular` | « NF Inter » |
| `polices/nf_inter_medium.ttf` | 500 | `nf_inter_medium` | « NF Inter Medium » |
| `polices/nf_inter_semibold.ttf` | 600 | `nf_inter_semibold` | « NF Inter SemiBold » |
| `polices/nf_inter_bold.ttf` | 700 | `nf_inter_bold` | « NF Inter » gras |
| `polices/nf_bricolage_condensed_bold.ttf` | 700 | `nf_bricolage_condensed_bold` | « NF Bricolage Condensed » gras |
| `polices/nf_bricolage_condensed_extrabold.ttf` | 800 | `nf_bricolage_condensed_extrabold` | « NF Bricolage Condensed ExtraBold » |

## Statuts — forme, libellé, couleur

| Statut | Libellé | Forme | Glyphe | Chemin SVG (24×24) |
|:--|:--|:--|:--|:--|
| success | Conforme | cercle | ● | `M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20z` |
| warning | Attention | losange | ◆ | `M12 1L23 12L12 23L1 12z` |
| danger | Alerte | triangle | ▲ | `M12 2L23 21H1z` |
| info | Information | carré | ■ | `M4 4H20V20H4z` |

## Typographie

| Style | Famille | Taille | Interligne | Graisse | Interlettrage | Particularités |
|:--|:--|--:|--:|--:|--:|:--|
| `typography.display-large` | `font.family.display` | 96 px | 1.1 (105.6 px) | 800 | -2 px |  Affiche, chiffre de tuile. |
| `typography.display` | `font.family.display` | 72 px | 1.1 (79.2 px) | 800 | -1.5 px |  |
| `typography.headline` | `font.family.display` | 46 px | 1.1 (50.6 px) | 700 | -1 px |  Titre éditorial (« Lundi matin, 07:42 »). |
| `typography.title-large` | `font.family.display` | 30 px | 1.15 (34.5 px) | 700 | -0.5 px |  |
| `typography.title` | `font.family.text` | 22 px | 1.27 (27.94 px) | 700 | -0.2 px |  |
| `typography.body-large` | `font.family.text` | 17 px | 1.47 (24.99 px) | 500 | 0 px |  |
| `typography.body` | `font.family.text` | 15 px | 1.47 (22.05 px) | 500 | 0 px |  Corps : Inter 500. |
| `typography.label` | `font.family.text` | 14 px | 1.29 (18.06 px) | 700 | 0.1 px |  Étiquette : Inter 700. |
| `typography.caption` | `font.family.text` | 13 px | 1.38 (17.94 px) | 500 | 0.1 px |  |
| `typography.numeric` | `font.family.text` | 17 px | 1.41 (23.97 px) | 600 | 0 px | OpenType tnum, lnum Chiffres tabulaires (montants, kilométrages). |
| `typography.plate` | `font.family.mono` | 18 px | 1.33 (23.94 px) | 700 | 1 px |  Plaques d’immatriculation. |
| `typography.driving` | `font.family.display` | 34 px | 1.12 (38.08 px) | 800 | -0.5 px |  Instruction de conduite. |
| `typography.hero` | `font.family.display` | 96 px | 1.1 (105.6 px) | 800 | -2 px | OpenType tnum, lnum Chiffre héros d’une tuile (bento). |
| `typography.speed` | `font.family.display` | 150 px | 1.1 (165 px) | 800 | -4 px | OpenType tnum, lnum Vitesse en conduite (Bricolage condensé). |

| Famille | Pile | Android | JavaFX |
|:--|:--|:--|:--|
| `font.family.text` | NF Inter, Inter, system-ui, sans-serif | SansSerif | System |
| `font.family.display` | NF Bricolage Condensed, Bricolage Grotesque, Arial Narrow, sans-serif | SansSerif | System |
| `font.family.mono` | ui-monospace, DejaVu Sans Mono, Menlo, Consolas, monospace | Monospace | Monospaced |

## Espacements

| Jeton | Valeur | Description |
|:--|--:|:--|
| `space.0` | 0 px |  |
| `space.1` | 4 px |  |
| `space.2` | 8 px |  |
| `space.3` | 12 px |  |
| `space.4` | 16 px |  |
| `space.5` | 20 px |  |
| `space.6` | 24 px |  |
| `space.8` | 32 px |  |
| `space.10` | 40 px |  |
| `space.12` | 48 px |  |
| `space.16` | 64 px |  |

## Rayons

| Jeton | Valeur | Description |
|:--|--:|:--|
| `radius.none` | 0 px |  |
| `radius.sm` | 8 px |  |
| `radius.md` | 14 px |  |
| `radius.lg` | 20 px | Rayon de la direction (20). |
| `radius.xl` | 30 px | Rayon de la direction (30). |
| `radius.xxl` | 38 px | Rayon de la direction (38). |
| `radius.full` | 999 px | Pilules (actions). |
| `radius.tile.top-start` | 28 px |  |
| `radius.tile.top-end` | 28 px |  |
| `radius.tile.bottom-end` | 80 px |  |
| `radius.tile.bottom-start` | 28 px |  |

## Tailles et cibles

| Jeton | Valeur | Description |
|:--|--:|:--|
| `size.target.standard` | 48 px | Cible minimale (≥ 48 dp). |
| `size.target.field` | 64 px | Actions de mission (64 à 80 dp). |
| `size.target.driving` | 76 px | Pilules de conduite (76 dp). |
| `size.icon.sm` | 16 px |  |
| `size.icon.md` | 20 px |  |
| `size.icon.lg` | 24 px |  |
| `size.icon.xl` | 32 px |  |
| `size.border.hairline` | 1 px |  |
| `size.border.focus` | 3 px |  |

## Élévations

| Niveau | Décalage Y | Flou | Couleur clair | Couleur sombre |
|:--|--:|--:|:--|:--|
| `elevation.0` | 0 px | 0 px | `rgba(23, 18, 14, 0.1)` | `rgba(0, 0, 0, 0.5)` |
| `elevation.1` | 1 px | 2 px | `rgba(23, 18, 14, 0.1)` | `rgba(0, 0, 0, 0.5)` |
| `elevation.2` | 6 px | 16 px | `rgba(23, 18, 14, 0.1)` | `rgba(0, 0, 0, 0.5)` |
| `elevation.3` | 16 px | 40 px | `rgba(23, 18, 14, 0.1)` | `rgba(0, 0, 0, 0.5)` |

## Mouvement

| Jeton | Valeur |
|:--|:--|
| `motion.duration.instant` | 90 ms |
| `motion.duration.short` | 160 ms |
| `motion.duration.medium` | 280 ms |
| `motion.duration.long` | 450 ms |
| `motion.duration.extra-long` | 700 ms |
| `motion.easing.standard` | cubic-bezier(0.2, 0, 0, 1) |
| `motion.easing.decelerate` | cubic-bezier(0.05, 0.7, 0.1, 1) |
| `motion.easing.accelerate` | cubic-bezier(0.3, 0, 0.8, 0.15) |
| `motion.easing.emphasized` | cubic-bezier(0.3, 0, 0, 1) |
| `motion.spring.standard.damping-ratio` | 0.8 |
| `motion.spring.standard.stiffness` | 380 |
| `motion.spring.gentle.damping-ratio` | 0.8 |
| `motion.spring.gentle.stiffness` | 200 |
| `motion.spring.snappy.damping-ratio` | 0.8 |
| `motion.spring.snappy.stiffness` | 1400 |

## Contrastes (WCAG 2.2) — mesurés à la génération

Seuils : texte 4,5:1, interface 3,0:1, plein soleil (conduite) 7,0:1.

### Thème clair

| Premier plan | Fond | Niveau | Rapport | Résultat |
|:--|:--|:--|--:|:--|
| `color.text.primary` | `color.background` | texte (≥ 4,5) | 17,01:1 | conforme |
| `color.text.primary` | `color.surface` | texte (≥ 4,5) | 18,60:1 | conforme |
| `color.text.primary` | `color.surface-elevated` | texte (≥ 4,5) | 18,60:1 | conforme |
| `color.text.primary` | `color.surface-sunken` | texte (≥ 4,5) | 15,31:1 | conforme |
| `color.text.secondary` | `color.background` | texte (≥ 4,5) | 6,67:1 | conforme |
| `color.text.secondary` | `color.surface` | texte (≥ 4,5) | 7,29:1 | conforme |
| `color.text.secondary` | `color.surface-elevated` | texte (≥ 4,5) | 7,29:1 | conforme |
| `color.text.secondary` | `color.surface-sunken` | texte (≥ 4,5) | 6,00:1 | conforme |
| `color.text.tertiary` | `color.background` | texte (≥ 4,5) | 5,62:1 | conforme |
| `color.text.tertiary` | `color.surface` | texte (≥ 4,5) | 6,14:1 | conforme |
| `color.text.tertiary` | `color.surface-elevated` | texte (≥ 4,5) | 6,14:1 | conforme |
| `color.action.accent` | `color.background` | texte (≥ 4,5) | 8,36:1 | conforme |
| `color.action.accent` | `color.surface` | texte (≥ 4,5) | 9,14:1 | conforme |
| `color.action.accent` | `color.surface-elevated` | texte (≥ 4,5) | 9,14:1 | conforme |
| `color.action.on-accent` | `color.action.accent` | texte (≥ 4,5) | 9,14:1 | conforme |
| `color.action.on-accent` | `color.action.accent-pressed` | texte (≥ 4,5) | 12,00:1 | conforme |
| `color.action.on-accent-container` | `color.action.accent-container` | texte (≥ 4,5) | 14,25:1 | conforme |
| `color.inverse.text` | `color.inverse.surface` | texte (≥ 4,5) | 17,01:1 | conforme |
| `color.inverse.accent` | `color.inverse.surface` | texte (≥ 4,5) | 7,87:1 | conforme |
| `color.status.success.content` | `color.background` | texte (≥ 4,5) | 4,65:1 | conforme |
| `color.status.success.content` | `color.surface` | texte (≥ 4,5) | 5,08:1 | conforme |
| `color.status.success.content` | `color.surface-elevated` | texte (≥ 4,5) | 5,08:1 | conforme |
| `color.status.warning.content` | `color.background` | texte (≥ 4,5) | 13,44:1 | conforme |
| `color.status.warning.content` | `color.surface` | texte (≥ 4,5) | 14,69:1 | conforme |
| `color.status.warning.content` | `color.surface-elevated` | texte (≥ 4,5) | 14,69:1 | conforme |
| `color.status.danger.content` | `color.background` | texte (≥ 4,5) | 5,35:1 | conforme |
| `color.status.danger.content` | `color.surface` | texte (≥ 4,5) | 5,84:1 | conforme |
| `color.status.danger.content` | `color.surface-elevated` | texte (≥ 4,5) | 5,84:1 | conforme |
| `color.status.info.content` | `color.background` | texte (≥ 4,5) | 8,36:1 | conforme |
| `color.status.info.content` | `color.surface` | texte (≥ 4,5) | 9,14:1 | conforme |
| `color.status.info.content` | `color.surface-elevated` | texte (≥ 4,5) | 9,14:1 | conforme |
| `color.status.success.on-container` | `color.status.success.container` | texte (≥ 4,5) | 13,32:1 | conforme |
| `color.status.warning.on-container` | `color.status.warning.container` | texte (≥ 4,5) | 5,96:1 | conforme |
| `color.status.danger.on-container` | `color.status.danger.container` | texte (≥ 4,5) | 11,19:1 | conforme |
| `color.status.info.on-container` | `color.status.info.container` | texte (≥ 4,5) | 10,01:1 | conforme |
| `color.status.success.content` | `color.status.success.container` | interface (≥ 3,0) | 3,64:1 | conforme |
| `color.status.warning.content` | `color.status.warning.container` | interface (≥ 3,0) | 4,71:1 | conforme |
| `color.status.danger.content` | `color.status.danger.container` | interface (≥ 3,0) | 3,52:1 | conforme |
| `color.status.info.content` | `color.status.info.container` | interface (≥ 3,0) | 4,92:1 | conforme |
| `color.border.control` | `color.background` | interface (≥ 3,0) | 6,67:1 | conforme |
| `color.border.control` | `color.surface` | interface (≥ 3,0) | 7,29:1 | conforme |
| `color.border.control` | `color.surface-elevated` | interface (≥ 3,0) | 7,29:1 | conforme |
| `color.focus` | `color.background` | interface (≥ 3,0) | 8,36:1 | conforme |
| `color.focus` | `color.surface` | interface (≥ 3,0) | 9,14:1 | conforme |
| `color.focus` | `color.surface-elevated` | interface (≥ 3,0) | 9,14:1 | conforme |
| `color.action.accent` | `color.background` | interface (≥ 3,0) | 8,36:1 | conforme |
| `color.action.accent` | `color.surface` | interface (≥ 3,0) | 9,14:1 | conforme |
| `color.text.primary` | `color.material.glass (opacité 1) sur color.background` | texte (≥ 4,5) | 18,60:1 | conforme |
| `color.text.primary` | `color.material.glass (opacité 1) sur color.map.land` | texte (≥ 4,5) | 18,60:1 | conforme |
| `color.text.primary` | `color.material.glass (opacité 1) sur color.map.water` | texte (≥ 4,5) | 18,60:1 | conforme |
| `color.text.primary` | `color.material.glass (opacité 1) sur color.map.road` | texte (≥ 4,5) | 18,60:1 | conforme |
| `color.text.primary` | `color.material.glass (opacité 1) sur color.map.route` | texte (≥ 4,5) | 18,60:1 | conforme |
| `color.text.primary` | `color.material.glass (opacité 1) sur color.map.geofence` | texte (≥ 4,5) | 18,60:1 | conforme |
| `color.text.secondary` | `color.material.glass (opacité 1) sur color.background` | texte (≥ 4,5) | 7,29:1 | conforme |
| `color.text.secondary` | `color.material.glass (opacité 1) sur color.map.land` | texte (≥ 4,5) | 7,29:1 | conforme |
| `color.text.secondary` | `color.material.glass (opacité 1) sur color.map.water` | texte (≥ 4,5) | 7,29:1 | conforme |
| `color.text.secondary` | `color.material.glass (opacité 1) sur color.map.road` | texte (≥ 4,5) | 7,29:1 | conforme |
| `color.text.secondary` | `color.material.glass (opacité 1) sur color.map.route` | texte (≥ 4,5) | 7,29:1 | conforme |
| `color.text.secondary` | `color.material.glass (opacité 1) sur color.map.geofence` | texte (≥ 4,5) | 7,29:1 | conforme |
| `color.map.route` | `color.map.land` | interface (≥ 3,0) | 7,64:1 | conforme |
| `color.map.route` | `color.map.road` | interface (≥ 3,0) | 9,14:1 | conforme |
| `color.map.route` | `color.map.water` | interface (≥ 3,0) | 6,88:1 | conforme |
| `color.map.geofence` | `color.map.land` | interface (≥ 3,0) | 4,88:1 | conforme |
| `color.map.geofence` | `color.map.road` | interface (≥ 3,0) | 5,84:1 | conforme |
| `color.map.vehicle` | `color.map.land` | interface (≥ 3,0) | 15,54:1 | conforme |
| `color.map.vehicle` | `color.map.road` | interface (≥ 3,0) | 18,60:1 | conforme |
| `color.map.vehicle` | `color.map.water` | interface (≥ 3,0) | 13,98:1 | conforme |
| `color.map.vehicle-outline` | `color.map.vehicle` | interface (≥ 3,0) | 18,60:1 | conforme |
| `color.map.label` | `color.map.land` | texte (≥ 4,5) | 6,10:1 | conforme |
| `color.map.label` | `color.map.road` | texte (≥ 4,5) | 7,29:1 | conforme |
| `color.driving.text` | `color.driving.background` | pleinSoleil (≥ 7,0) | 16,90:1 | conforme |
| `color.driving.text` | `color.driving.surface` | pleinSoleil (≥ 7,0) | 15,72:1 | conforme |
| `color.driving.text-secondary` | `color.driving.background` | pleinSoleil (≥ 7,0) | 7,82:1 | conforme |
| `color.driving.text-secondary` | `color.driving.surface` | pleinSoleil (≥ 7,0) | 7,27:1 | conforme |
| `color.driving.on-action` | `color.driving.action` | pleinSoleil (≥ 7,0) | 7,47:1 | conforme |
| `color.driving.on-highlight` | `color.driving.highlight` | pleinSoleil (≥ 7,0) | 16,50:1 | conforme |
| `color.driving.action` | `color.driving.background` | interface (≥ 3,0) | 7,42:1 | conforme |
| `color.driving.action` | `color.driving.surface` | interface (≥ 3,0) | 6,90:1 | conforme |
| `color.driving.highlight` | `color.driving.background` | interface (≥ 3,0) | 16,40:1 | conforme |
| `color.driving.map-route` | `color.driving.map-land` | interface (≥ 3,0) | 11,42:1 | conforme |
| `color.expressive.on-mandarine` | `color.expressive.mandarine` | texte (≥ 4,5) | 5,96:1 | conforme |
| `color.expressive.on-citron` | `color.expressive.citron` | texte (≥ 4,5) | 16,50:1 | conforme |
| `color.expressive.on-rose` | `color.expressive.rose` | texte (≥ 4,5) | 11,25:1 | conforme |
| `color.expressive.on-indigo` | `color.expressive.indigo` | texte (≥ 4,5) | 9,14:1 | conforme |

### Thème sombre

| Premier plan | Fond | Niveau | Rapport | Résultat |
|:--|:--|:--|--:|:--|
| `color.text.primary` | `color.background` | texte (≥ 4,5) | 17,01:1 | conforme |
| `color.text.primary` | `color.surface` | texte (≥ 4,5) | 15,54:1 | conforme |
| `color.text.primary` | `color.surface-elevated` | texte (≥ 4,5) | 13,76:1 | conforme |
| `color.text.primary` | `color.surface-sunken` | texte (≥ 4,5) | 17,95:1 | conforme |
| `color.text.secondary` | `color.background` | texte (≥ 4,5) | 10,82:1 | conforme |
| `color.text.secondary` | `color.surface` | texte (≥ 4,5) | 9,89:1 | conforme |
| `color.text.secondary` | `color.surface-elevated` | texte (≥ 4,5) | 8,76:1 | conforme |
| `color.text.secondary` | `color.surface-sunken` | texte (≥ 4,5) | 11,42:1 | conforme |
| `color.text.tertiary` | `color.background` | texte (≥ 4,5) | 6,51:1 | conforme |
| `color.text.tertiary` | `color.surface` | texte (≥ 4,5) | 5,95:1 | conforme |
| `color.text.tertiary` | `color.surface-elevated` | texte (≥ 4,5) | 5,27:1 | conforme |
| `color.action.accent` | `color.background` | texte (≥ 4,5) | 7,87:1 | conforme |
| `color.action.accent` | `color.surface` | texte (≥ 4,5) | 7,19:1 | conforme |
| `color.action.accent` | `color.surface-elevated` | texte (≥ 4,5) | 6,37:1 | conforme |
| `color.action.on-accent` | `color.action.accent` | texte (≥ 4,5) | 7,87:1 | conforme |
| `color.action.on-accent` | `color.action.accent-pressed` | texte (≥ 4,5) | 11,04:1 | conforme |
| `color.action.on-accent-container` | `color.action.accent-container` | texte (≥ 4,5) | 9,14:1 | conforme |
| `color.inverse.text` | `color.inverse.surface` | texte (≥ 4,5) | 17,01:1 | conforme |
| `color.inverse.accent` | `color.inverse.surface` | texte (≥ 4,5) | 8,36:1 | conforme |
| `color.status.success.content` | `color.background` | texte (≥ 4,5) | 12,80:1 | conforme |
| `color.status.success.content` | `color.surface` | texte (≥ 4,5) | 11,69:1 | conforme |
| `color.status.success.content` | `color.surface-elevated` | texte (≥ 4,5) | 10,35:1 | conforme |
| `color.status.warning.content` | `color.background` | texte (≥ 4,5) | 10,58:1 | conforme |
| `color.status.warning.content` | `color.surface` | texte (≥ 4,5) | 9,66:1 | conforme |
| `color.status.warning.content` | `color.surface-elevated` | texte (≥ 4,5) | 8,56:1 | conforme |
| `color.status.danger.content` | `color.background` | texte (≥ 4,5) | 6,55:1 | conforme |
| `color.status.danger.content` | `color.surface` | texte (≥ 4,5) | 5,98:1 | conforme |
| `color.status.danger.content` | `color.surface-elevated` | texte (≥ 4,5) | 5,30:1 | conforme |
| `color.status.info.content` | `color.background` | texte (≥ 4,5) | 7,29:1 | conforme |
| `color.status.info.content` | `color.surface` | texte (≥ 4,5) | 6,66:1 | conforme |
| `color.status.info.content` | `color.surface-elevated` | texte (≥ 4,5) | 5,89:1 | conforme |
| `color.status.success.on-container` | `color.status.success.container` | texte (≥ 4,5) | 8,64:1 | conforme |
| `color.status.warning.on-container` | `color.status.warning.container` | texte (≥ 4,5) | 8,06:1 | conforme |
| `color.status.danger.on-container` | `color.status.danger.container` | texte (≥ 4,5) | 14,85:1 | conforme |
| `color.status.info.on-container` | `color.status.info.container` | texte (≥ 4,5) | 10,79:1 | conforme |
| `color.status.success.content` | `color.status.success.container` | interface (≥ 3,0) | 6,50:1 | conforme |
| `color.status.warning.content` | `color.status.warning.container` | interface (≥ 3,0) | 5,01:1 | conforme |
| `color.status.danger.content` | `color.status.danger.container` | interface (≥ 3,0) | 5,72:1 | conforme |
| `color.status.info.content` | `color.status.info.container` | interface (≥ 3,0) | 4,62:1 | conforme |
| `color.border.control` | `color.background` | interface (≥ 3,0) | 6,51:1 | conforme |
| `color.border.control` | `color.surface` | interface (≥ 3,0) | 5,95:1 | conforme |
| `color.border.control` | `color.surface-elevated` | interface (≥ 3,0) | 5,27:1 | conforme |
| `color.focus` | `color.background` | interface (≥ 3,0) | 16,50:1 | conforme |
| `color.focus` | `color.surface` | interface (≥ 3,0) | 15,07:1 | conforme |
| `color.focus` | `color.surface-elevated` | interface (≥ 3,0) | 13,35:1 | conforme |
| `color.action.accent` | `color.background` | interface (≥ 3,0) | 7,87:1 | conforme |
| `color.action.accent` | `color.surface` | interface (≥ 3,0) | 7,19:1 | conforme |
| `color.text.primary` | `color.material.glass (opacité 1) sur color.background` | texte (≥ 4,5) | 15,54:1 | conforme |
| `color.text.primary` | `color.material.glass (opacité 1) sur color.map.land` | texte (≥ 4,5) | 15,54:1 | conforme |
| `color.text.primary` | `color.material.glass (opacité 1) sur color.map.water` | texte (≥ 4,5) | 15,54:1 | conforme |
| `color.text.primary` | `color.material.glass (opacité 1) sur color.map.road` | texte (≥ 4,5) | 15,54:1 | conforme |
| `color.text.primary` | `color.material.glass (opacité 1) sur color.map.route` | texte (≥ 4,5) | 15,54:1 | conforme |
| `color.text.primary` | `color.material.glass (opacité 1) sur color.map.geofence` | texte (≥ 4,5) | 15,54:1 | conforme |
| `color.text.secondary` | `color.material.glass (opacité 1) sur color.background` | texte (≥ 4,5) | 9,89:1 | conforme |
| `color.text.secondary` | `color.material.glass (opacité 1) sur color.map.land` | texte (≥ 4,5) | 9,89:1 | conforme |
| `color.text.secondary` | `color.material.glass (opacité 1) sur color.map.water` | texte (≥ 4,5) | 9,89:1 | conforme |
| `color.text.secondary` | `color.material.glass (opacité 1) sur color.map.road` | texte (≥ 4,5) | 9,89:1 | conforme |
| `color.text.secondary` | `color.material.glass (opacité 1) sur color.map.route` | texte (≥ 4,5) | 9,89:1 | conforme |
| `color.text.secondary` | `color.material.glass (opacité 1) sur color.map.geofence` | texte (≥ 4,5) | 9,89:1 | conforme |
| `color.map.route` | `color.map.land` | interface (≥ 3,0) | 7,13:1 | conforme |
| `color.map.route` | `color.map.road` | interface (≥ 3,0) | 5,10:1 | conforme |
| `color.map.route` | `color.map.water` | interface (≥ 3,0) | 5,74:1 | conforme |
| `color.map.geofence` | `color.map.land` | interface (≥ 3,0) | 5,93:1 | conforme |
| `color.map.geofence` | `color.map.road` | interface (≥ 3,0) | 4,24:1 | conforme |
| `color.map.vehicle` | `color.map.land` | interface (≥ 3,0) | 15,42:1 | conforme |
| `color.map.vehicle` | `color.map.road` | interface (≥ 3,0) | 11,02:1 | conforme |
| `color.map.vehicle` | `color.map.water` | interface (≥ 3,0) | 12,41:1 | conforme |
| `color.map.vehicle-outline` | `color.map.vehicle` | interface (≥ 3,0) | 17,01:1 | conforme |
| `color.map.label` | `color.map.land` | texte (≥ 4,5) | 9,81:1 | conforme |
| `color.map.label` | `color.map.road` | texte (≥ 4,5) | 7,01:1 | conforme |
| `color.driving.text` | `color.driving.background` | pleinSoleil (≥ 7,0) | 16,90:1 | conforme |
| `color.driving.text` | `color.driving.surface` | pleinSoleil (≥ 7,0) | 15,72:1 | conforme |
| `color.driving.text-secondary` | `color.driving.background` | pleinSoleil (≥ 7,0) | 7,82:1 | conforme |
| `color.driving.text-secondary` | `color.driving.surface` | pleinSoleil (≥ 7,0) | 7,27:1 | conforme |
| `color.driving.on-action` | `color.driving.action` | pleinSoleil (≥ 7,0) | 7,47:1 | conforme |
| `color.driving.on-highlight` | `color.driving.highlight` | pleinSoleil (≥ 7,0) | 16,50:1 | conforme |
| `color.driving.action` | `color.driving.background` | interface (≥ 3,0) | 7,42:1 | conforme |
| `color.driving.action` | `color.driving.surface` | interface (≥ 3,0) | 6,90:1 | conforme |
| `color.driving.highlight` | `color.driving.background` | interface (≥ 3,0) | 16,40:1 | conforme |
| `color.driving.map-route` | `color.driving.map-land` | interface (≥ 3,0) | 11,42:1 | conforme |
| `color.expressive.on-mandarine` | `color.expressive.mandarine` | texte (≥ 4,5) | 5,96:1 | conforme |
| `color.expressive.on-citron` | `color.expressive.citron` | texte (≥ 4,5) | 16,50:1 | conforme |
| `color.expressive.on-rose` | `color.expressive.rose` | texte (≥ 4,5) | 11,25:1 | conforme |
| `color.expressive.on-indigo` | `color.expressive.indigo` | texte (≥ 4,5) | 9,14:1 | conforme |

## Daltonisme — pire paire par groupe et par simulation

Règle : deux couleurs d'un même groupe restent distinctes si ΔE2000 ≥ deltaE2000Min OU rapport de luminance ≥ rapportLuminanceMin, après simulation (ΔE2000 ≥ 10, rapport ≥ 1,5). Simulation : Machado et al. 2009, sévérité 1,0.

### Thème clair

| Groupe | Simulation | Paire la plus proche | ΔE2000 | Rapport de luminance | Résultat |
|:--|:--|:--|--:|--:|:--|
| statuts — contenu (icône, texte) | vision typique | `status.warning.content` / `status.danger.content` | 31,2 | 2,51 | distinct |
| statuts — contenu (icône, texte) | deuteranopie | `status.success.content` / `status.danger.content` | 16,3 | 1,10 | distinct |
| statuts — contenu (icône, texte) | protanopie | `status.success.content` / `status.danger.content` | 13,7 | 1,75 | distinct |
| statuts — contenu (icône, texte) | tritanopie | `status.success.content` / `status.info.content` | 21,9 | 1,53 | distinct |
| statuts — conteneurs (puces) | vision typique | `status.danger.container` / `status.info.container` | 20,9 | 1,12 | distinct |
| statuts — conteneurs (puces) | deuteranopie | `status.success.container` / `status.danger.container` | 14,9 | 1,12 | distinct |
| statuts — conteneurs (puces) | protanopie | `status.danger.container` / `status.info.container` | 13,0 | 1,02 | distinct |
| statuts — conteneurs (puces) | tritanopie | `status.success.container` / `status.info.container` | 13,3 | 1,30 | distinct |
| carte — éléments tracés | vision typique | `map.route` / `map.vehicle` | 37,4 | 2,03 | distinct |
| carte — éléments tracés | deuteranopie | `map.geofence` / `map.vehicle` | 35,4 | 3,78 | distinct |
| carte — éléments tracés | protanopie | `map.geofence` / `map.vehicle` | 20,8 | 2,27 | distinct |
| carte — éléments tracés | tritanopie | `map.route` / `map.vehicle` | 31,6 | 2,46 | distinct |
| conduite — surfaces d'action | vision typique | `driving.action` / `driving.highlight` | 51,3 | 2,21 | distinct |
| conduite — surfaces d'action | deuteranopie | `driving.action` / `driving.highlight` | 16,6 | 1,90 | distinct |
| conduite — surfaces d'action | protanopie | `driving.action` / `driving.highlight` | 26,3 | 2,62 | distinct |
| conduite — surfaces d'action | tritanopie | `driving.action` / `driving.highlight` | 40,5 | 2,48 | distinct |

### Thème sombre

| Groupe | Simulation | Paire la plus proche | ΔE2000 | Rapport de luminance | Résultat |
|:--|:--|:--|--:|--:|:--|
| statuts — contenu (icône, texte) | vision typique | `status.warning.content` / `status.danger.content` | 27,1 | 1,62 | distinct |
| statuts — contenu (icône, texte) | deuteranopie | `status.warning.content` / `status.danger.content` | 12,5 | 1,52 | distinct |
| statuts — contenu (icône, texte) | protanopie | `status.success.content` / `status.warning.content` | 11,4 | 1,45 | distinct |
| statuts — contenu (icône, texte) | tritanopie | `status.warning.content` / `status.danger.content` | 15,2 | 1,60 | distinct |
| statuts — conteneurs (puces) | vision typique | `status.warning.container` / `status.danger.container` | 25,8 | 1,84 | distinct |
| statuts — conteneurs (puces) | deuteranopie | `status.success.container` / `status.danger.container` | 11,6 | 1,58 | distinct |
| statuts — conteneurs (puces) | protanopie | `status.success.container` / `status.warning.container` | 15,2 | 1,11 | distinct |
| statuts — conteneurs (puces) | tritanopie | `status.warning.container` / `status.danger.container` | 13,2 | 1,81 | distinct |
| carte — éléments tracés | vision typique | `map.route` / `map.geofence` | 33,1 | 1,20 | distinct |
| carte — éléments tracés | deuteranopie | `map.geofence` / `map.vehicle` | 22,5 | 2,31 | distinct |
| carte — éléments tracés | protanopie | `map.geofence` / `map.vehicle` | 28,4 | 3,22 | distinct |
| carte — éléments tracés | tritanopie | `map.route` / `map.vehicle` | 25,0 | 2,10 | distinct |
| conduite — surfaces d'action | vision typique | `driving.action` / `driving.highlight` | 51,3 | 2,21 | distinct |
| conduite — surfaces d'action | deuteranopie | `driving.action` / `driving.highlight` | 16,6 | 1,90 | distinct |
| conduite — surfaces d'action | protanopie | `driving.action` / `driving.highlight` | 26,3 | 2,62 | distinct |
| conduite — surfaces d'action | tritanopie | `driving.action` / `driving.highlight` | 40,5 | 2,48 | distinct |

## Correspondances Material 3 (Compose)

| ColorScheme | Jeton |
|:--|:--|
| `primary` | `color.action.accent` |
| `onPrimary` | `color.action.on-accent` |
| `primaryContainer` | `color.action.accent-container` |
| `onPrimaryContainer` | `color.action.on-accent-container` |
| `inversePrimary` | `color.inverse.accent` |
| `secondary` | `color.text.secondary` |
| `onSecondary` | `color.surface` |
| `secondaryContainer` | `color.surface-sunken` |
| `onSecondaryContainer` | `color.text.primary` |
| `tertiary` | `color.status.info.content` |
| `onTertiary` | `color.surface` |
| `tertiaryContainer` | `color.status.info.container` |
| `onTertiaryContainer` | `color.status.info.on-container` |
| `background` | `color.background` |
| `onBackground` | `color.text.primary` |
| `surface` | `color.surface` |
| `onSurface` | `color.text.primary` |
| `surfaceVariant` | `color.surface-sunken` |
| `onSurfaceVariant` | `color.text.secondary` |
| `surfaceTint` | `color.action.accent` |
| `inverseSurface` | `color.inverse.surface` |
| `inverseOnSurface` | `color.inverse.text` |
| `error` | `color.status.danger.content` |
| `onError` | `color.surface` |
| `errorContainer` | `color.status.danger.container` |
| `onErrorContainer` | `color.status.danger.on-container` |
| `outline` | `color.border.control` |
| `outlineVariant` | `color.separator` |
| `scrim` | `color.scrim` |
| `surfaceBright` | `color.surface-elevated` |
| `surfaceDim` | `color.surface-sunken` |
| `surfaceContainerLowest` | `color.surface` |
| `surfaceContainerLow` | `color.background` |
| `surfaceContainer` | `color.surface` |
| `surfaceContainerHigh` | `color.surface-elevated` |
| `surfaceContainerHighest` | `color.surface-sunken` |

| Typography | Style |
|:--|:--|
| `displayLarge` | `typography.display-large` |
| `displayMedium` | `typography.display` |
| `displaySmall` | `typography.headline` |
| `headlineLarge` | `typography.headline` |
| `headlineMedium` | `typography.title-large` |
| `headlineSmall` | `typography.title-large` |
| `titleLarge` | `typography.title-large` |
| `titleMedium` | `typography.title` |
| `titleSmall` | `typography.label` |
| `bodyLarge` | `typography.body-large` |
| `bodyMedium` | `typography.body` |
| `bodySmall` | `typography.caption` |
| `labelLarge` | `typography.label` |
| `labelMedium` | `typography.label` |
| `labelSmall` | `typography.caption` |

| Shapes | Rayon |
|:--|:--|
| `extraSmall` | `radius.sm` (8 px) |
| `small` | `radius.md` (14 px) |
| `medium` | `radius.lg` (20 px) |
| `large` | `radius.xl` (30 px) |
| `extraLarge` | `radius.xxl` (38 px) |
