"""The looks of the races that are like a plain player otherwise: sculpted parts worn over the player's own skin and
armour (forms/client/FormLookLayer), as the awakened forms' are (looks.py, whose export and previews these use). Later stages
of a race wear larger horns and wings, the last ones with a glow.

  python -P scripts/forms/race_looks.py [look ...]   -> as looks.py: geometry/look, textures/entity/look, <PREVIEWS>/<look>.png

Root bones are named for the player's parts; tail, wing_right (+ _tip, from the wrist out) hang from the body.
"""
import math
import pathlib
import sys

sys.dont_write_bytecode = True
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import looks                                                                    # noqa: E402  (puts the race kit on the path)

looks.W, looks.L, looks.H = 128, 88, 112
looks.CX, looks.CY = 64, 44
from sculpt import noise                                                        # noqa: E402

V, at = looks.V, looks.g_at
JOINTS = {"head": (0, 0, 0), "body": (0, 0, 0), "right_arm": (-5, 2, 0), "right_leg": (-1.9, 12, 0), "tail": (0, 11, 2)}


def in_poly(poly, a, b):
    hit = False
    for i in range(len(poly)):
        (a0, b0), (a1, b1) = poly[i], poly[i - 1]
        if (b0 > b) != (b1 > b) and a < a0 + (b - b0) * (a1 - a0) / (b1 - b0):
            hit = not hit
    return hit


class Look(looks.LookGrid):
    """A look, sculpted in model pixels (x the creature's left, y down from the neck, z backward); the right side
    (x < 0) is mirrored. size: how much larger than the first stage's its horns, wings and tail are."""

    def __init__(self, size=1.0):
        super().__init__()
        self.size = size

    def grown(self, pts):
        """Points moved away from the first by the look's size."""
        return [tuple(a + (v - a) * self.size for a, v in zip(pts[0], p)) for p in pts]

    def horn(self, bone, pts, radii, mat):
        """A pipe that grows with the stage."""
        return self.pipe(bone, self.grown(pts), [r * self.size ** .6 for r in radii], mat)

    def wing(self, root, wrist, z=3.2):
        """What was sculpted as wing_right, cut at the wrist so that it folds there."""
        root, wrist = self.grown([root, wrist])
        cut = at(wrist[0], 0, 0)[0]
        self.rebone(lambda x, y, z, b: "wing_right_tip" if b == "wing_right" and x < cut else b)
        self.pivot("wing_right", at(*root, z)).pivot("wing_right_tip", at(*wrist, z))
        return self

    def ball(self, bone, c, r, mat, over=True):
        self.on(bone).ellipsoid(at(*c), (r[0] / V, r[2] / V, r[1] / V), mat, over)       # r as x, y, z of the model
        return self

    def pipe(self, bone, pts, radii, mat, over=True):
        self.on(bone).tube([at(*p) for p in pts], [r / V for r in radii], mat, over)
        return self

    def flat(self, bone, pts, z, mat, thick=1):
        """A flat shape facing back, pts (x, y) in model pixels."""
        self.on(bone).sheet([(at(x, y, 0)[0], at(x, y, 0)[2]) for x, y in pts], int(at(0, 0, z)[1]), mat, thick)
        return self

    def fin(self, bone, pts, x, mat, thick=1, grow=False):
        """A flat shape facing sideways, pts (z, y) in model pixels, at x."""
        pts = self.grown(pts) if grow else pts
        poly = [(at(0, 0, z)[1], at(0, y, 0)[2]) for z, y in pts]
        x0 = int(at(x, 0, 0)[0])
        self.on(bone).fill(lambda gx, gy, gz: x0 <= gx < x0 + thick and in_poly(poly, gy, gz), mat,
                           ((x0, min(p[0] for p in poly), min(p[1] for p in poly)),
                            (x0 + thick, max(p[0] for p in poly), max(p[1] for p in poly))))
        return self

    def tip(self, bone, mat, test):
        """Recolours a bone's voxels where test(x, y, z) in model pixels holds."""
        self.paint(lambda gx, gy, gz: test((gx - looks.CX) * V, 24 - gz * V, (looks.CY - gy) * V), mat, {bone})
        return self


