# Licence de l'application Android NexFleet

Depuis la version 0.12, l'application Android NexFleet (`apps/android`) est distribuée sous **GNU GPL version 3 ou
ultérieure** (texte complet : `LICENSE`). Jusqu'à la 0.12, elle incluait du code dérivé de Telegram pour Android
(GPL v2 ou ultérieure : fond de conversation à quatre couleurs, `app/TgWallpaper.kt`) ; ce fond a été retiré en 0.13
(fond mat de la direction « Haute tension »), l'application reste sous GPL v3.

Conséquences : toute personne qui reçoit l'APK peut obtenir le code source correspondant (ce dépôt) et le redistribuer
sous la même licence. Le serveur et l'application bureau NexFleet ne sont pas concernés.

Hors licence du code :
- le **logo et la marque CAMTEL** (`app/src/main/res/drawable-nodpi/camtel_logo.png`) appartiennent à CAMTEL ;
- le nom, le logo et les autocollants de Telegram ne sont **pas** repris ; les autocollants sont des créations NexFleet ;
- les composants tiers gardent leur licence (voir `THIRD_PARTY.md` à la racine).

## Polices (SIL Open Font License 1.1)

Depuis la version 0.13 (direction « 03 · Haute tension »), l'interface utilise les polices embarquées du design system,
compilées depuis `design-system/build/android/res/font` par le module `:designsystem` (lien de source, aucune copie) :

- **Inter** (400, 500, 600, 700) — © 2020 The Inter Project Authors ;
- **Bricolage Grotesque**, instances statiques condensées (700, 800) — © The Bricolage Grotesque Project Authors.

Ces polices restent sous **SIL OFL 1.1**, et non sous GPL : la licence OFL autorise leur intégration dans une
application sous une autre licence, à condition de joindre leur licence et de ne pas les vendre seules. Les textes
complets sont dans `design-system/build/android/polices-licences/` (`OFL-Inter.txt`, `OFL-BricolageGrotesque.txt`) et
sont rappelés dans Profil › Licences. Les anciens fichiers Inter de l'application (`res/font/inter_*.otf`) ont été retirés.

## Icônes 3D (licence MIT)

Les icônes illustratives (`app/src/main/res/drawable-nodpi/fx_*.webp` : barre de navigation, tuiles, raccourcis,
prise en main, profil, carburant, gestionnaire, assistant) proviennent de **Fluent Emoji** (dépôt
`microsoft/fluentui-emoji`, dossiers `assets/*/3D/`), redimensionnées en 144 px WebP :

> MIT License — Copyright (c) Microsoft Corporation.
>
> Permission is hereby granted, free of charge, to any person obtaining a copy of this software and associated
> documentation files (the "Software"), to deal in the Software without restriction, including without limitation the
> rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit
> persons to whom the Software is furnished to do so, subject to the following conditions:
>
> The above copyright notice and this permission notice shall be included in all copies or substantial portions of the
> Software.
>
> THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE
> WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR
> COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR
> OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.

Fichiers retenus : house, clipboard, automobile, speech balloon, light bulb, person, people hugging, fuel pump, ticket,
check mark button, hammer and wrench, page facing up, round pushpin, delivery truck, bell, world map, locked,
satellite antenna, sparkles, gear, chequered flag, calendar. Les glyphes d'interface (retour, fermer, flèches) restent
des icônes Material simples.
