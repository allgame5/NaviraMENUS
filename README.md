# Navira Menus

Fabric-Mod, die das Hauptmenü und alle weiteren Menüs von Minecraft in den Stil des [Navira Launchers](https://navira.codeflash.eu/) bringt.
**Eine einzige Datei** für Minecraft **1.21 bis 26.4.1**. Nötig sind Fabric und die [Fabric API](https://modrinth.com/mod/fabric-api).

## Herunterladen

[**NaviraMenus.jar** unter Releases](https://github.com/allgame5/NaviraMENUS/releases/latest) holen und in den Ordner `mods` legen.

## Was sich ändert

- **3D-Welt mit Tag und Nacht als Hintergrund:** vier Minecraft-Kulissen (Insel, Dschungel, Mesa, Spawn) mit Sonne, Mond, Sternen, ziehenden Wolken und wandernden Schatten; ein Tag dauert fünf Minuten
- **deine Spielfigur läuft darin herum**, mit deinem Skin, auf festen Wegen, mit Sprüngen und Gesten; ein Klick auf sie löst die nächste Geste aus
- eigene Startseite: Leiste mit allen Bereichen, Titel mit Startknopf, darunter die zuletzt gespielten Welten und der erste Server als Bildkarten
- Pausemenü und Optionen in einem gemeinsamen Raster, Welt erstellen mit Bildkarten und Umschaltern
- leicht abgerundete Knöpfe, Regler, Schalter, Textfelder, Tabs und Scrollbalken in allen Menüs
- glatte Schrift Rubik im ganzen Spiel; Zeichen, die sie nicht hat, bleiben in der Minecraft-Schrift
- im Spiel: neue Hotbar, plastische 3D-Herzen, -Keulen, -Rüstung und -Luftblasen, XP-Leiste, Bossleisten und Fadenkreuz
- Inventar, Kreativmenü, Rezeptbuch, Truhen, Werkbank, Öfen und alle anderen Vanilla-Fenster als dunkles Glas (Fenster anderer Mods bleiben, wie sie sind)
- Klänge für Knöpfe und Meldungen
- Optionen → Oberfläche: 3D-Welt, Figur, Bewegung, Klänge, Hotbar, Fenster und Schrift einzeln abschaltbar

Items und Blöcke bleiben unverändert.

## Automatischer Build

Jeder Push startet **Actions → Mod bauen**: alle Versionen bauen und in eine Jar packen. Auf `main` startet die Jar danach in jeder Version, erst dann wird das Release aktualisiert. Andere Zweige testen nur 1.21.1 und 26.2, um Actions-Minuten zu sparen.

- `src/main` – gemeinsamer Code, Texturen, Schrift und Übersetzungen
- `versions/<ära>` – nur das, was in dieser Minecraft-Version anders heißt
- `targets.json` – Liste der gebauten Versionen
- `werkzeug/kulissen` – berechnet aus Mineways-Modellen die Hintergründe und Laufwege (`backen.sh <Ordner>`); die Modelle selbst liegen nicht im Repo
- `.github/zusammenbauen.py` – packt alle Versionen in eine Datei

## Gut zu wissen

- Die kleinen Realms-Hinweissymbole und der gelbe Splash-Text im Hauptmenü sind ausgeblendet.
- Schrift: Rubik, SIL Open Font License (`font-license.txt`)
- Symbole: überwiegend [Lucide](https://lucide.dev), ISC und MIT (`lucide-license.txt`)
- Klänge: [Kenney](https://kenney.nl/assets/interface-sounds), CC0 (`kenney-license.txt`)

## Lizenz

**All Rights Reserved** – Copyright © 2026 allgame5 (Navira)

Du darfst die Mod aus offiziellen Quellen laden und privat spielen. Kopieren, verändern, erneut hochladen oder Teile daraus verwenden geht nur mit schriftlicher Erlaubnis. Es gilt der Text in [LICENSE](LICENSE). Fremde Bestandteile behalten ihre eigenen Lizenzen.
