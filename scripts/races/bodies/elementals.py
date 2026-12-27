"""Elementals (doc 11): spirit beings, one body for each of Tensura's seven elements - a figure from the waist up that
trails into a wisp instead of legs, floats, looks out of glowing eyes, with fragments of its element orbiting it (the
shards bone) and a crown that only an Elemental Lord wears (the crown bone; the renderer hides it otherwise). Sculpted
at a medium elemental's size (1.7 blocks floating; ElementalEntity scales the others by stage).
  flame - an ember-dark body cracked with fire, a mane of layered flame tongues, flames off shoulders and tail, embers
  water - a clear blue body (see-through), a wave of hair swept back, foam at the edges, droplets orbiting
  wind - a pale green body wound with gusting ribbons, a spiral tail, leaves orbiting
  earth - a heavy stone body, boulder shoulders with a crystal, a slab ridge down the back, moss, amber seams, rocks
  space - a deep indigo body specked with stars, a nebula mane, a broken ring orbiting
  light - a white-gold radiant body, a halo behind the head, motes orbiting
  darkness - a shadow body in a hooded, tattered shroud, horns of shadow, violet eyes, dark orbs orbiting
Sculpt units are voxels (32 a block); x across (its right at low x), y front at high y, z up from the ground."""
import math

from sculpt import Grid, noise

CX, CY = 30, 22


def figure(g, body, bulk=1.0, arm=1.0):
    """The shared spirit figure (right half): head, chest, arms flowing wider to the hands, a waist narrowing into a
    tail that curls back and down, all of material `body`."""
    g.on("body")
    g.ellipsoid((CX, CY, 38), (5.6 * bulk, 3.7 * bulk, 5.2), body)
    g.ellipsoid((CX - 2.6 * bulk, CY + 1.6, 39.5), (2.8 * bulk, 2.4, 2.6), body)
    g.capsule((CX, CY, 34), (CX, CY, 28.5), 4.6 * bulk, 3.2 * bulk, body, squash=(1, 0.8, 1))
    g.capsule((CX, CY, 43), (CX, CY + 0.4, 45.5), 1.8, 1.7, body)
    g.pivot("body", (CX, CY, 30))
    g.on("tail")
    g.tube([(CX, CY, 29), (CX, CY - 0.6, 23), (CX, CY - 2.4, 17), (CX, CY - 5.2, 13), (CX, CY - 8.6, 11.4), (CX, CY - 11.4, 12.4)],
           [3.4 * bulk, 3.0 * bulk, 2.5, 1.9, 1.3, 0.6], body, squash=(1, 0.85, 1))
    g.pivot("tail", (CX, CY, 29))
    g.on("right_arm")
    ax = CX - 6.8 * bulk
    g.ellipsoid((ax, CY, 41.2), (2.6 * bulk, 2.6, 2.4), body)
    g.capsule((ax - 0.4, CY, 40.5), (ax - 1.4, CY + 0.6, 34.0), 1.7 * bulk, 1.5 * bulk, body)
    g.capsule((ax - 1.4, CY + 0.6, 34.0), (ax - 2.0, CY + 1.4, 27.6), 1.5 * bulk, 2.1 * arm, body)
    g.ellipsoid((ax - 2.0, CY + 1.6, 26.4), (1.6 * arm, 1.6, 2.0), body)
    g.pivot("right_arm", (ax, CY, 41))
    g.on("head")
    g.ellipsoid((CX, CY + 0.4, 50), (4.4, 4.4, 4.8), body)
    g.ellipsoid((CX, CY + 1.6, 47.8), (3.0, 3.2, 2.6), body)
    g.pivot("head", (CX, CY, 45))
    # the crown (a lord's): a band and five tines
    g.on("crown")
    g.capsule((CX - 3.6, CY + 0.4, 54.4), (CX + 3.6, CY + 0.4, 54.4), 1.0, 1.0, "crown_glow", squash=(1, 4.0, 1))
    g.carve(lambda x, y, z: (x - CX) ** 2 + (y - CY - 0.4) ** 2 < 9.5, bones=("crown",))
    for dx, h in ((0, 5.0), (2.6, 3.8), (3.8, 2.6)):
        g.cone((CX - dx, CY + 0.4 + (3.6 if dx < 1 else 2.6 - dx * 0.2), 55), (CX - dx * 1.1, CY + 0.6 + (3.6 if dx < 1 else 2.6 - dx * 0.2), 55 + h), 1.0, "crown_glow")
    g.pivot("crown", (CX, CY, 54))


