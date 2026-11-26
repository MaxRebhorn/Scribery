#!/usr/bin/env python3
"""Hausvorlagen aus der Testwelt holen und fuer andere Biome umbauen.

  python tools/house_tool.py extract   -> liest das erste Haus (plains) aus run/saves/Scribery Village Houses
                                          und schreibt es als Vorlage village_scribe_house_plains.nbt
  Dann werden Taiga/Savanne/Schnee durch Blockaustausch daraus abgeleitet (siehe VARIANTS).

Maske: Vorlage-Zellen, die in der alten Vorlage vorkamen, plus alles, was in der Welt nicht Luft ist.
Alles andere bleibt "leer" (wird beim Platzieren nicht ueberschrieben, wie structure_void).
Jigsaws und Blockentities, die in der Welt fehlen, werden aus der alten Vorlage uebernommen.
"""
import gzip, io, struct, sys, zlib, os, math, copy

# ---------- minimal NBT ----------
class Rd:
    def __init__(s, b): s.b, s.p = b, 0
    def u(s, f, n):
        v = struct.unpack_from(">" + f, s.b, s.p)[0]; s.p += n; return v
    def str(s):
        n = s.u("H", 2); v = s.b[s.p:s.p + n].decode("utf-8", "replace"); s.p += n; return v
    def payload(s, t):
        if t == 1: return ("b", s.u("b", 1))
        if t == 2: return ("s", s.u("h", 2))
        if t == 3: return ("i", s.u("i", 4))
        if t == 4: return ("l", s.u("q", 8))
        if t == 5: return ("f", s.u("f", 4))
        if t == 6: return ("d", s.u("d", 8))
        if t == 7:
            n = s.u("i", 4); v = s.b[s.p:s.p + n]; s.p += n; return ("ba", bytes(v))
        if t == 8: return ("str", s.str())
        if t == 9:
            et = s.u("B", 1); n = s.u("i", 4)
            return ("list", (et, [s.payload(et) for _ in range(n)]))
        if t == 10:
            d = {}
            while True:
                tt = s.u("B", 1)
                if tt == 0: break
                k = s.str(); d[k] = (tt, s.payload(tt))
            return ("comp", d)
        if t == 11:
            n = s.u("i", 4); v = list(struct.unpack_from(">%di" % n, s.b, s.p)); s.p += 4 * n; return ("ia", v)
        if t == 12:
            n = s.u("i", 4); v = list(struct.unpack_from(">%dq" % n, s.b, s.p)); s.p += 8 * n; return ("la", v)
        raise ValueError(t)

TID = {"b": 1, "s": 2, "i": 3, "l": 4, "f": 5, "d": 6, "ba": 7, "str": 8, "list": 9, "comp": 10, "ia": 11, "la": 12}

def parse(b):
    r = Rd(b); t = r.u("B", 1); r.str(); return r.payload(t)

def wstr(o, s):
    e = s.encode("utf-8"); o.write(struct.pack(">H", len(e))); o.write(e)

def wpay(o, v):
    k, x = v
    if k == "b": o.write(struct.pack(">b", x))
    elif k == "s": o.write(struct.pack(">h", x))
    elif k == "i": o.write(struct.pack(">i", x))
    elif k == "l": o.write(struct.pack(">q", x))
    elif k == "f": o.write(struct.pack(">f", x))
    elif k == "d": o.write(struct.pack(">d", x))
    elif k == "ba": o.write(struct.pack(">i", len(x))); o.write(x)
    elif k == "str": wstr(o, x)
    elif k == "list":
        et, items = x; o.write(struct.pack(">Bi", et, len(items)))
        for i in items: wpay(o, i)
    elif k == "comp":
        for name, (t, p) in x.items():
            o.write(struct.pack(">B", t)); wstr(o, name); wpay(o, p)
        o.write(b"\0")
    elif k == "ia": o.write(struct.pack(">i", len(x))); o.write(struct.pack(">%di" % len(x), *x))
    elif k == "la": o.write(struct.pack(">i", len(x))); o.write(struct.pack(">%dq" % len(x), *x))

