"""Kobold (doc 11): a small dog-folk merchant, 1.3 blocks - a shiba-like head (pricked ears, cream muzzle and cheeks,
black nose, dark bright eyes), russet fur, a teal travelling tunic with a gold-trimmed hem, a red neck scarf, a belt
with a pouch and a satchel strap across the chest, digitigrade legs on padded paws, a curled bushy tail.
High Kobold, 1.6 blocks: a master of the trade roads - a silver-grey coat and a long mane, a wide feathered hat, an indigo coat
over the tunic with a fur collar and gold clasps.
Sculpt units are voxels (40 a block); x 0..28 (its right at low x), y front at high y, z up."""
from sculpt import Grid

CX, CY = 14, 14


def kobold(high=False):
    g = Grid(28, 30, 62, seed=5) if high else Grid(28, 30, 54, seed=3)
    # ---- legs: thigh, a backward-bent hock (digitigrade), paw ----
    g.on("right_leg")
    x = CX - 3.6
    g.capsule((x, CY, 19), (x, CY + 1.5, 12), 3.4, 2.6, "fur")             # thigh
    g.capsule((x, CY + 1.5, 12), (x, CY - 1.2, 5), 2.4, 1.8, "fur")        # shank, back to the hock
    g.capsule((x, CY - 1.2, 5), (x, CY + 0.5, 2), 1.8, 1.7, "fur")         # the raised heel
    g.ellipsoid((x, CY + 2.2, 1.5), (2.4, 3.4, 1.6), "cream")               # paw
    for t in (-1.2, 0, 1.2):
        g.put((x + t, CY + 5.2, 0.5), "pad")
    g.pivot("right_leg", (x, CY, 18))

    # ---- body: a small barrel of a chest under the tunic, the belly cream ----
    g.on("body")
    g.ellipsoid((CX, CY, 25), (6.2, 4.6, 8.5), "fur")                       # torso
    g.ellipsoid((CX, CY + 0.6, 28), (6.6, 4.6, 5.5), "fur")                 # chest
    g.ellipsoid((CX, CY + 1.2, 25), (3.8, 3.6, 6.5), "cream")               # chest ruff / belly
    # tunic: a shell over the torso from the shoulders to mid-thigh, flaring a little at the hem
    g.ellipsoid((CX, CY, 26), (6.9, 5.3, 8.6), "tunic")
    g.capsule((CX, CY, 21), (CX, CY, 14.5), 6.6, 7.4, "tunic", over=False, squash=(1, 0.8, 1))
    g.paint(lambda px, py, pz: pz > 26 and py > CY + 2.5 and abs(px - CX) < (pz - 26) * 0.75, "cream", bones=("body",))   # the V neck
    g.carve(lambda px, py, pz: pz < 18 and abs(px - CX) < 1.0 and py > CY + 2)          # the front slit of the skirt
    g.paint(lambda px, py, pz: 14 <= pz < 15.5 and abs(px - CX) > 0.8, "trim", bones=("body",))
    g.paint(lambda px, py, pz: 18.6 <= pz < 26 and abs(px - CX) <= 0.6 and py > CY + 3.5, "trim", bones=("body",))     # the placket
    g.slab((CX, CY, 20.3), (14.5, 11.5, 1.6), 0, "leather")                # belt
    g.slab((CX, CY + 5.6, 20.3), (2.2, 0.8, 2.2), 0, "gold")               # buckle
    # scarf: a ring at the neck, the knot and tail hanging at the front
    g.capsule((CX - 4.5, CY + 0.5, 33), (CX + 4.5, CY + 0.5, 33), 3.3, 3.3, "scarf", squash=(1, 1.35, 0.7))
    g.ellipsoid((CX - 2, CY + 4.6, 31.5), (1.6, 1.2, 1.6), "scarf")
    g.slab((CX - 2.6, CY + 5.0, 28.6), (2.2, 1.0, 4.6), 0, "scarf", roll=-12)
    if high:                                                                # a long coat, open in front, gold at its edge; a fur collar
        g.capsule((CX, CY - 0.6, 31), (CX, CY - 1.0, 8.5), 6.6, 8.4, "coat", over=False, squash=(1.05, 0.85, 1))
        g.carve(lambda px, py, pz: pz < 7.5, bones=("body",))
        g.carve(lambda px, py, pz: py > CY + 1.5 and abs(px - CX) < 7.5 - (pz - 8) * 0.12 and pz < 30 and
                g.mat.get((int(px), int(py), int(pz)), "") == "coat", bones=("body",))
        g.paint(lambda px, py, pz: 7.5 <= pz < 9.2 and g.mat.get((int(px), int(py), int(pz)), "") == "coat", "trim", bones=("body",))
        g.capsule((CX - 6.0, CY - 1.4, 33), (CX - 1, CY - 4.6, 33.4), 2.6, 2.8, "cream", squash=(1, 1, 0.9))
        g.ellipsoid((CX - 3.0, CY + 5.4, 30.0), (1.1, 0.9, 1.1), "gold")
    g.pivot("body", (CX, CY, 20))

    # ---- arms: short, fur to the elbow under a sleeve, cream-tipped paws ----
    g.on("right_arm")
    ax = CX - 7.4
    g.capsule((ax + 0.8, CY, 30.5), (ax - 0.2, CY + 0.6, 23.5), 2.6, 2.2, "tunic")
    g.capsule((ax - 0.2, CY + 0.6, 23.5), (ax - 0.5, CY + 1.4, 17.5), 2.0, 1.8, "fur")
    g.ellipsoid((ax - 0.5, CY + 1.6, 16.2), (2.1, 2.1, 2.2), "cream")      # paw
    g.paint(lambda px, py, pz: 22.6 <= pz < 23.8, "trim", bones=("right_arm",))                      # cuff
    if high:
        g.capsule((ax + 0.6, CY, 31), (ax - 0.4, CY + 0.7, 21.5), 3.1, 2.7, "coat")
        g.paint(lambda px, py, pz: 19.5 < pz < 21, "trim", bones=("right_arm",))
    g.pivot("right_arm", (ax + 0.5, CY, 30))

    # ---- head: a round skull, cheek ruffs, the muzzle, pricked ears ----
    g.on("head")
    hz = 41.5
    g.ellipsoid((CX, CY, hz), (7.0, 6.6, 6.6), "fur")                        # skull
    g.ellipsoid((CX - 3.6, CY + 1.6, hz - 2.6), (3.2, 3.6, 3.0), "cream")    # cheek ruff
    g.capsule((CX, CY + 4, hz - 2.2), (CX, CY + 10.5, hz - 3.2), 3.4, 2.3, "fur", squash=(1, 1, 0.85))   # muzzle
    g.paint(lambda px, py, pz: pz < hz - 2.4 and py > CY + 3.2, "cream", bones=("head",))     # the muzzle's underside, chin
    g.paint(lambda px, py, pz: pz < hz - 0.5 and py > CY + 5.4 and abs(px - CX) > 1.2, "cream", bones=("head",))
    g.ellipsoid((CX, CY + 11.2, hz - 2.0), (2.0, 1.2, 1.5), "nose")
    g.capsule((CX - 1.5, CY + 6.5, hz + 3.2), (CX - 1.5, CY + 10, hz - 0.5), 0.9, 0.6, "fur_dark", over=False)
    # ears: thick triangles up and a little out, a cream inside
    for i in range(9):
        t = i / 8
        g.slab((CX - 4.4 - 1.0 * t, CY - 0.6, hz + 5 + 6 * t), (4.4 * (1 - t) + 0.9, 2.4 * (1 - 0.4 * t), 1.4), -8, "fur_dark", roll=-14)
    g.paint(lambda px, py, pz: pz > hz + 5.3 and py > CY + 0.1 and abs(px - CX) > 3.4 and abs(px - CX) < 5.6 and pz < hz + 9.5, "ear", bones=("head",))
    if high:                                                                # a mane down the neck, a broad travelling hat between the ears
        g.capsule((CX, CY - 3.6, hz + 1), (CX, CY - 5.2, 31), 5.6, 4.0, "cream", over=False, squash=(1.05, 0.8, 1))
        g.ellipsoid((CX, CY, hz + 6.6), (8.4, 8.4, 1.1), "coat")
        g.ellipsoid((CX, CY - 0.4, hz + 8.6), (4.6, 4.6, 4.0), "coat")
        g.paint(lambda px, py, pz: hz + 7.6 < pz < hz + 9.0 and abs(px - CX) < 5 and abs(py - CY) < 6 and
                g.mat.get((int(px), int(py), int(pz)), "") == "coat", "trim", bones=("head",))
    g.pivot("head", (CX, CY, 34))
    g.mirror_x()

    # ---- after the mirror: what isn't symmetric ----
    g.on("body")
    # satchel strap from the right shoulder to the left hip, the satchel on the left hip
    for i in range(16):
        t = i / 15
        g.slab((CX - 5 + 10 * t, CY + 5.0 - 0.6 * abs(t - 0.5), 31 - 10 * t), (1.6, 0.9, 1.6), 0, "leather")
        g.slab((CX - 5 + 10 * t, CY - 5.0 + 0.6 * abs(t - 0.5), 31 - 10 * t), (1.6, 0.9, 1.6), 0, "leather")
    g.slab((CX + 6.2, CY - 0.5, 18.2), (2.6, 6.6, 5.4), 0, "leather")       # satchel
    g.slab((CX + 6.4, CY - 0.5, 20.0), (2.4, 6.9, 2.0), 0, "leather_dark") # its flap
    g.put((CX + 7.5, CY - 0.5, 19), "gold")
    # tail: up from the base of the spine, curling over toward the left
    g.on("tail")
    g.tube([(CX, CY - 4.5, 19), (CX, CY - 8, 21.5), (CX + 0.5, CY - 9.5, 26), (CX + 1.8, CY - 8, 29), (CX + 3, CY - 5.5, 28.5)],
           [2.2, 3.0, 3.2, 2.8, 1.6], "fur")
    g.paint(lambda px, py, pz: (px - CX - 3) ** 2 + (py - CY + 5.5) ** 2 + (pz - 28.5) ** 2 < 7, "cream", bones=("tail",))   # the tip
    g.pivot("tail", (CX, CY - 4.5, 19.5))

    if high:                                                                # the hat's feather
        g.on("head").tube([(CX + 4.4, CY - 0.6, hz + 8.4), (CX + 6.4, CY - 3.4, hz + 12.0), (CX + 6.6, CY - 7.6, hz + 13.6), (CX + 5.6, CY - 11.0, hz + 12.4)],
                          [1.0, 1.4, 1.4, 0.5], "scarf", squash=(0.6, 1, 1))

    # face: eyes set into the brow above the muzzle, a mouth line
    g.on("head")
    for x in (CX - 4.2, CX - 3.2, CX - 2.2, CX + 2, CX + 3, CX + 4):       # 3 x 3 voxels: they read at a distance
        for z in (hz - 0.6, hz + 0.4, hz + 1.4):
            g.front(x, z, "eye", depth=1, bones=("head",))
    for x in (CX - 3.2, CX + 3):
        g.front(x, hz + 1.4, "eye_shine", bones=("head",))
    for x in (CX - 1.2, CX, CX + 1):
        g.front(x, hz - 3.6, "mouth", bones=("head",))
    return g


