"""Der kleine Schreiber neben dem Fragefenster (client/ScribeAskScreen).

Aufruf: python tools/gen_ask_chibi.py
Ausgabe: mod/src/main/resources/assets/scribery/textures/gui/ask_scribe.png, sechs Bilder nebeneinander (je 56 x 78):
0 ruhig, 1 Kopf gesenkt (Atmen), 2 blinzelt, 3 schaut zum Fenster, 4 redet (Arme unten), 5 redet (Arme oben, Kopf gesenkt).
Dazu fuer das Easter Egg (zehnmal auf die Muetze): ask_scribe_bald.png (zwei Bilder 56 x 92, 14 Punkte hoeher),
ask_scribe_hat.png (das Barett allein, 56 x 16), ask_rays.png (Strahlen) und ask_sparkle.png (Glitzern).
"""
import math
import os

from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "mod", "src", "main", "resources", "assets", "scribery", "textures", "gui", "ask_scribe.png")
W, H = 56, 78

O = (60, 10, 8)                                                      # Umriss
SKIN_SIDE, SKIN, SKIN_LIGHT = (202, 100, 71), (222, 179, 136), (233, 201, 159)
NOSE_SIDE, NOSE = (207, 138, 103), (226, 164, 125)
BROW, GREEN, GREEN_LIGHT, WHITE = (66, 29, 13), (58, 187, 32), (145, 235, 87), (250, 250, 242)
ROBE, ROBE_DARK, SLEEVE, SLEEVE_LIGHT = (104, 69, 53), (76, 48, 37), (127, 88, 69), (149, 109, 81)
HAT, HAT_DARK, BAND, BAND_DARK = (74, 77, 88), (42, 43, 54), (164, 42, 36), (112, 26, 24)
CREAM, CREAM_DARK, BELT, GOLD = (246, 232, 192), (206, 176, 124), (56, 36, 22), (246, 184, 44)


def draw(blink=False, bob=0, arms_up=False, look=0):
    im = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)

    def p(x, y, w, h, c):
        d.rectangle([x, y, x + w - 1, y + h - 1], fill=c)

    def arm(x, y, w, h, c):                      # Arme heben sich beim Reden
        p(x, y - (4 if arms_up else 0), w, h, c)

    def head(x, y, w, h, c):                     # Kopf und Barett wippen
        p(x, y + bob, w, h, c)

    def head_poly(points, **kw):
        d.polygon([(x, y + bob) for x, y in points], **kw)

    # Robe in zwei Stufen, mit dem offenen Streifen und der Schnalle
    p(8, 46, 40, 18, O)
    p(10, 48, 12, 14, ROBE_DARK)
    p(22, 48, 24, 14, ROBE)
    p(12, 62, 32, 12, O)
    p(14, 64, 10, 8, ROBE_DARK)
    p(24, 64, 18, 8, ROBE)
    p(30, 48, 8, 5, CREAM)
    p(30, 48, 2, 5, CREAM_DARK)
    p(30, 64, 8, 8, CREAM)
    p(14, 64, 28, 3, BELT)
    p(35, 64, 3, 3, BELT)
    p(32, 64, 4, 3, GOLD)

    # Arme: die Aermel kommen von den Schultern herunter und treffen sich in der Mitte
    arm(5, 49, 12, 17, O)
    arm(39, 49, 12, 17, O)
    arm(15, 53, 26, 13, O)
    arm(7, 51, 8, 13, ROBE_DARK)
    arm(41, 51, 8, 13, SLEEVE)
    arm(7, 51, 8, 2, SLEEVE)
    arm(41, 51, 8, 2, SLEEVE_LIGHT)
    arm(15, 55, 10, 9, ROBE_DARK)
    arm(31, 55, 10, 9, SLEEVE)
    arm(15, 55, 10, 2, SLEEVE)
    arm(31, 55, 10, 2, SLEEVE_LIGHT)
    arm(24, 54, 8, 11, O)
    arm(25, 55, 6, 9, SKIN)
    arm(25, 55, 6, 2, SKIN_LIGHT)

    # Kopf
    head(3, 8, 50, 40, O)
    head(6, 11, 20, 34, SKIN_SIDE)
    head(26, 11, 24, 34, SKIN)
    head(48, 11, 2, 34, SKIN_LIGHT)
    head(26, 41, 24, 4, SKIN_LIGHT)
    head(28, 23, 21, 3, BROW)
    if blink:
        head(28, 29, 7, 2, BROW)
        head(42, 29, 7, 2, BROW)
    else:
        head(28, 26, 6, 8, WHITE)
        head(43, 26, 6, 8, WHITE)
        for eye in (30 + look, 42 + look):
            head(eye, 26, 5, 8, GREEN)
            head(eye, 31, 5, 3, GREEN_LIGHT)
    head(33, 26, 11, 17, O)
    head(34, 26, 9, 16, NOSE)
    head(34, 26, 2, 16, NOSE_SIDE)
    head(34, 40, 9, 2, NOSE_SIDE)

    # Barett mit Feder
    head_poly([(14, 0), (42, 0), (52, 4), (52, 9), (4, 11), (2, 7), (6, 2)], fill=HAT, outline=O)
    head_poly([(8, 3), (20, 1), (12, 10), (4, 9), (3, 7)], fill=HAT_DARK)
    head(4, 10, 48, 4, O)
    head(6, 10, 44, 2, BAND)
    head(6, 12, 44, 1, BAND_DARK)
    head_poly([(46, 11), (45, 7), (48, 3), (51, 0), (55, 0), (54, 5), (52, 6), (54, 7), (50, 9)], fill=CREAM, outline=O)
    d.line([(45, 15 + bob), (54, 1 + bob)], fill=CREAM_DARK)
    return im


