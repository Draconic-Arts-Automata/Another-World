"""Fairies (doc 11: elementals incarnated into a vessel). Pixie - Ramiris's kind: a tiny fairy (0.7 blocks), a big head
with large blue eyes, pointed ears, rose-pink hair in twin tails, a petal dress, bare legs on pointed toes, two pairs
of glassy wings that catch the light. Dryad - a tree spirit of a Dryas tree (1.9 blocks): slender, bark-skinned with a
pale heartwood face and glowing green eyes, a mane of leaves with blossoms falling down the back, a twig crown, a
leaf dress, vines round the arms, feet spreading into roots.
Later stages, each its own body: Fairy Noble (a lilac gown to the ankles, a gold circlet, sun-gold hair, larger wings
edged in gold), Fairy Queen (a white and violet court gown with a standing collar, a tall crown, silver hair to the hem,
great wings with a rim of light); Ramiris (a pixie's body in her own colours); Elder Dryad (antlers, moss on the shoulders, runes of light in darker bark), Dryad
Sovereign (a crown of blossoming antlers, silver bark, a cloak of golden leaves down to the ground).
Sculpt units are voxels (pixie 64 a block, dryad 32; a later stage fewer, so it stands taller); x across (its right at low x), y front at high y, z up."""
import math

from sculpt import Grid, wing, noise


