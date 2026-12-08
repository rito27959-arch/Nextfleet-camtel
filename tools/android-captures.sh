#!/usr/bin/env bash
# Recette visuelle Android sur émulateur (CI) : installe l'APK de débogage et capture chaque écran (interface Compose 0.12).
# Les intentions de capture n'existent que dans l'APK de débogage (FLAG_DEBUGGABLE).
set -uo pipefail
APK=${1:?APK de débogage}
OUT=${2:-android-shots}
PKG=cm.camtel.nextfleet.mobile
mkdir -p "$OUT"
adb install -r -g "$APK" >/dev/null
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
shot() { sleep "${2:-5}"; timeout 30 adb exec-out screencap -p > "$OUT/$1.png"; echo "capture $1"; }
start() { timeout 60 adb shell am start -W -S -n "$PKG/.app.MainActivity" "$@" >/dev/null; }

adb shell pm clear "$PKG" >/dev/null; adb install -r -g "$APK" >/dev/null
# lancement réel (premier démarrage) : écran de lancement animé puis présentation
timeout 60 adb shell am start -n "$PKG/.app.MainActivity" >/dev/null; shot 01-lancement 1.2
shot 01b-lancement-fin 1.0
start --es captureScreen onboarding; shot 02-presentation 3
adb shell input swipe 900 1400 150 1400 250; shot 02b-presentation-gps 2
start --es captureScreen login; shot 03-connexion 3
start --es captureDemoLogin conducteur --ei captureTab 0; shot 04-conducteur-missions 5
start --es captureDemoLogin conducteur --ei captureTab 1 --ez captureDrive true; shot 05-conduite-3d 16
start --es captureDemoLogin conducteur --ei captureTab 2; shot 06-messages 5
start --es captureDemoLogin conducteur --ei captureTab 2 --es captureThread conv-015; shot 07-fil-de-mission 6
start --es captureDemoLogin conducteur --ei captureTab 3; shot 08-profil 4
start --es captureDemoLogin gestionnaire --ei captureTab 0; shot 09-gestionnaire-missions 5
start --es captureDemoLogin gestionnaire --ei captureTab 1; shot 10-conduite-hors-mission 4
timeout 30 adb logcat -d -b crash > "$OUT/logcat-crash.txt" 2>/dev/null
grep -E "FATAL|AndroidRuntime" "$OUT/logcat-crash.txt" | head -n 6 | while read -r l; do echo "::warning title=Android (émulateur)::${l:0:240}"; done
find "$OUT" -name '*.png' -size 0 -delete
ls -la "$OUT"
