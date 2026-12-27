"""Writes the Spirit World's places (run from anywhere): for each of the seven regions a village, a ruin, an element trial
and a floating isle (worldgen/structure/spirit_*.json, see SpiritPlaceStructure.java) and the structure sets that place
them. The shapes are the same for every element, its blocks its own. Letters: S a merchant, s a lesser elemental, C a
chest, X the trial's stone, A air; a space leaves the world as it is. With --preview DIR each is also drawn.
"""
import importlib.util
import json
import math
import pathlib
import random
import sys

REPO = pathlib.Path(__file__).resolve().parent.parent.parent
ROOT = REPO / "src/main/resources/data/tensura_anotherworld"
MC, OURS = "minecraft:", "tensura_anotherworld:"

# floor, wall, pillar, roof, glow, trim, the region's own ground
ELEMENTS = {
    "flame": ("polished_blackstone_bricks", "nether_bricks", "polished_basalt", "red_nether_bricks", "shroomlight", "gilded_blackstone", "netherrack"),
    "water": ("prismarine_bricks", "dark_prismarine", "prismarine", "warped_planks", "sea_lantern", "waxed_oxidized_copper", "prismarine"),
    "wind": ("smooth_quartz", "white_concrete", "quartz_pillar", "light_blue_terracotta", "pearlescent_froglight", "light_gray_wool", "grass_block"),
    "earth": ("mossy_stone_bricks", "mud_bricks", "packed_mud", "moss_block", "ochre_froglight", "waxed_cut_copper", "moss_block"),
    "space": ("end_stone_bricks", "purpur_block", "purpur_pillar", "obsidian", "pearlescent_froglight", "amethyst_block", "end_stone"),
    "light": ("smooth_quartz", "quartz_bricks", "quartz_pillar", "smooth_sandstone", "glowstone", "honeycomb_block", "calcite"),
    "darkness": ("polished_deepslate", "deepslate_bricks", "polished_blackstone", "deepslate_tiles", "crying_obsidian", "sculk", "deepslate"),
}


def key(element):
    names = dict(zip("PWLRGTU", (MC + b for b in ELEMENTS[element])))
    return {**names, "A": MC + "air", "Q": OURS + "spirit_rock", "O": OURS + "spirit_stone_ore", "D": OURS + "dryas_log", "E": OURS + "dryas_leaves[persistent=true]",
            "C": MC + "chest[facing=south]", "X": f"{OURS}element_trial[element={element}]"}


class Drawing:
    """A box of characters, x east, y up, z south."""

    def __init__(self, w, h, d):
        self.w, self.h, self.d, self.c = w, h, d, {}

    def put(self, x, y, z, c):
        if 0 <= x < self.w and 0 <= y < self.h and 0 <= z < self.d:
            self.c[x, y, z] = c

    def disc(self, y, r, c, r0=-1.0):
        """Filled from r0 (beyond) to r about the middle."""
        for x in range(self.w):
            for z in range(self.d):
                if r0 < math.hypot(x - (self.w - 1) / 2, z - (self.d - 1) / 2) <= r:
                    self.put(x, y, z, c)

    def ball(self, cx, cy, cz, rx, ry, c, keep=False):
        for x in range(self.w):
            for y in range(self.h):
                for z in range(self.d):
                    if ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 + ((z - cz) / rx) ** 2 <= 1 and not (keep and (x, y, z) in self.c):
                        self.c[x, y, z] = c

    def layers(self):
        return [["".join(self.c.get((x, y, z), " ") for x in range(self.w)) for z in range(self.d)] for y in range(self.h)]


