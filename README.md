# Winter Camp

Fabric-Mod, die das Minecraft-Hauptmenü in ein verschneites Lagerfeuer-Camp verwandelt und alle anderen Menüs passend gestaltet.
Läuft mit Minecraft **1.21 bis 26.4.1** und braucht die [Fabric API](https://modrinth.com/mod/fabric-api).

- Logo und Knöpfe links, dein Skin rechts am Feuer (mit der Maus drehbar), darunter „Aussehen ändern“
- animierter Hintergrund mit Feuer, Lichterketten, Funken und Schnee, auch hinter den Optionen, der Weltauswahl und dem Mehrspieler-Menü
- eigene Knöpfe, Regler, Textfelder, Tabs und Scrollbalken in allen Menüs, auch im Pausenmenü
- Knöpfe anderer Mods in der Menüspalte (z. B. Mod Menu) wandern mit

## Jars herunterladen

Jeder Push baut alle Versionen: **Actions → Mod bauen → neuester Lauf → Artifacts → `wintercamp-alle-versionen`**.

| Jar für | läuft mit |
|---|---|
| 1.21.1 | 1.21, 1.21.1 |
| 1.21.3 | 1.21.2, 1.21.3 |
| 1.21.4 | 1.21.4 |
| 1.21.5 | 1.21.5 |
| 1.21.8 | 1.21.6 – 1.21.8 |
| 1.21.10 | 1.21.9, 1.21.10 |
| 1.21.11 | 1.21.11 |
| 26.1.2 | 26.1 – 26.1.2 |
| 26.2 / 26.3 | 26.2 / 26.3 |
| 26.4.1 | 26.4, 26.4.1 |

Die Jobs „Starttest“ starten jede Version und legen ein Bild des Hauptmenüs als `vorschau-…` ab.

## Aufbau

- `src/main` – gemeinsamer Code, Texturen und Übersetzungen
- `versions/<ära>` – nur das, was in dieser Minecraft-Version anders heißt
- `targets.json` – Liste der gebauten Versionen; ein neuer Eintrag wird automatisch mitgebaut

## Bekannte Einschränkungen

- Die kleinen Realms-Hinweissymbole im Hauptmenü sind ausgeblendet.
- In sehr kleinen Fenstern (unter 400 GUI-Pixeln Breite) bleibt das Menü mittig und ohne Spielfigur.
