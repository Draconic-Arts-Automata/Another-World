"""The True Dragons, four-legged and winged, drawn 1.6 times this size by DragonRenderer. All have one build and its joints (dragon); each has its own
colours, spines, horns, mane, wings and tail. The wings are flat, spread to the sides; DragonModel beats and folds them.
  Tavrannis, the storm: slate scales, a mane of cloud, horns forked like lightning, and light running in the cracks.
  Isvareth, the frost: white scales, a crown and a back of clear ice, a beard of icicles, wings like a frozen pane.
  Orcandur, the flame: black scales over embers, horns curled like a ram's, a mane and a tail of fire, torn wings.
  Selyvane, the star: scales of the night sky with gold at their edges, a ring of gold behind the head, stars in the wings."""
import math

from sculpt import Grid, noise

STORM = {"scale": [(28, 34, 50), (38, 46, 66), (50, 60, 84), (66, 78, 104)], "belly": [(112, 120, 146), (138, 146, 172), (168, 176, 198)],
         "wing": [(34, 32, 62), (42, 40, 76), (52, 50, 92)], "bone": [(24, 28, 42), (36, 42, 60), (50, 58, 80)],
         "vein_glow": [(96, 176, 255), (140, 210, 255)], "horn": [(70, 76, 98), (98, 106, 130), (130, 140, 164)], "horn_glow": [(170, 226, 255), (232, 248, 255)],
         "claw": [(16, 18, 26), (32, 34, 46)], "cloud": [(104, 110, 134), (140, 146, 170), (178, 184, 204), (212, 218, 232)], "eye_glow": [(236, 252, 255)],
         "mouth": [(60, 30, 66)], "tooth": [(236, 236, 228)]}

FROST = {"scale": [(150, 178, 204), (184, 208, 228), (212, 230, 242), (236, 246, 252)], "belly": [(196, 214, 232), (222, 234, 246), (244, 250, 254)],
         "wing": [(120, 172, 214), (144, 194, 228), (168, 212, 238)], "bone": [(138, 166, 196), (172, 198, 220), (206, 224, 238)],
         "ice": [(92, 164, 216), (128, 196, 234), (172, 222, 246), (214, 242, 252)], "ice_glow": [(150, 232, 255), (214, 248, 255)], "horn": [(92, 164, 216), (128, 196, 234), (172, 222, 246)],
         "claw": [(52, 84, 122), (78, 116, 156)], "eye_glow": [(60, 214, 255)], "mouth": [(70, 96, 150)], "tooth": [(244, 250, 252)]}
FLAME = {"scale": [(22, 16, 18), (34, 24, 26), (48, 34, 34), (66, 46, 42)], "belly": [(96, 34, 20), (130, 48, 24), (168, 70, 30)],
         "wing": [(70, 18, 14), (92, 26, 18), (114, 36, 22)], "bone": [(26, 18, 20), (40, 28, 28), (56, 40, 38)],
         "ember_glow": [(255, 96, 20), (255, 150, 44)], "fire_glow": [(226, 58, 12), (255, 112, 20), (255, 172, 48), (255, 226, 120)], "horn": [(58, 46, 42), (84, 68, 60), (114, 94, 80)],
         "claw": [(18, 12, 12), (38, 28, 26)], "eye_glow": [(255, 232, 120)], "mouth": [(150, 40, 16)], "tooth": [(226, 214, 190)]}
STAR = {"scale": [(20, 16, 48), (30, 24, 68), (42, 34, 92), (60, 48, 120)], "belly": [(92, 74, 140), (120, 98, 170), (152, 128, 200)],
        "wing": [(24, 14, 58), (32, 20, 76), (44, 28, 98)], "bone": [(150, 112, 46), (190, 148, 66), (222, 184, 96)],
        "gold": [(164, 120, 44), (206, 160, 68), (238, 200, 108), (252, 230, 160)], "star_glow": [(226, 214, 255), (255, 250, 236)], "chart": [(104, 88, 168)],
        "horn": [(164, 120, 44), (206, 160, 68), (238, 200, 108)], "mane": [(58, 34, 110), (84, 50, 148), (118, 76, 186), (160, 116, 220)],
        "claw": [(150, 112, 46), (206, 160, 68)], "eye_glow": [(255, 236, 170)], "mouth": [(88, 40, 110)], "tooth": [(240, 236, 226)]}


