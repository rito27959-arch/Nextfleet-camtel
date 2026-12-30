#!/usr/bin/env bash
# Recette visuelle Android sur émulateur (CI) : installe l'APK de débogage et capture chaque écran (interface Compose 0.12).
# Les intentions de capture n'existent que dans l'APK de débogage (FLAG_DEBUGGABLE).
set -uo pipefail
APK=${1:?APK de débogage}
OUT=${2:-android-shots}
PKG=cm.camtel.nextfleet.mobile
mkdir -p "$OUT"
adb install -r -g "$APK" >/dev/null
# émulateur lent de la CI : le lanceur système finit par « ne pas répondre » et sa boîte masque les captures
adb shell settings put global hide_error_dialogs 1 >/dev/null 2>&1 || true
# NE PAS désactiver le lanceur (pm disable-user) : sur API 34, le PACKAGE_CHANGED fait planter SystemUI
# (OverviewProxyService, NullPointerException) ; l'écran reste NOIR le temps qu'il redémarre, et les premières captures
# (lancement) étaient entièrement noires. On réveille l'écran et on lève le verrou à la place.
adb shell input keyevent KEYCODE_WAKEUP >/dev/null 2>&1 || true
adb shell wm dismiss-keyguard >/dev/null 2>&1 || true
adb shell settings put global window_animation_scale 0
adb shell settings put global transition_animation_scale 0
# l'application a-t-elle le focus ? (évite de capturer un écran système, noir ou en transition)
focused() { adb shell dumpsys window 2>/dev/null | grep -E "mCurrentFocus|mFocusedApp" | grep -q "$PKG"; }
shot() {
  sleep "${2:-5}"
  for _ in 1 2 3 4 5 6 7 8 9 10; do focused && break; sleep 0.3; done
  timeout 30 adb exec-out screencap -p > "$OUT/$1.png"
  # image entièrement noire (SystemUI qui redémarre, écran éteint) : une seconde tentative, signalée
  if python3 -c "import sys,zlib,struct;d=open(sys.argv[1],'rb').read();sys.exit(0 if len(d)<40000 else 1)" "$OUT/$1.png" 2>/dev/null; then
    sleep 1; timeout 30 adb exec-out screencap -p > "$OUT/$1.png"; echo "::warning title=Android (émulateur)::$1 recapturée (première image vide)"
  fi
  echo "capture $1"
}
start() { timeout 60 adb shell am start -W -S -n "$PKG/.app.MainActivity" "$@" >/dev/null; }

adb shell pm clear "$PKG" >/dev/null; adb install -r -g "$APK" >/dev/null
# lancement réel (premier démarrage) : écran de lancement animé puis présentation
# l'émulateur de la CI coupe les animations : on les rétablit le temps de capturer l'écran de lancement animé
adb shell settings put global animator_duration_scale 1
# SystemUI et lanceur prêts avant le premier démarrage (sinon écran noir)
for _ in $(seq 1 30); do adb shell pidof com.android.systemui >/dev/null 2>&1 && break; sleep 1; done
sleep 2
timeout 60 adb shell am start -W -n "$PKG/.app.MainActivity" >/dev/null; shot 01-lancement 0.6
shot 01b-lancement-fin 1.2
adb shell settings put global animator_duration_scale 0
start --es captureScreen onboarding; shot 02-presentation 3
adb shell input swipe 900 1400 150 1400 250; shot 02b-presentation-gps 2
start --es captureScreen login; shot 03-connexion 3
start --es captureDemoLogin conducteur --ei captureTab 0; shot 04-conducteur-missions 5
start --es captureDemoLogin conducteur --ei captureTab 1 --ez captureDrive true; shot 05-conduite-3d 16
start --es captureDemoLogin conducteur --ei captureTab 2; shot 06-messages 5
start --es captureDemoLogin conducteur --ei captureTab 2 --es captureThread conv-015; shot 07-fil-de-mission 6
adb shell input tap 95 2030; shot 07b-autocollants 3
start --es captureDemoLogin conducteur --ei captureTab 4; shot 08-profil 4
start --es captureDemoLogin conducteur --es captureFuel FILL; shot 08b-saisie-plein 5
start --es captureDemoLogin conducteur --es captureSheet VEHICULE; shot 08c-vehicule-vidange 5
start --es captureDemoLogin conducteur --es captureSheet SINISTRE; shot 08d-sinistres 4
start --es captureDemoLogin conducteur --es captureSheet AMENDES; shot 08e-amendes 4
start --es captureDemoLogin conducteur --es captureSheet RESERVATION; shot 08f-reservations 4
start --es captureDemoLogin maintenance --es captureSheet ATELIER; shot 08g-atelier-interventions 4
start --es captureDemoLogin gestionnaire --ei captureTab 0; shot 09-gestionnaire-missions 5
start --es captureDemoLogin gestionnaire --ei captureTab 1; shot 10-conduite-hors-mission 4
start --es captureDemoLogin gestionnaire --ei captureTab 3; shot 13-assistant 4
adb shell input tap 540 830; shot 13b-assistant-reponse 4
# GPS réel de bout en bout sur l'appareil : démarrage d'une mission (démonstration), positions injectées dans le
# récepteur GPS de l'émulateur (adb emu geo fix), reçues par le service de mission puis affichées par l'écran Conduite.
geo() { # trajet Yaoundé → sud, ~15 m/s
  for i in $(seq "$1" "$2"); do
    LAT=$(awk -v i="$i" 'BEGIN{printf "%.6f", 3.8667 - i*0.00055}'); LON=$(awk -v i="$i" 'BEGIN{printf "%.6f", 11.5167 + 0.0004*sin(i/6)}')
    adb emu geo fix "$LON" "$LAT" 720 9 29 >/dev/null 2>&1; sleep 1
  done
}
start --es captureDemoLogin conducteur --ez captureStartMission true; sleep 6
geo 1 12; shot 11-mission-demarree 1
start --es captureDemoLogin conducteur --ei captureTab 1; geo 13 40; shot 12-conduite-gps-reel 1
adb shell dumpsys activity services cm.camtel.nextfleet.mobile | grep -c TrackingService | xargs -I{} echo "::notice title=Android — service de mission::{} service(s) de localisation actif(s) pendant la mission"
timeout 30 adb logcat -d -b crash > "$OUT/logcat-crash.txt" 2>/dev/null
grep -E "FATAL|AndroidRuntime" "$OUT/logcat-crash.txt" | head -n 6 | while read -r l; do echo "::warning title=Android (émulateur)::${l:0:240}"; done
find "$OUT" -name '*.png' -size 0 -delete
ls -la "$OUT"
