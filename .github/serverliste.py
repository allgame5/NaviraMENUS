"""Schreibt eine Serverliste mit einem Beispielserver, wie Minecraft sie speichert (NBT ohne Kompression)."""
import struct
import sys


def text(value):
    data = value.encode()
    return struct.pack(">H", len(data)) + data


entry = b"\x08" + text("name") + text("Navira SMP") + b"\x08" + text("ip") + text("play.example.org") + b"\x00"
data = b"\x0a" + text("") + b"\x09" + text("servers") + b"\x0a" + struct.pack(">i", 1) + entry + b"\x00"
open(sys.argv[1], "wb").write(data)
