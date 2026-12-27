#!/usr/bin/env bash
# Startet den Client auf einem unsichtbaren Bildschirm, fotografiert ihn und meldet Abstürze.
set -u
mc="$1"
mkdir -p run
printf 'onboardAccessibility:false\nskipMultiplayerWarning:true\nnarrator:0\n' > run/options.txt

Xvfb :99 -screen 0 1280x720x24 &
export DISPLAY=:99 LIBGL_ALWAYS_SOFTWARE=1 SDL_AUDIODRIVER=dummy ALSOFT_DRIVERS=null
sleep 2

./gradlew runClient -Pmc="$mc" > client.log 2>&1 &
client=$!

for _ in $(seq 1 90); do
  sleep 5
  if ! kill -0 "$client" 2>/dev/null; then
    tail -n 120 client.log
    echo "::error::Minecraft $mc hat sich beim Start beendet."
    exit 1
  fi
  if grep -q "gui.png-atlas" client.log; then
    sleep 30
    break
  fi
done

import -window root "vorschau-$mc.png"

if ! kill -0 "$client" 2>/dev/null || grep -Eq "MixinApplyError|InvalidInjectionException|Reported exception thrown|---- Minecraft Crash Report ----" client.log; then
  tail -n 120 client.log
  echo "::error::Minecraft $mc ist abgestürzt."
  exit 1
fi