def eyes(g, mat, wide=1.0):
    """Two almond eyes, set in, after the mirror."""
    for x0 in (CX - 2.6 * wide, CX - 1.6 * wide, CX + 1.4 * wide, CX + 2.4 * wide):
        for z in (50.0, 51.0):
            g.front(x0, z, mat, depth=1, bones=("head",))
    for x0 in (CX - 3.4 * wide, CX + 3.2 * wide):
        g.front(x0, 51.0, mat, depth=1, bones=("head",))


def orbit(g, n, r, z, piece):
    """n fragments of the element round the body (bone shards), each piece(x, y, z, i) at its place."""
    g.on("shards")
    for i in range(n):
        a = 2 * math.pi * i / n + 0.3
        piece(CX + r * math.cos(a), CY + r * math.sin(a), z + 2.0 * math.sin(3 * a), i)
    g.pivot("shards", (CX, CY, z))


def veins(g, mat, of, width=0.16, scale=1.0, bones=None):
    """Glowing seams through a material: where a smooth wave field crosses zero - long, wandering cracks rather than
    speckle."""
    for p, m in list(g.mat.items()):
        if m.partition("#")[0] == of and (bones is None or g.bone[p] in bones):
            x, y, z = (v / g.k / scale for v in p)
            v = math.sin(x * 0.55 + 2.2 * math.sin(z * 0.21)) + math.sin(z * 0.42 + y * 0.35 + 1.3 * math.sin(x * 0.3))
            if abs(v) < width:
                g.mat[p] = mat


def flame():
    g = Grid(60, 44, 70, seed=41)
    figure(g, "ember")
    g.on("head")
    # the mane: three layers of flat flame tongues, short at the brow, tallest behind, all licking up and back
    layers = (((0.0, 2.2, 5.5), (2.4, 2.0, 4.6), (4.2, 1.2, 3.6)),
              ((1.2, -0.4, 9.0), (3.4, -0.6, 7.6), (5.0, -1.0, 5.6)),
              ((0.0, -2.8, 12.0), (2.2, -3.0, 10.6), (4.2, -3.2, 8.0)))
    for li, layer in enumerate(layers):
        for ti, (dx, dy, h) in enumerate(layer):
            lean = -1.6 - li * 1.4
            out = 0.15 * dx
            g.tube([(CX - dx, CY + dy, 51.5), (CX - dx - out * 2, CY + dy + lean * 0.4, 51.5 + h * 0.45),
                    (CX - dx - out * 4 + 0.6, CY + dy + lean * 0.9, 51.5 + h * 0.8), (CX - dx - out * 5 - 0.4, CY + dy + lean * 1.2, 51.5 + h)],
                   [2.3 - li * 0.2, 1.9, 1.1, 0.35], f"flame_glow#{li}{ti}", squash=(0.75, 1, 1))
    g.on("tail")
    g.tube([(CX, CY - 2.4, 17), (CX - 2.4, CY - 5, 12), (CX - 1.4, CY - 8, 8), (CX - 3.0, CY - 10, 5.6)], [1.6, 1.4, 0.9, 0.4], "flame_glow#t")
    g.on("right_arm")                                          # flames off the shoulder and the forearm
    g.tube([(CX - 7.2, CY - 0.6, 43), (CX - 8.6, CY - 2.0, 46.8), (CX - 10.2, CY - 3.4, 49.6)], [2.0, 1.2, 0.35], "flame_glow#s")
    g.tube([(CX - 8.6, CY - 0.6, 31), (CX - 10.6, CY - 2.4, 33.4), (CX - 11.4, CY - 3.6, 36.6)], [1.4, 0.9, 0.3], "flame_glow#f")
    orbit(g, 5, 12, 30, lambda x, y, z, i: (g.ellipsoid((x, y, z), (1.1, 1.1, 1.3), "flame_hot_glow"),
                                            g.cone((x, y, z + 0.8), (x, y - 0.6, z + 3.4), 0.9, "flame_glow")))
    g.mirror_x()
    veins(g, "flame_glow", "ember", 0.22)
    for p, m in list(g.mat.items()):                           # hotter (yellow) toward the tips of the flames
        if m.startswith("flame_glow") and g.bone[p] == "head" and p[2] > 59 * g.k:
            g.mat[p] = "flame_hot_glow"
    eyes(g, "eye_glow")
    return g