def flat(g, pts, z, mat, thick=1.0):
    """A sheet lying flat (z to z + thick): the polygon pts [(x, y), ...] filled."""
    def inside(x, y, z_):
        hit = False
        for i in range(len(pts)):
            (x0, y0), (x1, y1) = pts[i], pts[i - 1]
            if (y0 > y) != (y1 > y) and x < x0 + (y - y0) * (x1 - x0) / (y1 - y0):
                hit = not hit
        return hit
    xs, ys = [p[0] for p in pts], [p[1] for p in pts]
    return g.fill(inside, mat, ((min(xs), min(ys), z), (max(xs), max(ys), z + thick)))


def scallop(a, b, to, k=0.2):
    """Midway from a to b, drawn in toward a point: a membrane's edge between two fingers."""
    return ((a[0] + b[0]) / 2 * (1 - k) + to[0] * k, (a[1] + b[1]) / 2 * (1 - k) + to[1] * k)


def bolt(g, points, mat, r=0.6, bones=None):
    g.lines(list(zip(points, points[1:])), mat, r=r, bones=bones)


# ---- the storm ----

def storm_spines(g, X, Y):
    for i in range(9):                                             # spines along the back
        y = Y + 22 - i * 6
        g.cone((X, y, 46 + 2.4 * math.sin(i / 8 * math.pi)), (X, y - 6, 53 + 3 * math.sin(i / 8 * math.pi)), 2.1, "horn")


def storm_horns(g, X, hy, hz):
    a, b, c = (X - 5, hy - 4, hz + 5), (X - 9, hy - 13, hz + 11), (X - 8, hy - 21, hz + 10)          # a horn like a bolt: it breaks and turns
    d, e = (X - 13, hy - 29, hz + 17), (X - 14, hy - 38, hz + 15)
    g.tube([a, b, c, d, e], [3, 2.4, 2, 1.4, .5], "horn").tube([b, (X - 14, hy - 17, hz + 15), (X - 15, hy - 23, hz + 13)], [1.8, 1.2, .5], "horn")
    g.paint(lambda px, py, pz: py < hy - 24 or px < X - 12.6 and py < hy - 14, "horn_glow", ("head",))
    for i in range(3):
        g.cone((X - 7, hy - 1 - i * 2, hz - 1 - 3 * i), (X - 13 + i, hy - 9 - i, hz - 2 - 4 * i), 1.9, "horn")


def storm_mane(g, X, Y, hy, hz):
    # the mane of cloud, on the neck and behind the head
    for bone, n, y0, z0, y1, z1, r in (("neck_1", 9, Y + 20, 48, Y + 36, 60, 5.4), ("neck_2", 9, Y + 37, 61, Y + 50, 71, 4.8), ("head", 5, hy - 9, hz + 5, hy - 4, hz + 6, 4.4)):
        g.on(bone)
        for i in range(n):
            t, s = i / (n - 1), (i % 3 - 1)
            g.ellipsoid((X + s * 5.4 - (3 if not s else 0), y0 + (y1 - y0) * t - 2 * noise(bone, i), z0 + (z1 - z0) * t - abs(s) * 3.4), (r * (.8 + .4 * noise(i, bone)),) * 3, "cloud", over=False)


