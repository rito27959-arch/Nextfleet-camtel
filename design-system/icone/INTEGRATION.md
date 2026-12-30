# Icône NexFleet « N-trajet » : intégration

Cette note dit quoi remplacer, sans rien changer : aucun fichier de `apps/` ni de `.github/` n'a été modifié. Les numéros de ligne ont été relevés le 22/12/2026.

## Le dessin, en bref

Un seul trait crème part d'un **point plein** mandarine (le départ), monte, traverse la diagonale du N et se **soude à l'anneau** citron (l'arrivée). Le tout est posé sur une tuile indigo dont le grand coin, en haut à droite, est **concentrique à l'anneau**.

- Couleurs : jetons exacts de `build/web/nexfleet-jetons.css` (indigo `#3A1FD1`, crème `#FBF4E8`, citron `#E3FF3B`, mandarine `#FF5A1F`, encre `#17120E` pour le monochrome).
- Régénérer tout :

```bash
cd design-system/icone/scripts
python3 pistes.py       # exploration/ : les 6 pistes
python3 exporter.py     # source/, bureau/, android/
python3 planches.py     # android/controle/ et planches/*.png (Playwright + Chrome)
```

Dépendances : `pip install cairosvg icnsutil pillow lxml fonttools playwright`.

## 1. Bureau : paquets jpackage (Windows .exe/.msi, Linux .deb)

Aujourd'hui, l'icône vient uniquement de `jpackage --icon`. Il n'existe aucun `stage.getIcons()` dans le code Java, et le `pom.xml` ne déclare aucune icône (sa ligne 77 ne fait que copier les dépendances).

| Fichier actuel | À remplacer par | Remarque |
|---|---|---|
| `apps/desktop-javafx/packaging/nexfleet.ico` (7 tailles : 16, 24, 32, 48, 64, 128, 256 ; quatre feuilles turquoise) | `design-system/icone/bureau/windows/nexfleet.ico` | Même nom : rien à changer dans la CI. |
| `apps/desktop-javafx/packaging/nexfleet.png` (512) | `design-system/icone/bureau/linux/nexfleet.png` (512) | Même nom. jpackage l'installe sous `/opt/nexfleet/lib/NexFleet.png`. |

Commandes :

```bash
cp design-system/icone/bureau/windows/nexfleet.ico apps/desktop-javafx/packaging/nexfleet.ico
cp design-system/icone/bureau/linux/nexfleet.png   apps/desktop-javafx/packaging/nexfleet.png
```

Fichiers qui en dépendent (à garder tels quels) :

- `.github/workflows/ci.yml`, lignes 239 et 240 : `icon: nexfleet.png` / `icon: nexfleet.ico`. Inchangées.
- `.github/workflows/ci.yml`, ligne 276 : `--icon apps/desktop-javafx/packaging/${{ matrix.icon }}`. Inchangée.
- `apps/desktop-javafx/packaging/linux/NexFleet.desktop`, ligne 6 : `Icon=/opt/nexfleet/lib/NexFleet.png`. Inchangée (chemin absolu vers le PNG 512).

Optionnel (Linux, meilleur rendu en 16 à 48 px dans les menus) : installer l'arborescence `bureau/linux/hicolor/` dans `/usr/share/icons/hicolor/` depuis `packaging/linux/postinst`, puis mettre `Icon=nexfleet` à la ligne 6 du `.desktop`. Ce n'est pas nécessaire pour que l'icône s'affiche.

## 2. Bureau : icône de la fenêtre JavaFX (barre de titre, Alt+Tab, barre des tâches Linux)

Sans icône de fenêtre, JavaFX affiche son icône par défaut quand l'application est lancée hors paquet (`mvn javafx:run`, jar), et sur Linux, où la fenêtre ne reprend pas l'icône du lanceur.

1. Copier les PNG dans les ressources, à côté du logo CAMTEL :

```bash
mkdir -p apps/desktop-javafx/src/main/resources/cm/camtel/nextfleet/desktop/brand/icone
cp design-system/icone/bureau/javafx/nexfleet-{16,32,48,64,128,256}.png \
   apps/desktop-javafx/src/main/resources/cm/camtel/nextfleet/desktop/brand/icone/
```

2. Dans `apps/desktop-javafx/src/main/java/cm/camtel/nextfleet/desktop/NextfleetDesktopApp.java`, méthode `start(Stage)`, **juste après la ligne 79** (`stage.setTitle("NexFleet — CAMTEL" …);`), ajouter :

```java
for (int s : new int[] {16, 32, 48, 64, 128, 256}) {
    var in = getClass().getResourceAsStream("brand/icone/nexfleet-" + s + ".png");
    if (in != null) stage.getIcons().add(new javafx.scene.image.Image(in));
}
```

Le chemin est relatif à `cm/camtel/nextfleet/desktop/`, comme `ds/nexfleet-jetons.css` à la ligne 70. JavaFX choisit lui-même la taille la plus proche. Les 16 et 32 sont les versions retouchées au pixel.

Si d'autres `Stage` sont créés (dialogues propres), il faut leur passer les mêmes icônes, ou leur donner `initOwner(stage)` : sous Windows, une fenêtre possédée hérite alors de l'icône.

## 3. macOS (non construit par la CI aujourd'hui)

`bureau/macos/nexfleet.icns` contient 11 entrées (16 à 1024, avec les @2x) sur le gabarit 824/1024. Le jour où un job macOS est ajouté : `--icon apps/desktop-javafx/packaging/nexfleet.icns`, après avoir copié le fichier dans `packaging/`.

## 4. Android (livré à part, non intégré)

`minSdk 26` : l'icône adaptative suffit, aucun PNG `mipmap-*` hérité n'est nécessaire.

| Actuel (`apps/android/app/src/main/res/`) | Livré (`design-system/icone/android/res/`) |
|---|---|
| `mipmap-anydpi-v26/ic_launcher.xml` (fond `@color/nf_navy`, avant-plan PNG) | `mipmap-anydpi-v26/ic_launcher.xml` : background, foreground **et monochrome** (icônes à thème, Android 13+) |
| `mipmap-{m,h,xh,xxh,xxxh}dpi/ic_launcher_foreground.png` | `drawable/ic_launcher_nexfleet_foreground.xml` (VectorDrawable) |
| `mipmap-{m,h,xh,xxh,xxxh}dpi/ic_launcher.png` | à supprimer : plus référencés une fois le XML remplacé (minSdk 26) |
| (absent) | `drawable/ic_launcher_nexfleet_background.xml`, `drawable/ic_launcher_nexfleet_monochrome.xml`, `values/nf_icone.xml` (`nf_icone_fond` = indigo), `mipmap-anydpi-v26/ic_launcher_round.xml` |

Étapes :

1. Copier `android/res/*` dans `apps/android/app/src/main/res/`. Cela écrase `mipmap-anydpi-v26/ic_launcher.xml`.
2. Supprimer les 10 PNG `mipmap-*dpi/ic_launcher*.png`.
3. Facultatif : ajouter `android:roundIcon="@mipmap/ic_launcher_round"` à côté de `android:icon` (ligne 27 de `AndroidManifest.xml`). Le reste ne change pas.
4. Fiche Play Store : `android/nexfleet-play-512.png`.

À traiter séparément (hors périmètre, à voir avec l'agent Android) : `drawable/nf_logo.xml` et l'animation de lancement (`values-v31/themes.xml` pointe sur `splash_blank`). La revue DA demande de retirer le « X » partout. Le glyphe `source/nexfleet-glyphe-*.svg` peut le remplacer.

## 5. Vérifications faites

- **ICO** relu avec Pillow : `[(16,16), (20,20), (24,24), (32,32), (40,40), (48,48), (64,64), (96,96), (128,128), (256,256)]`.
  - Entrées 16 à 128 en DIB 32 bits BGRA avec masque AND, 256 en PNG.
  - Chaque image décodée est identique, pixel pour pixel, à sa source.
  - 16, 20, 24 et 32 sont les versions redessinées.
- **ICNS** : `icnsutil.IcnsFile.verify` ne signale aucune erreur ; entrées `icp4 icp5 icp6 ic07 ic08 ic09 ic10 ic11 ic12 ic13 ic14`.
- **XML Android** :
  - analysés par lxml ;
  - `aapt2 compile` puis `aapt2 link` réussis (build-tools 36.0.0, `android-36.jar`, minSdk 26) avec un manifeste de test qui référence `@mipmap/ic_launcher` et `@mipmap/ic_launcher_round` ;
  - les PNG de contrôle (`android/controle/`) sont rendus **à partir des XML livrés**, pas de la source SVG.
- **Zone de sécurité** : le glyphe est inscrit dans un cercle de 60 dp, 3 dp à l'intérieur de la zone de sécurité de 66 dp.

## 6. Planches

Toutes dans `design-system/icone/planches/` :

| Planche | Contenu |
|---|---|
| `planche-01-pistes.png` | Les 6 pistes et leur verdict |
| `planche-02-icone-finale.png` | Icône, construction, variantes, couleurs |
| `planche-03-tailles-reelles.png` | 16 à 256 px sur 5 fonds ; comparaison entre version retouchée et simple réduction |
| `planche-04-barre-des-taches-et-dock.png` | Windows et Linux, clair et sombre |
| `planche-05-android.png` | Calques, masques, icônes à thème |
