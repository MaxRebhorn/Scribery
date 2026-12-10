"""Gleicht das Complete Greek Lexicon mit jedem Wort des Johannesevangeliums (Manuskript-Daten) ab.

Aufruf: python tools/check_lexicon.py [bericht.txt]
Prueft: sind alle Verse da, hat jedes Wort einen Eintrag, und passen Grundform und Wortart zur Wortanalyse des Wortes.
"""
import collections
import json
import os
import re
import sys
import unicodedata

import gen_lexicon as GL

VERSES = [51, 25, 36, 54, 47, 71, 53, 59, 41, 42, 57, 50, 38, 31, 27, 33, 26, 40, 42, 31, 25]


def bare(s):
    s = unicodedata.normalize("NFD", s).lower().replace("ς", "σ")
    return "".join(c for c in s if c.isalpha())


def main():
    out = open(sys.argv[1] if len(sys.argv) > 1 else "lexicon-check.txt", "w", encoding="utf-8")

    def say(t=""):
        out.write(t + "\n")

    words, verses = [], collections.defaultdict(set)
    for f in ("manuscripts.john1.json", "manuscripts.john-rest.json"):
        for p in json.load(open(os.path.join(GL.DATA, f), encoding="utf-8"))["fragments"]:
            m = re.fullmatch(r"John (\d+):(\d+)[a-z]*(?:[-–](?:(\d+):)?(\d+)[a-z]*)?", p["ref"])
            assert m, p["ref"]
            ch, v = int(m[1]), int(m[2])
            verses[ch].update(range(v, int(m[4] or v) + 1))
            words += [(p["ref"], w) for w in p["words"]]

    missing_verses = [f"{c}:{v}" for c in range(1, 22) for v in range(1, VERSES[c - 1] + 1) if v not in verses[c]]
    say(f"Woerter: {len(words)}")
    say(f"Verse abgedeckt: {sum(len(s) for s in verses.values())} von {sum(VERSES)}; es fehlen: {', '.join(missing_verses) or 'keine'}")

    heads = {}
    for line in open(os.path.join(GL.BOOKS, "complete_greek_lexicon.md"), encoding="utf-8"):
        m = re.match(r"^(\S[^*]*?) \*\*([^*]+)\*\*(?: \*([^*]*)\*)? — (.*)$", line.rstrip())
        if m:
            heads[unicodedata.normalize("NFC", m[1])] = (m[3] or "", m[4])
    by_key = {e[6]: e for es in GL.load_entries(with_key=True).values() for e in es}

    no_entry, forms = collections.Counter(), collections.defaultdict(collections.Counter)
    for _ref, w in words:
        key = "G" + re.fullmatch(r"GG(\d{4})\w?", w["lemma"])[1]
        e = by_key.get(key)
        head = unicodedata.normalize("NFC", e[1]) if e else None
        if head not in heads:
            no_entry[(w["greek"], w["lemma"])] += 1
        else:
            forms[head][(bare(w["greek"]), w["morph"])] += 1
    say(f"Woerter ohne Eintrag im Complete Lexicon: {sum(no_entry.values())}")
    for (g, l), n in no_entry.most_common():
        say(f"  {g} {l} x{n}")
    unused = sorted(set(heads) - set(forms))
    say(f"Eintraege: {len(heads)}, davon ohne Wort bei Johannes: {len(unused)} {' '.join(unused)}")

    # Wortart des Eintrags gegen die Wortanalyse (Robinson-Code) der Woerter
    kind = {"V": {"v."}, "N": {"m.", "f.", "n.", "noun", "name"}, "A": {"adj.", "pron.", "adv."}, "T": {"art."},
            "P": {"pron."}, "R": {"pron."}, "C": {"pron."}, "D": {"pron."}, "K": {"pron."}, "I": {"pron."},
            "X": {"pron."}, "Q": {"pron."}, "F": {"pron."}, "S": {"pron."}}
    wrong_pos = []
    for head, fm in forms.items():
        main_code = collections.Counter()
        for (_g, m), n in fm.items():
            main_code[m.split("-")[0]] += n
        code = main_code.most_common(1)[0][0]
        if code in kind and "-" in next(iter(fm))[1] and heads[head][0] not in kind[code]:
            wrong_pos.append((head, heads[head][0], code, heads[head][1]))
    say(f"\nWortart passt nicht: {len(wrong_pos)}")
    for h, p, c, g in sorted(wrong_pos):
        say(f"  {h}: im Lexikon '{p}', Analyse '{c}-' ({g})")

    # Formen, die mit ihrer Grundform nicht einmal den ersten Laut teilen: unregelmaessig oder falsch einsortiert
    odd = []
    for head, fm in forms.items():
        h = bare(head)
        strange = sorted({g for (g, m) in fm if g[:1] != h[:1] and not m.startswith("V") and not m.startswith("T")})
        if strange:
            odd.append((head, heads[head][1], strange))
    say(f"\nNicht-Verben, deren Formen anders anfangen als die Grundform: {len(odd)}")
    for h, g, s in sorted(odd):
        say(f"  {h} ({g}): {' '.join(s)}")


if __name__ == "__main__":
    main()
