# Composants tiers et attributions

Ce fichier recense le code et les données d'autres auteurs utilisés par NexFleet (version 0.13).

| Composant | Où | Licence |
|---|---|---|
| ~~Telegram pour Android~~ — le fond de conversation dérivé (`app/TgWallpaper.kt`, GPL v2+) a été **retiré en 0.13** ; l'application Android reste publiée sous **GPL v3 ou ultérieure** (`apps/android/LICENSE`) | — | — |
| Logo CAMTEL (fichier publié sur camtel.cm, non modifié) | Lancement, présentation, connexion, barre latérale | Marque et logo propriété de CAMTEL, hors licences du code |
| **BikeTrackd** (Higor Silva) — conception d'origine du tableau de bord de conduite (compteur, voyants, carte qui suit le trajet) ; écran entièrement réécrit en 0.13, l'attribution est conservée | Android (`apps/android/.../app/DriveScreen.kt`) | MIT (texte ci-dessous) |
| MapLibre GL JS 5.24.1 | Carte 3D bureau (`shared/map3d/vendor`) | BSD-3-Clause (`shared/map3d/vendor/LICENSE-maplibre-gl.txt`) |
| MapLibre Native Android 13.6.1 | Android | BSD-2-Clause |
| JCEF (Chromium Embedded Framework pour Java) et jcefmaven 152.0.6 | Bureau (Chromium intégré) | BSD-3-Clause ; Apache-2.0 |
| Natural Earth 1:10 m | Fond 2D hors ligne du bureau (`map/cameroun-basemap.json`) | Domaine public |
| OpenStreetMap via OpenMapTiles / OpenFreeMap | Tuiles vectorielles des cartes 3D | Données ODbL © contributeurs OpenStreetMap ; schéma OpenMapTiles (CC-BY) |
| Terrain Tiles (AWS Open Data, Mapzen) | Relief des cartes 3D | Attribution aux sources (SRTM, GMTED, ETOPO1…) |
| **Inter** (400, 500, 600, 700) — © The Inter Project Authors | Polices du design system (Android, bureau, web) : `design-system/directions/haute-tension/polices/`, générées dans `design-system/build/*` | SIL Open Font License 1.1 (`design-system/build/android/polices-licences/OFL-Inter.txt`, texte complet aussi dans l'APK : Profil › Licences) |
| **Bricolage Grotesque**, instances statiques condensées (700, 800) — © The Bricolage Grotesque Project Authors | Polices du design system (titres, chiffres) | SIL Open Font License 1.1 (`OFL-BricolageGrotesque.txt`, idem) |
| **Fluent Emoji** (Microsoft, `microsoft/fluentui-emoji`, rendus 3D) — 22 icônes redimensionnées en WebP 144 px | Android (`apps/android/app/src/main/res/drawable-nodpi/fx_*.webp`) | MIT (texte ci-dessous ; aussi dans l'APK : Profil › Licences) |

Le logo CAMTEL est le fichier publié par CAMTEL sur son site, repris tel quel (voir
`apps/desktop-javafx/src/main/resources/cm/camtel/nextfleet/desktop/brand/LISEZMOI.txt`). Aucun nom, logo ni autocollant
de Telegram n'est repris.

## BikeTrackd — licence MIT

```
MIT License

Copyright (c) 2026 Higor Silva

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

## Fluent Emoji — licence MIT

```
MIT License

Copyright (c) Microsoft Corporation.

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE
```
