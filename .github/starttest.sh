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
printf 'version:999999\npreferredGraphicsBackend:"opengl"\nonboardAccessibility:false\nskipMultiplayerWarning:true\nnarrator:0\nrenderDistance:2\nsimulationDistance:5\nentityDistanceScaling:0.5\nmaxFps:30\ntutorialStep:none\npauseOnLostFocus:false\njoinedFirstServer:true\n' > run/options.txt

# Xvfb warnt sonst bei jedem Start vor unbekannten Sondertasten.
Xvfb :99 -screen 0 1920x1080x24 2> /dev/null &
export DISPLAY=:99 LIBGL_ALWAYS_SOFTWARE=1 SDL_AUDIODRIVER=dummy ALSOFT_DRIVERS=null
sleep 2

# Ordner, den sich Launcher und Mods teilen, mit Outfits und einem Lied
export NAVIRA_SHARED_DIR="$PWD/navira"
python3 .github/testdaten.py "$NAVIRA_SHARED_DIR"
convert -size 128x128 gradient:'#ff7a59'-'#5b2bd0' "$NAVIRA_SHARED_DIR/playing/cover.png"
musik() { if [ "$1" = an ]; then cp "$NAVIRA_SHARED_DIR/playing/lied.json" "$NAVIRA_SHARED_DIR/playing/now.json"; else rm -f "$NAVIRA_SHARED_DIR/playing/now.json"; fi; sleep 1; }

# Relay für „Mit Freunden spielen“, mit einer gesperrten Person in der Liste
DATA_DIR="$PWD/relay" DOMAIN=worldlink.test GAME_PORT=25570 LINK_PORT=6468 ALLOW_OFFLINE=1 node worldlink/src/main.js > relay.log 2>&1 &
for i in $(seq 20); do grep -q '#' relay.log && break; sleep 0.5; done
export NAVIRA_WORLDLINK_TEST=1
echo "{\"server\":\"localhost:6468#$(sed -n 's/.*#//p' relay.log | head -1)\",\"ask\":true,\"blocked\":[{\"id\":\"11111111-1111-3111-8111-111111111111\",\"name\":\"Stoerenfried\"}]}" > "$NAVIRA_SHARED_DIR/worldlink.json"