def pixie(stage=1):
    """The fairies: 1 a pixie, 2 a noble, 3 a queen."""
    g = Grid(60, 30, 52, seed=31) if stage == 1 else Grid(76, 34, 64, seed=31 + stage)
    CX, CY = (30, 15) if stage == 1 else (38, 18)
    # ---- legs, pointed toes ----
    g.on("right_leg")
    x = CX - 1.7
    g.capsule((x, CY, 15), (x - 0.2, CY + 0.3, 7.5), 1.6, 1.2, "skin")
    g.capsule((x - 0.2, CY + 0.3, 7.5), (x - 0.3, CY - 0.2, 2.0), 1.2, 0.9, "skin")
    g.capsule((x - 0.3, CY - 0.2, 2.2), (x - 0.3, CY + 2.4, 0.4), 1.1, 0.6, "shoe")
    g.pivot("right_leg", (x, CY, 15))
    # ---- body: a bodice and a flared petal skirt ----
    g.on("body")
    g.capsule((CX, CY, 19), (CX, CY, 24.5), 2.6, 3.0, "skin", squash=(1, 0.8, 1))
    g.capsule((CX, CY, 19), (CX, CY, 24.5), 2.9, 3.3, "dress_top", squash=(1, 0.8, 1))
    hem = (11.5, 7.0, 6.2)[stage - 1]                            # a skirt to the knee, a gown to the ankle, a court gown
    wide = (6.4, 6.0, 8.0)[stage - 1]
    g.capsule((CX, CY, 20.5), (CX, CY, hem), 3.0, wide, "petal", over=False, squash=(1, 0.82, 1))
    if stage > 1:
        g.carve(lambda px, py, pz: pz < hem - 4.6, bones=("body",))
    low = hem + 0.9 if stage == 1 else hem - 4.4
    g.carve(lambda px, py, pz: pz < low + 1.3 * abs(math.sin(math.atan2(py - CY, px - CX) * 3)), bones=("body",))   # scalloped hem
    for i in range(6):                                          # each petal its own tone, a fold line between
        a0 = i * math.pi / 3
        g.paint(lambda px, py, pz, a0=a0: pz < 20 and (math.atan2(py - CY, px - CX) - a0) % (2 * math.pi) < math.pi / 3,
                f"petal#{i % 3}", bones=("body",))
    g.paint(lambda px, py, pz: 19.6 < pz < 20.6, "sash", bones=("body",))
    if stage > 1:                                               # a gold hem, a line of gold down the front
        g.paint(lambda px, py, pz: low + 1.2 < pz < low + 2.4, "sash", bones=("body",))
        g.paint(lambda px, py, pz: pz < 20 and py > CY and abs(px - CX) < 0.7, "sash", bones=("body",))
    if stage == 3:                                              # a standing collar behind the head, a jewel at the neck
        for i in range(7):
            a = math.radians(i * 15)
            g.slab((CX - 4.6 * math.sin(a), CY - 3.6 * math.cos(a) - 0.4, 27.6), (1.8, 0.9, 4.4 - i * 0.25), 14, "collar", yaw=math.degrees(a))
        g.ellipsoid((CX, CY + 2.4, 24.8), (0.9, 0.9, 1.1), "jewel_glow")
    g.capsule((CX, CY, 24.5), (CX, CY, 27), 1.2, 1.1, "skin")
    g.pivot("body", (CX, CY, 15))
    # ---- arms ----
    g.on("right_arm")
    g.capsule((CX - 3.6, CY, 24.2), (CX - 4.6, CY + 0.6, 16.8), 1.15, 0.9, "skin")
    g.ellipsoid((CX - 3.5, CY, 24.0), (1.6, 1.6, 1.4), "dress_top")         # a puff sleeve
    if stage == 3:                                              # long sleeves, open at the wrist
        g.capsule((CX - 3.8, CY, 23.4), (CX - 4.8, CY + 0.4, 17.4), 1.3, 2.0, "dress_top", over=False)
    g.pivot("right_arm", (CX - 3.4, CY, 24.2))
    # ---- head: big, round, hair over the back and top, twin tails, pointed ears ----
    g.on("head")
    hz = 33
    g.ellipsoid((CX, CY - 0.6, hz + 0.6), (6.6, 6.2, 6.6), "hair")
    g.ellipsoid((CX, CY + 0.6, hz - 0.4), (5.8, 5.6, 6.0), "skin")
    g.ellipsoid((CX, CY + 2.6, hz + 4.6), (5.6, 3.2, 1.9), "hair")          # bangs
    g.carve(lambda px, py, pz: py > CY + 4.4 and pz < hz + 3.2 and pz > hz - 6 and abs(px - CX) < 5.2 and
            g.mat.get((int(px), int(py), int(pz))) == "hair", bones=("head",))
    if stage > 1:                                               # loose down the back, for the queen to the hem
        end = 19 if stage == 2 else 9
        g.capsule((CX, CY - 3.4, hz - 1), (CX, CY - 5.0, end), 5.0, 2.6 if stage == 2 else 3.4, "hair", squash=(1.1, 0.6, 1), over=False)
        g.tube([(CX - 5.6, CY + 0.6, hz + 3.0), (CX - 6.4, CY + 1.0, hz - 3.0), (CX - 5.6, CY + 1.2, hz - 8.0)], [1.6, 1.4, 0.7], "hair")
        for i in range(8 if stage == 2 else 10):                # a circlet; the queen's crown, its points tallest in front
            a = math.radians(i * 180 / (7 if stage == 2 else 9))
            px, py = CX - 6.0 * math.sin(a), CY + 0.4 + 5.6 * math.cos(a)
            h = 1.2 if stage == 2 else (2.0 + 4.4 * max(0.0, math.cos(a)) if i % 2 == 0 else 1.6)
            g.capsule((px, py, hz + 4.6), (px * 1.0, py, hz + 4.6 + h), 0.9, 0.45 if stage == 3 else 0.8, "crown")
        g.ellipsoid((CX, CY + 6.2, hz + 5.2), (1.0, 0.9, 1.2), "jewel_glow")
    if stage == 1:
        g.tube([(CX - 5.4, CY - 1.0, hz + 4.0), (CX - 8.4, CY - 1.6, hz + 2.0), (CX - 9.4, CY - 1.0, hz - 3.0),
                (CX - 8.6, CY - 0.4, hz - 8.0), (CX - 9.8, CY - 0.6, hz - 11.0)], [2.0, 2.3, 2.0, 1.5, 0.8], "hair")    # twin tail
        g.ellipsoid((CX - 6.2, CY - 0.6, hz + 4.2), (1.3, 1.3, 1.3), "ribbon")
    g.cone((CX - 5.8, CY + 0.4, hz - 0.4), (CX - 9.0, CY - 0.6, hz + 2.2), 1.2, "skin")     # pointed ear
    g.pivot("head", (CX, CY, 26.5))
    # ---- wings: an upper pair rising, a lower pair falling, glassy with bright veins ----
    wy = CY - (4 if stage == 1 else 6.4)                        # behind the hair
    wing(g, "wing_right", (CX - 1.2, 25.5), (19, 24, 29)[stage - 1], (12, 14, 17)[stage - 1], -7, wy, mat="wing", vein="wing_vein")
    wing(g, "wing_right_low", (CX - 1.2, 23.0), (14, 17, 21)[stage - 1], (9, 11, 13)[stage - 1], 7, wy - 0.6, low=True, mat="wing", vein="wing_vein")
    if stage > 1:
        for p in [p for p, m in g.mat.items() if m == "wing_vein" and any((p[0] + dx, p[1], p[2] + dz) not in g.mat
                                                                          for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))]:
            g.mat[p] = "wing_rim" if stage == 2 else "wing_rim_glow"
    g.mirror_x()
    # ---- after the mirror: the face, a flower in the hair ----
    g.on("head")
    for x0 in (CX - 4.4, CX + 1.4):                            # big eyes, 4 x 5 voxels, a dark lash line on top
        for dx in (0, 1, 2, 3):
            for z in (hz - 2.4, hz - 1.4, hz - 0.4, hz + 0.6, hz + 1.6):
                g.front(x0 + dx, z, "eye" if z < hz + 1 else "eye_dark", bones=("head",))
            g.front(x0 + dx, hz - 2.4, "eye_light", bones=("head",))
        for dx, z in ((1, hz + 0.6), (2, hz + 0.6), (1, hz - 0.4)):
            g.front(x0 + (dx if x0 < CX else 3 - dx), z, "eye_shine", bones=("head",))
        g.front(x0 + (0 if x0 < CX else 3), hz - 3.6, "blush", bones=("head",))
    for x0 in (CX - 0.5, CX + 0.5):
        g.front(x0, hz - 3.8, "mouth", bones=("head",))
    if stage == 1:
        g.ellipsoid((CX + 4.4, CY + 1.4, hz + 5.2), (1.6, 1.2, 1.6), "flower")
        g.put((CX + 4.4, CY + 2.6, hz + 5.2), "flower_heart")
    return g


