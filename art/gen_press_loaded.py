"""
Presse mit liegendem Bogen: leitet models/block/printing_press_loaded.json und die Blockstates aus dem Modell der leeren
Presse (gen_stations.py) ab. Nach gen_stations.py erneut ausfuehren.
"""
import json
import os
import random

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "mod/src/main/resources/assets/scribery")

# Bogen mit Druckzeilen
rng = random.Random(7)
tex = Image.new("RGB", (16, 16), (240, 226, 184))
px = tex.load()
for y in range(16):
    for x in range(16):
        if rng.random() < 0.12:
            px[x, y] = (228, 211, 164)
for y in (3, 5, 7, 9, 11, 13):
    x = 2
    while x < 13:
        w = rng.randint(1, 3)
        for i in range(x, min(x + w, 14)):
            px[i, y] = (74, 52, 34)
        x += w + 1
tex.save(os.path.join(RES, "textures/block/ws_press_sheet.png"))

model = json.load(open(os.path.join(RES, "models/block/printing_press.json")))
model["textures"]["sheet"] = "scribery:block/ws_press_sheet"


def face(uv):
    return {"uv": uv, "texture": "#sheet"}


# Der Bogen ragt vorne unter dem Tiegel hervor und haengt ein Stueck ueber die Vorderkante
model["elements"].append({"from": [3.5, 12, -0.5], "to": [12.5, 12.4, 11], "faces": {
    "up": face([0, 0, 16, 16]), "north": face([0, 0, 16, 1]), "south": face([0, 15, 16, 16]),
    "east": face([15, 0, 16, 16]), "west": face([0, 0, 1, 16])}})
model["elements"].append({"from": [3.5, 9, -0.5], "to": [12.5, 12, -0.1], "faces": {
    "north": face([0, 0, 16, 5]), "south": face([0, 0, 16, 5]), "east": face([0, 0, 1, 5]), "west": face([15, 0, 16, 5]),
    "down": face([0, 0, 16, 1])}})
json.dump(model, open(os.path.join(RES, "models/block/printing_press_loaded.json"), "w", newline="\n"), indent=1)

variants = {}
for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
    for loaded in (False, True):
        v = {"model": "scribery:block/printing_press" + ("_loaded" if loaded else "")}
        if y:
            v["y"] = y
        variants[f"facing={facing},loaded={str(loaded).lower()}"] = v
json.dump({"variants": variants}, open(os.path.join(RES, "blockstates/printing_press.json"), "w", newline="\n"), indent=2)