def square():
    """A village's middle: a paved round with a crystal hanging over a plinth, four lights, a merchant."""
    g = Drawing(11, 9, 11)
    g.disc(0, 5.3, "P")
    g.disc(0, 5.3, "T", 4.4)
    for y in range(1, 4):
        g.disc(y, 5.3, "A")
    g.disc(1, 1.5, "W")
    g.put(5, 2, 5, "L")
    for y, r in ((4, 0), (5, 1), (6, 1), (7, 0)):
        for dx in range(-1, 2):
            for dz in range(-1, 2):
                if abs(dx) + abs(dz) <= r:
                    g.put(5 + dx, y, 5 + dz, "G")
    for x, z in ((2, 2), (8, 2), (2, 8), (8, 8)):
        g.put(x, 1, z, "L")
        g.put(x, 2, z, "L")
        g.put(x, 3, z, "G")
    g.put(5, 1, 8, "S")
    g.put(2, 1, 5, "s")
    return g.layers()


def dome():
    """A round house under a stepped dome, open to the south; a merchant lives in it."""
    g = Drawing(9, 8, 9)
    g.disc(0, 4.3, "P")
    for y in (1, 2, 3):
        g.disc(y, 4.3, "A")
        g.disc(y, 4.3, "W", 3.3)
    for x, z in ((1, 1), (7, 1), (1, 7), (7, 7)):
        for y in (1, 2, 3):
            g.put(x, y, z, "L")
    for y in (1, 2):
        g.put(4, y, 8, "A")
    for z in (0,):
        g.put(4, 2, z, "G")
    g.put(0, 2, 4, "G")
    g.put(8, 2, 4, "G")
    g.disc(4, 4.3, "R", 2.9)
    g.disc(4, 2.9, "A")
    g.disc(5, 3.2, "R", 1.6)
    g.disc(5, 1.6, "A")
    g.disc(6, 1.8, "R")
    g.put(4, 7, 4, "G")
    g.put(4, 1, 4, "S")
    g.put(2, 1, 4, "T")
    return g.layers()


def pavilion():
    """Four pillars and a pointed roof, two spirits under it."""
    g = Drawing(7, 9, 7)
    for x in range(7):
        for z in range(7):
            g.put(x, 0, z, "P")
            for y in (1, 2, 3):
                g.put(x, y, z, "A")
    for x, z in ((0, 0), (6, 0), (0, 6), (6, 6)):
        for y in (1, 2, 3):
            g.put(x, y, z, "L")
    for step in range(4):
        for x in range(step, 7 - step):
            for z in range(step, 7 - step):
                edge = x in (step, 6 - step) or z in (step, 6 - step)
                if edge or step == 3:
                    g.put(x, 4 + step, z, "R")
    g.put(3, 8, 3, "G")
    g.put(3, 1, 3, "T")
    g.put(2, 1, 4, "s")
    g.put(4, 1, 2, "s")
    return g.layers()


def ruin(seed):
    """What is left of a hall: broken walls and pillars, fallen stones, a chest."""
    r = random.Random(seed)
    w, d = (15, 11) if seed % 2 else (13, 13)
    g = Drawing(w, 7, d)
    for x in range(w):
        for z in range(d):
            if r.random() < 0.85:
                g.put(x, 0, z, "P" if r.random() < 0.8 else "Q")
    for x in range(w):
        for z in range(d):
            if x in (0, w - 1) or z in (0, d - 1):
                t = 2.2 + 2.2 * math.sin(x * 0.55 + z * 0.8 + seed) + r.random() * 1.2
                for y in range(1, 1 + int(max(0, min(5, t)))):
                    g.put(x, y, z, "W")
    for x in (3, w - 4):
        for z in range(3, d - 2, 3):
            tall = r.choice((1, 2, 4, 6))
            for y in range(1, tall + 1):
                g.put(x, y, z, "L")
            if tall == 6:
                g.put(x, 6, z, "G")
    for _ in range(9):
        x, z = r.randrange(1, w - 1), r.randrange(1, d - 1)
        if (x, 1, z) not in g.c:
            g.put(x, 1, z, r.choice("WLT"))
    x, z = w // 2, 2
    g.put(x, 0, z, "P")
    g.put(x, 1, z, "C")
    g.put(x, 2, z, "A")
    g.put(x, 1, z + 1, "A")
    return g.layers()


