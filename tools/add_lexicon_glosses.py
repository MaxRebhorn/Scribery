"""Der Translator's Desk nimmt auch an, was im Lexikon steht.

Aufruf: python tools/add_lexicon_glosses.py   (nach tools/build_manuscripts.py)
Haengt die Bedeutungen aus dem Lexikon an "gloss.ok" der Manuskripte an; die erste Glosse bleibt die kanonische.
Nur wo die Grundbedeutung auch zur Form passt: unveraenderliche Woerter, Nomen und Adjektive im Nom./Akk. Singular.
(Bei Verben und anderen Faellen soll die Form weiter zaehlen: "we know" ist nicht "to know".)
"""
import json
import os
import re
import sys

sys.dont_write_bytecode = True
import gen_lexicon as GL

INDECLINABLE = ("ADV", "CONJ", "PREP", "PRT", "INJ", "COND")


def alternatives(gloss):
    """'where(-ever)' -> where, wherever; 'in/on/among' -> in, on, among; 'look!' -> look."""
    out = []
    for part in gloss.split("/"):
        m = re.fullmatch(r"(.*?)\(-(\w+)\)(.*)", part)
        for p in ([m[1] + m[3], m[1] + m[2] + m[3]] if m else [part]):
            p = re.sub(r"\([^)]*\)", "", p).strip(" ?!.,")
            if p:
                out.append(p)
    return out


def fits(morph):
    parts = morph.split()[0].split("-")
    if parts[0] in INDECLINABLE:
        return True
    return parts[0] in ("N", "A") and len(parts) > 1 and parts[1][:1] in "NA" and parts[1][1:2] == "S"


def main():
    entries = {e[6]: e for v in GL.load_entries(with_key=True).values() for e in v}
    for name in ("manuscripts.john1.json", "manuscripts.john-rest.json"):
        path = os.path.join(GL.DATA, name)
        raw = open(path, encoding="utf-8", newline="").read()
        data = json.loads(raw)
        added = 0
        for fragment in data["fragments"]:
            for word in fragment["words"]:
                entry = entries.get(GL.strong_of(word))
                if not entry or not fits(word["morph"]) or " + " in word["morph"]:
                    continue
                ok = word["gloss"]["ok"]
                for alt in alternatives(entry[4]):
                    if alt.lower() not in (o.lower() for o in ok):
                        ok.append(alt)
                        added += 1
        indent = re.search(r'\n( +)"', raw)
        text = json.dumps(data, ensure_ascii=False, indent=len(indent[1]) if indent else None,
                          separators=None if indent else (",", ":"))
        open(path, "w", encoding="utf-8", newline="\n").write(text + "\n")
        print(name, added, "Bedeutungen ergaenzt")


if __name__ == "__main__":
    main()