def water():
    g = Grid(60, 48, 66, seed=42)
    figure(g, "water")
    g.on("head")
    g.tube([(CX, CY + 1.0, 54.4), (CX, CY - 2.6, 55.4), (CX, CY - 6.6, 52.4), (CX, CY - 9.4, 47.0), (CX, CY - 9.0, 41.6), (CX, CY - 11.6, 38.4)],
           [3.6, 4.4, 4.0, 3.2, 2.2, 1.0], "water", squash=(1.25, 1, 1))
    g.lines([((CX - 2, CY - 2.6, 56.6), (CX - 2, CY - 9.6, 48.6))], "foam", r=0.9, bones=("head",))
    g.on("right_arm")
    g.tube([(CX - 8.8, CY + 1.4, 28.4), (CX - 10.4, CY - 0.6, 25.4), (CX - 9.8, CY - 2.4, 22.8)], [1.6, 1.1, 0.5], "water")
    orbit(g, 6, 11, 30, lambda x, y, z, i: (g.ellipsoid((x, y, z), (1.1, 1.1, 1.3), "water"),
                                            g.cone((x, y, z + 0.8), (x, y, z + 3.0), 0.9, "water")))
    g.mirror_x()
    g.outline("foam", "water")                                 # a bright skin where it meets the air ...
    for p, m in list(g.mat.items()):                           # ... thinned to the crests (upward faces)
        if m == "foam" and (p[0], p[1], p[2] + 1) in g.mat:
            g.mat[p] = "water_skin"
    eyes(g, "eye_glow")
    return g


def wind():
    g = Grid(60, 48, 66, seed=43)
    figure(g, "wind", bulk=0.9)
    g.on("head")
    for dx, dz in ((0.0, 0.0), (2.6, -1.4), (3.8, -3.2)):
        g.tube([(CX - dx, CY + 0.8, 53.4 + dz), (CX - dx * 1.2, CY - 4.4, 54.6 + dz), (CX - dx * 1.5, CY - 9.6, 51.6 + dz),
                (CX - dx * 1.7, CY - 13.0, 53.6 + dz)], [2.0, 1.5, 0.9, 0.4], "wind")
    g.on("body")
    pts = [(CX + 8.4 * math.cos(t * 0.55), CY + 6.0 * math.sin(t * 0.55), 12 + t * 1.4) for t in range(22)]
    g.tube(pts, [0.75] * len(pts), "gust_glow")                # a gust ribbon wound up round the body
    g.on("tail")
    pts = [(CX + 3.4 * math.cos(t * 0.8), CY - 4 + 2.6 * math.sin(t * 0.8), 21 - t * 1.0) for t in range(14)]
    g.tube(pts, [1.4 - t * 0.07 for t in range(14)], "wind")
    orbit(g, 5, 12.5, 32, lambda x, y, z, i: g.slab((x, y, z), (3.0, 1.0, 1.6), 30, f"leaf#{i}", yaw=i * 40, roll=20))
    g.mirror_x()
    eyes(g, "eye_glow")
    return g


