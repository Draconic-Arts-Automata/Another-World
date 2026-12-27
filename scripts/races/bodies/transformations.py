"""The bodies Tensura's transformations turn into (forms/transformation data): Beast Transformation's upright wolf, tiger,
bear or rabbit, Dragon Mode's winged dragon, Ogre Berserker's giant and its darker Mad Ogre. Sized for the scale their
form gives the player (1.3 / 1.6 / 1.25)."""
import math

from sculpt import Grid, noise

HORN_TIP = [(196, 178, 146), (224, 208, 178), (242, 230, 204)]
GOLD = [(150, 104, 26), (196, 144, 44), (236, 190, 76), (255, 226, 130)]
DRAGON = {"scale": [(116, 24, 30), (144, 34, 36), (174, 50, 44), (200, 74, 58)], "belly": [(196, 146, 84), (220, 176, 110), (238, 204, 144)],
          "wing": [(96, 22, 34), (118, 30, 40), (142, 42, 48)], "vein": [(70, 16, 26), (92, 24, 32)], "horn": [(56, 44, 44), (84, 68, 62), (118, 98, 84)],
          "horn_tip": [(214, 196, 160), (236, 222, 190)], "claw": [(40, 34, 36), (62, 54, 54)], "eye_glow": [(255, 210, 70)], "mouth": [(60, 14, 18)],
          "tooth": [(240, 234, 216)]}


def eyes(g, cx, z, dx, mat="eye_glow"):
    for s in (-1, 1):
        for a in range(3):
            for b in range(2):
                x = cx + dx + a if s > 0 else cx - 1 - dx - a
                g.front(x, z + b, mat, bones=("head",))


BEAST = {"wolf": [(70, 72, 84), (92, 96, 108), (118, 122, 134), (146, 150, 160)], "tiger": [(176, 92, 26), (202, 116, 40), (224, 142, 58), (240, 170, 88)],
         "bear": [(58, 36, 24), (76, 50, 34), (98, 66, 44), (120, 84, 58)], "rabbit": [(150, 134, 116), (176, 160, 142), (204, 190, 172), (226, 214, 198)]}