SPECIES_PAL = {
    "fur": [(112, 56, 26), (138, 72, 32), (164, 90, 40), (186, 108, 50), (204, 126, 62), (218, 146, 80)],
    "fur_dark": [(92, 46, 22), (112, 58, 28), (134, 72, 34)],
    "cream": [(196, 168, 132), (214, 190, 154), (230, 210, 178), (242, 228, 202)],
    "ear": [(210, 150, 130), (226, 170, 150)],
    "nose": [(26, 20, 20), (40, 32, 32), (58, 48, 48)],
    "eye": [(22, 16, 14)],
    "eye_shine": [(232, 226, 210)],
    "mouth": [(70, 36, 26)],
    "pad": [(70, 44, 40)],
    "tunic": [(26, 64, 68), (34, 82, 84), (44, 100, 100), (56, 118, 114), (68, 134, 126)],
    "trim": [(150, 112, 40), (184, 142, 56), (212, 172, 76)],
    "gold": [(196, 150, 50), (232, 192, 88)],
    "scarf": [(120, 30, 28), (148, 40, 34), (172, 52, 42), (192, 66, 50)],
    "leather": [(70, 44, 26), (88, 56, 32), (104, 68, 40), (118, 80, 48)],
    "leather_dark": [(54, 34, 20), (68, 44, 26), (82, 54, 32)],
}

HIGH_PAL = {**SPECIES_PAL,
            "fur": [(74, 78, 88), (94, 98, 110), (116, 120, 132), (140, 144, 156), (164, 168, 178), (190, 194, 202)],
            "fur_dark": [(52, 56, 66), (66, 70, 82), (82, 86, 98)],
            "cream": [(196, 196, 200), (214, 214, 216), (232, 232, 232), (246, 246, 244)],
            "coat": [(30, 28, 70), (40, 38, 92), (52, 50, 114), (66, 64, 136), (84, 82, 158)],
            "eye": [(20, 60, 110)]}

MODELS = {
    "kobold": dict(vpb=40, hitbox=(0.5, 1.3), grid=kobold, palettes=SPECIES_PAL,
                   parents={"tail": "body"}),
    "high_kobold": dict(vpb=33, hitbox=(0.5, 1.6), grid=lambda: kobold(True), palettes=HIGH_PAL, parents={"tail": "body"}),
}
