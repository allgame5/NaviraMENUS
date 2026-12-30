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

Xvfb :99 -screen 0 1920x1080x24 &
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
# Koordinaten: GUI-Größe 4, also Fenster 480 x 270 mal 4.
# Die Figur schaut zur Maus und reagiert auf einen Klick.
xdotool mousemove 150 700 sleep 2 && foto figur1
xdotool mousemove 1880 250 sleep 2 && foto figur2
klick 1520 430
for i in 3 4 5 6; do sleep 0.5; foto "figur$i"; done
klick 1240 100 && foto optionen
klick 484 276 && foto grafik
klick 722 276 && foto musik
klick 1296 140 && foto vollstaendig
xdotool key Escape sleep 3
klick 1672 276 && foto oberflaeche
xdotool key Escape sleep 4
klick 300 712 && foto welt

# Welt mit erlaubten Befehlen anlegen und die Oberflächen im Spiel fotografieren.
befehl() { xdotool key t sleep 1.5 type --delay 25 "$1"; xdotool sleep 0.5 key Return sleep 1.5; }
klick 644 876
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
# Rezeptbuch auf und wieder zu
klick 1056 480
foto rezeptbuch
klick 1364 480
xdotool key Escape sleep 2
for block in chest crafting_table furnace enchanting_table anvil brewing_stand smithing_table loom stonecutter cartography_table grindstone hopper beacon; do
  befehl "/setblock 0 200 1 $block"
  xdotool click 3 sleep 3
  if [ "$block" = enchanting_table ]; then
    xdotool keydown shift mousemove 744 808 sleep 0.5 click 1 sleep 1 mousemove 816 808 click 1 sleep 2 keyup shift
    xdotool mousemove 960 440 sleep 1
  fi
  foto "block-$block"
  xdotool key Escape sleep 1.5
done
befehl "/gamemode creative"
xdotool key e sleep 4
foto kreativ
xdotool key Escape sleep 2 key Escape sleep 3
foto pause
# Navira-Einstellungen: Hotbar und Fenster abschalten, übernehmen, danach das Bild ohne beides.
klick 352 844
klick 1672 276
klick 532 728
klick 1388 728
foto einstellungen
klick 1664 140
sleep 25
xdotool key Escape sleep 3 key e sleep 4
foto vanilla
# Zurück auf den Boden, dann zur Startseite: Die Welt soll den Hintergrund bilden.
xdotool key Escape sleep 3
befehl "/tp @s 60 200 60"
sleep 6
befehl "/execute in minecraft:overworld positioned 60 0 60 positioned over world_surface run tp @s ~ ~ ~"
sleep 4
xdotool key Escape sleep 3
klick 1032 584
sleep 25
foto schnellstart
for i in 1 2 3 4 5 6 7 8; do sleep 0.25; import -window root -crop 1000x800+900+200 "vorschau-$mc-lauf$i.png"; done
# Mit weiteren Welten und einem Server, wie nach längerem Spielen.
cp -r "run/saves/New World" run/saves/Canyon
python3 .github/serverliste.py run/servers.dat
klick 1336 100
xdotool key Escape sleep 5
sleep 6
foto karten
klick 780 890
sleep 3
foto karte2
klick 256 880
sleep 4
foto karte3
klick 300 644
sleep 40
foto weiter

# Kleine Vorschaubilder auch ins Protokoll, als Base64-JPEG.
for datei in "$bild" "vorschau-$mc-optionen.png" "vorschau-$mc-musik.png" "vorschau-$mc-welt.png"; do
  [ -f "$datei" ] || continue
  echo "VORSCHAU $(convert "$datei" -quality 82 jpg:- | base64 -w 0)"
done
for datei in cheats start hud inventar rezeptbuch kreativ pause einstellungen vanilla grafik vollstaendig oberflaeche schnellstart karten karte2 karte3 lauf1 lauf2 lauf3 lauf4 lauf5 lauf6 lauf7 lauf8 weiter figur1 figur2 figur3 figur4 figur5 figur6; do
  echo "SPIELBILD $datei $(convert "vorschau-$mc-$datei.png" -quality 80 jpg:- | base64 -w 0)"
done
for datei in vorschau-"$mc"-block-*.png; do
  name="${datei#vorschau-$mc-block-}"
  echo "SPIELBILD ${name%.png} $(convert "$datei" -crop 1120x900+400+90 +repage -quality 78 jpg:- | base64 -w 0)"
done
kill -0 "$client" 2>/dev/null || ende "Nach dem Start beendet."
grep -Eq "MixinApplyError|InvalidInjectionException|Reported exception thrown|---- Minecraft Crash Report ----" client.log && ende "Abgestürzt."

# Abweichung des Fotos von der Hintergrundgrafik (0 = gleich, 1 = völlig anders).
convert src/main/resources/assets/naviramenus/textures/gui/background.png -resize '1920x1080!' soll.png
abweichung() {
  convert "$bild" -crop "$1" +repage -alpha off a.png
  convert soll.png -crop "$1" +repage -alpha off b.png
  compare -metric RMSE a.png b.png null: 2>&1 | sed -E 's/.*\(([0-9.e-]+)\).*/\1/'
}
hintergrund=$(abweichung 400x90+700+190)
frei=$(abweichung 70x60+800+400)
knopf=$(abweichung 500x240+60+740)
logo=$(abweichung 104x104+44+44)
figur=$(abweichung 110x360+1465+300)
echo "::notice title=Messung $mc::Welt $hintergrund, frei neben dem Menü $frei | Knöpfe $knopf, Navira-Logo $logo, Figur $figur (groß = vorhanden)"

grep -i "naviramenus" client.log | grep -iE "warn|error" | head -n 5 | while read -r zeile; do
  echo "::warning title=Log $mc::$zeile"
done
grep -iE "warn|error" client.log | grep -iE "nine|scaling|font|manrope|mcmeta|sprite" | head -n 5 | while read -r zeile; do
  echo "::warning title=Texturen $mc::$zeile"
done

if awk "BEGIN{exit !($hintergrund < 0.05 || $logo < 0.05)}"; then
  tail -n 80 client.log
  echo "::error title=Minecraft $mc::Das Navira-Hauptmenü ist nicht zu sehen."
  exit 1
fi
