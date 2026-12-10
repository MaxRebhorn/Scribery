"""Pixel-Griechisch mit echten Unterlaengen: textures/font/greek_pixel.png und minecraft/font/default.json.

Aufruf: python tools/gen_greek_pixel_font.py
Zeichnet alle griechischen Kleinbuchstaben der Buecher und Manuskripte: Grundbuchstabe aus dem Raster unten, Akzente und
Hauche darueber, Iota subscriptum darunter. Gilt im ganzen Spiel; Grossbuchstaben bleiben die von Minecraft.
"""
import glob
import json
import os
import unicodedata

from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
ASSETS = os.path.join(ROOT, "mod", "src", "main", "resources", "assets", "scribery")
# 10 Zeilen: 0-1 Oberlaenge, 2-6 Mittellaenge, 7-9 Unterlaenge
G = {
 'α': "..... ..... .##.# #..#. #..#. #..#. .##.# ..... ..... .....",
 'β': ".##.. #..#. #..#. ###.. #..#. #..#. ###.. #.... #.... .....",
 'γ': "..... ..... #...# .#..# .#.#. ..##. ..#.. .#.#. .#.#. ..#..",
 'δ': ".###. .#... ..#.. .###. #...# #...# .###. ..... ..... .....",
 'ε': "..... ..... .###. #.... .##.. #.... .###. ..... ..... .....",
 'ζ': "####. ..#.. .#... #.... #.... #.... .###. ....# ..##. .....",
 'η': "..... ..... #.##. ##..# .#..# .#..# .#..# ....# ....# ....#",
 'θ': ".##.. #..#. #..#. ####. #..#. #..#. .##.. ..... ..... .....",
 'ι': ".. .. #. #. #. #. .# .. .. ..",
 'κ': "..... ..... #..#. #.#.. ##... #.#.. #..#. ..... ..... .....",
 'λ': "##... ..#.. ..#.. ..#.. .#.#. #..#. #...# ..... ..... .....",
 'μ': "..... ..... #...# #...# #...# #..## ###.# #.... #.... #....",
 'ν': "..... ..... ##..# .#..# .#.#. .##.. .#... ..... ..... .....",
 'ξ': ".###. #.... .##.. #.... #.... #.... .###. ....# ..##. .....",
 'ο': "..... ..... .###. #...# #...# #...# .###. ..... ..... .....",
 'π': "..... ..... ##### .#.#. .#.#. .#.#. .#.## ..... ..... .....",
 'ρ': "..... ..... .###. #...# #...# #...# ####. #.... #.... #....",
 'σ': "..... ..... .#### #..#. #...# #...# .###. ..... ..... .....",
 'ς': "..... ..... .###. #.... #.... #.... .##.. ...#. ..#.. .....",
 'τ': "..... ..... ##### ..#.. ..#.. ..#.. ...#. ..... ..... .....",
 'υ': "..... ..... ##.#. .#..# .#..# .#..# ..##. ..... ..... .....",
 'φ': "..... ..#.. .###. #.#.# #.#.# #.#.# .###. ..#.. ..#.. ..#..",
 'χ': "..... ..... #...# .#.#. ..#.. ..#.. ..#.. .#.#. #...# .....",
 'ψ': "..... ..#.. #.#.# #.#.# #.#.# #.#.# .###. ..#.. ..#.. ..#..",
 'ω': "..... ..... .#.#. #...# #.#.# #.#.# .#.#. ..... ..... .....",
}
ABOVE = 3                      # Zeilen ueber der Oberlaenge fuer Akzente
CELL_W, CELL_H, ASCENT = 7, ABOVE + 10, ABOVE + 7
MARKS = {                      # zwei Zeilen
    "\u0301": ["..#", ".#."], "\u0300": ["#..", ".#."], "\u0342": [".#.#", "#.#."],
    "\u0313": [".#", "#."], "\u0314": ["#.", ".#"], "\u0308": ["#.#", "..."],
}


def draw(ch):
    d = unicodedata.normalize("NFD", ch)
    base, marks = d[0], d[1:]
    rows = G[base].split()
    px = {(x, y + ABOVE) for y, r in enumerate(rows) for x, v in enumerate(r) if v == "#"}
    width = len(rows[0])
    top = [m for m in marks if m in MARKS]
    if top:
        first = min(y for _x, y in px if y >= ABOVE)
        first = ABOVE if first < ABOVE + 2 else ABOVE + 2
        # Hauch links, Akzent rechts daneben
        top.sort(key=lambda m: m not in "\u0313\u0314\u0308")
        total = sum(len(MARKS[m][0]) for m in top)
        x0 = max(0, (width - total) // 2)
        for m in top:
            for dy, r in enumerate(MARKS[m]):
                for x, v in enumerate(r):
                    if v == "#":
                        px.add((min(CELL_W - 1, x0 + x), first - 3 + dy))
            x0 += len(MARKS[m][0])
    if "\u0345" in marks:
        px |= {(1, CELL_H - 2), (1, CELL_H - 1)}
    return px


def main():
    files = glob.glob(os.path.join(ASSETS, "books", "*.md")) + glob.glob(os.path.join(ROOT, "tools", "data", "*.json"))
    text = unicodedata.normalize("NFC", "".join(open(f, encoding="utf-8").read() for f in files))
    chars = sorted({c for c in text + "".join(G) if unicodedata.normalize("NFD", c)[0] in G})
    cols = 16
    while len(chars) % cols:
        chars.append("\u0000")
    img = Image.new("RGBA", (cols * CELL_W, len(chars) // cols * CELL_H), (0, 0, 0, 0))
    for i, c in enumerate(chars):
        if c != "\u0000":
            for x, y in draw(c):
                img.putpixel((i % cols * CELL_W + x, i // cols * CELL_H + y), (255, 255, 255, 255))
    os.makedirs(os.path.join(ASSETS, "textures", "font"), exist_ok=True)
    rows = ["".join(chars[i:i + cols]) for i in range(0, len(chars), cols)]
    img.save(os.path.join(ASSETS, "textures", "font", "greek_pixel.png"))
    vanilla = os.path.join(ASSETS, "..", "minecraft", "font")      # kommt vor die Zeichen von Minecraft
    os.makedirs(vanilla, exist_ok=True)
    font = {"providers": [{"type": "bitmap", "file": "scribery:font/greek_pixel.png", "height": CELL_H,
                           "ascent": ASCENT, "chars": rows}]}
    json.dump(font, open(os.path.join(vanilla, "default.json"), "w", encoding="utf-8", newline=chr(10)),
              ensure_ascii=False, indent=1)
    print(len([c for c in chars if c != "\u0000"]), "Zeichen")


if __name__ == "__main__":
    main()
