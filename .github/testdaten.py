#!/usr/bin/env python3
"""Legt für den Starttest einen gemeinsamen Ordner an, wie ihn der Navira Launcher schreibt: Garderobe, Musik, Discord."""
import hashlib, json, pathlib, shutil, sys, time

ziel = pathlib.Path(sys.argv[1])
quelle = pathlib.Path(__file__).parent / "testdaten"
(ziel / "wardrobe").mkdir(parents=True, exist_ok=True)
(ziel / "playing").mkdir(exist_ok=True)
looks = []
for i, bild in enumerate(sorted(quelle.glob("*.png"))):
    datei = hashlib.sha1(bild.read_bytes()).hexdigest() + ".png"
    shutil.copy(bild, ziel / "wardrobe" / datei)
    looks.append({"id": f"look-{i}", "name": bild.stem.title(), "file": datei, "slim": False, "cape": None})
(ziel / "wardrobe" / "index.json").write_text(json.dumps({"worn": "look-1", "looks": looks}))
(ziel / "discord.json").write_text(json.dumps({"id": "1", "name": "Synx", "avatar": None}))
lied = {"title": "Nachtfahrt durch die Stadt", "artist": "Beispielband", "app": "Spotify", "seek": True, "playing": True, "position": 74, "duration": 214, "at": int(time.time() * 1000), "cover": "a"}
(ziel / "playing" / "lied.json").write_text(json.dumps(lied))
