"""Drei Entwuerfe fuer die Talg-Textur im klassischen Minecraft-Stil (Aufruf: python art/gen_tallow_options.py).
Ausgabe: art/out/items/tallow_a.png, tallow_b.png, tallow_c.png (16x16) und tallow_options.png (Vorschau, 8-fach)."""
import os
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "art/out/items")
T = (0, 0, 0, 0)


def grid(rows, pal):
    im = Image.new("RGBA", (16, 16), T)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                im.putpixel((x, y), pal[ch])
    return im


# A: dicker Klumpen wie ein Honigwaben-/Knochenmehl-Item: eckiger, 1 Pixel dunkle Kontur, Licht oben links
PAL_A = {"o": (112, 96, 64, 255), "l": (250, 244, 218, 255), "m": (232, 220, 178, 255), "d": (204, 188, 140, 255), "s": (170, 152, 106, 255)}
A = [
    "................",
    "................",
    "....oooooo......",
    "...ollllmmo.....",
    "..ollllmmmmo....",
    "..ollmmmmmdo....",
    ".ollmmmmmmddo...",
    ".olmmmmmmmddo...",
    ".ommmmmmmdddso..",
    ".ommmmmmddddso..",
    ".odmmmmddddsso..",
    "..oddddddddso...",
    "..ossddddsso....",
    "...ooosssooo....",
    "................",
    "................",
]
# B: Block-Stueck (Wuerfel von schraeg oben), wie ein Stueck Butter/Fett: Oberseite hell, Front mittel, Seite dunkel
PAL_B = {"o": (112, 96, 64, 255), "t": (252, 246, 222, 255), "f": (234, 222, 180, 255), "r": (200, 184, 136, 255), "h": (255, 255, 240, 255)}
B = [
    "................",
    "................",
    "................",
    "......oooo......",
    "....ootttthoo...",
    "...otttttttttoo.",
    "..otttttttttttro",
    "..oootttttttrro.",
    "..offoottttrro..",
    "..offfffooorro..",
    "..offfffffffro..",
    "..offfffffffro..",
    "..ooffffffffo...",
    "....oooooooo....",
    "................",
    "................",
]
# C: Tropfen/Klumpen mit Fettglanz, leicht gelblich, zwei kleine Fettaugen
PAL_C = {"o": (120, 98, 56, 255), "l": (255, 250, 226, 255), "m": (240, 226, 176, 255), "d": (214, 192, 128, 255), "s": (176, 152, 92, 255)}
C = [
    "................",
    ".......oo.......",
    "......olmo......",
    ".....olmmdo.....",
    ".....olmmdo.....",
    "....olmmmmdo....",
    "...ollmmmmddo...",
    "..ollmmmmmmddo..",
    "..olmmmlmmmddo..",
    ".olmmmmmmmmdddo.",
    ".olmmmmmmmmdddo.",
    ".ommmmmmmmddddo.",
    ".odmmmmmddddsso.",
    "..oddddddddsso..",
    "...ossddddsso...",
    "....oooooooo....",
]

if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    opts = [("a", grid(A, PAL_A)), ("b", grid(B, PAL_B)), ("c", grid(C, PAL_C))]
    sheet = Image.new("RGBA", (3 * 144 + 16, 144 + 16), (58, 54, 64, 255))
    for i, (n, im) in enumerate(opts):
        im.save(os.path.join(OUT, f"tallow_{n}.png"))
        big = im.resize((128, 128), Image.NEAREST)
        sheet.paste(big, (16 + i * 144, 16), big)
    sheet.save(os.path.join(OUT, "tallow_options.png"))
