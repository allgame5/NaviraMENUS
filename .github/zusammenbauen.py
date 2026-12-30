#!/usr/bin/env python3
"""Packt die Jars aller Minecraft-Versionen in eine einzige Mod-Datei.

Fabric Loader lädt eingebettete Mods nur, wenn ihre Bedingungen passen. Jede
enthaltene Jar nennt ihre Minecraft-Version, also startet immer genau die richtige.
Texturen, Schrift und Übersetzungen liegen nur einmal in der äußeren Datei.

Aufruf: zusammenbauen.py <Ordner mit Versions-Jars> <Ausgabedatei>
"""
import json
import sys
import urllib.request
import zipfile
from pathlib import Path

root = Path(__file__).resolve().parent.parent
source, output = Path(sys.argv[1]), Path(sys.argv[2])
properties = dict(
    line.split("=", 1) for line in (root / "gradle.properties").read_text().splitlines() if "=" in line and line[0] != "#"
)
version = properties["mod_version"].strip()
core_version = properties["core_version"].strip()
targets = json.loads((root / "targets.json").read_text())
jars = {mc: source / f"naviramenus-{version}+mc{mc}.jar" for mc in targets}
missing = [mc for mc, jar in jars.items() if not jar.is_file()]
if missing:
    sys.exit(f"Es fehlen Jars für: {', '.join(missing)}")

# Bringen mehrere Mods NaviraCORE mit, lädt Fabric nur die neueste.
with urllib.request.urlopen(
    f"https://github.com/allgame5/NaviraCORE/releases/download/v{core_version}/NaviraCORE.jar"
) as response:
    core = response.read()

metadata = {
    "schemaVersion": 1,
    "id": "naviramenus",
    "version": version,
    "name": "Navira Menus",
    "description": "Hauptmenü und alle weiteren Menüs im Stil des Navira Launchers.",
    "authors": ["allgame5"],
    "contact": {
        "homepage": "https://navira.codeflash.eu/",
        "sources": "https://github.com/allgame5/NaviraMENUS",
    },
    "license": "ARR",
    "icon": "assets/naviramenus/icon.png",
    "environment": "client",
    "depends": {"fabricloader": ">=0.16.10", "minecraft": ">=1.21 <=26.4.1", "java": ">=21", "fabric-api": "*", "naviracore": f">={core_version}"},
    "jars": [{"file": f"META-INF/jars/{name}"} for name in [*(jar.name for jar in jars.values()), "NaviraCORE.jar"]],
}

output.parent.mkdir(parents=True, exist_ok=True)
with zipfile.ZipFile(output, "w", zipfile.ZIP_DEFLATED) as out:
    out.writestr("fabric.mod.json", json.dumps(metadata, ensure_ascii=False, indent=2))
    resources = root / "src/main/resources"
    for folder in ("assets", "resourcepacks"):
        for file in sorted((resources / folder).rglob("*")):
            if file.is_file():
                out.write(file, file.relative_to(resources))
    for jar in jars.values():
        out.write(jar, f"META-INF/jars/{jar.name}", zipfile.ZIP_STORED)
    out.writestr("META-INF/jars/NaviraCORE.jar", core, zipfile.ZIP_STORED)
print(f"{output} mit {len(jars)} Versionen, {output.stat().st_size / 1e6:.1f} MB")