def storm_veins(g, X, Y, z):
    for i, line in enumerate(([(X - 14, Y + 10), (X - 20, Y - 4), (X - 16, Y - 12), (X - 22, Y - 28)], [(X - 34, Y + 18), (X - 31, Y + 2), (X - 38, Y - 8), (X - 34, Y - 24)])):
        bolt(g, [(p[0], p[1], z + .5) for p in line], "vein_glow", .7, ("wing_right",))
    for line in ([(X - 46, Y + 22), (X - 56, Y + 8), (X - 62, Y + 9), (X - 74, Y - 8)], [(X - 45, Y + 16), (X - 50, Y - 4), (X - 57, Y - 7), (X - 56, Y - 20)]):
        bolt(g, [(p[0], p[1], z + .5) for p in line], "vein_glow", .7, ("wing_right_tip",))


def storm_flanks(g, X, Y):
    # light in the cracks of its flanks and brow
    for s in (-1, 1):
        for line in ([(13, 22, 42), (13, 14, 37), (13, 9, 41), (12, 0, 35)], [(11, -2, 40), (11, -10, 35), (11, -14, 39), (10, -24, 33)]):
            pts = [(X + s * p[0], Y + p[1], p[2]) for p in line]
            g.lines(list(zip(pts, pts[1:])), "vein_glow", r=2.0, bones=("body", "right_leg", "left_leg", "right_arm", "left_arm"))


def storm_tail(g, X, Y):
    g.on("tail_4")
    for k in range(6):                                              # the cloud it trails
        g.ellipsoid((X + (k % 3 - 1) * 3, Y - 72 - k * 2.2, 20 + 1.6 * noise(k)), (3.6, 4, 3.4), "cloud", over=False)


# ---- the frost ----

def crystal(g, a, b, r, mat="ice"):
    """A shard of ice: thick near its foot, a glowing point."""
    mid = tuple(a[i] + (b[i] - a[i]) * .35 for i in range(3))
    g.tube([a, mid, b], [r * .8, r, .4], mat)


def frost_spines(g, X, Y):
    for i in range(8):
        y, up = Y + 22 - i * 6.6, math.sin((i + .6) / 8 * math.pi)
        crystal(g, (X, y, 44 + 2 * up), (X, y - 7, 54 + 9 * up), 2.2)
        for s in (-1, 1):
            crystal(g, (X + s * 4, y - 2, 43 + 2 * up), (X + s * 8, y - 7, 49 + 6 * up), 1.5)


def frost_horns(g, X, hy, hz):
    crystal(g, (X - 5, hy - 4, hz + 4), (X - 11, hy - 30, hz + 14), 2.9)
    crystal(g, (X - 6.4, hy - 3, hz + 2), (X - 17, hy - 20, hz + 9), 2.2)
    crystal(g, (X - 2.4, hy - 3, hz + 5.6), (X - 5, hy - 20, hz + 21), 2.1)
    g.paint(lambda px, py, pz: py < hy - 21 or pz > hz + 16, "ice_glow", ("head",))
    for i in range(3):
        crystal(g, (X - 7, hy - i * 3, hz - 2), (X - 13, hy - 7 - i * 3, hz - 5 - i), 1.5)


def frost_mane(g, X, Y, hy, hz):
    g.on("jaw")                                                    # a beard of icicles
    for i in range(5):
        for s in (-1, 1):
            g.cone((X + s * 2.6, hy + 5 + i * 2.8, hz - 8), (X + s * 3, hy + 3 + i * 2.6, hz - 17 + i * 1.5), 1.5, "ice")
    for bone, n, y0, z0, y1, z1 in (("neck_1", 4, Y + 22, 47, Y + 36, 58), ("neck_2", 4, Y + 39, 60, Y + 50, 69)):
        g.on(bone)
        for i in range(n):
            t = i / (n - 1)
            y, z = y0 + (y1 - y0) * t, z0 + (z1 - z0) * t
            crystal(g, (X, y, z - 1), (X, y - 9, z + 8), 1.9)
            for s in (-1, 1):
                crystal(g, (X + s * 5, y, z - 4), (X + s * 12, y - 8, z + 1), 1.6)


