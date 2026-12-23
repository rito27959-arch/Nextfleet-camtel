#!/usr/bin/env bash
# Point d'entrée unique des tests du design system NexFleet.
#   design-system/test.sh                 tout (jetons, auto-vérification, JavaFX, web, Android)
#   design-system/test.sh --regenerer     régénère build/ d'abord (sinon un build/ périmé fait échouer le test « à jour »)
#   NF_ETAPES="jetons javafx" design-system/test.sh   sous-ensemble d'étapes
# Variables : JAVAFX_LIB (défaut /usr/share/openjfx/lib), GRADLE (Gradle ≥ 9), ANDROID_HOME,
#             NF_AUTORISER_SAUT=1 pour tolérer l'absence d'un outil (l'étape est alors marquée SAUTÉE, pas réussie).
set -uo pipefail
DS="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
CAPTURES="$DS/captures"
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
ETAPES="${NF_ETAPES:-jetons mutations javafx web android}"
JAVAFX_LIB="${JAVAFX_LIB:-/usr/share/openjfx/lib}"
declare -a BILAN=()
ECHEC=0

etape() { printf '\n\033[1m=== %s\033[0m\n' "$1"; }
resultat() { # nom code
  if [ "$2" -eq 0 ]; then BILAN+=("RÉUSSI   $1"); elif [ "$2" -eq 77 ]; then BILAN+=("SAUTÉ    $1"); [ "${NF_AUTORISER_SAUT:-0}" = 1 ] || ECHEC=1; else BILAN+=("ÉCHEC    $1"); ECHEC=1; fi
}
manque() { echo "outil manquant : $1"; return 77; }
veut() { [[ " $ETAPES " == *" $1 "* ]]; }

command -v node >/dev/null || { echo "node est requis"; exit 2; }
if [ "${1:-}" = "--regenerer" ]; then etape "Génération"; node "$DS/scripts/generer.mjs" || exit 1; fi

if veut jetons; then
  etape "Jetons : format DTCG, références, parité, contrastes, plein soleil, statuts, daltonisme, cibles, typo, espacements, fraîcheur des sorties"
  node --test --test-reporter=spec "$DS/tests/jetons.test.mjs"; resultat "jetons (node:test)" $?
fi

if veut mutations; then
  etape "Auto-vérification : chaque régression volontaire doit faire échouer le bon test"
  node "$DS/tests/mutations.mjs"; resultat "auto-vérification (mutations)" $?
fi

if veut javafx; then
  etape "JavaFX : chargement du CSS généré, résolution des couleurs, tailles rendues, capture"
  (
    [ -f "$JAVAFX_LIB/javafx.controls.jar" ] || { manque "JavaFX ($JAVAFX_LIB)"; exit $?; }
    command -v javac >/dev/null || { manque javac; exit $?; }
    command -v xvfb-run >/dev/null || { manque xvfb-run; exit $?; }
    javac -encoding UTF-8 -nowarn --module-path "$JAVAFX_LIB" --add-modules javafx.controls,javafx.swing -d "$TMP/fx" \
      "$DS/build/javafx/cm/camtel/nextfleet/designsystem/NfJetons.java" "$DS/tests/javafx/CatalogueFx.java" 2>&1 | grep -v -e '^Picked up' -e '^Note:' ; [ "${PIPESTATUS[0]}" -eq 0 ] || exit 1
    xvfb-run -a -s "-screen 0 1920x1080x24" java -Dstdout.encoding=UTF-8 -Dprism.order=sw --module-path "$JAVAFX_LIB" \
      --add-modules javafx.controls,javafx.swing -cp "$TMP/fx" CatalogueFx "$DS/build" "$CAPTURES/javafx-catalogue.png" 2>&1 \
      | grep -v -e '^Picked up' -e '^[A-Z][a-z][a-z] [0-9]*, [0-9]* ' -e '^WARNING: ' ; exit "${PIPESTATUS[0]}"
  ); resultat "JavaFX (CSS chargé + rendu + capture)" $?
fi

if veut web; then
  etape "Web : catalogue rendu dans Chrome (Playwright), variables résolues, cibles, captures"
  (
    python3 -c "import playwright" 2>/dev/null || { manque "playwright (pip install playwright)"; exit $?; }
    python3 "$DS/tests/web/capture.py" "$DS/build" "$CAPTURES"
  ); resultat "web (Chrome + captures)" $?
fi

if veut android; then
  etape "Android : compilation du Kotlin généré (AGP 9.3.1, Compose BOM 2025.06.00) + tests JVM des valeurs"
  (
    G="${GRADLE:-}"
    if [ -z "$G" ]; then
      for c in gradle /opt/gradle-9*/bin/gradle; do
        command -v "$c" >/dev/null 2>&1 || continue
        v=$("$c" --version 2>/dev/null | sed -n 's/^Gradle \([0-9]*\)\..*/\1/p')
        [ "${v:-0}" -ge 9 ] && { G="$c"; break; }
      done
    fi
    [ -n "$G" ] || { manque "Gradle ≥ 9 (AGP 9.3.1) — définir GRADLE"; exit $?; }
    export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/opt/android-sdk}}"
    [ -d "$ANDROID_HOME/platforms" ] || { manque "SDK Android (ANDROID_HOME)"; exit $?; }
    cd "$DS/tests/android" && rm -rf build/test-results && "$G" --no-daemon -q compileDebugKotlin testDebugUnitTest 2>&1 | grep -v '^Picked up'; c=${PIPESTATUS[0]}
    r=$(cat build/test-results/testDebugUnitTest/*.xml 2>/dev/null | grep -o 'tests="[0-9]*" skipped="[0-9]*" failures="[0-9]*" errors="[0-9]*"' | head -1)
    echo "Gradle : code $c ; tests JVM : ${r:-aucun résultat}"
    exit "$c"
  ); resultat "Android (compilation Compose + tests JVM)" $?
fi

printf '\n\033[1m=== Bilan\033[0m\n'; printf '  %s\n' "${BILAN[@]}"
[ "$ECHEC" -eq 0 ] && echo "TOUT EST VERT" || echo "AU MOINS UNE ÉTAPE A ÉCHOUÉ (ou a été sautée sans NF_AUTORISER_SAUT=1)"
exit "$ECHEC"