FRAMES = [dict(), dict(bob=1), dict(blink=True), dict(look=1), dict(), dict(bob=1, arms_up=True)]

sheet = Image.new("RGBA", (W * len(FRAMES), H), (0, 0, 0, 0))
for i, frame in enumerate(FRAMES):
    sheet.paste(draw(**frame), (i * W, 0))
os.makedirs(os.path.dirname(OUT), exist_ok=True)
sheet.save(OUT)
print("ask_scribe.png", sheet.size)

TOP = 14                         # so viel ragt die Glatze ueber das normale Bild
TEXTURES = os.path.dirname(OUT)


def hat():
    im = Image.new("RGBA", (W, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    d.polygon([(14, 0), (42, 0), (52, 4), (52, 9), (4, 11), (2, 7), (6, 2)], fill=HAT, outline=O)
    d.polygon([(8, 3), (20, 1), (12, 10), (4, 9), (3, 7)], fill=HAT_DARK)
    d.rectangle([4, 10, 51, 13], fill=O)
    d.rectangle([6, 10, 49, 11], fill=BAND)
    d.rectangle([6, 12, 49, 12], fill=BAND_DARK)
    d.polygon([(46, 11), (45, 7), (48, 3), (51, 0), (55, 0), (54, 5), (52, 6), (54, 7), (50, 9)], fill=CREAM, outline=O)
    return im


def bald(bob=0):
    """Ohne Barett: glaenzende Kuppel und empoerter Blick (ohne Mund)."""
    im = Image.new("RGBA", (W, H + TOP), (0, 0, 0, 0))
    im.alpha_composite(draw(bob=bob), (0, TOP))
    d = ImageDraw.Draw(im)
    y = TOP + bob
    im.paste((0, 0, 0, 0), (0, 0, W, y + 8))
    d.rounded_rectangle([3, y - 6, 52, y + 24], radius=17, fill=O)
    d.rounded_rectangle([6, y - 3, 49, y + 22], radius=14, fill=SKIN)
    d.rectangle([3, y + 12, 52, y + 24], fill=O)
    d.rectangle([6, y + 11, 25, y + 25], fill=SKIN_SIDE)
    d.rectangle([26, y + 11, 49, y + 22], fill=SKIN)
    d.rectangle([48, y + 11, 49, y + 22], fill=SKIN_LIGHT)
    d.pieslice([6, y - 3, 34, y + 25], 180, 262, fill=SKIN_SIDE)
    d.rectangle([6, y + 11, 25, y + 14], fill=SKIN_SIDE)
    d.ellipse([27, y - 1, 45, y + 9], fill=(252, 226, 196))
    d.ellipse([31, y, 42, y + 6], fill=(255, 246, 232))
    d.rectangle([35, y + 1, 39, y + 3], fill=(255, 255, 255))
    d.rectangle([24, y + 6, 25, y + 8], fill=(255, 246, 232))
    d.rectangle([26, y + 18, 50, y + 34], fill=SKIN)
    d.line([(27, y + 19), (36, y + 23)], fill=BROW, width=3)
    d.line([(49, y + 19), (41, y + 23)], fill=BROW, width=3)
    for eye in (28, 43):
        d.rectangle([eye - 1, y + 25, eye + 6, y + 34], fill=WHITE, outline=O)
        d.rectangle([eye + 2, y + 28, eye + 3, y + 31], fill=(20, 60, 10))
    d.rectangle([33, y + 26, 43, y + 42], fill=O)
    d.rectangle([34, y + 26, 42, y + 41], fill=NOSE)
    d.rectangle([34, y + 26, 35, y + 41], fill=NOSE_SIDE)
    return im


def rays(size=256):
    im = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    c = size / 2
    for i in range(14):
        a = i * math.tau / 14
        width, length = (0.07, c * 0.75) if i % 2 else (0.13, c * 0.98)
        d.polygon([(c, c), (c + length * math.cos(a - width), c + length * math.sin(a - width)),
                   (c + length * math.cos(a + width), c + length * math.sin(a + width))], fill=(255, 250, 225, 120))
    d.ellipse([c * 0.7, c * 0.7, c * 1.3, c * 1.3], fill=(255, 250, 225, 160))
    return im.filter(ImageFilter.GaussianBlur(4))


def sparkle():
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    ImageDraw.Draw(im).polygon([(8, 0), (10, 6), (16, 8), (10, 10), (8, 16), (6, 10), (0, 8), (6, 6)], fill=(255, 255, 255, 255))
    return im


bald_sheet = Image.new("RGBA", (W * 2, H + TOP), (0, 0, 0, 0))
for i in range(2):
    bald_sheet.paste(bald(bob=i), (i * W, 0))
for name, image in (("ask_scribe_bald", bald_sheet), ("ask_scribe_hat", hat()), ("ask_rays", rays()), ("ask_sparkle", sparkle())):
    image.save(os.path.join(TEXTURES, name + ".png"))
    print(name, image.size)