def beast(kind):
    """An upright beast: digitigrade legs, a heavy chest and mane, the animal's own head."""
    def make():
        g = Grid(72, 72, 106, seed=5)
        X, Y = 36, 34
        bulk = {"wolf": 1, "tiger": 1.05, "bear": 1.16, "rabbit": .84}[kind]
        g.on("right_leg")
        x = X - 7.5 * bulk
        g.capsule((x, Y, 38), (x - 1, Y + 4, 25), 7 * bulk, 5 * bulk, "fur")
        g.capsule((x - 1, Y + 4, 25), (x - 1, Y - 4, 11), 4.6 * bulk, 3.2 * bulk, "fur")
        g.capsule((x - 1, Y - 4, 11), (x - 1, Y, 3), 3.2 * bulk, 3 * bulk, "fur_dark")
        g.ellipsoid((x - 1, Y + 4, 2.6), (4.4 * bulk, 9.4 if kind == "rabbit" else 7, 2.8), "fur_dark")
        for t in (-2.6, 0, 2.6):
            g.capsule((x - 1 + t * bulk, Y + 9, 2), (x - 1 + t * bulk, Y + 12.5, .8), 1.1, .5, "claw")
        g.pivot("right_leg", (x, Y, 38))
        g.on("body")
        g.ellipsoid((X, Y, 42), (11 * bulk, 8.5 * bulk, 9), "fur")
        g.ellipsoid((X, Y + 1, 57), (14.5 * bulk, 10.5 * bulk, 13), "fur")
        g.ellipsoid((X, Y + 4.5, 55), (9 * bulk, 8.6 * bulk, 13.5), "pale")
        g.ellipsoid((X, Y + 3, 42), (6.5 * bulk, 7.4 * bulk, 9), "pale")
        g.capsule((X, Y - 2, 67), (X, Y + 3, 73), 9.5 * bulk, 7.5 * bulk, "mane")
        for i in range(26):                                                     # tufts of the mane
            a, r = math.radians(i * 360 / 26), 11 * bulk
            c = (X + math.sin(a) * r, Y - 1 + math.cos(a) * r * .78, 66 + 3 * noise(i))
            g.cone(c, (c[0] + math.sin(a) * 2.6, c[1] + math.cos(a) * 2.2, c[2] - 7 - 3 * noise(i, 1)), 2.4, "mane")
        g.pivot("body", (X, Y, 38))
        g.on("right_arm")
        ax = X - 18 * bulk
        g.ellipsoid((ax + 1.5, Y, 63), (6.4 * bulk, 6.6 * bulk, 6.6), "fur")
        g.capsule((ax, Y, 62), (ax - 2, Y + 1, 48), 5.2 * bulk, 4.2 * bulk, "fur")
        g.capsule((ax - 2, Y + 1, 48), (ax - 2, Y + 6, 34), 4.6 * bulk, 4 * bulk, "fur")
        g.ellipsoid((ax - 2, Y + 7, 31), (4.4 * bulk, 4.6 * bulk, 4.6), "fur_dark")
        for t in (-3, -1, 1, 3):
            g.capsule((ax - 2 + t * bulk, Y + 10, 28.5), (ax - 2 + t * bulk, Y + 12.5, 23.5), 1.2, .45, "claw")
        g.pivot("right_arm", (ax + 1.5, Y, 63))
        g.on("head")
        hy, hz = Y + 7, 80
        g.ellipsoid((X, hy, hz), (8.4, 8.4, 7.8), "fur")
        if kind == "wolf":
            g.capsule((X, hy + 6, hz - 2), (X, hy + 16, hz - 3.6), 4.6, 2.8, "fur", squash=(1, 1, .8))
            g.paint(lambda px, py, pz: pz < hz - 3.2 and py > hy + 3, "pale", ("head",))
            g.ellipsoid((X, hy + 18, hz - 2.4), (2.2, 1.6, 1.7), "claw")
            for i in range(12):
                t = i / 11
                g.slab((X - 5.4 - 1.2 * t, hy - 2, hz + 6 + 10 * t), (5.8 * (1 - t) + 1, 2.4, 1.6), -6, "fur_dark", roll=-10)
        elif kind == "tiger":
            g.ellipsoid((X, hy + 7, hz - 3), (5, 4.6, 3.8), "pale")
            g.ellipsoid((X - 6.4, hy + 1, hz - 3), (4, 4.6, 5), "pale")
            g.slab((X, hy + 11.6, hz - 1), (3.4, 1.4, 1.8), 0, "nose")
            g.ellipsoid((X - 6.4, hy - 2, hz + 7), (3.4, 1.8, 3.6), "fur").ellipsoid((X - 6.4, hy - .6, hz + 6.8), (1.8, 1.2, 2), "pale")
            g.capsule((X - 2.6, hy + 9.6, hz - 5), (X - 2.6, hy + 10, hz - 9), 1, .5, "tooth")
        elif kind == "bear":
            g.ellipsoid((X, hy, hz), (9.6, 8.8, 8.4), "fur")
            g.capsule((X, hy + 6, hz - 2.6), (X, hy + 12.5, hz - 3.4), 4.6, 3.6, "pale")
            g.ellipsoid((X, hy + 15.6, hz - 1.8), (2.4, 1.5, 1.7), "claw")
            g.ellipsoid((X - 7.6, hy - 2, hz + 7), (3.2, 2, 3.2), "fur_dark").ellipsoid((X - 7.4, hy - .4, hz + 6.6), (1.6, 1.2, 1.7), "pale")
        else:
            g.ellipsoid((X, hy + 6.6, hz - 2.8), (4.6, 3.8, 3.8), "pale")
            g.ellipsoid((X, hy + 10.2, hz - 1.4), (1.5, 1, 1), "nose")
            g.slab((X, hy + 9.6, hz - 6.4), (2.6, 1.2, 2.6), 0, "tooth")
            g.capsule((X - 3.4, hy - 2, hz + 5), (X - 5.4, hy - 6, hz + 22), 2.7, 1.6, "fur", squash=(1, .6, 1))
            g.capsule((X - 3.4, hy - .6, hz + 7), (X - 5.2, hy - 4.6, hz + 19), 1.4, .8, "nose", squash=(1, .6, 1))
        g.capsule((X - 7, hy + 6.2, hz + 3.6), (X - 1.6, hy + 7.4, hz + 2), 1.5, 1.2, "fur_dark")        # a frowning brow
        g.pivot("head", (X, Y + 3, 72))
        g.mirror_x()
        g.on("tail")
        if kind == "wolf":
            g.tube([(X, Y - 8, 40), (X, Y - 15, 35), (X, Y - 21, 26), (X, Y - 24, 17)], [3, 5, 5, 1.2], "fur")
            g.paint(lambda a, b, c: c < 22, "pale", ("tail",))
        elif kind == "tiger":
            g.tube([(X, Y - 8, 40), (X, Y - 16, 30), (X, Y - 23, 20), (X, Y - 29, 21), (X, Y - 31, 28)], [2.6, 2.4, 2.3, 2.3, 2.2], "fur")
        else:
            g.ellipsoid((X, Y - 10 * bulk, 40), (4, 3.6, 4), "pale" if kind == "rabbit" else "fur")
        g.pivot("tail", (X, Y - 8, 40))
        if kind == "tiger":
            for p in list(g.mat):
                if g.mat[p] in ("fur", "mane") and (p[2] * .62 + abs(p[0] + .5 - X) * .35 + 1.6 * noise(p[2] // 5, p[0] // 6)) % 5 < 1.5:
                    g.mat[p] = "stripe"
        eyes(g, X, hz - .5, 2)
        pal = BEAST[kind]
        return g, {"fur": pal, "fur_dark": [tuple(int(v * .68) for v in c) for c in pal[:3]], "mane": [tuple(int(v * .82) for v in c) for c in pal],
                   "pale": [tuple(min(255, int(v * .4 + 145)) for v in c) for c in pal], "claw": [(34, 30, 32), (54, 48, 50)],
                   "nose": [(206, 120, 116), (226, 146, 138)], "tooth": [(240, 234, 216)], "stripe": [(30, 24, 24), (46, 36, 32)], "eye_glow": [(255, 206, 64)]}
    return make


def dragon():
    g = Grid(150, 108, 124, seed=9)
    X, Y = 75, 56
    g.on("right_leg")
    x = X - 8
    g.capsule((x, Y, 38), (x - 2, Y + 5, 24), 8, 5.4, "scale")
    g.capsule((x - 2, Y + 5, 24), (x - 2, Y - 4, 11), 5, 3.6, "scale")
    g.capsule((x - 2, Y - 4, 11), (x - 2, Y, 3), 3.6, 3.4, "scale")
    g.ellipsoid((x - 2, Y + 4, 2.8), (5, 7.4, 3), "scale")
    for t in (-3, 0, 3):
        g.capsule((x - 2 + t, Y + 9.5, 2.4), (x - 2 + t, Y + 14, .8), 1.4, .5, "claw")
    g.pivot("right_leg", (x, Y, 38))
    g.on("body")
    g.ellipsoid((X, Y, 42), (12, 9.6, 10), "scale").ellipsoid((X, Y + 1, 58), (15.6, 11, 14), "scale")
    for i in range(11):                                                          # belly plates up to the throat
        z = 35 + i * 3.6
        g.ellipsoid((X, Y + 4.6 - abs(i - 6) * .28, z), (8.4 - abs(i - 6) * .55, 8.4, 2.2), f"belly#{i}")
    for i in range(9):                                                           # spines down the back
        z = 74 - i * 4.4
        g.cone((X, Y - 9 + abs(i - 3) * .3, z), (X, Y - 15 + abs(i - 3) * .5, z + 3), 1.9, "horn")
    g.pivot("body", (X, Y, 38))
    g.on("right_arm")
    ax = X - 19.5
    g.ellipsoid((ax + 1, Y, 64), (7, 7, 7), "scale")
    for i in range(3):
        g.cone((ax - 2 - i, Y - 3 + 3 * i, 69 - i), (ax - 8 - i, Y - 5 + 3 * i, 74 - 2 * i), 2, "horn")
    g.capsule((ax, Y, 62), (ax - 2, Y + 1, 48), 5.4, 4.4, "scale").capsule((ax - 2, Y + 1, 48), (ax - 2, Y + 7, 34), 5, 4.2, "scale")
    g.ellipsoid((ax - 2, Y + 8, 31), (4.6, 4.8, 4.6), "scale")
    for t in (-3, -1, 1, 3):
        g.capsule((ax - 2 + t, Y + 11, 28), (ax - 2 + t, Y + 14, 22.5), 1.3, .45, "claw")
    g.pivot("right_arm", (ax + 1, Y, 64))
    g.on("head")
    g.tube([(X, Y + 1, 70), (X, Y + 5, 78), (X, Y + 10, 86)], [8.4, 6.8, 6.4], "scale")
    hy, hz = Y + 12, 89
    g.paint(lambda a, b, c: abs(a - X) < 4.6 and b > Y + 5 + (c - 70) * .5, "belly", ("head",))
    g.ellipsoid((X, hy, hz), (7.6, 8.6, 6.8), "scale")
    g.capsule((X, hy + 6, hz - .6), (X, hy + 19, hz - 2.4), 5.2, 3.6, "scale", squash=(1, 1, .72))
    g.capsule((X, hy + 4, hz - 6), (X, hy + 16, hz - 7), 4.2, 2.8, "belly", squash=(1, 1, .6))
    g.carve(lambda a, b, c: b > hy + 6 and hz - 5.2 < c < hz - 4.2, ("head",))
    for i in range(5):
        g.capsule((X - 4 + i * .25, hy + 8 + i * 2.5, hz - 3.6), (X - 4 + i * .25, hy + 8 + i * 2.5, hz - 6), .7, .4, "tooth")
    g.ellipsoid((X - 1.9, hy + 21.4, hz - .6), (1, 1, .9), "mouth")
    g.tube([(X - 4.4, hy - 3, hz + 4), (X - 7, hy - 9, hz + 9), (X - 8.6, hy - 17, hz + 11), (X - 8, hy - 24, hz + 16)], [2.8, 2.3, 1.6, .4], "horn")
    g.paint(lambda a, b, c: b < hy - 16 and c > hz + 9, "horn_tip", ("head",))
    for i in range(3):
        g.cone((X - 6.6, hy - 2 - i, hz - 1 - 3 * i), (X - 12 + i, hy - 9, hz - 1 - 4 * i), 1.8, "horn")
    g.capsule((X - 6.4, hy + 5.4, hz + 4), (X - 2, hy + 9, hz + 3), 1.7, 1.2, "scale")
    g.pivot("head", (X, Y + 2, 72))
    g.on("wing_right")
    root, wrist, wy = (X - 6, 68), (X - 32, 98), Y - 12
    tips = [(X - 68, 104), (X - 70, 74), (X - 56, 48), (X - 32, 36)]
    poly = [root, wrist]
    for a, b in zip(tips, tips[1:]):
        poly += [a, ((a[0] + b[0]) / 2 * .84 + wrist[0] * .16, (a[1] + b[1]) / 2 * .84 + wrist[1] * .16)]
    poly += [tips[-1], (X - 16, 46), (X - 6, 54)]
    g.sheet(poly, wy, "wing")
    g.capsule((root[0], wy, root[1]), (wrist[0], wy, wrist[1]), 3, 2, "scale")
    for t in tips:
        g.capsule((wrist[0], wy, wrist[1]), (t[0], wy, t[1]), 1.6, .7, "vein")
    g.cone((wrist[0], wy, wrist[1]), (wrist[0] - 1, wy + 2, wrist[1] + 8), 1.8, "horn_tip")
    g.pivot("wing_right", (root[0], wy, root[1]))
    g.mirror_x()
    eyes(g, X, hz + .6, 3)
    g.on("tail").tube([(X, Y - 8, 40), (X, Y - 18, 32), (X, Y - 30, 20), (X, Y - 42, 10), (X, Y - 54, 6)], [6.6, 5.6, 4.2, 2.8, .6], "scale")
    g.pivot("tail", (X, Y - 8, 40))
    return g, DRAGON


def berserker():
    g = Grid(84, 64, 116, seed=11)
    X, Y = 42, 32
    g.on("right_leg")
    x = X - 8
    g.capsule((x, Y, 36), (x - 1, Y + 1, 18), 8, 5.6, "skin").capsule((x - 1, Y + 1, 18), (x - 1, Y, 5), 5.6, 4.4, "skin")
    g.ellipsoid((x - 1, Y + 3.6, 3), (5.2, 8, 3.2), "skin")
    for t in (-3, -1, 1, 3):
        g.ellipsoid((x - 1 + t, Y + 11, 2), (.9, 1, .9), "nail")
    for z in (8, 10.5, 13):
        g.ellipsoid((x - 1, Y + .4, z), (6, 6.2, 1.6), "wrap")
    g.pivot("right_leg", (x, Y, 36))
    g.on("body")
    g.ellipsoid((X, Y, 42), (13, 9.6, 9), "skin").ellipsoid((X, Y, 62), (20, 11.6, 14), "skin")
    g.ellipsoid((X - 8.4, Y + 6.6, 64), (8.4, 6.2, 6.6), "skin#1")                # chest
    for i in range(3):
        g.ellipsoid((X - 3.8, Y + 7 - i * .4, 54 - i * 5), (3.8, 3.6, 2.7), f"skin#{i + 2}")
    g.ellipsoid((X, Y, 37), (14.4, 11, 4.4), "hide")
    g.slab((X, Y + 10.6, 27), (12, 1.6, 20), 0, "hide").slab((X, Y - 9.6, 27), (15, 1.6, 20), 0, "hide")
    g.paint(lambda a, b, c: c < 20 + 3 * noise(int(a) // 3), "hide_dark", ("body",))
    g.capsule((X - 13, Y, 40), (X + 13, Y, 40), 3, 3, "rope", over=False, squash=(1, 3.8, 1))
    g.pivot("body", (X, Y, 36))
    g.on("right_arm")
    ax = X - 24
    g.ellipsoid((ax + 1, Y, 68), (9, 9, 9), "skin")
    g.capsule((ax, Y, 66), (ax - 3, Y + 1, 49), 7.4, 6, "skin").capsule((ax - 3, Y + 1, 49), (ax - 3, Y + 5, 32), 6.8, 5, "skin")
    g.ellipsoid((ax - 3, Y + 7, 28), (6, 6.4, 5.6), "skin")
    for i in range(4):
        g.ellipsoid((ax - 3, Y + 4 - i * .7, 36 + i * 2.6), (7, 7, 1.5), "gold" if i in (0, 3) else "iron")
    for t in (-4, -1.4, 1.2, 3.8):
        g.capsule((ax - 3 + t, Y + 11, 25.5), (ax - 3 + t, Y + 12.5, 22), 1.4, .9, "nail")
    g.pivot("right_arm", (ax + 1, Y, 68))
    g.on("head")
    hy, hz = Y + 6, 84
    g.capsule((X, Y, 74), (X, Y + 4, 80), 8.6, 7, "skin")
    g.ellipsoid((X, hy, hz), (8.2, 8.4, 8.4), "skin").ellipsoid((X, hy + 4, hz - 5), (6.8, 5.6, 4.6), "skin")
    g.capsule((X - 6.4, hy + 6.4, hz + 2.6), (X, hy + 8.4, hz + 1.2), 1.9, 1.6, "skin")
    g.ellipsoid((X, hy + 9, hz - 1.6), (1.9, 1.8, 2), "skin")
    g.slab((X, hy + 9.4, hz - 5.6), (8, 2.4, 1.2), 0, "mouth")
    g.capsule((X - 3.4, hy + 9.6, hz - 6), (X - 4.2, hy + 11, hz - .8), 1.4, .5, "tooth")
    g.tube([(X - 5, hy + 3.4, hz + 6), (X - 8.4, hy + 6.4, hz + 11), (X - 9.8, hy + 6, hz + 18), (X - 8.2, hy + 3, hz + 25)], [2.9, 2.5, 1.8, .4], "horn")
    g.paint(lambda a, b, c: c > hz + 17, "horn_tip", ("head",))
    g.ellipsoid((X, hy - 2.6, hz + 2), (9, 7.4, 8.4), "hair", over=False)
    for i in range(12):
        a = math.radians(70 + i * 20)
        c = (X - math.cos(a) * 7, hy - 3 - abs(math.sin(a)) * 3.6, hz + 5 - i % 3 * 2)
        g.cone(c, (c[0] + (c[0] - X) * .9, c[1] - 9, c[2] - 8 - 9 * noise(i)), 3, "hair", over=False)
    g.pivot("head", (X, Y + 2, 76))
    g.mirror_x()
    eyes(g, X, hz - .4, 2)
    return g, {"skin": [(118, 34, 28), (142, 44, 34), (166, 58, 42), (190, 78, 56)], "nail": [(44, 34, 32), (64, 50, 46)], "wrap": [(170, 150, 118), (196, 178, 144)],
               "hide": [(120, 86, 48), (146, 108, 62), (172, 132, 80)], "hide_dark": [(56, 40, 28), (74, 54, 36)], "rope": [(196, 178, 140), (222, 206, 170)],
               "gold": GOLD, "iron": [(60, 60, 66), (84, 84, 92), (112, 112, 120)], "horn": [(38, 28, 26), (58, 44, 38), (84, 66, 54)], "horn_tip": HORN_TIP,
               "hair": [(22, 18, 22), (34, 28, 34), (50, 42, 48)], "mouth": [(48, 12, 14)], "tooth": [(240, 232, 208)], "eye_glow": [(255, 226, 90)]}


def of(make, vpb, height, tail=True, wings=False, darker=None):
    def grid():
        return make()[0]
    pal = make()[1]
    if darker:
        pal = {**pal, **darker}
    parents = {**({"tail": "body"} if tail else {}), **({"wing_right": "body", "wing_left": "body"} if wings else {})}
    return dict(vpb=vpb, hitbox=(0.9, height), grid=grid, palettes=pal, parents=parents)


MODELS = {**{f"beast_{k}": of(beast(k), 38, 2.3) for k in BEAST},
          "dragon_mode": of(dragon, 33, 2.9, wings=True),
          "ogre_berserker": of(berserker, 41, 2.25, tail=False),
          "mad_ogre": of(berserker, 41, 2.25, tail=False, darker={
              "skin": [(44, 26, 40), (58, 34, 50), (74, 44, 62), (94, 58, 78)], "hair": [(120, 112, 120), (150, 142, 148), (182, 174, 178)],
              "eye_glow": [(255, 60, 40)]})}