def dump(root):
    o = io.BytesIO(); o.write(b"\x0a"); wstr(o, ""); wpay(o, root); return o.getvalue()

def C(d):  # compound payload from dict of (type, payload)
    return ("comp", d)

def get(c, k):
    if k not in c[1]: return None
    p = c[1][k][1]; kind, x = p
    if kind == "list": return x[1]
    if kind == "comp": return p
    return x

# ---------- Anvil ----------
def read_chunk(region, cx, cz):
    with open(region, "rb") as f: data = f.read()
    i = (cx & 31) + (cz & 31) * 32
    off = struct.unpack_from(">I", data, i * 4)[0]
    if off == 0: return None
    sec = off >> 8
    ln = struct.unpack_from(">I", data, sec * 4096)[0]
    comp = data[sec * 4096 + 4]
    raw = data[sec * 4096 + 5: sec * 4096 + 4 + ln]
    return parse(zlib.decompress(raw) if comp == 2 else gzip.decompress(raw))

class World:
    def __init__(self, folder):
        self.folder, self.cache = folder, {}
    def chunk(self, cx, cz):
        k = (cx, cz)
        if k not in self.cache:
            rx, rz = cx >> 5, cz >> 5
            self.cache[k] = read_chunk(os.path.join(self.folder, "region", "r.%d.%d.mca" % (rx, rz)), cx, cz)
        return self.cache[k]
    def block(self, x, y, z):
        ch = self.chunk(x >> 4, z >> 4)
        secs = get(ch, "sections")
        sy = y >> 4
        for s in secs:
            if get(s, "Y") == sy:
                bs = get(s, "block_states")
                pal = get(bs, "palette")
                def st(p):
                    name = get(p, "Name"); props = get(p, "Properties")
                    return (name, {k: v[1][1] for k, v in props[1].items()} if props else {})
                if len(pal) == 1: return st(pal[0])
                data = get(bs, "data")
                bits = max(4, math.ceil(math.log2(len(pal))))
                per = 64 // bits
                idx = ((y & 15) * 16 + (z & 15)) * 16 + (x & 15)
                v = data[idx // per] & 0xFFFFFFFFFFFFFFFF
                return st(pal[(v >> ((idx % per) * bits)) & ((1 << bits) - 1)])
        return ("minecraft:air", {})
    def block_entity(self, x, y, z):
        ch = self.chunk(x >> 4, z >> 4)
        bes = get(ch, "block_entities")
        if not bes: return None
        for be in bes:
            if get(be, "x") == x and get(be, "y") == y and get(be, "z") == z: return be
        return None

# ---------- Vorlagen ----------
def load_template(path):
    t = parse(open(path, "rb").read() if not open(path, "rb").read(2) == b"\x1f\x8b" else gzip.open(path).read())
    size = [v[1] for v in get(t, "size")]
    pal = []
    for p in get(t, "palette"):
        name = get(p, "Name"); props = get(p, "Properties")
        pal.append((name, {k: v[1][1] for k, v in props[1].items()} if props else {}))
    blocks = {}
    for b in get(t, "blocks"):
        pos = tuple(v[1] for v in get(b, "pos"))
        blocks[pos] = (pal[get(b, "state")], b[1].get("nbt"))
    return t, size, blocks

def save_template(path, root_src, size, blocks):
    pal, palidx, out = [], {}, []
    for pos in sorted(blocks, key=lambda p: (p[1], p[2], p[0])):
        st, nbt = blocks[pos]
        key = (st[0], tuple(sorted(st[1].items())))
        if key not in palidx:
            palidx[key] = len(pal)
            d = {"Name": (8, ("str", st[0]))}
            if st[1]: d["Properties"] = (10, ("comp", {k: (8, ("str", v)) for k, v in st[1].items()}))
            pal.append(("comp", d))
        d = {"state": (3, ("i", palidx[key])), "pos": (9, ("list", (3, [("i", c) for c in pos])))}
        if nbt: d["nbt"] = nbt
        out.append(("comp", d))
    root = ("comp", {
        "DataVersion": root_src[1]["DataVersion"],
        "size": (9, ("list", (3, [("i", s) for s in size]))),
        "palette": (9, ("list", (10, pal))),
        "blocks": (9, ("list", (10, out))),
        "entities": (9, ("list", (0, []))),
    })
    with gzip.open(path, "wb") as f: f.write(dump(root))

# ---------- Biome-Varianten ----------
SUFFIX = ["planks", "log", "wood", "stairs", "slab", "fence", "fence_gate", "door", "trapdoor", "button",
          "pressure_plate", "sign", "wall_sign", "stripped_log", "stripped_wood"]
# Holzart je Stil: oak -> X; Akzent spruce -> Y (damit ein Akzent nicht mit dem Hauptholz verschmilzt)
STYLES = {
    "plains": {"oak": "oak", "spruce": "spruce"},
    "taiga": {"oak": "spruce", "spruce": "dark_oak"},
    "savanna": {"oak": "acacia", "spruce": "dark_oak"},
}
VILLAGERS = {"plains": "minecraft:village/plains/villagers", "taiga": "minecraft:village/taiga/villagers",
             "savanna": "minecraft:village/savanna/villagers", "desert": "minecraft:village/desert/villagers"}

def convert(name, mapping):
    for w, to in mapping.items():
        for s in SUFFIX:
            if name == "minecraft:%s_%s" % (w, s): return "minecraft:%s_%s" % (to, s)
    return name

GROUND = {"minecraft:grass_block", "minecraft:dirt", "minecraft:dirt_path", "minecraft:coarse_dirt"}
AIR = ("minecraft:air", "minecraft:structure_void", "minecraft:cave_air")

def extract_house(world, x0, x1, z0, z1, y0=-61, ytop=-40):
    """Haus aus der Welt holen. Im Haus-Kasten x0..x1, z0..z1 (Schild vorm Haus liegt ausserhalb)."""
    solid = {}
    for x in range(x0, x1 + 1):
        for z in range(z0, z1 + 1):
            for y in range(y0, ytop):
                st = world.block(x, y, z)
                if st[0] in AIR: continue
                if y == y0 and st[0] in GROUND: continue
                solid[(x, y, z)] = st
    mn = [min(p[i] for p in solid) for i in range(3)]; mx = [max(p[i] for p in solid) for i in range(3)]
    mn[1] = y0
    size = [mx[i] - mn[i] + 1 for i in range(3)]
    # Aussenluft: Flutfuellung durch Luft/Void vom erweiterten Rand aus; was nicht erreicht wird, ist Innenraum
    ext = set(); stack = []
    lo = [mn[i] - 1 for i in range(3)]; hi = [mx[i] + 1 for i in range(3)]
    for x in range(lo[0], hi[0] + 1):
        for y in range(lo[1], hi[1] + 1):
            for z in range(lo[2], hi[2] + 1):
                if x in (lo[0], hi[0]) or y in (lo[1], hi[1]) or z in (lo[2], hi[2]): stack.append((x, y, z))
    while stack:
        c = stack.pop()
        if c in ext or c in solid: continue
        if not all(lo[i] <= c[i] <= hi[i] for i in range(3)): continue
        ext.add(c)
        for d in ((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)):
            stack.append((c[0]+d[0], c[1]+d[1], c[2]+d[2]))
    blocks = {}
    interior = 0
    for x in range(mn[0], mx[0] + 1):
        for y in range(mn[1], mx[1] + 1):
            for z in range(mn[2], mx[2] + 1):
                c = (x, y, z); rel = (x - mn[0], y - mn[1], z - mn[2])
                if c in solid:
                    st = solid[c]
                elif c not in ext and y > mn[1]:
                    st = ("minecraft:air", {}); interior += 1
                else: continue
                be = world.block_entity(x, y, z); nbt = None
                if be: nbt = (10, ("comp", {k: v for k, v in be[1].items() if k not in ("x", "y", "z")}))
                blocks[rel] = (st, nbt)
    # Boden der Grundflaeche: Gras wird zu Erde, wo darueber Haus steht (sonst Loecher unter dem Boden)
    for (x, y, z) in list(solid):
        pass
    for x in range(mn[0], mx[0] + 1):
        for z in range(mn[2], mx[2] + 1):
            rel = (x - mn[0], 0, z - mn[2])
            if rel not in blocks and (x - mn[0], 1, z - mn[2]) in blocks:
                blocks[rel] = (("minecraft:dirt", {}), None)
    print("  Ursprung", mn, "Groesse", size, len(blocks), "Bloecke,", interior, "Innenluft")
    return size, blocks

PANE = lambda n: n.endswith("glass_pane") or n == "minecraft:iron_bars"
FENCE = lambda n: n.endswith("_fence") and "nether_brick" not in n
SKIP = ("stairs", "slab", "wall", "fence", "pane", "door", "trapdoor", "carpet", "lantern", "sign", "bed", "button", "torch",
        "ladder", "air", "flower_pot", "candle", "bars")
FULL = ("planks", "log", "wood", "sandstone", "terracotta", "stone", "bricks", "cobblestone", "dirt", "wool", "concrete",
        "bookshelf", "_block", "barrel", "mud")

def full_cube(n):
    return not any(k in n for k in SKIP) and n.endswith(FULL)

def fix_connections(blocks):
    """Scheiben und Zaeune verbinden sich mit Nachbarn. Beim Setzen aus dem Code (ohne Block-Updates) blieben sie einzeln stehen."""
    dirs = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0)}
    out = {}
    changed = 0
    for p, (st, nbt) in blocks.items():
        n = st[0]
        if PANE(n) or FENCE(n):
            props = dict(st[1])
            for d, (dx, dy, dz) in dirs.items():
                q = (p[0] + dx, p[1] + dy, p[2] + dz)
                nb = blocks.get(q)
                nn = nb[0][0] if nb else "minecraft:air"
                if PANE(n): ok = PANE(nn) or full_cube(nn)
                else: ok = FENCE(nn) or "fence_gate" in nn or full_cube(nn)
                props[d] = "true" if ok else "false"
            if props != st[1]: changed += 1
            st = (n, props)
        out[p] = (st, nbt)
    print("  Verbindungen angepasst:", changed)
    return out