starten() {
  ./gradlew fertigTest -Pmc="$mc" -Pjar="$jar" "$@" > client.log 2>&1 &
  client=$!
}
# Fotografiert nebenbei den Start: bis zur Startseite ständig, danach noch 30 Bilder. Die letzten 48 bleiben.
aufnahme() {
  mkdir -p folge-ladestart
  rest=30
  while [ "$rest" -gt 0 ]; do
    import -window root -resize 640x "folge-ladestart/$(date +%s%N).jpg" 2> /dev/null
    grep -q "gui.png-atlas" client.log && rest=$((rest - 1))
    ls folge-ladestart/*.jpg 2> /dev/null | head -n -48 | xargs -r rm -f
  done
}
starten
aufnahme &
versuche=1

# Kleine Vorschaubilder auch ins Protokoll, als Base64-JPEG.
bilder() {
  for datei in "$bild" "vorschau-$mc-optionen.png" "vorschau-$mc-musik.png" "vorschau-$mc-welt.png"; do
    [ -f "$datei" ] || continue
    echo "VORSCHAU $(convert "$datei" -quality 82 jpg:- | base64 -w 0)"
  done
  for datei in schub ladestart cheats start hud inventar kreativ pause wechsel-leer wechsel gewechselt oberflaeche schnellstart karten karte2 karte3 verbinden verbindet zurueck beitritt ankunft weiter verlassen figur1 figur2 garderobe garderobe-wahl gesten geste musik-start news optionen-unten tasten taste-neu taste-info suche optionen-spiel pause-musik host-aus host-an host-anfrage host-gast host-gespeichert; do
    [ -f "vorschau-$mc-$datei.png" ] || continue
    echo "SPIELBILD ${datei//-/_} $(convert "vorschau-$mc-$datei.png" -resize "2600x>" -quality 80 jpg:- | base64 -w 0)"
  done
  for datei in vorschau-"$mc"-design*.png; do
    [ -f "$datei" ] || continue
    name="${datei#vorschau-$mc-}"
    echo "SPIELBILD $(echo "${name%.png}" | tr - _) $(convert "$datei" -quality 80 jpg:- | base64 -w 0)"
  done
}
# Merkt sich einen Fehler, macht aber weiter, damit alle Bilder entstehen.
mangel() { echo "::error title=Minecraft $mc::$1"; echo "$1" >> maengel; }

ende() {
  bilder
  tail -n 60 client.log
  for bericht in run/crash-reports/*.txt; do
    [ -f "$bericht" ] && echo "ABSTURZBERICHT" && head -n 45 "$bericht"
  done
  echo "::error title=Minecraft $mc::$1 $(grep -iE 'error|exception|incompatible|what went wrong' -A2 client.log | head -n 6 | tr '\n' ' ' | cut -c1-900)"
  exit 1
}

for _ in $(seq 1 170); do
  sleep 5
  if ! kill -0 "$client" 2>/dev/null; then
    # Ein Maven-Server hat nicht geantwortet: noch einmal versuchen.
    if [ "$versuche" -lt 6 ] && grep -qE "Could not (resolve|download|GET|HEAD)|Failed to download" client.log; then
      versuche=$((versuche + 1))
      sleep $((versuche * 40))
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
montage folge-ladestart/*.jpg -tile 6x -geometry +4+4 "vorschau-$mc-ladestart.png"
# Danach typische Untermenüs öffnen: Optionen, Musik-Regler, Design und „Neue Welt“ mit Tabs.
foto() { import -window root "vorschau-$mc-$1.png"; }
klick() { xdotool mousemove "$1" "$2" sleep 1 click 1 sleep 5; }
# Koordinaten: GUI-Größe 4, also Fenster 480 x 270 mal 4.
# Die Figur schaut zur Maus und reagiert auf einen Klick.
xdotool mousemove 150 700 sleep 2 && foto figur1
xdotool mousemove 1880 250 sleep 2 && foto figur2
# Ein Klick auf die Figur öffnet die Garderobe.
klick 1520 430 && foto garderobe
klick 260 480 && foto garderobe-wahl
klick 1062 124 && foto gesten
xdotool mousemove 300 330 sleep 1 click 1 sleep 0.6 && foto geste
xdotool key Escape sleep 4
musik an && foto musik-start
# Die Steuerung schreibt ihren Befehl für den Launcher.
klick 776 236
grep -q toggle "$NAVIRA_SHARED_DIR/playing/command.json" || mangel "Der Player lässt sich nicht steuern."
klick 540 288
grep -q seek "$NAVIRA_SHARED_DIR/playing/command.json" || mangel "Der Klick auf die Leiste springt nicht."
case "$mc" in 26.*) klick 1472 100 ;; *) klick 1552 100 ;; esac
foto news
xdotool key Escape sleep 3
musik aus
# Optionen: Bereiche links, Suche, Tastenbelegung
klick 1240 100 && foto optionen
xdotool mousemove 1200 700 click --repeat 6 --delay 120 5 sleep 2 && foto optionen-unten
klick 280 236 && foto musik
klick 280 356 && foto tasten
klick 1564 724
xdotool key F9 sleep 2
foto taste-neu
xdotool mousemove 1200 200 sleep 2 && foto taste-info
klick 1660 100
xdotool type --delay 60 "vol"
sleep 2
foto suche
klick 280 545
foto oberflaeche
xdotool key Escape sleep 3 key Escape sleep 4
grep -rq "keyboard.f9" --include=options.txt . || mangel "Die neue Taste wurde nicht gespeichert."
klick 300 712 && foto welt

# Welt mit erlaubten Befehlen anlegen und die Oberflächen im Spiel fotografieren.
befehl() { xdotool key t sleep 1.5 type --delay 25 "$1"; xdotool sleep 0.5 key Return sleep 1.5; }
klick 960 588
foto cheats
klick 646 1016
sleep 75
foto start
befehl "/gamerule doDaylightCycle false"
befehl "/time set 6000"
befehl "/gamemode creative"
befehl "/tp @s 0 200 0 0 50"
sleep 8
befehl "/fill -3 199 -3 3 199 5 stone"
befehl "/tp @s 0 200 0 0 50"
befehl "/gamemode survival"
befehl "/give @s iron_chestplate"
befehl "/give @s diamond_sword"
befehl "/give @s lapis_lazuli 30"
befehl "/give @s golden_apple 12"
befehl "/give @s oak_log 40"
befehl "/xp add @s 25 points"
befehl "/xp add @s 17 levels"
befehl "/effect give @s hunger 20 60"
befehl "/damage @s 7"
xdotool key 2 sleep 8
foto hud
xdotool key e sleep 4
foto inventar
xdotool key Escape sleep 2
befehl "/gamemode creative"
xdotool key e sleep 4
foto kreativ
xdotool key Escape sleep 2 key Escape sleep 3
foto pause
# Die erste Karte im Raster öffnet den schnellen Wechsel, hier noch ohne Server.
klick 328 644
foto wechsel-leer
xdotool key Escape sleep 3
# Designs in der Reihenfolge der Karten; das letzte ist Vanilla und lädt die Texturen neu.
klick 320 900
foto optionen-spiel
klick 280 518
klick 532 384 && foto design-autumn
klick 1672 384
sleep 25
xdotool key Escape sleep 3
foto design-vanilla-pause
xdotool key Escape sleep 3 key e sleep 4
foto design-vanilla-inventar
xdotool key Escape sleep 3 key Escape sleep 3
# Optionen von Minecraft: der Knopf rechts oben führt zurück.
klick 750 631
foto design-vanilla-optionen
klick 1424 64
sleep 25
foto design-zurueck
# Zurück zur Startseite und die Welt über den Schnellstart wieder öffnen.
xdotool key Escape sleep 3 key Escape sleep 3
klick 1032 512
sleep 25
foto schnellstart
# Bildfolge: Knopf drücken und so schnell wie möglich fotografieren, danach alles auf einem Bogen.
folge() {
  mkdir -p "folge-$1"
  for i in $(seq -w 1 "$2"); do import -window root -resize 640x "folge-$1/$i.jpg"; done
  montage "folge-$1"/*.jpg -tile 4x -geometry +4+4 "vorschau-$mc-$1.png"
}
# Mit weiteren Welten und einem Server, wie nach längerem Spielen.
cp -r "run/saves/New World" run/saves/Canyon
python3 .github/serverliste.py run/servers.dat
klick 1336 100
klick 280 545
klick 816 384
xdotool key Escape sleep 3 key Escape sleep 11
foto design-bamboo
klick 1336 100
klick 280 545
klick 1104 384
xdotool key Escape sleep 3 key Escape sleep 11
foto design-coral
klick 1336 100
klick 280 545
klick 1388 384
xdotool key Escape sleep 3 key Escape sleep 11
foto design-city
klick 1336 100
klick 280 545
klick 248 384
foto designs
# FPS-Schub an und wieder aus: Die Einstellungen müssen sich ändern und danach genau wie vorher sein.
werte() { grep -E '^(enableVsync|maxFps|renderDistance|simulationDistance|biomeBlendRadius|entityShadows|entityDistanceScaling|renderClouds|cloudStatus|particles):' "$(find . -name options.txt -not -path '*/node_modules/*' -printf '%T@ %p\n' | sort -rn | head -1 | cut -d' ' -f2-)" | sort; }
klick 1385 935 && foto schub && werte > schub-an
klick 1385 935 && werte > schub-aus
klick 1385 935 && werte > schub-an2
klick 1385 935 && werte > schub-aus2
echo "SCHUB an: $(tr '\n' ' ' < schub-an)"
echo "SCHUB aus: $(tr '\n' ' ' < schub-aus)"
if cmp -s schub-an schub-aus || ! cmp -s schub-an schub-an2 || ! cmp -s schub-aus schub-aus2; then mangel 'FPS-Schub stellt die Einstellungen nicht richtig um'; fi
xdotool key Escape sleep 3 key Escape sleep 11
foto karten
klick 590 890
foto karte2
klick 944 890
foto karte3
# Der Server antwortet nicht, so bleibt der Bildschirm zum Verbinden stehen.
xdotool mousemove 300 644 sleep 1 click 1
folge verbinden 8
foto verbindet
# Abbrechen, zurück zur Startseite und die Welt betreten.
klick 248 768
xdotool key Escape sleep 5
foto zurueck
klick 240 890
xdotool mousemove 300 644 sleep 1 click 1
folge beitritt 12
vorher=$(grep -c "joined the game" client.log)
for _ in $(seq 400); do [ "$(grep -c "joined the game" client.log)" -gt "$vorher" ] && break; sleep 0.2; done
folge ankunft 32
sleep 5
foto weiter
# Verlassen: Speichern und das Hereingleiten der Startseite.
xdotool key Escape sleep 4 mousemove 1032 512 sleep 1 click 1
folge verlassen 24
# Pausemenü mit Musik
sleep 8
xdotool mousemove 300 644 sleep 1 click 1 sleep 25 key Escape sleep 3
musik an && foto pause-musik
musik aus
# Mit Freunden spielen: öffnen, Anfrage annehmen, rauswerfen, speichern, schließen
klick 860 644 && foto host-aus
klick 1576 304
for i in $(seq 20); do grep -q "Welt online" relay.log && break; sleep 1; done
sleep 1
foto host-an
klick 1624 452
grep -oE '(hosted on port|port) ?[0-9]+|Starting integrated.*|on port [0-9]+' client.log | tail -3
adresse=$(timeout 5 xclip -o -selection clipboard)
echo "WORLDLINK Adresse $adresse"
gast() { timeout 70 node worldlink/test/gast.js 25570 "$adresse" "$@"; }
gast Freund | tee gast1.log | cut -c1-300
grep -q '^status.*New World' gast1.log || mangel "Die Welt ist über den Relay nicht zu sehen."
grep -q '^kick.*asked' gast1.log || mangel "Ein neuer Gast wird nicht erst angefragt."
sleep 1
foto host-anfrage
klick 1388 760
gast Freund bleiben > gast2.log 2>&1 &
for i in $(seq 20); do grep -q '^drin' gast2.log && break; sleep 1; done
grep -q '^drin' gast2.log || mangel "Ein angenommener Gast kommt nicht in die Welt."
sleep 2
foto host-gast
klick 1388 872
sleep 2
grep -q '^raus' gast2.log || mangel "Rauswerfen wirkt nicht."
klick 1380 560 && foto host-gespeichert
klick 1576 304
sleep 2
foto host-zu
gast | tee gast3.log | cut -c1-300
grep -q 'nicht online' gast3.log || mangel "Die Welt ist nach dem Schließen noch erreichbar."
cat relay.log gast2.log | cut -c1-300
[ ! -s maengel ] || grep -nE -A12 'Freund|WorldLink' client.log | cut -c1-400 | tail -60
xdotool key Escape sleep 3
xdotool key Escape sleep 3
# Schneller Wechsel mitten im Spiel: Taste J, dann auf die Karte des Servers.
xdotool key j sleep 3
foto wechsel
klick 388 596
sleep 6
foto gewechselt
grep -q "Connecting to 10.255.255.1" client.log || mangel "Der schnelle Wechsel hat nicht zum Server verbunden."

bilder
kill -0 "$client" 2>/dev/null || ende "Nach dem Start beendet."
grep -Eq "MixinApplyError|InvalidInjectionException|Reported exception thrown|---- Minecraft Crash Report ----" client.log && ende "Abgestürzt."

# Abweichung des Fotos von der Hintergrundgrafik (0 = gleich, 1 = völlig anders).
convert src/main/resources/assets/naviramenus/textures/gui/background.png -resize '1920x1080!' soll.png
abweichung() {
  convert "$bild" -crop "$1" +repage -alpha off a.png
  convert soll.png -crop "$1" +repage -alpha off b.png
  compare -metric RMSE a.png b.png null: 2>&1 | sed -E 's/.*\(([0-9.e-]+)\).*/\1/'
}
hintergrund=$(abweichung 300x120+700+190)
frei=$(abweichung 70x60+800+400)
knopf=$(abweichung 500x240+60+740)
logo=$(abweichung 104x104+44+44)
figur=$(abweichung 110x360+1465+300)
echo "::notice title=Messung $mc::Welt $hintergrund, frei neben dem Menü $frei | Knöpfe $knopf, Navira-Logo $logo, Figur $figur (groß = vorhanden)"

grep -i "naviramenus" client.log | grep -iE "warn|error" | head -n 5 | while read -r zeile; do
  echo "::warning title=Log $mc::$zeile"
done
grep -iE "warn|error" client.log | grep -iE "naviramenus" | head -n 5 | while read -r zeile; do
  echo "::warning title=Texturen $mc::$zeile"
done

if awk "BEGIN{exit !($hintergrund > 0.2 || $logo < 0.05)}"; then
  tail -n 80 client.log
  echo "::error title=Minecraft $mc::Das Navira-Hauptmenü ist nicht zu sehen."
  exit 1
fi
[ ! -s maengel ]
