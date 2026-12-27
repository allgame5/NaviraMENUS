# Navira Menus

Fabric-Mod, die das Hauptmenü und alle weiteren Menüs von Minecraft in den Stil des [Navira Launchers](https://navira.codeflash.eu/) bringt.
**Eine einzige Datei** für Minecraft **1.21 bis 26.4.1**. Nötig sind Fabric und die [Fabric API](https://modrinth.com/mod/fabric-api).

## Herunterladen

[**NaviraMenus.jar** unter Releases](https://github.com/allgame5/NaviraMENUS/releases/latest) holen und in den Ordner `mods` legen.

## Was sich ändert

- Hintergrund „Lagerfeuer im Schnee“ mit bewegten Flammen, Funken und Schnee, auch hinter Optionen, Weltauswahl und Mehrspieler
- eigene Startseite: große Kacheln für Einzelspieler, Mehrspieler und Realms, eine Leiste für kleine Knöpfe (auch von anderen Mods), rechts dein drehbarer Skin auf einer leuchtenden Bühne
- runde Glas-Knöpfe, blaue Auswahl, Regler mit blauem Füllstand, passende Textfelder, Tabs, Häkchen und Scrollbalken in allen Menüs
- glatte Schrift Manrope im ganzen Spiel; Zeichen, die sie nicht hat, bleiben in der Minecraft-Schrift

## Automatischer Build

Jeder Push startet **Actions → Mod bauen**: alle Versionen bauen, in eine Jar packen, die Jar in jeder Version wirklich starten und danach das Release aktualisieren.

- `src/main` – gemeinsamer Code, Texturen, Schrift und Übersetzungen
- `versions/<ära>` – nur das, was in dieser Minecraft-Version anders heißt
- `targets.json` – Liste der gebauten Versionen
- `.github/zusammenbauen.py` – packt alle Versionen in eine Datei

## Gut zu wissen

- Die kleinen Realms-Hinweissymbole und der gelbe Splash-Text im Hauptmenü sind ausgeblendet.
- In sehr kleinen Fenstern bleibt das Menü mittig und ohne Figur.
- Manrope steht unter der SIL Open Font License (`font-license.txt`).