def frost_veins(g, X, Y, z):
    for a, b, bone in (((40, 27), (62, -6), "wing_right_tip"), ((40, 27), (70, 3), "wing_right_tip"), ((25, 21), (34, -12), "wing_right"), ((16, 17), (14, -14), "wing_right")):
        for t in (.35, .6, .85):                                   # feathers of rime along the panes
            px, py = X - a[0] + (a[0] - b[0]) * t, Y + a[1] + (b[1] - a[1]) * t
            for dx, dy in ((-6, -2), (6, -3), (0, -8)):
                bolt(g, [(px, py, z + .5), (px + dx, py + dy, z + .5)], "ice_glow", .6, (bone,))


def frost_flanks(g, X, Y):
    g.paint(lambda a, b, c: noise(int(a) // 2, int(b) // 2, int(c) // 2) > .9, "ice", ("body", "right_leg", "left_leg", "right_arm", "left_arm"))


def frost_tail(g, X, Y):
    g.on("tail_4")
    for dx, dz, dy in ((0, 9, -14), (0, -7, -13), (-8, 1, -13), (8, 1, -13), (-6, 7, -10), (6, 7, -10)):
        crystal(g, (X, Y - 79, 19), (X + dx, Y - 80 + dy, 19 + dz), 1.9)


# ---- the flame ----

def flame_spines(g, X, Y):
    for i in range(9):
        y, up = Y + 22 - i * 6, math.sin(i / 8 * math.pi)
        g.cone((X, y, 45 + 2.4 * up), (X, y - 4, 53 + 5 * up), 3, "horn")
        g.lines([((X, y - 3, 46 + 2 * up), (X, y - 7, 50 + 3 * up))], "ember_glow", r=1.5, bones=("body",))


def flame_horns(g, X, hy, hz):
    ring = [(X - 6 - 3.4 * min(1, i / 3) - .35 * i, hy - 7 + 9 * math.cos(1.5 + i * .55), hz - 2 + 9.5 * math.sin(1.5 + i * .55)) for i in range(11)]
    g.tube(ring, [4.2 - i * .36 for i in range(11)], "horn")       # curled like a ram's
    g.capsule((X - 5, hy + 3, hz + 6), (X - 6, hy + 5, hz + 11), 1.8, .5, "horn")
    for i in range(3):
        g.cone((X - 6, hy + 12 + i * 3, hz + 2 - i * .4), (X - 7, hy + 9 + i * 3, hz + 6 - i * .6), 1.3, "horn")
    g.paint(lambda px, py, pz: (math.atan2(pz - hz + 2, py - hy + 7) * 5) % 1 < .16 and px < X - 8.5, "ember_glow", ("head",))


def flame_mane(g, X, Y, hy, hz):
    for bone, n, y0, z0, y1, z1, r in (("neck_1", 8, Y + 20, 48, Y + 36, 59, 3.6), ("neck_2", 8, Y + 37, 60, Y + 50, 70, 3.2), ("head", 4, hy - 9, hz + 5, hy - 5, hz + 7, 3)):
        g.on(bone)
        for i in range(n):
            t, s = i / (n - 1), i % 3 - 1
            x, y, z, up = X + s * 4, y0 + (y1 - y0) * t, z0 + (z1 - z0) * t - abs(s) * 3, 8 + 7 * noise(bone, i)
            g.tube([(x, y, z), (x + s * 2, y - up * .5, z + up * .5), (x + s * 1.4, y - up * 1.3, z + up * .8)], [r, r * .7, .4], "fire_glow")


def flame_veins(g, X, Y, z):
    for tip, bone in (((88, 10), "wing_right_tip"), ((78, -20), "wing_right_tip"), ((48, -34), "wing_right_tip")):
        g.lines([((X - 40 - (tip[0] - 40) * .45, Y + 27 + (tip[1] - 27) * .45, z + .5), (X - tip[0], Y + tip[1], z + .5))], "ember_glow", r=1.5, bones=(bone,))
    for x, y in ((56, 6), (64, -4), (50, -14), (70, 8), (30, 2), (24, -14), (38, -10), (17, -4)):
        g.lines([((X - x, Y + y, z + .5), (X - x - 1, Y + y - 4, z + .5))], "ember_glow", r=1.4, bones=("wing_right", "wing_right_tip"))


def flame_flanks(g, X, Y):
    def ember(a, b, c):                                            # the cracks between plates of cooled stone
        u, v = (b + 3 * noise(int(c) // 6)) / 7, (c + 3 * noise(int(b) // 7)) / 7
        return min(u % 1, v % 1) < .14 and c < 42
    g.paint(ember, "ember_glow", ("body", "right_leg", "left_leg", "right_arm", "left_arm", "tail_1", "tail_2"))


def flame_tail(g, X, Y):
    g.on("tail_4")
    for i in range(7):
        a = i * 2.4
        g.tube([(X, Y - 74 - i, 20), (X + 4 * math.cos(a), Y - 82 - i, 21 + 4 * math.sin(a)), (X + 3 * math.cos(a), Y - 90 - 4 * noise(i), 24 + 5 * math.sin(a))], [2.8, 2.6, .4], "fire_glow")


# ---- the star ----

def star_spines(g, X, Y):
    for i in range(12):
        y, up = Y + 23 - i * 4.4, math.sin(i / 11 * math.pi)
        g.cone((X, y, 45 + 2.4 * up), (X, y - 7, 49 + 3 * up), 1.6, "gold")


def star_horns(g, X, hy, hz):
    g.tube([(X - 4.6, hy - 3, hz + 5), (X - 9, hy - 12, hz + 12), (X - 9, hy - 22, hz + 20), (X - 5, hy - 28, hz + 29)], [2.4, 2, 1.4, .5], "gold")
    for i in range(24):                                            # a ring of gold behind its head, a star on every fourth
        a, b = i * math.pi / 12, (i + 1) * math.pi / 12
        at = lambda t, r=17: (X + r * math.cos(t), hy - 11, hz + 5 + r * math.sin(t))
        if at(a)[0] <= X + 1 and at(a)[2] > hz - 9:
            g.capsule(at(a), at(b), 1.15, 1.15, "gold")
            if i % 3 == 0:
                g.cone(at(a, 17), at(a, 24), 1.5, "star_glow")
    g.capsule((X - 7, hy - 9, hz + 5), (X - 16, hy - 11, hz + 5), 1, 1, "gold")
    g.ellipsoid((X, hy + 6, hz + 5.6), (1.8, 2.4, 1.6), "star_glow")


def star_mane(g, X, Y, hy, hz):
    for bone, n, y0, z0, y1, z1 in (("neck_1", 9, Y + 20, 47, Y + 36, 58), ("neck_2", 9, Y + 37, 60, Y + 51, 70)):
        g.on(bone)
        for i in range(n):                                         # long locks, light at the ends
            t, s = i / (n - 1), i % 3 - 1
            x, y, z, long = X + s * 4.6, y0 + (y1 - y0) * t, z0 + (z1 - z0) * t - abs(s) * 3, 10 + 5 * noise(bone, i)
            g.tube([(x, y, z), (x + s * 3, y - long * .6, z + 1), (x + s * 4, y - long, z - 5)], [2.6, 2.2, .6], "mane")
    g.paint(lambda a, b, c: noise(int(a), int(b), int(c), "m") > .965, "star_glow", ("neck_1", "neck_2"))


def star_veins(g, X, Y, z):
    stars = [(66, 9), (58, -2), (70, -7), (62, -14), (52, -22), (46, 6), (34, 12), (30, -4), (22, -16), (18, 4), (36, -20), (48, -8), (76, 3)]
    for i, (x, y) in enumerate(stars):
        r = 2 if i % 3 == 0 else 1
        for dx, dy in ((r, 0), (0, r)):
            g.lines([((X - x - dx, Y + y - dy, z + .5), (X - x + dx, Y + y + dy, z + .5))], "star_glow", r=.8, bones=("wing_right", "wing_right_tip"))
    for a, b in ((0, 1), (1, 3), (3, 4), (1, 11), (6, 7), (7, 8), (7, 9)):   # a few joined, as in a chart
        g.lines([((X - stars[a][0], Y + stars[a][1], z + .5), (X - stars[b][0], Y + stars[b][1], z + .5))], "chart", r=.55, bones=("wing_right", "wing_right_tip"))


def star_flanks(g, X, Y):
    limbs = ("body", "right_leg", "left_leg", "right_arm", "left_arm", "tail_1", "tail_2", "tail_3")
    g.paint(lambda a, b, c: noise(int(a), int(b), int(c), "s") > .985, "star_glow", limbs)
    g.paint(lambda a, b, c: (b + abs(a - X) * .5) % 9 < 1 and 33 < c < 45, "gold", ("body",))


def star_tail(g, X, Y):
    g.on("tail_4")
    for i in range(5):                                             # a fan of five rays
        a = (i - 2) * .55
        g.tube([(X, Y - 78, 19.5), (X + 9 * math.sin(a), Y - 78 - 9 * math.cos(a), 20), (X + 15 * math.sin(a), Y - 78 - 15 * math.cos(a), 21)], [1.6, 1.8, .5], "gold")
        g.ellipsoid((X + 15 * math.sin(a), Y - 78 - 15 * math.cos(a), 21), (1.6, 1.6, 1.6), "star_glow")


# ---- the build ----

def dragon(look):
    """One dragon: the build all share, dressed by its look (LOOKS)."""
    g = Grid(184, 190, 92, seed=look["seed"])
    X, Y = 92, 96                                                  # the middle of its back
    g.on("body")
    g.ellipsoid((X, Y + 12, 36), (13, 17, 14), "scale").ellipsoid((X, Y - 8, 35), (11, 19, 11.5), "scale")
    for i in range(12):                                            # belly plates
        y = Y + 25 - i * 4.2
        g.ellipsoid((X, y, 28.5 + abs(i - 4) * .5), (8.4 - abs(i - 4) * .45, 2.6, 6.4), f"belly#{i}")
    look["spines"](g, X, Y)
    g.pivot("body", (X, Y, 34))
    # hind and fore legs
    g.on("right_leg")
    x = X - 11
    g.ellipsoid((x, Y - 16, 32), (6.6, 10, 10.5), "scale").capsule((x - 1, Y - 13, 26), (x - 2, Y - 21, 14), 5, 3.6, "scale")
    g.capsule((x - 2, Y - 21, 14), (x - 2, Y - 15, 4), 3.4, 3.2, "scale").ellipsoid((x - 2, Y - 11.5, 2.8), (5, 7, 2.9), "scale")
    for t in (-3.2, 0, 3.2):
        g.capsule((x - 2 + t, Y - 6, 2.4), (x - 2 + t, Y - 1.6, .8), 1.5, .5, "claw")
    g.pivot("right_leg", (x, Y - 15, 34))
    g.on("right_arm")
    x = X - 13
    g.ellipsoid((x, Y + 18, 32), (6, 7.6, 9.4), "scale").capsule((x - 1, Y + 17, 27), (x - 2, Y + 13, 15), 4.6, 3.5, "scale")
    g.capsule((x - 2, Y + 13, 15), (x - 2, Y + 19, 4), 3.4, 3, "scale").ellipsoid((x - 2, Y + 22, 2.8), (4.8, 6.4, 2.9), "scale")
    for t in (-3.2, 0, 3.2):
        g.capsule((x - 2 + t, Y + 27, 2.4), (x - 2 + t, Y + 31.4, .8), 1.4, .5, "claw")
    g.pivot("right_arm", (x, Y + 18, 34))
    # neck, in two
    g.on("neck_1").tube([(X, Y + 22, 40), (X, Y + 31, 47), (X, Y + 38, 54)], [10, 8.2, 7], "scale")
    g.pivot("neck_1", (X, Y + 23, 41))
    g.on("neck_2").tube([(X, Y + 38, 54), (X, Y + 45, 61), (X, Y + 53, 66)], [7, 6.4, 6.2], "scale")
    g.pivot("neck_2", (X, Y + 38, 54))
    g.paint(lambda a, b, c: abs(a - X) < 5 and c < 36 + (b - Y - 22) * .84, "belly", ("neck_1", "neck_2"))
    # head
    hy, hz = Y + 58, 68
    g.on("head").ellipsoid((X, hy, hz), (8, 9, 7), "scale").capsule((X, hy + 6, hz - .4), (X, hy + 22, hz - 2.6), 5.4, 3.6, "scale", squash=(1, 1, .74))
    g.capsule((X - 6.8, hy + 4, hz + 4.6), (X - 2.4, hy + 11, hz + 3.2), 1.9, 1.2, "scale").ellipsoid((X - 2, hy + 24, hz - .8), (1.1, 1, .9), "mouth")
    for i in range(6):
        g.capsule((X - 4.4 + i * .3, hy + 8 + i * 2.6, hz - 3.6), (X - 4.4 + i * .3, hy + 8 + i * 2.6, hz - 6.4), .8, .4, "tooth")
    look["horns"](g, X, hy, hz)
    g.pivot("head", (X, Y + 53, 66))
    g.on("jaw").capsule((X, hy + 3, hz - 6.4), (X, hy + 19, hz - 7.4), 4.4, 2.8, "belly", squash=(1, 1, .62))
    g.paint(lambda px, py, pz: pz > hz - 5.4, "mouth", ("jaw",))
    g.pivot("jaw", (X, hy + 2, hz - 5))
    look["mane"](g, X, Y, hy, hz)
    # wings
    z, root, wrist = 47, (X - 9, Y + 14), (X - 40, Y + 27)
    t1, t2, t3, t4 = [(X - a, Y + b) for a, b in look["wing"]]
    k = look["scallop"]
    g.on("wing_right")
    flat(g, [root, wrist, t3, scallop(t3, t4, wrist, k), t4, scallop(t4, (X - 8, Y - 20), root, k), (X - 8, Y - 20)], z, "wing")
    g.capsule((*root, z), (*wrist, z + .5), 3.4, 2.3, "bone").capsule((*wrist, z), (*t3, z), 1.7, .7, "bone").capsule((X - 25, Y + 21, z), (*t4, z), 1.5, .7, "bone")
    g.pivot("wing_right", (root[0], root[1], z))
    g.on("wing_right_tip")
    flat(g, [wrist, t1, scallop(t1, t2, wrist, k), t2, scallop(t2, t3, wrist, k), t3], z, "wing")
    for t, r in ((t1, 2), (t2, 1.6)):
        g.capsule((*wrist, z), (*t, z), r, .7, "bone")
    g.cone((*wrist, z), (wrist[0] - 2, wrist[1] + 8, z + 2), 2, "horn")
    g.pivot("wing_right_tip", (wrist[0], wrist[1], z))
    look["veins"](g, X, Y, z)
    g.mirror_x()
    look["flanks"](g, X, Y)
    for s in (-1, 1):
        for a_ in range(3):
            for b_ in range(2):
                q = g.surface(hy + 6 + a_, hz + 1.4 + b_, left=s < 0)
                if q is not None:
                    g.mat[(q, int(hy + 6 + a_), int(hz + 1.4 + b_))] = "eye_glow"
    # tail, in four
    run = [(X, Y - 24, 35), (X, Y - 38, 30), (X, Y - 52, 25), (X, Y - 66, 21), (X, Y - 82, 19)]
    rad = [9, 7, 5.2, 3.6, 1]
    for i in range(4):
        g.on(f"tail_{i + 1}").capsule(run[i], run[i + 1], rad[i], rad[i + 1], "scale")
        for k in (.2, .7):
            p = [run[i][n] + (run[i + 1][n] - run[i][n]) * k for n in range(3)]
            g.cone((X, p[1], p[2] + rad[i] * .8), (X, p[1] - 5, p[2] + rad[i] + 4.5), 1.7, "horn")
        g.pivot(f"tail_{i + 1}", run[i])
    look["tail"](g, X, Y)
    g.paint(lambda a, b, c: c < 21 + (b - Y + 66) * .3, "belly", ("tail_1", "tail_2", "tail_3"))
    return g


PARENTS = {"neck_1": "body", "neck_2": "neck_1", "head": "neck_2", "jaw": "head", "tail_1": "body", "tail_2": "tail_1", "tail_3": "tail_2", "tail_4": "tail_3",
           "wing_right": "body", "wing_left": "body", "wing_right_tip": "wing_right", "wing_left_tip": "wing_left"}


def both(**bones):
    """Bone turns (x, y, z), a right side's mirrored to the left."""
    out = {}
    for b, v in bones.items():
        v = (0, 0, 0) * (len(v) == 3) + v
        out[b] = v
        if "right" in b:
            out[b.replace("right", "left")] = (-v[0], v[1], v[2], v[3], -v[4], -v[5])
    return out


# the poses DragonModel blends between, for the previews
FOLDED = dict(wing_right=(0, .95, .95), wing_right_tip=(0, .5, -.9))
POSES = [both(**FOLDED, head=(.1, .3, 0)),
         both(wing_right=(0, 0, .45), wing_right_tip=(0, 0, .3), neck_1=(.5, 0, 0), neck_2=(.3, 0, 0), head=(-.5, 0, 0), jaw=(.5, 0, 0),
              right_leg=(1.1, 0, 0), right_arm=(.9, 0, 0)),
         both(**FOLDED, body=(0, 17, 0, 0, 0, 0), right_leg=(-1.3, .3, 0), right_arm=(-1.35, .2, 0), neck_1=(.95, .3, 0), neck_2=(.45, .15, 0), head=(-.75, .2, 0),
              tail_1=(.1, .35, 0), tail_2=(-.1, .5, 0), tail_3=(-.1, .6, 0), tail_4=(0, .6, 0))]
WIDE = [(88, 10), (78, -20), (48, -34), (22, -36)]
LOOKS = {
    "storm": dict(seed=23, spines=storm_spines, horns=storm_horns, mane=storm_mane, wing=WIDE, scallop=.2, veins=storm_veins, flanks=storm_flanks, tail=storm_tail),
    "frost": dict(seed=31, spines=frost_spines, horns=frost_horns, mane=frost_mane, wing=[(88, 14), (80, -14), (52, -30), (22, -32)], scallop=.08, veins=frost_veins, flanks=frost_flanks, tail=frost_tail),
    "flame": dict(seed=37, spines=flame_spines, horns=flame_horns, mane=flame_mane, wing=WIDE, scallop=.42, veins=flame_veins, flanks=flame_flanks, tail=flame_tail),
    "star": dict(seed=41, spines=star_spines, horns=star_horns, mane=star_mane, wing=[(89, 18), (80, -16), (52, -38), (24, -40)], scallop=.26, veins=star_veins, flanks=star_flanks, tail=star_tail)}
PALETTES = {"storm": STORM, "frost": FROST, "flame": FLAME, "star": STAR}
MODELS = {f"true_dragon_{k}": dict(vpb=12, hitbox=(3.2, 3.0), grid=lambda k=k: dragon(LOOKS[k]), palettes=PALETTES[k], gloss=("horn", "claw", "belly", "ice", "gold"), calm=(),
                                   parents=PARENTS, poses=POSES) for k in LOOKS}
