"""Die Hauptbedeutungen aus dem Lexikon fuer den Schreiber (Wort erfragen), damit er dasselbe sagt wie die Buecher.

Aufruf: python tools/gen_ask_words.py
Ausgabe: mod/src/main/resources/assets/scribery/data/ask_headwords.json: [[Grundform, Bedeutung], ...]
"""
import json
import os

import gen_lexicon as GL

OUT = os.path.join(GL.ROOT, "mod", "src", "main", "resources", "assets", "scribery", "data", "ask_headwords.json")

rows = []
for letter in GL.load_entries().values():
    for entry in letter:
        greek, gloss = entry[1].split(",")[0].strip(), entry[4]
        rows.append([greek, [g.strip() for g in gloss.split("/") if g.strip()]])
rows.sort()
os.makedirs(os.path.dirname(OUT), exist_ok=True)
with open(OUT, "w", encoding="utf-8", newline="\n") as f:
    json.dump(rows, f, ensure_ascii=False, separators=(",", ":"))
    f.write("\n")
print("ask_headwords.json", len(rows))