def finish(g, pal, glow=None):
    """Mirrored, joints set; glow = {material: colour} lights those up."""
    for m, c in (glow or {}).items():
        for p in [p for p, x in g.mat.items() if x.partition("#")[0] == m]:
            g.mat[p] = m + "_glow"
        pal = {**pal, m + "_glow": [c]}
    used = set(g.bone.values())
    for b, p in JOINTS.items():
        if b in used or b in ("head", "body"):
            g.pivot(b, at(*p))
    g.mirror_x()
    if any(b.startswith(("wing", "tail")) for b in used) and "body" not in used:
        g.on("body").put(tuple(int(v) for v in at(-.2, 6, .4)), next(iter(g.mat.values())))        # a joint inside the chest
    parents = {b: "body" for b in ("tail", "wing_right", "wing_left") if b in g.bone.values()}
    parents.update({f"wing_{s}_tip": f"wing_{s}" for s in ("right", "left") if f"wing_{s}_tip" in g.bone.values()})
    return dict(grid=g, vpb=looks.VPB, hitbox=(0.6, 1.8), palettes=pal, parents=parents)


HORN = {"horn": [(70, 56, 44), (98, 80, 60), (130, 108, 82), (164, 140, 108)], "horn_tip": [(196, 178, 146), (224, 208, 178), (242, 230, 204)],
        "dark": [(26, 20, 26), (40, 32, 40), (58, 48, 58), (78, 66, 78)], "gold": [(150, 104, 26), (196, 144, 44), (236, 190, 76), (255, 226, 130)],
        "ember_glow": [(255, 120, 40), (255, 168, 72)], "bone": [(168, 156, 132), (196, 186, 160), (218, 210, 188), (236, 230, 212)]}


# ---- ogres ---------------------------------------------------------------------------------------------------------

def ogre():
    g = Look()
    g.horn("head", [(-2.4, -7.6, -3.6), (-2.9, -9.2, -4.4), (-3.1, -10.6, -4.2)], [1.25, .95, .35], "horn")
    g.tip("head", "horn_tip", lambda x, y, z: y < -9.7)
    g.pipe("head", [(-1.6, -1.2, -4.3), (-1.8, -2.4, -4.9)], [.55, .3], "bone")
    return finish(g, HORN)


def kijin():
    g = Look()
    g.horn("head", [(-1.9, -7.4, -3.8), (-2.3, -9.4, -4.8), (-2.5, -11.4, -4.9), (-2.3, -13, -4.3)], [.8, .68, .5, .22], "bone")
    g.tip("head", "dark", lambda x, y, z: y < -11)
    g.tip("head", "gold", lambda x, y, z: -8.9 < y < -8.2)
    return finish(g, HORN)


def oni(size=1.0, glow=None):
    g = Look(size)
    g.horn("head", [(-2.6, -7.3, -3.4), (-4.2, -9.0, -4.6), (-5.2, -11.6, -4.6), (-4.6, -14.4, -3.4), (-3.7, -16.2, -2.2)], [1.2, 1.1, .85, .55, .2], "dark")
    g.tip("head", "ember_glow", lambda x, y, z: y < -7.3 - 6.9 * size or (noise(int(x * 2), int(y * 2)) < .12 and y < -8.4))
    g.tip("head", "gold", lambda x, y, z: -10.2 < y < -9.2)
    g.pipe("head", [(-1.7, -1.2, -4.3), (-1.9, -2.6, -4.9)], [.5, .25], "bone")
    ring = [(-math.sin(math.radians(a)) * 6.4, 2 - math.cos(math.radians(a)) * 6.4, 5) for a in range(0, 181, 12)]
    g.pipe("body", ring, [.4] * len(ring), "dark", over=False)
    for i in range(5):                                                           # a ring of small drums behind the back
        a = math.radians(18 + i * 36)
        g.ball("body", (-math.sin(a) * 6.4, 2 - math.cos(a) * 6.4, 5), (1.15, 1.15, .8), "gold")
        g.ball("body", (-math.sin(a) * 6.4, 2 - math.cos(a) * 6.4, 5.7), (.6, .6, .45), "ember_glow")
    return finish(g, HORN, glow)