def dryad(stage=1):
    """The dryads: 1 a dryad, 2 an elder, 3 a sovereign."""
    g = Grid(40, 30, 66, seed=32) if stage == 1 else Grid(56, 36, 84, seed=32 + stage * 10)
    CX, CY = (20, 15) if stage == 1 else (28, 18)
    # ---- legs ending in roots ----
    g.on("right_leg")
    x = CX - 2.6
    g.capsule((x, CY, 31), (x - 0.2, CY + 0.4, 17), 2.5, 1.8, "bark")
    g.capsule((x - 0.2, CY + 0.4, 17), (x - 0.3, CY - 0.2, 3.5), 1.9, 1.3, "bark")
    for a in (-60, -15, 30, 160):
        r = math.radians(a)
        g.tube([(x - 0.3, CY, 4.0), (x - 0.3 + 1.6 * math.sin(r), CY + 2.6 * math.cos(r), 1.6),
                (x - 0.3 + 2.6 * math.sin(r), CY + 4.6 * math.cos(r), 0.5)], [1.3, 0.9, 0.5], "root")
    g.pivot("right_leg", (x, CY, 31))
    # ---- body ----
    g.on("body")
    g.ellipsoid((CX, CY, 31), (4.6, 3.2, 3.4), "bark")
    g.ellipsoid((CX, CY, 35.5), (3.3, 2.5, 3.2), "bark")
    g.ellipsoid((CX, CY, 41), (4.7, 3.0, 4.4), "bark")
    g.ellipsoid((CX - 2.0, CY + 1.7, 41.0), (2.1, 1.7, 2.0), "bark")
    g.capsule((CX, CY, 44.5), (CX, CY + 0.3, 48.5), 1.6, 1.4, "heart")
    # a leaf dress: a bodice wrapped over the chest, a skirt of overlapping leaves to below the knee
    g.paint(lambda px, py, pz: 36.5 < pz < 43.6 and not (pz > 41.5 and abs(px - CX) < 1.4 and py > CY + 1), "leaf", bones=("body",))
    g.capsule((CX, CY, 34), (CX, CY, 16.5), 3.6, 6.6, "leaf", over=False, squash=(1, 0.78, 1))
    g.carve(lambda px, py, pz: pz < 17.6 + 2.4 * abs(math.sin(math.atan2(py - CY, px - CX) * 4)), bones=("body",))
    for t in range(4):                                        # tiers of leaves, each leaf its own tone
        for i in range(8):
            a0 = i * math.pi / 4 + t * 0.4
            g.paint(lambda px, py, pz, a0=a0, t=t: 17 + t * 4.5 <= pz < 21.5 + t * 4.5 and
                    (math.atan2(py - CY, px - CX) - a0) % (2 * math.pi) < math.pi / 4, f"leaf#{t}{i}", bones=("body",))
    g.pivot("body", (CX, CY, 31))
    # ---- arms, a vine wound round ----
    g.on("right_arm")
    g.capsule((CX - 5.6, CY, 44.5), (CX - 6.5, CY + 0.3, 37), 1.6, 1.3, "bark")
    g.capsule((CX - 6.5, CY + 0.3, 37), (CX - 6.9, CY + 1.0, 29.8), 1.4, 1.0, "bark")
    for dx, dy in ((-0.8, 0.6), (0.0, 1.2), (0.8, 0.6)):
        g.tube([(CX - 6.9, CY + 1.0, 29.6), (CX - 6.9 + dx, CY + 1.0 + dy, 27.6), (CX - 6.9 + dx * 1.2, CY + 1.4 + dy, 26.2)], [0.8, 0.6, 0.4], "bark")
    g.lines([((CX - 5.6 + 1.6 * math.cos(t * 0.9), CY + 1.6 * math.sin(t * 0.9), 44 - t * 1.0),
              (CX - 5.6 + 1.6 * math.cos((t + 1) * 0.9), CY + 1.6 * math.sin((t + 1) * 0.9), 43 - t * 1.0)) for t in range(14)],
            "vine", r=0.8, bones=("right_arm",))
    g.pivot("right_arm", (CX - 5.4, CY, 44.5))
    # ---- head: heartwood face, a mane of leaves down the back, a twig crown ----
    g.on("head")
    hz = 53.5
    g.ellipsoid((CX, CY - 1.2, hz + 1.4), (5.0, 4.6, 5.4), "leaf")
    g.capsule((CX, CY - 2.6, hz - 1), (CX, CY - 4.2, 38), 4.4, 3.0, "leaf", squash=(1.15, 1, 1))
    g.ellipsoid((CX, CY + 0.5, hz), (3.8, 4.0, 4.6), "heart")
    g.ellipsoid((CX, CY + 2.6, hz + 4.0), (4.0, 2.0, 1.6), "leaf")
    g.tube([(CX - 4.2, CY + 0.2, hz + 2.4), (CX - 5.2, CY + 0.6, hz - 3.0), (CX - 4.8, CY + 0.4, hz - 9.0)], [1.8, 1.6, 1.0], "leaf")
    if stage == 1:
        g.tube([(CX - 2.4, CY, hz + 5.0), (CX - 3.6, CY - 0.6, hz + 8.0), (CX - 5.6, CY - 1.2, hz + 10.0)], [0.9, 0.7, 0.4], "twig")
        g.tube([(CX - 3.4, CY - 0.4, hz + 7.4), (CX - 2.6, CY - 0.8, hz + 10.4)], [0.6, 0.35], "twig")
    else:                                                     # antlers: a beam sweeping out and up, tines off it
        big = 1.0 if stage == 2 else 1.35
        at = lambda dx, dy, dz: (CX - 2.6 - dx * big, CY + dy, hz + 4.6 + dz * big)
        g.tube([at(0, 0, 0), at(2.6, -1.0, 3.0), at(6.0, -1.2, 6.0), at(7.4, -0.6, 10.5), at(6.4, 0, 14.0)], [1.4, 1.2, 1.0, 0.8, 0.4], "twig")
        for a, b in ((at(2.6, -1.0, 3.0), at(1.4, 0.8, 7.0)), (at(6.0, -1.2, 6.0), at(9.6, -0.4, 7.6)), (at(6.9, -0.9, 8.4), at(4.4, 0, 11.6)),
                     (at(7.4, -0.6, 10.5), at(10.2, 0, 13.0)))[:3 if stage == 2 else 4]:
            g.capsule(a, b, 0.9, 0.7, "twig")
        for p in (at(1.4, 0.8, 7.0), at(9.6, -0.4, 7.6), at(4.4, 0, 11.6))[:1 if stage == 2 else 3]:
            g.ellipsoid(p, (1.3, 1.3, 1.3), "blossom")
        g.on("right_arm").ellipsoid((CX - 5.8, CY, 45.2), (2.9, 3.0, 2.0), "moss")       # moss grown over the shoulders
        g.on("body")
        if stage == 3:                                        # a cloak of leaves from the shoulders to the ground
            g.capsule((CX, CY - 4.4, 44), (CX, CY - 6.4, 4), 6.0, 9.0, "cloak", over=False, squash=(1.1, 0.35, 1))
            g.carve(lambda px, py, pz: pz < 2.4 + 2.2 * abs(math.sin(px * 0.7)) and py < CY - 3, bones=("body",))
            g.on("body").ellipsoid((CX - 3.6, CY + 0.6, 45.6), (2.6, 2.8, 1.5), "gold")              # a collar of gold leaf
        g.on("head")
    for p in list(g.mat):                                     # the mane in leaves of their own tone
        if g.mat[p] == "leaf" and g.bone[p] == "head":
            g.mat[p] = f"leaf#h{int(noise(p[0] // 3, p[1] // 3, p[2] // 2) * 6)}"
        elif g.mat[p] == "cloak":
            g.mat[p] = f"cloak#{int(noise(p[0] // 4, p[2] // 4) * 6)}"
    g.pivot("head", (CX, CY, 47))
    g.mirror_x()
    # ---- after the mirror: eyes, mouth, blossoms, bark grain ----
    for x0 in (CX - 2.4, CX - 1.4, CX + 1, CX + 2):
        g.front(x0, hz + 0.4, "eye_glow", depth=1, bones=("head",))
    g.front(CX, hz - 2.6, "mouth", bones=("head",))
    for p in [p for p, m in g.mat.items() if m == "bark" and noise(p[0], p[1] // 2) < 0.22]:
        g.mat[p] = "bark_line"                                 # grain running down the limbs
    if stage > 1:                                             # runes of light down the limbs and over the brow
        for s in (-1, 1):
            g.paint(lambda px, py, pz: abs(px - (CX + s * (6.1 + (42 - pz) * 0.06))) < 0.6 and py > CY + 0.6 and 30 < pz < 42 and pz % 4 < 2.6, "rune_glow",
                    bones=("right_arm", "left_arm"))
            g.paint(lambda px, py, pz: abs(px - (CX + s * 2.8)) < 0.6 and py > CY + 0.6 and 5 < pz < 16 and pz % 4 < 2.6, "rune_glow", bones=("right_leg", "left_leg"))
        g.front(CX, hz + 2.4, "rune_glow", bones=("head",))
        g.front(CX - 1, hz + 2.4, "rune_glow", bones=("head",))
    for i, (x0, y0, z0) in enumerate(((CX + 3.8, CY + 1.8, hz + 3.4), (CX - 4.6, CY - 1.0, hz + 1.0), (CX + 3.6, CY - 3.6, 46),
                                       (CX - 2.6, CY - 4.6, 41.6), (CX + 1.4, CY - 5.0, 51.0), (CX - 5.0, CY + 3.6, 22.0),
                                       (CX + 5.6, CY + 1.6, 26.6))):
        g.on("head" if z0 > 40 else "body").ellipsoid((x0, y0, z0), (1.3, 1.3, 1.3), "blossom")
        g.put((x0, y0 + (1.4 if y0 > CY else -1.4), z0), "blossom_heart")
    return g


PIXIE = {
    "skin": [(232, 196, 178), (244, 214, 196), (252, 228, 212), (255, 240, 228)],
    "shoe": [(150, 84, 120), (180, 104, 146)],
    "hair": [(198, 86, 148), (222, 112, 172), (240, 142, 194), (250, 176, 214), (255, 208, 232)],
    "ribbon": [(80, 160, 210), (110, 190, 232)],
    "dress_top": [(96, 170, 130), (122, 196, 152), (150, 216, 174)],
    "petal": [(200, 110, 160), (226, 140, 186), (244, 172, 208), (252, 204, 228)],
    "sash": [(240, 210, 110), (252, 232, 150)],
    "eye": [(40, 110, 200), (60, 140, 226)],
    "eye_dark": [(24, 30, 70)],
    "eye_light": [(110, 190, 250)],
    "eye_shine": [(250, 252, 255)],
    "blush": [(244, 170, 170)],
    "mouth": [(190, 90, 100)],
    "flower": [(250, 240, 140), (255, 250, 190)],
    "flower_heart": [(240, 150, 60)],
    "wing": [(170, 220, 250, 110), (196, 236, 255, 120), (222, 246, 255, 135), (240, 252, 255, 150)],
    "wing_vein": [(210, 236, 255, 220), (250, 250, 255, 235)],
}
RAMIRIS = PIXIE | {                                            # Ramiris of the Labyrinth: blonde twin tails, yellow eyes, black and violet
    "hair": [(222, 180, 96), (240, 206, 124), (250, 226, 152), (255, 240, 184), (255, 248, 214)],
    "ribbon": [(60, 40, 84), (90, 62, 122)],
    "dress_top": [(44, 34, 62), (62, 48, 86), (84, 66, 114)],
    "petal": [(74, 48, 112), (100, 68, 148), (130, 94, 180), (168, 134, 212)],
    "sash": [(236, 228, 248), (250, 246, 255)],
    "shoe": [(44, 34, 62), (62, 48, 86)],
    "eye": [(196, 104, 16), (220, 128, 24)],
    "eye_dark": [(150, 92, 40)],
    "eye_light": [(255, 206, 70)],
    "flower": [(196, 150, 236), (222, 188, 250)],
    "flower_heart": [(255, 226, 120)],
}
DRYAD = {
    "bark": [(70, 78, 44), (88, 96, 54), (106, 114, 66), (124, 130, 80), (140, 146, 96)],
    "bark_line": [(54, 58, 34), (66, 72, 40)],
    "heart": [(170, 176, 128), (188, 194, 146), (204, 210, 164), (218, 222, 182)],
    "root": [(70, 52, 32), (88, 66, 40), (106, 80, 50)],
    "leaf": [(34, 92, 40), (44, 114, 48), (58, 136, 56), (76, 158, 66), (100, 180, 80), (140, 204, 104)],
    "vine": [(46, 120, 50), (70, 150, 64)],
    "twig": [(80, 60, 38), (100, 76, 48), (120, 94, 60)],
    "eye_glow": [(120, 255, 150)],
    "mouth": [(110, 100, 70)],
    "blossom": [(236, 150, 190), (248, 180, 212), (255, 212, 232)],
    "blossom_heart": [(250, 226, 120)],
}

NOBLE = {**PIXIE,
         "hair": [(190, 130, 40), (214, 158, 58), (236, 188, 84), (248, 212, 118), (255, 234, 164)],
         "dress_top": [(120, 92, 176), (146, 116, 200), (172, 144, 220)],
         "petal": [(150, 120, 200), (176, 148, 220), (202, 178, 236), (226, 208, 248)],
         "sash": [(206, 160, 60), (240, 204, 104)], "shoe": [(120, 92, 170), (150, 120, 196)],
         "crown": [(196, 146, 44), (228, 180, 70), (250, 218, 124)], "jewel_glow": [(150, 110, 240), (190, 160, 255)],
         "eye": [(120, 70, 190), (150, 96, 216)], "eye_light": [(200, 160, 250)], "eye_dark": [(44, 22, 70)],
         "wing": [(214, 200, 250, 115), (228, 216, 255, 128), (240, 232, 255, 142), (250, 246, 255, 155)],
         "wing_vein": [(236, 208, 140, 225), (252, 232, 176, 238)], "wing_rim": [(230, 186, 84, 240), (250, 216, 126, 245)]}
QUEEN = {**NOBLE,
         "hair": [(150, 160, 190), (178, 188, 214), (204, 212, 232), (226, 232, 246), (246, 250, 255)],
         "dress_top": [(214, 210, 232), (232, 228, 246), (248, 246, 255)],
         "petal": [(196, 184, 230), (218, 208, 242), (238, 232, 250), (252, 250, 255)],
         "collar": [(130, 90, 190), (158, 116, 214), (188, 150, 236)],
         "jewel_glow": [(80, 200, 255), (160, 232, 255)], "eye": [(196, 120, 40), (226, 156, 62)], "eye_light": [(255, 214, 120)],
         "eye_dark": [(74, 36, 16)],
         "wing": [(190, 220, 255, 120), (208, 230, 255, 132), (228, 240, 255, 146), (246, 250, 255, 160)],
         "wing_vein": [(214, 190, 255, 228), (236, 220, 255, 240)], "wing_rim_glow": [(150, 220, 255, 245), (200, 240, 255, 250)]}
ELDER = {**DRYAD,
         "bark": [(54, 44, 32), (70, 58, 42), (88, 74, 54), (106, 90, 66), (126, 108, 80)], "bark_line": [(40, 32, 24), (50, 42, 30)],
         "leaf": [(26, 70, 44), (34, 90, 54), (46, 110, 62), (62, 132, 72), (86, 156, 84), (124, 184, 106)],
         "moss": [(70, 110, 40), (92, 136, 50), (118, 162, 64), (148, 188, 84)], "rune_glow": [(120, 255, 180), (180, 255, 214)],
         "twig": [(96, 78, 54), (122, 100, 70), (150, 126, 92)]}
SOVEREIGN = {**ELDER,
             "bark": [(150, 146, 136), (172, 168, 156), (194, 190, 178), (214, 210, 198), (232, 230, 220)], "bark_line": [(120, 114, 104), (134, 128, 118)],
             "heart": [(224, 216, 190), (236, 230, 206), (246, 242, 222), (252, 250, 236)],
             "leaf": [(150, 104, 24), (178, 130, 34), (204, 156, 48), (226, 182, 68), (242, 206, 98), (252, 230, 146)],
             "cloak": [(120, 82, 22), (150, 106, 28), (180, 132, 38), (206, 158, 54), (228, 184, 78), (246, 214, 120)],
             "moss": [(196, 150, 46), (222, 178, 66), (240, 204, 98)], "gold": [(206, 160, 60), (236, 194, 90), (252, 226, 140)],
             "root": [(120, 112, 98), (146, 138, 122), (172, 164, 148)], "twig": [(170, 160, 140), (196, 186, 166), (220, 212, 194)], "eye_glow": [(255, 214, 110)],
             "rune_glow": [(255, 206, 100), (255, 232, 160)], "vine": [(196, 150, 50), (222, 180, 76)]}

MODELS = {
    **{name: dict(vpb=vpb, hitbox=hitbox, grid=lambda stage=stage: pixie(stage), palettes=palettes, floating=True,
                  parents={"head": "body", "right_arm": "body", "left_arm": "body", "right_leg": "body", "left_leg": "body",
                           "wing_right": "body", "wing_left": "body", "wing_right_low": "body", "wing_left_low": "body"})
       for name, stage, vpb, hitbox, palettes in (("pixie", 1, 64, (0.4, 0.7), PIXIE), ("ramiris", 1, 64, (0.4, 0.7), RAMIRIS), ("fairy_noble", 2, 54, (0.4, 0.8), NOBLE),
                                             ("fairy_queen", 3, 46, (0.5, 1.0), QUEEN))},
    "dryad": dict(vpb=32, hitbox=(0.6, 1.9), grid=dryad, palettes=DRYAD),
    "elder_dryad": dict(vpb=30.5, hitbox=(0.6, 2.0), grid=lambda: dryad(2), palettes=ELDER),
    "dryad_sovereign": dict(vpb=28.5, hitbox=(0.6, 2.1), grid=lambda: dryad(3), palettes=SOVEREIGN),
}