def trial():
    """A ring of eight pillars about a raised stone."""
    g = Drawing(17, 8, 17)
    g.disc(0, 8.4, "P")
    g.disc(0, 8.4, "T", 7.4)
    g.disc(0, 4.6, "T", 3.7)
    for y in range(1, 7):
        g.disc(y, 8.4, "A")
    for i in range(8):
        a = i * math.pi / 4 + math.pi / 8
        x, z = round(8 + math.cos(a) * 7), round(8 + math.sin(a) * 7)
        for y in range(1, 6 if i % 2 else 5):
            g.put(x, y, z, "L")
        g.put(x, 6 if i % 2 else 5, z, "G")
    g.disc(1, 1.5, "W")
    g.put(8, 2, 8, "X")
    return g.layers()


def isle(sight, seed):
    """An isle hanging in the air: the region's ground on spirit rock that narrows to a point, and a sight on it."""
    r = random.Random(seed)
    g = Drawing(21, 30, 21)
    top = 10
    for y in range(top + 1):
        rad = 9.6 * ((y + 1) / (top + 1)) ** 0.6
        for x in range(21):
            for z in range(21):
                a = math.atan2(z - 10, x - 10)
                edge = rad + math.sin(a * 3 + seed) * 0.9 + math.sin(a * 5 + y) * 0.5
                if math.hypot(x - 10, z - 10) <= edge:
                    g.put(x, y, z, "U" if y == top else "O" if r.random() < 0.025 else "Q")
    if sight == "tree":                                       # a giant tree asleep: its crown leans down on one side
        for k in range(26):
            t = k / 25
            cx, cy = 7 + 6.5 * t ** 2.2, top + 1 + 13 * math.sin(t * 2.1)
            g.ball(cx, cy, 10, 1.9 - 0.8 * t, 1.6, "D")
        for cx, cy, cz, rad in ((10, 24, 10, 5.5), (14, 22, 7, 4.5), (15, 20, 13, 4.5), (17, 16, 10, 3.6), (7, 22, 12, 3.5)):
            g.ball(cx, cy, cz, rad, rad * 0.6, "E", keep=True)
        for dx, dz in ((-3, 0), (-1, 3), (-1, -3), (2, 2)):   # roots
            for k in range(3):
                g.put(round(7 + dx * (0.5 + k / 3)), top + 1, round(10 + dz * (0.5 + k / 3)), "D")
        chest = (11, 14)
    else:                                                     # a great gate, broken: half its ring still stands
        for k in range(120):
            a = k * math.tau / 120
            if 0.55 < a < 1.35:
                continue
            for rad in (6.5, 7.3):
                x, y = 10 + math.cos(a) * rad, top + 7 + math.sin(a) * rad
                if y > top:
                    for z in (9, 10, 11):
                        g.put(round(x), round(y), z, "L" if z != 10 else "G" if k % 15 == 0 else "W")
        for x, z, h in ((15, 15, 2), (16, 14, 1), (14, 16, 1), (5, 15, 1), (13, 5, 1)):       # what fell
            for y in range(h):
                g.put(x, top + 1 + y, z, "L")
        for x in range(8, 13):
            for z in range(8, 13):
                g.put(x, top, z, "P")
        chest = (10, 13)
    g.put(chest[0], top + 1, chest[1], "C")
    g.put(chest[0], top + 2, chest[1], "A")
    return g.layers()


def layout(element, layers):
    used = {c for layer in layers for row in layer for c in row}
    return {"key": {c: b for c, b in key(element).items() if c in used}, "layers": layers}


KINDS = {   # place -> (its drawings' maker, spacing, separation, salt)
    "village": (38, 16, 1162101), "ruin": (22, 9, 1162102), "trial": (56, 24, 1162103), "isle": (44, 18, 1162104)}


