#!/usr/bin/env bash
# Startet die fertige Mod-Datei auf einem unsichtbaren Bildschirm, fotografiert das
# Hauptmenü und prüft, ob die Navira-Oberfläche wirklich zu sehen ist.
# Aufruf: starttest.sh <Minecraft-Version> <Mod-Datei>
set -u
mc="$1"
jar="$(realpath "$2")"
bild="vorschau-$mc.png"
mkdir -p run
# Ohne Grafikkarte läuft OpenGL auf dem Testrechner zuverlässiger als Vulkan (ab 26.x wählbar).
printf 'version:999999\npreferredGraphicsBackend:"opengl"\nonboardAccessibility:false\nskipMultiplayerWarning:true\nnarrator:0\n' > run/options.txt

Xvfb :99 -screen 0 1280x720x24 &
export DISPLAY=:99 LIBGL_ALWAYS_SOFTWARE=1 SDL_AUDIODRIVER=dummy ALSOFT_DRIVERS=null
sleep 2

starten() {
  ./gradlew fertigTest -Pmc="$mc" -Pjar="$jar" "$@" > client.log 2>&1 &
  client=$!
}
starten
versuche=1

ende() {
  tail -n 60 client.log
  for bericht in run/crash-reports/*.txt; do
    [ -f "$bericht" ] && echo "ABSTURZBERICHT" && head -n 45 "$bericht"
  done
  echo "::error title=Minecraft $mc::$1 $(grep -iE 'error|exception|incompatible|what went wrong' -A2 client.log | head -n 6 | tr '\n' ' ' | cut -c1-900)"
  exit 1
}

for _ in $(seq 1 110); do
  sleep 5
  if ! kill -0 "$client" 2>/dev/null; then
    # Ein Maven-Server hat nicht geantwortet: noch einmal versuchen.
    if [ "$versuche" -lt 3 ] && grep -qE "Could not (resolve|download|GET|HEAD)|Failed to download" client.log; then
      versuche=$((versuche + 1))
      sleep 45
      starten --refresh-dependencies
      continue
    fi
    ende "Beim Start beendet."
  fi
  if grep -q "gui.png-atlas" client.log; then
    sleep 30
    break
  fi
done

import -window root "$bild"
# Danach typische Untermenüs öffnen: Optionen, Musik-Regler und „Neue Welt“ mit Tabs.
foto() { import -window root "vorschau-$mc-$1.png"; }
klick() { xdotool mousemove "$1" "$2" sleep 1 click 1 sleep 5; }
klick 234 510 && foto optionen
klick 874 289 && foto musik
xdotool key Escape sleep 3 key Escape sleep 4
klick 400 250 && foto welt

# Kleine Vorschaubilder auch ins Protokoll, als Base64-JPEG.
for datei in "$bild" "vorschau-$mc-optionen.png" "vorschau-$mc-musik.png" "vorschau-$mc-welt.png"; do
  echo "VORSCHAU $(convert "$datei" -resize 960x540 -quality 80 jpg:- | base64 -w 0)"
done
kill -0 "$client" 2>/dev/null || ende "Nach dem Start beendet."
grep -Eq "MixinApplyError|InvalidInjectionException|Reported exception thrown|---- Minecraft Crash Report ----" client.log && ende "Abgestürzt."

# Abweichung des Fotos von der Hintergrundgrafik (0 = gleich, 1 = völlig anders).
convert src/main/resources/assets/naviramenus/textures/gui/background.png -resize '1280x720!' soll.png
abweichung() {
  convert "$bild" -crop "$1" +repage -alpha off a.png
  convert soll.png -crop "$1" +repage -alpha off b.png
  compare -metric RMSE a.png b.png null: 2>&1 | sed -E 's/.*\(([0-9.e-]+)\).*/\1/'
}
hintergrund=$(abweichung 280x60+580+8)
frei=$(abweichung 50x40+738+300)
knopf=$(abweichung 300x100+300+195)
logo=$(abweichung 330x80+80+60)
figur=$(abweichung 70x250+919+170)
echo "::notice title=Messung $mc::Hintergrund $hintergrund, frei neben dem Menü $frei (klein = richtig) | Knöpfe $knopf, Navira-Logo $logo, Figur $figur (groß = vorhanden)"

grep -i "naviramenus" client.log | grep -iE "warn|error" | head -n 5 | while read -r zeile; do
  echo "::warning title=Log $mc::$zeile"
done
grep -iE "warn|error" client.log | grep -iE "nine|scaling|font|manrope|mcmeta|sprite" | head -n 5 | while read -r zeile; do
  echo "::warning title=Texturen $mc::$zeile"
done

if awk "BEGIN{exit !($hintergrund > 0.12 || $logo < 0.05 || $figur < 0.03)}"; then
  tail -n 80 client.log
  echo "::error title=Minecraft $mc::Das Navira-Hauptmenü ist nicht zu sehen."
  exit 1
fi