def earth():
    g = Grid(60, 48, 66, seed=44)
    figure(g, "stone", bulk=1.2, arm=1.5)
    g.on("right_arm")
    g.ellipsoid((CX - 8.8, CY - 0.4, 44.0), (4.4, 4.2, 3.6), "stone#boulder")
    g.cone((CX - 10.0, CY - 1.0, 46.0), (CX - 12.6, CY - 2.0, 50.6), 1.8, "crystal")         # a crystal out of the shoulder
    g.ellipsoid((CX - 9.6, CY + 1.6, 26.0), (3.0, 3.0, 3.0), "stone#fist")
    g.on("body")
    for i, (dx, dy, z, r) in enumerate(((2.6, 2.8, 37.0, 2.4), (4.2, 2.0, 32.4, 1.8), (1.0, -3.0, 40.6, 2.8))):
        g.ellipsoid((CX - dx, CY + dy, z), (r, r * 0.9, r), f"stone#plate{i}")
    for i, (dx, z, h) in enumerate(((1.6, 42, 6), (3.6, 39, 4.6), (2.0, 35, 3.6))):           # a ridge of slabs down the back
        g.slab((CX - dx, CY - 4.0, z + h * 0.3), (2.0, 2.6, h), 25, f"stone#ridge{i}", roll=-14)
    g.on("head")
    g.ellipsoid((CX, CY + 0.6, 53.0), (4.4, 3.8, 2.0), "stone#brow")
    g.cone((CX - 3.2, CY - 0.6, 53.4), (CX - 5.0, CY - 2.4, 57.6), 1.4, "stone#horn")
    orbit(g, 4, 13, 28, lambda x, y, z, i: g.ellipsoid((x, y, z), (1.9, 1.7, 1.6), f"stone#orb{i}"))
    g.mirror_x()
    veins(g, "seam_glow", "stone", 0.13, bones=("body", "tail"))
    for p, m in list(g.mat.items()):                           # moss in broad patches where the stone faces the sky
        if (m.startswith("stone") and (p[0], p[1], p[2] + 1) not in g.mat and g.bone[p] in ("body", "right_arm", "left_arm", "head")
                and noise(p[0] // 5, p[1] // 5, p[2] // 6) < 0.5):
            g.mat[p] = "moss"
    eyes(g, "eye_glow", 1.1)
    return g


def space():
    g = Grid(60, 48, 66, seed=45)
    figure(g, "void")
    g.on("head")
    g.ellipsoid((CX, CY - 2.6, 52.0), (5.4, 4.4, 5.6), "nebula")
    g.capsule((CX, CY - 4, 50), (CX, CY - 6.4, 38), 4.0, 1.6, "nebula", squash=(1.1, 1, 1))
    g.on("shards")
    for i in range(18):                                        # a broken ring round the waist
        a = 2 * math.pi * i / 22
        g.slab((CX + 12 * math.cos(a), CY + 12 * math.sin(a), 30 + 1.5 * math.sin(a)), (2.4, 1.2, 0.9), 0, "ring_glow", yaw=math.degrees(a) + 90)
    g.pivot("shards", (CX, CY, 30))
    g.mirror_x()
    for p, m in list(g.mat.items()):                           # stars in the dark
        if m in ("void", "nebula") and noise(*p) < 0.014:
            g.mat[p] = "star_glow"
    eyes(g, "eye_glow")
    return g


def light():
    g = Grid(60, 48, 66, seed=46)
    figure(g, "radiance")
    g.on("head")
    g.ellipsoid((CX, CY - 1.0, 52.6), (4.8, 4.0, 4.6), "radiance_glow")
    g.capsule((CX - 4.2, CY - 1.0, 51), (CX - 5.0, CY - 1.6, 43), 2.0, 1.2, "radiance_glow")
    pts = [(CX + 7.6 * math.cos(t * 2 * math.pi / 40), CY - 5.0, 51 + 7.6 * math.sin(t * 2 * math.pi / 40)) for t in range(41)]
    g.tube(pts, [0.7] * len(pts), "halo_glow")                 # the halo, square to its back
    orbit(g, 6, 11.5, 32, lambda x, y, z, i: g.ellipsoid((x, y, z), (1.0, 1.0, 1.0), "light_glow"))
    g.mirror_x()
    veins(g, "light_glow", "radiance", 0.08)
    eyes(g, "eye_glow")
    return g


def darkness():
    g = Grid(60, 50, 66, seed=47)
    figure(g, "shadow")
    g.on("head")
    g.ellipsoid((CX, CY - 1.4, 51.6), (5.6, 5.0, 5.8), "shroud")                              # a hood over the head
    g.carve(lambda x, y, z: y > CY + 1.2 and z < 54.5 and abs(x - CX) < 4.2, bones=("head",))
    g.ellipsoid((CX, CY + 0.4, 50), (4.4, 4.4, 4.8), "shadow", over=False)
    g.tube([(CX - 3.6, CY + 0.2, 55.0), (CX - 5.8, CY - 1.0, 58.6), (CX - 6.0, CY - 3.4, 61.4), (CX - 4.4, CY - 5.4, 62.0)],
           [1.4, 1.1, 0.7, 0.3], "horn")
    g.on("body")
    # a tattered shroud from the shoulders, its hem in ragged points
    pts = [(CX, 46), (CX - 8.6, 44.5), (CX - 10.4, 32), (CX - 10.8, 18)]
    for i in range(6):
        x0 = CX - 10.8 + i * 1.8
        pts.append((x0 + 0.9, 12 + 5 * (i % 2) + (2 if i == 5 else 0)))
        pts.append((x0 + 1.8, 17 + (i % 3)))
    pts.append((CX, 16))
    g.sheet(pts, CY - 5.0, "shroud", thick=1.4)
    g.on("tail")
    for dx, l in ((1.8, 7), (-1.4, 9)):                         # tatters off the tail
        g.tube([(CX - dx, CY - 4.0, 15), (CX - dx * 2, CY - 7.0, 10), (CX - dx * 2.4, CY - 9.0, 15 - l)], [1.4, 0.9, 0.4], "shroud")
    g.on("right_arm")
    g.tube([(CX - 8.8, CY + 1.4, 28.0), (CX - 9.8, CY - 1.4, 24.0), (CX - 9.0, CY - 3.0, 20.6)], [1.4, 0.9, 0.4], "shroud")
    orbit(g, 4, 12, 30, lambda x, y, z, i: (g.ellipsoid((x, y, z), (1.6, 1.6, 1.6), "orb"),
                                            g.ellipsoid((x, y + 0.9, z + 0.6), (0.6, 0.6, 0.6), "umbra_glow")))
    g.mirror_x()
    eyes(g, "eye_glow")
    return g


def pal(extra, crown):
    return {**extra, "crown_glow": crown}


GOLD = [(200, 150, 50), (232, 186, 80), (252, 222, 130)]
PALETTES = {
    "flame": pal({"ember": [(46, 14, 8), (66, 20, 10), (90, 28, 12), (116, 38, 14)],
                  "flame_glow": [(220, 70, 20), (244, 104, 30), (255, 140, 40), (255, 170, 60)],
                  "flame_hot_glow": [(255, 196, 80), (255, 224, 130), (255, 244, 190)],
                  "eye_glow": [(255, 236, 160)]}, GOLD),
    "water": pal({"water": [(30, 90, 190, 200), (44, 116, 214, 200), (64, 144, 232, 200), (96, 176, 244, 205)],
                  "water_skin": [(80, 160, 236, 215), (110, 190, 246, 215)],
                  "foam": [(200, 236, 255, 235), (230, 248, 255, 240)],
                  "eye_glow": [(200, 250, 255)]}, [(160, 220, 255), (200, 240, 255)]),
    "wind": pal({"wind": [(110, 190, 150, 210), (136, 210, 170, 210), (164, 228, 190, 215), (196, 242, 214, 220)],
                 "gust_glow": [(200, 255, 220), (230, 255, 240)],
                 "leaf": [(80, 150, 60), (106, 176, 76), (136, 200, 96)],
                 "eye_glow": [(230, 255, 240)]}, [(180, 250, 210), (220, 255, 236)]),
    "earth": pal({"stone": [(62, 52, 42), (80, 68, 54), (98, 84, 66), (118, 102, 80), (138, 120, 96)],
                  "moss": [(60, 92, 40), (76, 112, 50), (96, 132, 62)],
                  "crystal": [(200, 120, 40), (236, 166, 60), (255, 210, 120)],
                  "seam_glow": [(240, 160, 50), (255, 196, 80)],
                  "eye_glow": [(255, 210, 110)]}, GOLD),
    "space": pal({"void": [(18, 12, 44), (26, 18, 62), (36, 26, 84), (48, 36, 108)],
                  "nebula": [(70, 30, 110), (100, 44, 150), (140, 70, 190), (180, 110, 220)],
                  "star_glow": [(240, 230, 255), (255, 255, 255)],
                  "ring_glow": [(200, 120, 255), (230, 170, 255)],
                  "eye_glow": [(240, 200, 255)]}, [(210, 150, 255), (240, 200, 255)]),
    "light": pal({"radiance": [(220, 200, 150), (236, 220, 170), (248, 236, 196), (255, 248, 224)],
                  "radiance_glow": [(255, 236, 160), (255, 246, 200)],
                  "light_glow": [(255, 250, 220), (255, 255, 245)],
                  "halo_glow": [(255, 226, 120), (255, 240, 170)],
                  "eye_glow": [(255, 255, 255)]}, GOLD),
    "darkness": pal({"shadow": [(10, 6, 16), (16, 10, 26), (24, 14, 38), (34, 20, 52)],
                     "shroud": [(14, 10, 22), (22, 16, 34), (32, 22, 48), (46, 32, 66), (62, 44, 86)],
                     "horn": [(20, 14, 26), (34, 24, 44), (60, 44, 76)],
                     "orb": [(20, 10, 30), (34, 18, 50)],
                     "umbra_glow": [(150, 70, 230), (180, 110, 250)],
                     "eye_glow": [(200, 120, 255)]}, [(130, 70, 200), (170, 110, 240)]),
}
GLOSS = {"water": ("water",), "light": ("radiance",), "darkness": ("horn", "orb"), "earth": ("crystal",)}
CALM = {"flame": ("ember",), "earth": ("stone",), "darkness": ("shadow", "shroud"), "space": ("void", "nebula"), "wind": ("wind",)}
PARENTS = {"head": "body", "right_arm": "body", "left_arm": "body", "tail": "body", "crown": "head"}

MODELS = {f"elemental_{name}": dict(vpb=32, hitbox=(0.6, 1.8), grid=fn, palettes=PALETTES[name], gloss=GLOSS.get(name, ()),
                                    calm=CALM.get(name, ()), floating=True, parents=PARENTS)
          for name, fn in (("flame", flame), ("water", water), ("wind", wind), ("earth", earth), ("space", space), ("light", light),
                           ("darkness", darkness))}