def places(element, n):
    common = {"type": OURS + "spirit_place", "biomes": f"{OURS}spirit_{element}", "step": "surface_structures", "spawn_overrides": {}, "element": element}

    def of(*drawn):
        return [layout(element, x) for x in drawn]
    return {
        "village": {**common, "terrain_adaptation": "beard_thin", "centres": of(square()), "houses": of(dome(), pavilion()),
                    "count": {"type": "minecraft:uniform", "min_inclusive": 3, "max_inclusive": 5}, "radius": 13},
        "ruin": {**common, "terrain_adaptation": "beard_thin", "centres": of(ruin(n * 2), ruin(n * 2 + 1)), "loot": OURS + "chests/spirit_ruin"},
        "trial": {**common, "terrain_adaptation": "beard_thin", "centres": of(trial())},
        "isle": {**common, "terrain_adaptation": "none", "centres": of(isle("tree", n), isle("gate", n + 7)), "loot": OURS + "chests/spirit_isle", "aloft": 26}}


def write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, separators=(",", ":")) + "\n", encoding="utf-8", newline="\n")


def main():
    out = pathlib.Path(sys.argv[2]) if len(sys.argv) > 2 and sys.argv[1] == "--preview" else None
    if out:
        spec = importlib.util.spec_from_file_location("hamlets", REPO / "scripts/people/gen-hamlets.py")
        hamlets = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(hamlets)
        hamlets.COLOURS.update(COLOURS)
    for n, element in enumerate(ELEMENTS):
        for kind, data in places(element, n).items():
            write(ROOT / f"worldgen/structure/spirit_{kind}_{element}.json", data)
            if out:
                for i, one in enumerate(data["centres"] + data.get("houses", [])):
                    hamlets.preview(one["key"], one["layers"], out / f"{kind}-{element}-{i}.png", 8)
    for kind, (spacing, separation, salt) in KINDS.items():
        write(ROOT / f"worldgen/structure_set/spirit_{kind}s.json", {
            "structures": [{"structure": f"{OURS}spirit_{kind}_{e}", "weight": 1} for e in ELEMENTS],
            "placement": {"type": "minecraft:random_spread", "spacing": spacing, "separation": separation, "salt": salt}})


COLOURS = {
    "polished_blackstone_bricks": (56, 50, 58), "nether_bricks": (68, 34, 40), "polished_basalt": (98, 98, 102), "red_nether_bricks": (110, 20, 24),
    "shroomlight": (250, 166, 80), "gilded_blackstone": (130, 96, 46), "netherrack": (112, 46, 46), "prismarine_bricks": (100, 172, 158),
    "dark_prismarine": (52, 92, 76), "prismarine": (100, 156, 150), "warped_planks": (44, 104, 100), "sea_lantern": (210, 230, 222),
    "waxed_oxidized_copper": (82, 162, 132), "smooth_quartz": (236, 230, 222), "white_concrete": (208, 214, 214), "quartz_pillar": (236, 230, 224),
    "light_blue_terracotta": (114, 110, 138), "pearlescent_froglight": (246, 226, 240), "light_gray_wool": (142, 142, 134), "grass_block": (110, 170, 80),
    "mossy_stone_bricks": (116, 122, 106), "mud_bricks": (138, 104, 80), "packed_mud": (142, 106, 80), "moss_block": (90, 110, 46), "ochre_froglight": (250, 244, 206),
    "waxed_cut_copper": (192, 108, 80), "end_stone_bricks": (218, 224, 162), "purpur_block": (170, 126, 170), "purpur_pillar": (172, 128, 172), "obsidian": (32, 24, 44),
    "amethyst_block": (134, 98, 192), "end_stone": (220, 222, 158), "quartz_bricks": (234, 228, 220), "smooth_sandstone": (216, 202, 156), "glowstone": (250, 214, 130),
    "honeycomb_block": (230, 150, 30), "calcite": (224, 226, 220), "polished_deepslate": (72, 72, 74), "deepslate_bricks": (70, 70, 72), "polished_blackstone": (54, 48, 56),
    "deepslate_tiles": (54, 54, 56), "crying_obsidian": (90, 30, 160), "sculk": (14, 50, 58), "deepslate": (80, 80, 84), "spirit_rock": (214, 216, 224),
    "spirit_stone_ore": (150, 210, 236), "dryas_log": (150, 190, 150), "dryas_leaves": (150, 220, 170), "chest": (164, 110, 40), "element_trial": (255, 250, 200)}

if __name__ == "__main__":
    main()
