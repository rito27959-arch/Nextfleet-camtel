# Illustrations d'états · NexFleet (direction « 03 · Haute tension »)

Huit illustrations originales, en clair et en sombre : hors-ligne, serveur injoignable, synchro en attente, aucune mission, aucun message, recherche sans résultat, erreur inattendue, accès non autorisé.

**Source unique : `source/`.** Tout est **généré**, ne rien retoucher à la main :

```bash
python3 design-system/illustrations/source/genere.py     # SVG, VectorDrawable, AVD, PNG, Java, Kotlin, JSON
python3 design-system/illustrations/source/verifier.py   # VD/AVD relus et comparés aux SVG ; couleurs = jetons
python3 design-system/illustrations/source/planche.py    # planches/ (HTML + PNG @2x, Chrome)
```

Prérequis : Python 3, `rsvg-convert`, Playwright avec Google Chrome (`channel="chrome"`).

## Grammaire

- **Cadre** : `viewBox 0 0 320 240`.
- **Socle** commun à coins asymétriques (28/28/72/28).
- **Objet héros** en indigo et encre.
- **Un seul accent** : citron OU rose.
- **Trajectoire pointillée**, qui commence par un point plein et finit par un anneau.
- **5 couleurs de jetons au plus.** Toutes les couleurs sont listées dans `illustrations.json` → `roles_couleur`.
- **Pas de mandarine** : elle reste l'unique action de la vue.
- **Citron** : si `contient_citron` vaut `true`, l'écran n'a pas d'autre surface citron.
- **Pointillés en vrais points** : pas de `stroke-dasharray`, qui n'existe pas en VectorDrawable.
- **Illustrations décoratives** : `contentDescription = null`. C'est le titre qui porte le sens.

## Android (Compose)

1. Dans `apps/android/designsystem/build.gradle` :
   ```groovy
   res.srcDirs    += ["${rootDir}/../../design-system/illustrations/android/res"]
   kotlin.srcDirs += ["${rootDir}/../../design-system/illustrations/android/kotlin"]
   implementation 'androidx.compose.animation:animation-graphics'   // BOM 2025.06.00
   ```
2. Utilisation :
   ```kotlin
   NfIllustration(NfEtatIllustration.HorsLigne, sombre = LocalDark.current,
                  modifier = Modifier.fillMaxWidth(), animer = !enConduite)
   ```
   Le composable affiche le VectorDrawable fixe dans trois cas : `animer = false`, réglage système « Supprimer les animations » activé (`ANIMATOR_DURATION_SCALE == 0`), ou état sans animation. Pour hors-ligne et synchro, il joue l'AnimatedVectorDrawable et le relance à chaque fin de cycle. Les titres, textes et actions sont dans `illustrations.json`.

## Bureau (JavaFX)

- **Vectoriel, recommandé** : copier `bureau/java/…/NfIllustrations.java` dans les sources.
  ```java
  Group illu = NfIllustrations.creer(Etat.HORS_LIGNE, sombre, 240);   // net à toute échelle
  Animation a = NfIllustrations.animer((Group) illu.getChildren().get(0), Etat.HORS_LIGNE); // null si réduites
  if (a != null) a.play();   // à l'affichage ; a.stop() + NfIllustrations.reinitialiser(illu) au retrait
  ```
  « Réduire les animations » : `NfIllustrations.reduireAnimations = prefs.reduireAnimations()` ou `-Dnexfleet.animations.reduites=true`.
- **Images** : copier `bureau/png/{clair,sombre}/` dans `src/main/resources/cm/camtel/nextfleet/desktop/illustrations/`. Puis `new Image(getClass().getResource(Etat.X.png(sombre)).toExternalForm())` : JavaFX prend `@2x` tout seul sur les écrans HiDPI.

## Mouvement (identique sur les deux apps)

Les courbes sont décrites une seule fois dans `source/animations.py`, puis échantillonnées toutes les 40 ms vers l'AVD et la `Timeline`.

- **Hors ligne** (cycle de 2 400 ms) : les ondes pointillées s'allument de l'intérieur vers l'extérieur (0,22 → 1 → 0,22, décalage de 220 ms). La balise citron passe de 1 à 1,16 puis revient à 1, sur un ressort `standard` (amortissement 0,8, raideur 380). Le pick-up ne bouge pas.
- **Synchro en attente** (cycle de 2 800 ms) : la saisie citron monte de 7 px puis se repose, sur un ressort `gentle` (0,8 / 200). Six points remontent vers le nuage (décalage de 160 ms). L'aiguille fait un tour.
- **Animations coupées** si « animations réduites » est actif, en conduite, ou si l'état n'est pas à l'écran. L'état fixe s'affiche alors directement.

## Vérifications faites

- **aapt2** (build-tools 36) : compilation et édition de liens des 20 XML.
- **Gradle / AGP 9.3.1** : compilation du composable avec les ressources.
- **`verifier.py`** : 20 VD/AVD relus et comparés aux SVG, 0 pixel d'écart.
- **JavaFX 11 sous xvfb** : 16 rendus `SVGPath` comparés aux PNG, et images d'animation (`source/verif-javafx/`).
- **Contre-vérification `svg2vectordrawable`** : convertit les 16 SVG, sortie acceptée par aapt2.