def variant(blocks, style, villagers):
    mapping = STYLES.get(style)
    out = {}
    for p, (st, nbt) in blocks.items():
        name = convert(st[0], mapping) if mapping else st[0]
        if st[0] == "minecraft:jigsaw" and nbt:
            d = dict(nbt[1][1])
            if "pool" in d and d["pool"][1][1] != "minecraft:empty": d["pool"] = (8, ("str", villagers))
            if "final_state" in d and mapping: d["final_state"] = (8, ("str", convert(d["final_state"][1][1], mapping)))
            nbt = (10, ("comp", d))
        out[p] = ((name, st[1]), nbt)
    return out

def main():
    root = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    tdir = os.path.join(root, "mod", "src", "main", "resources", "data", "scribery", "structure")
    world = World(os.path.join(root, "run", "saves", "Scribery Village Houses"))
    src, _, _ = load_template(os.path.join(tdir, "village_scribe_house_plains.nbt"))
    write = "--write" in sys.argv
    jobs = [("scriptorium", 108, 118, 0, 14, ["plains", "taiga", "savanna"]),
            ("desert", 54, 62, 0, 12, ["desert"])]
    for name, x0, x1, z0, z1, styles in jobs:
        print(name)
        size, blocks = extract_house(world, x0, x1, z0, z1)
        blocks = fix_connections(blocks)
        for st in styles:
            out = variant(blocks, st, VILLAGERS[st])
            if write:
                save_template(os.path.join(tdir, "village_scribe_house_%s.nbt" % st), src, size, out)
                print("  geschrieben:", st)

if __name__ == "__main__":
    if len(sys.argv) > 1 and sys.argv[1] == "extract": main()
