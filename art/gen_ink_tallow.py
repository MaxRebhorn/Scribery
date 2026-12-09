"""Texturen fuer verduennte Tinte (Flasche mit grauschwarzer Tinte) und Talg (cremefarbener Klumpen).

Aufruf: python art/gen_ink_tallow.py
Ausgabe: Item-Texturen und -Modelle im Mod, Kopie in art/out/items/.
"""
import json
import os
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "art/out/items")
_raw = json.load(open(os.path.join(ROOT, "art/palette.json")))
P = {k: tuple(int(v[i:i + 2], 16) for i in (1, 3, 5)) + (255,)
     for k, v in _raw.items() if isinstance(v, str) and v.startswith("#")}

GLASS_EDGE = (40, 52, 60, 255)
GLASS_LIGHT = (214, 232, 240, 255)
GLASS = (168, 196, 210, 140)
INK = [(52, 52, 62, 255), (74, 74, 86, 255), (98, 98, 112, 255)]   # verduennt: heller als ink_0
CORK = [(120, 86, 52, 255), (156, 116, 72, 255)]


def outline(im, color):
    mask = {(x, y) for x in range(16) for y in range(16) if im.getpixel((x, y))[3]}
    for (x, y) in mask:
        if any((x + dx, y + dy) not in mask for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            im.putpixel((x, y), color)


def diluted_ink():
    """Bauchige Flasche, halb gefuellt mit grauschwarzer Tinte, Korken oben."""
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    body = {}
    for y in range(7, 15):  # Bauch: Kreis um (7.5, 10.5)
        for x in range(2, 14):
            if (x - 7.5) ** 2 / 30 + (y - 10.5) ** 2 / 14 <= 1:
                body[(x, y)] = GLASS
    for y in range(3, 8):  # Hals
        for x in range(6, 10):
            body[(x, y)] = GLASS
    for (x, y), c in body.items():
        im.putpixel((x, y), c)
    for (x, y) in body:
        if y >= 9 and (x, y) in body:
            im.putpixel((x, y), INK[1] if x < 9 else INK[0])
        if y == 9:
            im.putpixel((x, y), INK[2])  # Oberflaeche
    outline(im, GLASS_EDGE)
    for (x, y) in ((4, 9), (4, 10), (5, 8)):  # Glanz
        im.putpixel((x, y), GLASS_LIGHT)
    for x in range(6, 10):  # Korken
        im.putpixel((x, 2), CORK[1] if x < 8 else CORK[0])
        im.putpixel((x, 1), CORK[0])
    return im


def tallow():
    """Ein rundlicher Klumpen Talg, cremeweiss mit gelblichem Schatten."""
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    light, mid, dark = (244, 236, 208, 255), (226, 212, 170, 255), (196, 178, 128, 255)
    for y in range(16):
        for x in range(16):
            if (x - 8) ** 2 / 36 + (y - 9.5) ** 2 / 20 <= 1 or (x - 9) ** 2 + (y - 5) ** 2 <= 6:
                im.putpixel((x, y), mid)
    for y in range(16):
        for x in range(16):
            if im.getpixel((x, y))[3]:
                if x + y < 13:
                    im.putpixel((x, y), light)
                elif x + y > 20:
                    im.putpixel((x, y), dark)
    outline(im, (150, 128, 84, 255))
    for (x, y) in ((6, 8), (10, 10), (8, 12)):  # kleine Vertiefungen
        im.putpixel((x, y), dark)
    return im


def main():
    os.makedirs(OUT, exist_ok=True)
    tex = os.path.join(ROOT, "mod/src/main/resources/assets/scribery/textures/item")
    mod = os.path.join(ROOT, "mod/src/main/resources/assets/scribery/models/item")
    # Die Textur der verduennten Tinte kommt aus art/gen_ink_options.py (Entwurf A, das Tintenfass, vom Nutzer gewaehlt), nicht von hier.
    for name, fn in (("tallow", tallow),):
        im = fn()
        im.save(os.path.join(tex, name + ".png"))
        im.resize((128, 128), Image.NEAREST).save(os.path.join(OUT, name + ".png"))
        with open(os.path.join(mod, name + ".json"), "w", encoding="utf-8", newline="\n") as f:
            json.dump({"parent": "minecraft:item/generated", "textures": {"layer0": f"scribery:item/{name}"}}, f, indent=2)
            f.write("\n")


if __name__ == "__main__":
    main()
