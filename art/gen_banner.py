"""Banner fuer README und Release (docs/images/banner.png): Holzplanken wie in der Presse, darauf ein grosses Stueck Papyrus
mit dem Titel. Der Titel steht in der Minecraft-Schrift; einige Buchstaben sind durch griechische ersetzt, die ihnen in der
Form aehneln (E -> Σ, A -> Λ, B -> β). Nur Farben aus art/palette.json.

Die Schrift kommt aus dem Minecraft-Client (nicht im Repository): python art/gen_banner.py [Pfad zu minecraft-client.jar]
Ohne Pfad wird der Client aus dem Gradle-Cache von Fabric Loom genommen."""
import io, json, random, sys, zipfile
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
P = {k: tuple(int(v[i:i + 2], 16) for i in (1, 3, 5)) for k, v in json.loads((ROOT / "art/palette.json").read_text()).items() if k[0] != "_"}
JAR = Path(sys.argv[1]) if len(sys.argv) > 1 else Path.home() / ".gradle/caches/fabric-loom/1.21.1/minecraft-client.jar"

# ---------------------------------------------------------------- Minecraft-Schrift (Bitmap-Provider aus font/include/default.json)
GLYPHS = {}
with zipfile.ZipFile(JAR) as z:
    for prov in json.loads(z.read("assets/minecraft/font/include/default.json"))["providers"]:
        if prov.get("type") != "bitmap":
            continue
        ns, path = prov["file"].split(":")
        sheet = Image.open(io.BytesIO(z.read(f"assets/{ns}/textures/{path}"))).convert("RGBA")
        rows = prov["chars"]
        cw, ch = sheet.width // len(rows[0]), sheet.height // len(rows)
        for r, row in enumerate(rows):
            for c, char in enumerate(row):
                if char in GLYPHS or char == "\0":
                    continue
                g = sheet.crop((c * cw, r * ch, (c + 1) * cw, (r + 1) * ch))
                bbox = g.getbbox()
                GLYPHS[char] = (g, (bbox[2] if bbox else 0), prov.get("ascent", 7), ch)

def glyph_line(s):
    """Text als Maske (L), ein Pixel pro Schriftpixel, Zeichenabstand 1 wie im Spiel."""
    widths = [4 if c == " " else GLYPHS[c][1] + 1 for c in s]
    out = Image.new("L", (sum(widths), 12), 0)
    x = 0
    for c, w in zip(s, widths):
        if c != " ":
            g, _, ascent, ch = GLYPHS[c]
            out.paste(g.split()[3], (x, 9 - ascent))   # Grundlinie bei y=9
        x += w
    return out

# ---------------------------------------------------------------- Bild
S = 4                      # ein Spielpixel = 4 Bildpixel
W, H = 320, 96             # in Spielpixeln -> 1280 x 384
rnd = random.Random(7)
img = Image.new("RGB", (W, H), P["wood_2"])
d = ImageDraw.Draw(img)

for y0 in range(0, H, 16):     # Planken mit Maserung und Fugen
    d.rectangle([0, y0, W, y0 + 15], fill=P[rnd.choice(["wood_2", "wood_3", "wood_2"])])
    for _ in range(60):
        x, y = rnd.randrange(W), y0 + rnd.randrange(1, 15)
        d.line([x, y, x + rnd.randrange(3, 14), y], fill=P[rnd.choice(["wood_1", "wood_2", "wood_4"])])
    d.line([0, y0 + 15, W, y0 + 15], fill=P["wood_0"])
    for x in range(rnd.randrange(30, 90), W, rnd.randrange(80, 140)):
        d.line([x, y0, x, y0 + 14], fill=P["wood_1"])

# Papyrus: fast so gross wie das Banner, ausgefranste Raender wie bei den Fragmenten im Spiel
x0, y0, x1, y1 = 10, 7, W - 11, H - 9
def edge(n, depth):
    """Zufaelliger, zusammenhaengender Rand: Tiefe je Spalte/Zeile 0..depth."""
    v, out = 1, []
    for _ in range(n):
        v = max(0, min(depth, v + rnd.choice((-1, 0, 0, 1))))
        out.append(v)
    return out
top, bot = edge(x1 - x0 + 1, 3), edge(x1 - x0 + 1, 3)
lef, rig = edge(y1 - y0 + 1, 3), edge(y1 - y0 + 1, 3)
mask = Image.new("L", (W, H), 0)
for x in range(x0, x1 + 1):
    for y in range(y0, y1 + 1):
        i, j = x - x0, y - y0
        if y - y0 >= top[i] and y1 - y >= bot[i] and x - x0 >= lef[j] and x1 - x >= rig[j]:
            mask.putpixel((x, y), 255)
shadow = Image.new("RGB", (W, H), P["wood_0"])
img.paste(shadow, (2, 2), mask)
paper = Image.new("RGB", (W, H), P["parchment_3"])
pd = ImageDraw.Draw(paper)
for y in range(y0, y1 + 1, 3):            # Papyrusfasern: waagerechte Streifen
    if rnd.random() < 0.5:
        pd.line([x0, y, x1, y], fill=P["parchment_2"])
for _ in range(220):
    pd.point((rnd.randrange(x0, x1), rnd.randrange(y0, y1)), fill=P[rnd.choice(["parchment_2", "parchment_1"])])
img.paste(paper, (0, 0), mask)
# dunkler Rand: Pixel der Maske, die an Leeres grenzen
for x in range(W):
    for y in range(H):
        if mask.getpixel((x, y)) and any(not (0 <= x + dx < W and 0 <= y + dy < H) or not mask.getpixel((x + dx, y + dy))
                                         for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            img.putpixel((x, y), P["parchment_1"])

def text(parts, y, scale):
    """parts: [(Text, Farbe), ...] in einer Zeile, zentriert, scale = Vergroesserung in Spielpixeln."""
    masks = [(glyph_line(t), c) for t, c in parts]
    total = sum(m.width for m, _ in masks)
    x = (W - total * scale) // 2
    for m, c in masks:
        m = m.resize((m.width * scale, m.height * scale), Image.NEAREST)
        img.paste(Image.new("RGB", m.size, P[c]), (x, y), m)
        x += m.width

ink, red = "ink_1", "rubric"
# SCRIβΣRY & CRΛFTS: griechische Buchstaben in Rot, der Rest in Tinte
text([("SCRI", ink), ("β", red), ("Σ", red), ("RY ", ink), ("& ", red), ("CR", ink), ("Λ", red), ("FTS", ink)], y0 + 10, 3)
text([("A small starter for learning Greek", "ink_1")], y0 + 50, 1)
text([("through the Gospel of John", "parchment_0")], y0 + 62, 1)

out = ROOT / "docs/images/banner.png"
img.resize((W * S, H * S), Image.NEAREST).save(out)
print(out)
