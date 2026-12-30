#!/usr/bin/env bash
# Berechnet alle Kulissen neu. Aufruf: backen.sh <Ordner mit den Modellen> [weg]
# Erwartet darin je Kulisse <name>/obj/Mineways2Skfb.obj und die Textur daneben (Export mit Mineways).
set -eu
cd "$(dirname "$0")"
aus="$(mktemp -d)"
javac -encoding UTF-8 -d "$aus" ./*.java ../../src/main/java/eu/codeflash/naviramenus/stage/{Daylight,Camera}.java
ziel=../../src/main/resources/assets/naviramenus/stages
#     Name    x      y      z      Drehung Neigung Bildwinkel Dunst Meer
while read -r name rest; do
  echo "== $name"
  java -Xmx5g -cp "$aus" Backen "$name" "$1/$name/obj/Mineways2Skfb.obj" "$1/$name/obj/Mineways2Skfb-RGBA.png" "$ziel/$name" $rest ${2:-}
done <<'L'
insel 225.5 72.47 378.5 315 -17.7 50 900 60.89
koth 51.5 18.92 39.5 75 -17.3 50 260 0
mesa 170.5 63.53 208.5 300 -19.6 50 620 0
kitmap 91.5 14.10 28.5 300 -14.8 50 320 0
L