# ---- harpy, merfolk, giant, vampire, wight, daemon --------------------------------------------------------------------

FEATHER = {"f1": [(92, 54, 30), (120, 74, 42), (146, 94, 54)], "f2": [(150, 104, 62), (178, 130, 82), (202, 156, 104)],
           "f3": [(214, 188, 146), (234, 214, 178), (248, 236, 210)], "claw": [(50, 42, 40), (74, 62, 56)]}


def feathers(g, bone, root, end, n, length, z, spread=(0, 30)):
    """A row of feathers hanging from the line root..end (x, y), longer to the end, three tones deep."""
    (root, end), length, n = g.grown([root, end]), length * g.size, int(n * g.size)
    for i in range(n):
        t = i / (n - 1)
        x, y = root[0] + (end[0] - root[0]) * t, root[1] + (end[1] - root[1]) * t
        a = math.radians(spread[0] + (spread[1] - spread[0]) * t)
        for ln, mat, dz in ((1, "f1", 0), (.68, "f2", -.5), (.38, "f3", -1)):
            n_len = length * (.6 + .4 * t) * ln
            dx, dy, w = -math.sin(a), math.cos(a), .95
            px, py = dy * w, -dx * w
            g.flat(bone, [(x - px, y - py), (x + px, y + py), (x + dx * n_len * .8 + px * .8, y + dy * n_len * .8 + py * .8),
                          (x + dx * n_len, y + dy * n_len), (x + dx * n_len * .8 - px * .8, y + dy * n_len * .8 - py * .8)], z + dz, mat)


def harpy(size=1.0, glow=None):
    g = Look(size)
    feathers(g, "wing_right", (-1.5, 2), (-12, -2), 9, 12, 4.2, (4, 40))
    g.horn("wing_right", [(-1.5, 2.4, 3.6), (-6, .6, 3.8), (-12.2, -2.2, 3.8)], [1.1, .9, .5], "f2")
    g.wing((-1.5, 2), (-6.5, 0), 3.8)
    for i, a in enumerate((8, 24)):                                              # the tail's fan
        dx, dy = -math.sin(math.radians(a)), math.cos(math.radians(a))
        g.flat("tail", [(-.1, 10.5), (-1.4, 10.8), (-1.6 + dx * 9, 11 + dy * 9), (dx * 10, 11 + dy * 10), (dx * 9 + .9, 11 + dy * 9)], 2.6 + i * .5, "f1" if i else "f2")
    for i in range(3):                                                           # a crest swept back
        g.horn("head", [(-1.2 - i, -7.8, -1 + i), (-2 - i * 1.1, -9.6 + i * .4, 2 + i), (-2.4 - i * 1.3, -10.4 + i, 5 + i)], [.8, .7, .25], ("f3", "f2", "f1")[i])
    for toe in (-3, -1.9, -.8):
        g.pipe("right_leg", [(toe, 23.2, -2), (toe, 23.4, -3.8)], [.6, .3], "claw")
    for y in (15.5, 17):
        g.ball("right_leg", (-1.9, y, 0), (2.7, 1.1, 2.7), "f2" if y > 16 else "f1")
    if glow:                                                                     # the flight feathers' ends light up
        g.tip("wing_right_tip", "end", lambda x, y, z: y > 6 * size - abs(x + 9 * size) * .5)
        g.tip("head", "end", lambda x, y, z: z > 5)
    return finish(g, {**FEATHER, "end": FEATHER["f3"]}, glow)


