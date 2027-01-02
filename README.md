# Navira Menus

Fabric-Mod, die das Hauptmenü und alle weiteren Menüs von Minecraft in den Stil des [Navira Launchers](https://navira.codeflash.eu/) bringt.
**Eine einzige Datei** für Minecraft **1.21 bis 26.4.1**. Nötig sind Fabric, die [Fabric API](https://modrinth.com/mod/fabric-api) und [NaviraCORE](https://github.com/allgame5/NaviraCORE/releases/latest). In den Instanzen des Navira Launchers ist alles dabei.

## Herunterladen

[**NaviraMenus.jar** unter Releases](https://github.com/allgame5/NaviraMENUS/releases/latest) holen und in den Ordner `mods` legen.

## Was sich ändert

- **fünf Designs mit eigenem Bild, eigener Farbe und eigenen Teilchen:** Winter, Herbst, Bambus, Koralle und Tiefe Stadt, dazu **Vanilla**, das alle Menüs wieder wie im normalen Minecraft aussehen lässt (Optionen → Navira-Design)
- **deine Spielfigur** steht groß im Menü, atmet, schaut zur Maus und zeigt Gesten; ein Klick öffnet die **Garderobe**
- **Garderobe:** Outfits und Capes wechseln, Skins anderer Spieler holen, acht Gesten; dieselben Outfits wie im Navira Launcher
- **eigener Startbildschirm:** Beim Start von Minecraft setzt sich das Logo zusammen, darunter rasten Bausteine ein, danach fliegt es an seinen Platz auf der Startseite.
- **Animationen:** Beim Öffnen gleitet alles herein. Beim Betreten einer Welt rennt die Figur los, ein eigener Ladebildschirm zeigt den Fortschritt, danach blendet die Welt mit ihrem Namen ein
- eigene Startseite: Leiste mit allen Bereichen, Titel mit Startknopf, darunter die zuletzt gespielten Welten und der erste Server als Bildkarten
- Pausemenü im eigenen Raster
- **schneller Wechsel:** im Pausemenü oder mit der Taste **J** direkt zu einem anderen Server oder in eine andere Welt
- **Optionen auf einer Seite:** Bereiche links, Suche über alles, kurze Erklärungen und eine Tastatur, die belegte und doppelt belegte Tasten zeigt
- **Mit Freunden spielen:** die eigene Welt im Pausemenü öffnen, Adresse weitergeben, Spieler verwalten. Läuft über den eigenen Relay, siehe [worldlink/](worldlink/README.md)
- **Musik-Player:** Lied und Steuerung auf der Startseite und im Pausemenü, solange der Navira Launcher offen ist. Einstellbar unter Optionen → Musik & Geräusche
- **News** von Navira und Minecraft hinter einem kleinen Zeichen oben rechts
- Welt erstellen und alle weiteren Menüs behalten die gewohnte Anordnung von Minecraft
- Bilder in 4K, Flächen und Symbole auch bei großer GUI scharf
- leicht abgerundete Knöpfe, Regler, Schalter, Textfelder, Tabs und Scrollbalken in allen Menüs
- glatte Schrift Rubik; Zeichen, die sie nicht hat, bleiben in der Minecraft-Schrift
- eigene, satte Klänge: Klick, Auswahl, An, Aus, Zurück, Beitreten und Ankommen klingen verschieden
- FPS-Schub: ein Schalter stellt die Grafik auf viele FPS und wieder zurück
- Teilchen, Figur, Animationen, Klänge und Schrift sind einzeln abschaltbar
- Design und Schalter gelten über [NaviraCORE](https://github.com/allgame5/NaviraCORE) in jeder Instanz, das Design auch im Launcher und in NaviraSOCIALS

Hotbar, Herzen, Inventar und alle anderen Fenster im Spiel bleiben wie im Original. Items und Blöcke bleiben unverändert.

## Automatischer Build

Jeder Push startet **Actions → Mod bauen**: alle Versionen bauen und in eine Jar packen. Auf `main` startet die Jar danach in jeder Version, erst dann wird das Release aktualisiert. Andere Zweige testen nur 1.21.1 und 26.2, um Actions-Minuten zu sparen.

- `src/main` – gemeinsamer Code, Texturen, Schrift und Übersetzungen
- `versions/<ära>` – nur das, was in dieser Minecraft-Version anders heißt
- `targets.json` – Liste der gebauten Versionen
- `.github/zusammenbauen.py` – packt alle Versionen in eine Datei

## Gut zu wissen

- Die kleinen Realms-Hinweissymbole und der gelbe Splash-Text im Hauptmenü sind ausgeblendet.
- Schrift: Rubik, SIL Open Font License (`font-license.txt`)
- Symbole: überwiegend [Lucide](https://lucide.dev), ISC und MIT (`lucide-license.txt`)

## Lizenz

**All Rights Reserved** – Copyright © 2026 allgame5 (Navira)

Du darfst die Mod aus offiziellen Quellen laden und privat spielen. Kopieren, verändern, erneut hochladen oder Teile daraus verwenden geht nur mit schriftlicher Erlaubnis. Es gilt der Text in [LICENSE](LICENSE). Fremde Bestandteile behalten ihre eigenen Lizenzen.
