# Navira WorldLink

Der Relay hinter „Mit Freunden spielen“ in Navira Menus. Er bringt Freunde in eine Einzelspieler-Welt, ohne Portfreigabe
beim Host. Freunde brauchen keine Mod, nur die Adresse.

```
Freund ── Minecraft ──► Relay :6469 ◄── TLS ── Navira Menus ──► Welt auf dem PC des Hosts
                        abc23xyz.worldlink.navira.codeflash.eu:6469
```

Der Host baut nur Verbindungen nach außen auf. Der Relay liest den ersten Gruß von Minecraft, findet über die Adresse darin die
Welt und reicht danach alle Bytes ungelesen durch.

## Einrichten

1. **DNS:** zwei A-Einträge auf die IP des Servers, bei Cloudflare mit grauer Wolke („Nur DNS“):
   `worldlink.navira.codeflash.eu` und `*.worldlink.navira.codeflash.eu`
2. **Firewall:** TCP `6469` (Freunde) und `6468` (Mod) öffnen. Beide liegen im Bereich 6000–7000 neben
   NaviraSOCIALS (`6466`) und NaviraCORE (`6467`).
3. **Starten**, braucht nur Docker:

   ```
   git clone https://github.com/allgame5/NaviraMENUS.git
   cd NaviraMENUS/worldlink
   docker compose up -d --build
   docker compose logs relay | grep Adresse
   ```

4. Die Adresse sieht so aus: `worldlink.navira.codeflash.eu:6468#YatUN8ZH…`. Sie gehört in
   `src/main/java/eu/codeflash/naviramenus/WorldLink.java` bei `RELAY`. Der Teil hinter dem `#` ist der Fingerabdruck des
   Servers und nicht geheim. Ohne diese Adresse zeigt die Mod den Knopf nicht.

Zum Ausprobieren ohne neue Version reicht die Datei `worldlink.json` im Ordner `.navira` deines Benutzers:
`{"server": "worldlink.navira.codeflash.eu:6468#YatUN8ZH…"}`

**Sichere das Docker-Volume `data`.** Darin liegen der Serverschlüssel und das Geheimnis, aus dem die Adressen der Welten
entstehen. Geht es verloren, braucht die Mod eine neue Adresse.

Andere Werte kommen in `worldlink/.env`:

| Name | Voreinstellung | |
| --- | --- | --- |
| `DOMAIN` | `worldlink.navira.codeflash.eu` | Die Welten bekommen Unteradressen davon |
| `GAME_PORT` | `6469` | Steht mit in der Adresse. Nur bei `25565` fällt er dort weg |
| `LINK_PORT` | `6468` | |
| `MAX_WORLDS` | `200` | Welten gleichzeitig |
| `MBIT_PER_WORLD` | `48` | Höchstes Tempo je Welt |
| `BLOCKED` | | UUIDs von Konten, die keine Welt öffnen dürfen, mit Komma getrennt |

Aktualisieren: `git pull && docker compose up -d --build`. Wer gerade über den Relay spielt, fliegt dabei kurz raus.

## Sicherheit

- **Nur echte Konten** können eine Welt öffnen. Der Relay fragt bei Mojang nach, der Zugang zum Konto geht nie an ihn.
- **Beitritte muss der Host bestätigen**, solange er das nicht abschaltet. Eine Adresse allein ist kein Geheimnis: Sie steht im
  Klartext in DNS-Anfragen und im ersten Gruß von Minecraft.
- **Wer herein darf, entscheidet der PC des Hosts.** Minecraft prüft jeden Gast bei Mojang, erst danach gelten die Listen der Mod.
- **Das Spiel ist zwischen Gast und Host verschlüsselt**, der Relay kann es nicht mitlesen. Er sieht IP-Adressen, Namen beim
  Anmelden und die Datenmenge. Gast und Host sehen die IP des anderen nicht.
- **Gegen Überlastung** gelten Grenzen je IP und je Welt: neue und offene Verbindungen, Anmeldungen, Tempo. Gezählt wird schon
  vor der TLS-Begrüßung. Der Container hat feste Grenzen für Speicher, Rechenzeit und Protokolle.
- **Adressen** sind zufällig (50 Bit) und bleiben gleich, bis der Host eine neue erstellt. Wer Adressen durchprobiert, wird gesperrt.
- **Leitung zur Mod:** TLS 1.3, geprüft über den Fingerabdruck.
- Der Relay speichert nichts über Spieler oder Welten.

## Grenzen

- Alle Welten teilen sich einen Port, der Relay unterscheidet sie an der Unteradresse. Auf dem PC des Hosts nimmt die Mod einen
  freien Port zwischen 6000 und 7000.
- Minecraft lässt in einer Einzelspieler-Welt höchstens 8 Spieler zu.
- Die Leitung des Hosts und die Entfernung zum Relay bestimmen den Ping.
- Vor Minecraft 26.2 bleibt die Welt nach dem Schließen im lokalen Netz sichtbar. Beitreten kann dann trotzdem niemand.

## Entwickeln

`npm test` prüft den Relay. Mit `TUNNEL_CLASSPATH` läuft zusätzlich der Java-Tunnel der Mod dagegen, wie in
`.github/workflows/build.yml`. Lokal starten: `ALLOW_OFFLINE=1 npm start`. `ALLOW_OFFLINE` nie öffentlich verwenden, damit kann
sich jeder als jeder ausgeben.