FIN = {"fin": [(28, 110, 130), (40, 140, 154), (66, 172, 178), (112, 206, 202)], "ray": [(18, 72, 98), (26, 90, 116)],
       "scale": [(34, 122, 140), (52, 150, 160), (92, 188, 188)], "pearl_glow": [(206, 250, 244)]}


def merfolk(size=1.0, glow=None):
    g = Look(size)
    g.fin("head", [(-1, -5), (1.2, -8.4), (3.8, -9.6), (3.4, -6.8), (4.6, -5.2), (3.2, -3.8), (3.2, -2), (0, -2.8)], -4.9, "fin", grow=True)
    for ez, ey in ((3.8, -9.6), (4.6, -5.2), (3.2, -2)):                          # the ear fin's rays
        for i in range(32):
            t = i / 31
            q = tuple(int(v) for v in at(-4.9, -4.4 + (ey * size + 4.4) * t, -.2 + (ez * size + .2) * t))
            if q in g.mat:
                g.mat[q] = "ray"
    g.fin("right_arm", [(2, 4), (5.4, 6.4), (4.2, 8), (4.8, 10.4), (2, 11.4)], -6.2, "fin", grow=True)
    g.fin("right_leg", [(2, 15), (5, 18), (3.8, 19.4), (4.4, 21.6), (2, 22.6)], -2.2, "fin", grow=True)
    g.fin("body", [(2, 0), (4.8, 2.4), (5.6, 5.4), (4, 7), (4.4, 9.4), (2, 11)], -.4, "fin", grow=True)
    for i in range(16):
        g.ball("right_arm", (-8.05, 5 + (i % 4) * 1.6, -1.4 + (i // 4) * .95), (.3, .55, .5), "scale", False)
    g.ball("head", (0, -6.6, -4.2), (.7, .7, .5), "pearl_glow")
    return finish(g, FIN, glow)


STONE = {"stone": [(84, 82, 80), (106, 104, 100), (130, 127, 121), (154, 150, 142)], "moss": [(66, 92, 48), (84, 114, 58)], "rune_glow": [(120, 220, 255)],
         "hide": [(84, 60, 40), (108, 78, 52), (132, 98, 66)]}


def giant(size=1.0, glow=None):
    g = Look(size)
    for i, (c, r) in enumerate((((-6.6, -.2, 0), (3.2, 1.9, 3.2)), ((-7.4, 1.8, .2), (2.5, 1.7, 2.9)), ((-5, -1.6, .4), (1.6, 1.2, 1.8)))):
        g.ball("right_arm", (c[0], c[1] - 2 * (size - 1), c[2]), [v * size for v in r], f"stone#{i}", False)
    g.ball("right_arm", (-6.2, -1.8, .8), (1.6, .5, 1.4), "moss")
    for i, y in enumerate((8, 9.4, 10.8)):
        g.ball("right_arm", (-6, y, 0), (2.7 + .2 * i, .9, 2.7 + .2 * i), f"stone#{i + 4}", False)
    g.ball("head", (-2, -8, -2.6), (2.3, 1, 1.9), "stone#8", False)
    g.ball("head", (-3.5, -7.8, .4), (1.4, 1.2, 1.8), "stone#9", False)
    g.on("body").slab(at(0, 11.4, 0), (17.4, 9.6, 3.4), 0, "hide", over=False)
    g.ball("body", (0, 11.4, -2.4), (1.6, 1.6, .7), "stone#12")
    g.tip("right_arm", "rune_glow", lambda x, y, z: abs(abs(z + .2) - 1.1) < .28 and -.5 < y < 1.6 and x < -8.4)
    if size > 1:                                                                 # crags on the shoulders
        for i, (x, z) in enumerate(((-5.4, 1.2), (-7, -.6), (-8.4, 1.4))):
            g.pipe("right_arm", [(x, -1.4, z), (x - .6 * i, -2.6 - 3.4 * size + i, z + .6)], [1.2, .3], "moss" if glow else f"stone#{20 + i}")
    return finish(g, STONE, glow)


VAMP = {"wing": [(44, 14, 22), (62, 20, 30), (82, 28, 38)], "vein": [(28, 12, 18), (44, 20, 28)], "cloth": [(24, 18, 24), (36, 26, 34), (50, 36, 46)],
        "lining": [(118, 18, 30), (150, 26, 38), (176, 40, 48)], "bone": HORN["bone"], "gold": HORN["gold"], "gem_glow": [(255, 50, 60)]}


def batwing(g, bone, root, tips, z, mat="wing", vein="vein", arm=.55):
    """A membrane wing: fingers from the wrist to each tip, the membrane scalloped between them; (x, y) model pixels."""
    wrist = tips[0]
    pts = [root, wrist]
    for a, b in zip(tips[1:], tips[2:]):
        pts += [a, ((a[0] + b[0]) / 2 * .82 + wrist[0] * .18, (a[1] + b[1]) / 2 * .82 + wrist[1] * .18)]
    pts += [tips[-1], (root[0], root[1] + 4)]
    pts, tips = g.grown([root] + pts)[1:], g.grown([root] + tips)[1:]
    wrist = tips[0]
    g.flat(bone, pts, z, mat)
    g.pipe(bone, [(*root, z), (*wrist, z)], [arm * 1.5, arm], vein)
    for t in tips[1:]:
        g.pipe(bone, [(*wrist, z), (*t, z)], [arm, arm * .5], vein)


def vampire(size=1.0, glow=None):
    g = Look(size)
    batwing(g, "wing_right", (-1.2, 2.5), [(-7, -2.4), (-14, -1.4), (-13, 4.6), (-9.4, 8.4), (-4.6, 10)], 3.2)
    g.wing((-1.2, 2.5), (-7, -2.4))
    g.fin("body", [(-2.6, -.2), (2.8, -4.6), (4, -4.6), (2.8, .8)], -5.3, "cloth")        # the raised collar
    g.fin("body", [(-2.2, 0), (2.8, -4), (3.4, -4), (2.6, .8)], -4.8, "lining")
    g.ball("body", (0, .8, -2.6), (.9, .9, .6), "gold")
    g.ball("body", (0, .8, -3.0), (.5, .5, .4), "gem_glow")
    g.pipe("head", [(-1, -1.7, -4.2), (-1, -.6, -4.3)], [.4, .2], "bone")
    g.pipe("head", [(-4.1, -4, 0), (-5, -5, .8), (-5.4, -6.6, 1.6)], [.9, .7, .2], "bone")
    return finish(g, VAMP, glow)


WIGHT = {"bone": HORN["bone"], "shade": [(20, 22, 30), (32, 36, 46), (46, 52, 64)], "soul_glow": [(90, 240, 200), (150, 255, 224)]}


def wight(size=1.0, glow=None):
    g = Look(size)
    for i in range(4):                                                           # ribs round the chest
        y = 2 + i * 2
        g.pipe("body", [(0, y - .2, -2.6), (-2.4, y, -2.9), (-4.4, y + .5, -1.6), (-4.6, y + .9, .8), (-2.4, y + .4, 2.8), (0, y, 2.9)], [.5] * 6, "bone")
    g.pipe("body", [(0, 1, -2.7), (0, 8.6, -2.7)], [.5, .4], "bone")
    g.pipe("body", [(0, .4, 2.9), (0, 11, 2.9)], [.7, .6], "bone")
    g.ball("body", (0, 5, -2.0), (1.2, 1.5, 1.2), "soul_glow", False)
    g.ball("right_arm", (-6.6, -.2, 0), (2.5, 1.4, 2.6), "bone", False)
    g.horn("right_arm", [(-7.6, -.6, 0), (-9, -3, .6)], [.9, .25], "bone")
    for i, x in enumerate((-.4, -2, -3.6)):                                       # a crown of bone
        g.horn("head", [(x, -7.2, -4.4), (x * 1.08, -10.6 + i * .7, -4.6)], [.8, .2], "bone")
    g.pipe("head", [(-4.4, -7.2, -4), (-4.5, -7.2, 0), (-4.4, -7.2, 4.4), (0, -7.2, 4.5)], [.6] * 4, "bone")
    g.pipe("head", [(-4.4, -7, 0), (-4.9, -9.4, .4)], [.7, .2], "bone")
    for i in range(5):                                                           # a tattered shroud from the waist
        x = -.4 - i * .9
        g.flat("body", [(x - .5, 10), (x + .5, 10), (x + .4, 17 + 3 * noise(i)), (x - .4, 16 + 3 * noise(i))], 2.6, "shade")
    if glow:
        g.tip("head", "end", lambda x, y, z: y < -9.4).tip("right_arm", "end", lambda x, y, z: y < -2.8)
    return finish(g, {**WIGHT, "end": WIGHT["bone"]}, glow)


DAEMON = {"horn": [(24, 18, 28), (38, 30, 42), (56, 44, 60)], "horn_tip": [(128, 110, 134), (164, 146, 168)], "hide": [(54, 26, 58), (72, 36, 76), (92, 50, 94)],
          "wing": [(50, 22, 54), (66, 30, 70), (84, 42, 88)], "vein": [(28, 14, 32), (44, 24, 50)], "mark_glow": [(214, 90, 255)]}


def daemon(size=1.0, glow=None):
    g = Look(size)
    g.horn("head", [(-3.2, -6.8, -1.4), (-5.2, -8.4, -.6), (-6.6, -7.8, 1.4), (-6.8, -5.4, 2.2), (-6, -3.6, 1), (-6, -3.6, -.6)], [1.3, 1.25, 1.1, .9, .6, .2], "horn")
    g.tip("head", "horn_tip", lambda x, y, z: y > -6.8 + 2.2 * size and x < -4.6)
    batwing(g, "wing_right", (-1.2, 2.5), [(-5, -1), (-9.4, -.6), (-9, 3), (-6.4, 5.8), (-3, 6.8)], 3.2)
    g.wing((-1.2, 2.5), (-5, -1))
    g.size = tail = min(size, 1.25)                                              # any longer and it hangs into the ground
    g.horn("tail", [(0, 11, 2.4), (0, 13.6, 5), (0, 17.5, 7), (0, 20.4, 10), (0, 19.2, 13.4)], [.9, .75, .6, .5, .45], "hide")
    g.size = size
    g.fin("tail", [(2.4 + (z - 2.4) * tail, 11 + (y - 11) * tail) for z, y in ((12.6, 19.2), (13.6, 16.4), (17, 17.4), (14.4, 20.6))], -.4, "hide")
    g.ball("head", (0, -6.4, -4.1), (.5, .9, .4), "mark_glow")
    g.pipe("head", [(-.7, -6, -4.15), (-1.7, -7, -4.15)], [.32, .2], "mark_glow")
    return finish(g, DAEMON, glow)


# ---- lycanthropes, dragonoids ------------------------------------------------------------------------------------------

def fur(a, b):
    return [a, tuple((p + q) // 2 for p, q in zip(a, b)), b]


LYCAN = {"wolf": {"fur": fur((84, 86, 96), (142, 146, 156)), "inner": [(206, 176, 168)], "pale": fur((196, 198, 204), (232, 232, 236)), "claw": [(40, 36, 38)]},
         "tiger": {"fur": fur((188, 106, 34), (232, 150, 62)), "inner": [(240, 214, 196)], "pale": fur((226, 214, 196), (250, 244, 232)),
                   "stripe": [(34, 26, 24), (52, 40, 34)], "claw": [(40, 36, 38)]},
         "bear": {"fur": fur((66, 42, 28), (112, 76, 50)), "inner": [(170, 124, 92)], "pale": fur((130, 94, 64), (160, 120, 84)), "claw": [(38, 32, 30)]},
         "rabbit": {"fur": fur((190, 176, 160), (232, 222, 208)), "inner": [(238, 184, 178)], "pale": fur((236, 232, 226), (252, 250, 246)), "claw": [(60, 52, 50)]}}


def ears(g, h, w, x, roll=-10, lean=-6):
    n = 10
    for i in range(n):
        t = i / (n - 1)
        for m, k, dz in (("fur", 1, 0), ("inner", .55, -.55)):
            if m == "inner" and t > .75:
                continue
            g.on("head").slab(at(x + math.tan(math.radians(roll)) * h * t, -7.8 - h * t, dz), ((w * (1 - t) + .8) * k / V, 1.5 / V, h / n * 1.5 / V), lean, m, roll=roll)


def lycan(kind, size=1.0, glow=None):
    def make():
        g = Look(size)
        if kind == "wolf":
            ears(g, 4.2 * size, 3.4, -2.6)
            g.horn("tail", [(0, 11, 2.2), (0, 13, 4.6), (0, 16.4, 6.4), (0, 19.4, 7.2)], [1.1, 1.7, 1.8, .5], "fur")
            g.tip("tail", "pale", lambda x, y, z: y > 11 + 6.8 * size)
        elif kind == "tiger":
            g.ball("head", (-3, -9, 0), (1.9, 2.2, .9), "fur").ball("head", (-3, -8.9, -.7), (1.1, 1.3, .5), "inner")
            g.horn("tail", [(0, 11, 2.2), (0, 14, 4.4), (0, 18, 6), (0, 19.6, 9), (0, 17.4, 11.4)], [.95, .9, .85, .85, .75], "fur")
            g.tip("tail", "stripe", lambda x, y, z: z > 2.6 and (int((y + z * 1.3) * .8) % 3 == 0 or z > 10.6))
        elif kind == "bear":
            g.ball("head", (-3.2, -8.8, 0), (1.9, 1.9, 1), "fur").ball("head", (-3.2, -8.7, -.8), (1, 1, .5), "inner")
            g.ball("tail", (0, 11, 3), (1.5, 1.4, 1.3), "fur")
        else:
            ears(g, 8 * size, 1.9, -1.8, roll=-7, lean=6)
            g.ball("tail", (0, 10.8, 3.4), (1.7, 1.6, 1.7), "pale")
        big = {"bear": .55, "wolf": .35, "tiger": .3, "rabbit": .3}[kind]        # fur over the forearms, clawed hands
        for i in range(4):
            w = (4 + big * 2 + .3 * (i % 2)) / V
            g.on("right_arm").slab(at(-6, 7.2 + i * 1.2, 0), (w, w, 1.2 / V), 0, "fur" if i else "pale")
        for i in range(4):
            g.pipe("right_arm", [(-7.4 + i * .95, 11.8, -2.1), (-7.4 + i * .95, 13, -2.6)], [.4, .2], "claw")
        if kind == "tiger":
            g.tip("right_arm", "stripe", lambda x, y, z: int(y * 1.1 + x * .4) % 3 == 0 and y < 11.6)
        for i in range(3):                                                       # a ruff at the neck
            g.ball("body", (-1.6 - i * 1.3, .4, -2 + i * .3), (1.1 * size, (1.3 - i * .2) * size ** 3, .7 * size), "pale", False)
        return finish(g, LYCAN[kind], glow)
    return make


DRAGON = {"scale": [(116, 24, 30), (144, 34, 36), (174, 50, 44), (200, 74, 58)], "belly": [(196, 146, 84), (220, 176, 110), (238, 204, 144)],
          "wing": [(96, 22, 34), (118, 30, 40), (142, 42, 48)], "vein": [(70, 16, 26), (92, 24, 32)], "horn": [(56, 44, 44), (84, 68, 62), (118, 98, 84)],
          "horn_tip": [(214, 196, 160), (236, 222, 190)], "claw": [(40, 34, 36), (62, 54, 54)], "eye_glow": [(255, 210, 70)], "mouth": [(60, 14, 18)],
          "tooth": [(240, 234, 216)]}


def dragonoid(size=1.0, glow=None, wings=True):
    g = Look(size)
    g.horn("head", [(-3, -7, -1), (-3.8, -8.8, 1.4), (-4.4, -9.8, 4.4), (-4.2, -11.4, 7)], [1.2, 1.05, .75, .2], "horn")
    g.tip("head", "horn_tip", lambda x, y, z: z > -1 + 5.6 * size)
    g.pipe("head", [(-4.1, -4.4, .2), (-4.9, -5.4, 2.4), (-5, -6, 4.2)], [.8, .6, .2], "scale")
    if wings:
        batwing(g, "wing_right", (-1.2, 2.4), [(-9, -6), (-18, -6), (-17.4, 1), (-13, 6), (-7, 8)], 3.2, arm=.65)
        g.wing((-1.2, 2.4), (-9, -6))
    g.size = min(size, 1.05)                                                     # any longer and it hangs into the ground
    g.horn("tail", [(0, 10.6, 2), (0, 13.4, 5), (0, 17.8, 8), (0, 21.6, 12.4), (0, 22, 17)], [1.9, 1.7, 1.35, .95, .25], "scale")
    g.size = size
    for i in range(12):
        g.ball("right_arm", (-8.05, 2 + (i % 4) * 1.5, -1.3 + (i // 4) * 1.3), (.35, .8, .7), f"scale#{i}", False)
    for i in range(4):
        g.pipe("right_arm", [(-7.4 + i * .95, 11.8, -2.1), (-7.4 + i * .95, 13.2, -2.7)], [.42, .2], "claw")
    return finish(g, DRAGON, glow)


LORD = {"wolf": (130, 200, 255), "tiger": (255, 190, 70), "bear": (255, 120, 60), "rabbit": (255, 170, 230)}
looks.LOOKS = {
    "ogre": ogre, "kijin": kijin, "oni": oni, "divine_oni": lambda: oni(1.25, {"gold": (255, 214, 110)}),
    "harpy": harpy, "harpy_queen": lambda: harpy(1.2), "divine_bird": lambda: harpy(1.35, {"end": (255, 226, 150)}),
    "merfolk": merfolk, "enlightened_merfolk": lambda: merfolk(1.15), "merfolk_saint": lambda: merfolk(1.3, {"ray": (110, 240, 255)}),
    "giant": giant, "ancient_giant": lambda: giant(1.12), "divine_giant": lambda: giant(1.2, {"moss": (120, 220, 255)}),
    "vampire": vampire, "vampire_lord": lambda: vampire(1.25), "divine_vampire": lambda: vampire(1.4, {"vein": (210, 30, 60)}),
    "wight": wight, "wight_king": lambda: wight(1.5), "divine_skeleton": lambda: wight(1.7, {"end": (120, 255, 214)}),
    "daemon": daemon, "arch_daemon": lambda: daemon(1.25), "devil_lord": lambda: daemon(1.45, {"vein": (170, 60, 230), "horn_tip": (214, 120, 255)}),
    **{f"{k}_lycanthrope": lycan(k) for k in LYCAN}, **{f"{k}_beast_lord": lycan(k, 1.2, {"claw": c}) for k, c in LORD.items()},
    "dragonewt": lambda: dragonoid(.8, wings=False), "dragonoid": dragonoid, "true_dragonoid": lambda: dragonoid(1.15, {"vein": (255, 150, 60)})}

if __name__ == "__main__":
    looks.main(sys.argv[1:])
