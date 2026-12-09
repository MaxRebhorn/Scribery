"""Drei Entwuerfe fuer die Textur der verduennten Tinte im klassischen Minecraft-Stil (Aufruf: python art/gen_ink_options.py).
Ausgabe: art/out/items/ink_a.png, ink_b.png, ink_c.png (16x16) und ink_options.png (Vorschau, 8-fach, dazu die bisherige)."""
import os
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "art/out/items")


def grid(rows, pal):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                im.putpixel((x, y), pal[ch])
    return im


# A: Tintenfass: breiter, flacher Topf aus dunklem Glas mit Korken, schwarze Tinte bis oben
PAL_A = {"o": (24, 22, 30, 255), "g": (72, 84, 96, 255), "h": (176, 200, 214, 255), "i": (40, 40, 52, 255), "j": (62, 62, 78, 255),
         "k": (150, 108, 66, 255), "c": (104, 74, 44, 255)}
A = [
    "................",
    "................",
    "................",
    ".....oooooo.....",
    ".....okkkco.....",
    ".....occccco....",
    "....oggggggo....",
    "...ogiiiiiijo...",
    "..ogiiiiiiijjo..",
    "..ohiiiiiiijjo..",
    "..ohiiiiiiijjo..",
    "..ogiiiiiijjjo..",
    "..ogiiiiijjjjo..",
    "...ogjjjjjjjo...",
    "....ooooooooo...",
    "................",
]
# B: schmale Glasflasche wie ein Vanilla-Trank, aber mit schwarzer Tinte und weissem Etikett
PAL_B = {"o": (24, 22, 30, 255), "g": (110, 138, 152, 255), "h": (200, 226, 238, 255), "i": (44, 44, 58, 255), "j": (70, 70, 88, 255),
         "w": (236, 228, 200, 255), "v": (188, 176, 142, 255), "k": (150, 108, 66, 255), "c": (104, 74, 44, 255)}
B = [
    "................",
    "......ooo.......",
    "......kkc.......",
    "......occ.......",
    ".....ogggo......",
    ".....ohggo......",
    "....oghggjo.....",
    "...ogiiiiijo....",
    "...ohwwwwwjo....",
    "...ohwvvvwjo....",
    "...ogwwwwwjo....",
    "...ogiiiijjo....",
    "...ogiiijjjo....",
    "....ogjjjjo.....",
    ".....oooooo.....",
    "................",
]
# C: Tintenfass mit Federkiel, der schraeg heraussteht
PAL_C = {"o": (24, 22, 30, 255), "g": (84, 92, 104, 255), "h": (176, 200, 214, 255), "i": (40, 40, 52, 255), "j": (64, 64, 80, 255),
         "f": (244, 240, 226, 255), "e": (206, 198, 176, 255), "q": (120, 96, 64, 255)}
C = [
    "..........ooo...",
    ".........offfo..",
    "........offeeo..",
    ".......offeeo...",
    "......ofeeeo....",
    ".....ofeeoo.....",
    "....oqeoo.......",
    "...oqooggggo....",
    "...oggiiiiijo...",
    "..ogiiiiiiijjo..",
    "..ohiiiiiiijjo..",
    "..ohiiiiiiijjo..",
    "..ogiiiiiijjjo..",
    "...ogjjjjjjjo...",
    "....oooooooo....",
    "................",
]

if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    old = Image.open(os.path.join(OUT, "diluted_ink.png")).resize((16, 16), Image.NEAREST)
    opts = [("a", grid(A, PAL_A)), ("b", grid(B, PAL_B)), ("c", grid(C, PAL_C))]
    sheet = Image.new("RGBA", (4 * 144 + 16, 144 + 16), (58, 54, 64, 255))
    big = old.resize((128, 128), Image.NEAREST)
    sheet.paste(big, (16, 16), big)
    for i, (n, im) in enumerate(opts, 1):
        im.save(os.path.join(OUT, f"ink_{n}.png"))
        big = im.resize((128, 128), Image.NEAREST)
        sheet.paste(big, (16 + i * 144, 16), big)
    sheet.save(os.path.join(OUT, "ink_options.png"))
