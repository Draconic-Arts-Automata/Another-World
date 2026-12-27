"""Insectars (doc 11): humanoid insects from another universe in metal-infused exoskeletons, born for war - glossy plated
chitin, ringed joints, compound eyes, antennae and mandibles, claws for hands and feet. Kinds: beetle (bulky, a
rhinoceros horn, domed elytra on the back; deep blue steel), mantis (tall and slender, a triangle head, raptorial
arms folded with their blades, wing covers down the back; green), wasp (slim, a striped abdomen with a sting, two
pairs of wings; black and gold), ant (four arms, big mandibles, elbowed antennae, an abdomen; red-brown); the Insect
Queen (taller, a crest crown, a gold-banded abdomen, violet wings, a gold collar) and the Insect Lord (black steel
plate, swept horns, spiked pauldrons, red glowing eyes, smoke-dark wings); and the insect soldier the queen raises (a
six-legged war drone the size of a dog).
A greater insectar is its kind grown for war: taller, spiked at shoulder, elbow and knee, a metal brow and breastplate, and what
marks its kind bigger - the beetle's forked great horn, the mantis's crest and second blades, the wasp's crown of stings and red
bands, the ant's war helm and steel mandibles.

Sculpt units are voxels at 32 a block for a 1.8-block frame (k scales a kind up); x 0..60 (its right at low x), y
front at high y, z up from the feet."""
import math

from sculpt import Grid, wing

CX, CY = 30, 25


def frame(g, kind, bulk=1.0, shoulder=8.0, slim=1.0):
    """The insectar frame: legs, waist, thorax, arms, neck, head with compound eyes, mandibles and antennae - the
    right half (mirror after). bulk widens the thorax and limbs, slim thins the limbs."""
    r = lambda v: v * slim
    # ---- legs ----
    x = CX - 3.6 * bulk
    g.on("right_leg")
    g.ellipsoid((x, CY, 27), (3.0 * bulk, 3.0, 3.0), "chitin#hip")
    g.capsule((x, CY, 27), (x - 0.3, CY + 1.2, 15.5), r(2.8) * bulk, r(2.1) * bulk, "chitin#thigh")
    g.ellipsoid((x - 0.3, CY + 1.3, 15), (r(2.2), 2.2, 2.0), "joint")
    g.ellipsoid((x - 0.3, CY + 2.8, 15.5), (r(1.8), 1.0, 1.8), "chitin#knee")
    g.capsule((x - 0.3, CY + 1.2, 14.5), (x - 0.4, CY - 0.4, 3.6), r(2.3) * bulk, r(1.4), "chitin#shin")
    g.cone((x - 0.6, CY - 1.4, 11), (x - 0.9, CY - 4.2, 8.6), 0.9, "chitin_dark")          # a spur off the shin
    g.ellipsoid((x - 0.4, CY - 0.2, 3), (1.6, 1.6, 1.4), "joint")
    for dx in (-1.5, 0.2, 1.8):
        g.tube([(x - 0.4, CY + 0.2, 2.4), (x - 0.4 + dx * 0.8, CY + 3.2, 1.6), (x - 0.4 + dx, CY + 5.2, 0.5)], [1.1, 0.8, 0.5], "claw")
    g.tube([(x - 0.4, CY - 0.6, 2.2), (x - 0.4, CY - 3.0, 0.5)], [0.9, 0.5], "claw")
    g.pivot("right_leg", (x, CY, 27))

    # ---- waist and thorax ----
    g.on("body")
    g.ellipsoid((CX, CY, 28.2), (5.6 * bulk, 3.9, 3.0), "chitin#pelvis")
    g.ellipsoid((CX, CY, 31.2), (3.6 * bulk, 3.0, 2.4), "joint")
    g.ellipsoid((CX, CY, 38.5), (6.8 * bulk, 4.7 * bulk, 7.4), "chitin#thorax")
    g.ellipsoid((CX - 3.2 * bulk, CY + 2.0 * bulk, 40.6), (3.6 * bulk, 2.8, 3.4), "chitin#pec")
    for i, z in enumerate((32.6, 35.0, 37.3)):                                            # the plated belly
        g.ellipsoid((CX - 1.6, CY + 2.4 * bulk, z), (1.9 * bulk, 2.0, 1.15), f"chitin#ab{i}")
    g.ellipsoid((CX, CY - 1.6 * bulk, 40), (6.6 * bulk, 4.0 * bulk, 6.6), "chitin_dark#back")  # the back plate
    g.capsule((CX, CY, 44), (CX, CY + 0.6, 47.2), 2.3, 2.1, "joint")
    g.pivot("body", (CX, CY, 28))

    # ---- arms ----
    ax = CX - shoulder * bulk
    g.on("right_arm")
    g.ellipsoid((ax, CY, 43), (3.2 * bulk, 3.3, 2.8), "chitin#shoulder")
    if kind != "mantis":
        g.capsule((ax - 0.6, CY, 42), (ax - 1.5, CY + 0.5, 34.2), r(2.1) * bulk, r(1.8) * bulk, "chitin#upper")
        g.ellipsoid((ax - 1.5, CY + 0.6, 34), (r(1.9), 1.9, 1.7), "joint")
        g.capsule((ax - 1.5, CY + 0.7, 33.4), (ax - 1.7, CY + 1.6, 26.6), r(2.1) * bulk, r(1.5), "chitin#fore")
        g.ellipsoid((ax - 1.7, CY + 1.7, 25.8), (1.4, 1.4, 1.2), "joint")
        for dx, dy in ((-1.0, 1.4), (0.2, 2.2), (1.2, 1.0)):
            g.tube([(ax - 1.7, CY + 1.8, 25.4), (ax - 1.7 + dx, CY + 1.8 + dy, 23.4), (ax - 1.7 + dx * 0.8, CY + 2.4 + dy, 21.4)],
                   [0.85, 0.65, 0.4], "claw")
    g.pivot("right_arm", (ax, CY, 42.5))

    # ---- head ----
    g.on("head")
    g.ellipsoid((CX, CY + 1.0, 51.5), (4.6, 4.5, 5.0), "chitin#head")
    g.ellipsoid((CX, CY + 4.0, 49.4), (2.4, 1.5, 2.2), "chitin#clypeus")
    g.ellipsoid((CX - 3.3, CY + 2.6, 52.2), (2.2, 2.6, 3.0), "eye")
    g.tube([(CX - 1.6, CY + 4.2, 47.6), (CX - 2.3, CY + 6.0, 46.4), (CX - 0.7, CY + 7.0, 45.8)], [0.95, 0.75, 0.45], "mandible")
    g.pivot("head", (CX, CY, 46))
    g.on("antenna_right")
    g.tube([(CX - 1.5, CY + 4.2, 54.8), (CX - 2.8, CY + 5.6, 59.5), (CX - 5.0, CY + 6.4, 63.2), (CX - 6.6, CY + 5.6, 64.6)],
           [0.75, 0.6, 0.5, 0.45], "antenna")
    g.pivot("antenna_right", (CX - 1.5, CY + 4.2, 54.8))


def eyes(g, bones=("head",)):
    """A bright highlight in each compound eye (after the mirror)."""
    for x in (CX - 3.8, CX + 3.6):
        g.front(x, 53.4, "eye_shine", bones=bones)


def abdomen(g, length, radius, drop, bands=None, sting=False):
    """The abdomen hanging behind the waist (bone tail): a short stalk, then the gaster tapering back and down; bands
    painted across it ([material, ...] repeated)."""
    g.on("tail")
    g.capsule((CX, CY - 2.8, 29.5), (CX, CY - 5.6, 28.6), 1.6, 1.4, "joint")
    a, b = (CX, CY - 5.5 - radius * 0.7, 28.5), (CX, CY - 5.5 - length, 28.5 - drop)
    g.capsule(a, b, radius, radius * 0.45, "chitin#gaster", squash=(1, 1, 0.92))
    g.ellipsoid((CX, CY - 5.5 - length * 0.35, 28.5 - drop * 0.35), (radius * 1.04, radius * 0.9, radius * 0.95), "chitin#gaster")
    if bands:
        d = [b[i] - a[i] for i in range(3)]
        L = math.sqrt(sum(v * v for v in d))
        n = len(bands)

        def band(i):
            def inside(x, y, z):
                t = ((x - a[0]) * d[0] + (y - a[1]) * d[1] + (z - a[2]) * d[2]) / (L * L)
                return int(max(0, t + 0.12) * 7) % n == i
            return inside
        for i, m in enumerate(bands):
            if m:
                g.paint(band(i), m, bones=("tail",))
    if sting:
        g.cone((b[0], b[1] + 0.8, b[2] + 0.3), (b[0], b[1] - 3.5, b[2] - 1.6), 0.9, "sting")
    g.pivot("tail", (CX, CY - 2.8, 29.5))


def greater_frame(g, bulk, shoulder, crest=True):
    """What every greater insectar wears over its frame (right half, before the mirror): metal over the brow, breast and
    shoulders, spikes at shoulder, elbow, knee and heel."""
    ax = CX - shoulder * bulk
    g.on("right_arm")
    g.ellipsoid((ax - 0.8, CY, 44.6), (3.9 * bulk, 3.9, 2.6), "metal#pauldron")
    for dy, h in ((-1.8, 4.0), (1.4, 3.2)):
        g.cone((ax - 1.8, CY + dy, 46.0), (ax - 4.0, CY + dy * 1.4, 46.0 + h), 1.1, "spike")
    g.on("right_leg")
    x = CX - 3.6 * bulk
    g.ellipsoid((x - 0.3, CY + 3.0, 15.8), (2.3, 1.3, 2.4), "metal#knee")
    g.cone((x - 0.3, CY + 4.0, 16.4), (x - 0.5, CY + 6.6, 18.6), 0.9, "spike")
    g.paint(lambda px, py, pz: 4.5 < pz < 12 and py > CY + 0.2, "metal#greave", bones=("right_leg",))
    g.on("body")
    g.ellipsoid((CX - 3.0 * bulk, CY + 2.3 * bulk, 41.0), (3.6 * bulk, 2.8, 3.0), "metal#breast")
    g.ellipsoid((CX, CY + 5.3 * bulk, 40.2), (1.3, 1.0, 1.6), "core_glow")
    if crest:
        g.on("head").ellipsoid((CX, CY + 1.6, 55.0), (4.0, 3.9, 1.9), "metal#brow")


def elbow_spike(g, bulk, shoulder):
    ax = CX - shoulder * bulk
    g.on("right_arm").cone((ax - 1.6, CY - 0.6, 34), (ax - 2.6, CY - 4.4, 35.6), 1.0, "spike")
    g.paint(lambda px, py, pz: 27 < pz < 32.4, "metal#vambrace", bones=("right_arm",))


# ---- the kinds -------------------------------------------------------------------------------------------------------

def beetle(greater=False):
    g = Grid(60, 54, 80, k=1.08, seed=41) if greater else Grid(60, 50, 72, seed=21)
    frame(g, "beetle", bulk=1.2, shoulder=8.4)
    g.on("head")
    g.tube([(CX, CY + 4.2, 53.5), (CX, CY + 6.8, 57.5), (CX, CY + 6.6, 62.5), (CX, CY + 4.6, 65.5)], [1.9, 1.5, 1.0, 0.5], "horn")
    g.tube([(CX, CY + 2.5, 55.6), (CX, CY + 2.5, 58.4)], [1.4, 0.7], "horn")                 # the short back horn
    g.on("body")
    g.ellipsoid((CX - 3.9, CY - 5.0, 37.5), (4.5, 3.2, 10.2), "shell#elytron")               # elytra: two domed shells
    g.carve(lambda x, y, z: abs(x - CX) < 0.5 and y < CY - 4.5 and z > 28, bones=("body",))                  # the seam between them
    g.on("right_arm").ellipsoid((CX - 10.0, CY, 44.0), (3.6, 3.6, 2.2), "shell#pauldron")
    if greater:
        greater_frame(g, 1.2, 8.4, crest=False)
        elbow_spike(g, 1.2, 8.4)
        g.on("head")                                                                          # the great horn, forked at its tip
        g.tube([(CX, CY + 4.6, 54.0), (CX, CY + 8.6, 58.5), (CX, CY + 9.6, 64.5), (CX, CY + 7.6, 69.5)], [2.3, 2.0, 1.6, 1.2], "horn")
        g.tube([(CX, CY + 7.8, 69.0), (CX - 2.6, CY + 7.0, 72.0), (CX - 3.4, CY + 5.6, 75.0)], [1.2, 1.0, 0.45], "horn")
        g.cone((CX - 3.2, CY + 2.8, 55.2), (CX - 5.6, CY + 3.6, 60.4), 1.3, "horn")
    g.mirror_x()
    g.outline("shell_rim", "shell", against=("chitin", "chitin_dark", "joint"))
    eyes(g)
    return g


def mantis(greater=False):
    g = Grid(60, 60, 80, k=1.18, seed=42) if greater else Grid(60, 54, 80, k=1.1, seed=22)
    frame(g, "mantis", bulk=0.9, shoulder=7.4, slim=0.85)
    g.on("right_arm")
    ax = CX - 7.4 * 0.9
    # raptorial arm folded in prayer, held up before the chest: the upper arm forward and down to the elbow, the broad
    # spined femur up and in to the wrist, the pale scythe of the tibia folded down along it
    g.capsule((ax - 0.4, CY + 0.4, 42), (ax + 1.0, CY + 6.0, 35.5), 1.9, 1.7, "chitin#upper")
    g.ellipsoid((ax + 1.0, CY + 6.2, 35.3), (1.8, 1.8, 1.8), "joint")
    a, b = (ax + 1.0, CY + 6.4, 35.6), (ax + 3.0, CY + 9.4, 46.6)
    g.capsule(a, b, 2.6, 2.0, "chitin#femur", squash=(0.75, 1, 1))
    for t in (0.2, 0.36, 0.52, 0.68, 0.84):                                                 # the inner spines
        px, py, pz = (a[i] + (b[i] - a[i]) * t for i in range(3))
        g.cone((px + 1.2, py + 1.0, pz), (px + 2.8, py + 2.4, pz - 1.2), 0.6, "blade")
    g.ellipsoid((b[0], b[1] + 0.4, b[2] + 0.2), (1.6, 1.6, 1.6), "joint")
    g.tube([(b[0] + 0.2, b[1] + 1.2, b[2]), (b[0] + 0.4, b[1] + 2.8, b[2] - 4.0), (b[0] + 0.4, b[1] + 2.6, b[2] - 9.6),
            (b[0] - 0.2, b[1] + 1.0, b[2] - 13.0)], [1.8, 1.6, 1.1, 0.4], "blade", squash=(0.7, 1, 1))
    g.lines([((b[0] + 0.4, b[1] + 4.2, b[2] - 3.0), (b[0] + 0.4, b[1] + 3.8, b[2] - 10.0))], "blade_dark", r=0.7, bones=("right_arm",))
    g.on("head")
    g.carve(lambda x, y, z: z < 49.5 and abs(x - CX) > 2.6 + (z - 46) * 0.6, bones=("head",))                 # a triangle face, narrow chin
    g.ellipsoid((CX - 4.4, CY + 1.8, 54.4), (2.3, 2.5, 2.6), "eye")                         # eyes high on the corners
    g.on("body")
    # wing covers folded flat down the back, leaf-shaped
    g.sheet([(CX - 0.6, 46), (CX - 4.5, 43), (CX - 5.6, 34), (CX - 4.4, 22), (CX - 1.5, 15), (CX - 0.6, 15)], CY - 6.0, "tegmen", thick=1.2)
    g.lines([((CX - 2.0, CY - 6, 44), (CX - 3.0, CY - 6, 18))], "tegmen_vein", r=0.5, plane="xz")
    if greater:
        greater_frame(g, 0.9, 7.4)
        g.on("right_arm")                                                                     # a second blade off the elbow, swept back
        g.tube([(ax + 0.6, CY + 5.0, 34.4), (ax - 1.6, CY + 1.0, 30.0), (ax - 2.6, CY - 5.0, 28.4), (ax - 2.6, CY - 10.0, 30.4)],
               [1.4, 1.5, 1.1, 0.4], "blade", squash=(0.6, 1, 1.3))
        g.on("head")                                                                          # a crest of three plates swept back
        for dx, h in ((0.0, 8.0), (2.4, 6.4)):
            g.tube([(CX - dx, CY + 1.0, 55.6), (CX - dx * 1.4, CY - 2.0, 55.6 + h * 0.6), (CX - dx * 1.7, CY - 6.0, 55.6 + h)], [1.6, 1.2, 0.45], "spike")
    g.mirror_x()
    g.paint(lambda x, y, z: abs(x - CX) < 0.6 and y < CY - 5, "tegmen_vein", bones=("body",))
    for x in (CX - 4.8, CX + 4.6):
        g.front(x, 55.4, "eye_shine", bones=("head",))
    return g


def wasp(greater=False):
    g = Grid(60, 60, 80, k=1.08, seed=43) if greater else Grid(60, 54, 72, seed=23)
    frame(g, "wasp", bulk=0.92, shoulder=7.8, slim=0.9)
    g.on("body")
    g.paint(lambda x, y, z: 32 < z < 43 and y > CY + 2 and abs(x - CX) < 2.0 + (z - 32) * 0.3 and int(z) % 4 < 2, "stripe", bones=("body",))
    g.on("right_arm").paint(lambda x, y, z: 30 < z < 33, "stripe", bones=("right_arm",))
    g.on("right_leg").paint(lambda x, y, z: 17 < z < 21, "stripe", bones=("right_leg",))
    g.on("head").paint(lambda x, y, z: y > CY + 4.0 and 48 < z < 52, "stripe", bones=("head",))
    abdomen(g, *((15, 5.9, 8) if greater else (13, 5.2, 7)), bands=[None, "stripe", "stripe"], sting=True)
    wing(g, "wing_right", (CX - 2.5, 45), 25 if greater else 19, 10 if greater else 7.5, 0 if greater else 3, CY - 5.5)
    wing(g, "wing_right_low", (CX - 2.5, 42.5), 18 if greater else 14, 7 if greater else 5.5, 4, CY - 6.6, low=True)
    if greater:
        greater_frame(g, 0.92, 7.8)
        elbow_spike(g, 0.92, 7.8)
        g.on("right_arm")                                                                     # a sting under each wrist
        g.cone((CX - 8.9, CY + 3.0, 28.0), (CX - 9.1, CY + 8.0, 24.0), 1.0, "sting")
        g.on("head")                                                                          # a crown of stings
        for a, h in ((0, 6.5), (32, 5.2), (64, 4.0)):
            t = math.radians(a)
            g.cone((CX - 3.6 * math.sin(t), CY + 1.4 + 3.2 * math.cos(t), 55.6), (CX - 5.4 * math.sin(t), CY + 1.4 + 4.8 * math.cos(t), 55.6 + h), 1.0, "spike")
    g.mirror_x()
    eyes(g)
    return g


def ant(greater=False):
    g = Grid(60, 58, 76, k=1.08, seed=44) if greater else Grid(60, 54, 72, seed=24)
    frame(g, "ant", bulk=0.95, shoulder=7.8, slim=0.9)
    g.on("right_arm_low")                                       # the second pair of arms: out and forward from the lower thorax
    ax = CX - 6.4
    g.ellipsoid((ax, CY + 1.4, 34.5), (2.4, 2.4, 2.1), "chitin_dark#shoulder2")
    g.capsule((ax - 0.6, CY + 1.6, 34.2), (ax - 3.0, CY + 4.2, 30.6), 1.7, 1.5, "chitin_dark#upper2")
    g.ellipsoid((ax - 3.0, CY + 4.4, 30.4), (1.5, 1.5, 1.4), "joint")
    g.capsule((ax - 3.0, CY + 4.6, 30.2), (ax - 2.4, CY + 9.4, 28.6), 1.6, 1.2, "chitin_dark#fore2")
    for dx, dz in ((-0.9, 0.6), (0.4, -0.6)):
        g.tube([(ax - 2.4, CY + 9.6, 28.6), (ax - 2.4 + dx, CY + 11.0, 28.0 + dz)], [0.8, 0.45], "claw")
    g.pivot("right_arm_low", (ax, CY + 1.4, 34.5))
    g.on("head")
    g.ellipsoid((CX, CY + 1.4, 51.4), (5.2, 4.6, 4.8), "chitin#head")                           # a bigger, broader head
    g.ellipsoid((CX - 3.9, CY + 2.8, 52.4), (1.8, 2.2, 2.3), "eye")
    g.tube([(CX - 2.0, CY + 4.6, 47.4), (CX - 3.6, CY + 7.4, 46.6), (CX - 2.6, CY + 9.4, 46.0), (CX - 0.4, CY + 9.8, 45.8)],
           [1.4, 1.2, 0.8, 0.45], "mandible", squash=(1, 1, 0.7))
    for t in (0.35, 0.65):
        g.cone((CX - 3.4 + t * 2, CY + 7.6 + t * 1.8, 46.3), (CX - 2.0 + t * 2, CY + 7.6 + t * 2.0, 46.3), 0.4, "mandible_dark")
    g.on("antenna_right")                                       # elbowed: up from the brow, then bent forward
    for p in [p for p, b in g.bone.items() if b == "antenna_right"]:
        del g.mat[p], g.bone[p]
    g.tube([(CX - 1.6, CY + 4.4, 54.6), (CX - 3.0, CY + 3.6, 61.0), (CX - 4.8, CY + 8.0, 63.0), (CX - 5.4, CY + 11.6, 61.6)],
           [0.8, 0.7, 0.55, 0.5], "antenna")
    if greater:
        greater_frame(g, 0.95, 7.8)
        elbow_spike(g, 0.95, 7.8)
        g.paint(lambda x, y, z: z < 48.5 and y > CY + 5.5, "blade", bones=("head",))              # steel mandibles
        g.on("head")                                                                          # a war helm: a ridge front to back, a horn at each temple
        g.tube([(CX, CY + 5.4, 55.4), (CX, CY + 1.0, 58.2), (CX, CY - 3.6, 56.6)], [1.1, 1.5, 0.8], "spike")
        g.tube([(CX - 4.6, CY + 0.6, 54.0), (CX - 7.2, CY + 0.6, 56.4), (CX - 7.6, CY + 1.4, 60.2)], [1.4, 1.1, 0.45], "spike")
        g.on("right_arm_low").ellipsoid((ax - 0.4, CY + 1.4, 35.6), (2.7, 2.7, 1.7), "metal#pauldron2")
    abdomen(g, *((13, 5.8, 6) if greater else (12, 5.0, 6)))
    g.mirror_x()
    for x in (CX - 4.4, CX + 4.2):
        g.front(x, 53.4, "eye_shine", bones=("head",))
    return g


def queen():
    g = Grid(60, 64, 84, k=1.1, seed=25)
    frame(g, "queen", bulk=0.95, shoulder=7.6, slim=0.92)
    g.on("head")
    for i, (dx, h, lean) in enumerate(((0.0, 7.5, 0.0), (1.8, 6.0, -0.8), (3.4, 4.2, -1.6))):       # the crest crown
        g.tube([(CX - dx, CY + 0.6, 54.6), (CX - dx + lean * 0.5, CY + 0.4, 54.6 + h * 0.6), (CX - dx + lean, CY - 0.4, 54.6 + h)],
               [1.2, 0.8, 0.35], f"gold#c{i}")
    g.ellipsoid((CX, CY + 0.6, 55.0), (4.0, 3.2, 1.0), "gold#band")
    g.on("body")
    for i in range(9):                                       # a gold collar of plates fanned around the neck
        a = math.radians(-10 + i * 22)
        g.slab((CX - 5.6 * math.cos(a) * 0.95, CY + 1.0 - 4.4 * math.sin(a), 46.0), (2.2, 1.2, 3.4), 18, f"gold#col{i % 3}",
               yaw=math.degrees(a) - 90)
    # a plated train from the hips, down the back like a gown
    g.capsule((CX, CY - 1.0, 28), (CX, CY - 2.0, 10), 6.2, 9.0, "chitin#train", over=False, squash=(1, 0.75, 1))
    g.carve(lambda x, y, z: z < 27 and y > CY - 1.2 and g.mat.get((int(x * g.k), int(y * g.k), int(z * g.k)), "").startswith("chitin#train"), bones=("body",))
    g.paint(lambda x, y, z: z < 27 and int(z) % 5 == 0, "gold#hem", bones=("body",))
    abdomen(g, 15, 6.4, 9, bands=["chitin", "gold", None, None])
    wing(g, "wing_right", (CX - 2.5, 46), 23, 10, 2, CY - 6.0)
    wing(g, "wing_right_low", (CX - 2.5, 43), 17, 7, 5, CY - 7.2, low=True)
    g.mirror_x()
    eyes(g)
    return g


def lord():
    g = Grid(60, 60, 84, k=1.22, seed=26)
    frame(g, "lord", bulk=1.15, shoulder=8.2)
    g.on("head")
    g.tube([(CX - 3.0, CY + 1.0, 54.8), (CX - 5.4, CY - 0.6, 58.6), (CX - 7.0, CY - 4.0, 61.0), (CX - 7.2, CY - 8.0, 61.4)],
           [1.6, 1.3, 0.9, 0.4], "horn")
    g.ellipsoid((CX, CY + 2.6, 54.4), (3.4, 2.6, 1.6), "metal#brow")
    g.on("right_arm")
    g.ellipsoid((CX - 10.6, CY, 44.2), (4.4, 4.2, 2.8), "metal#pauldron")
    for i, (dy, h) in enumerate(((-1.6, 4.5), (1.2, 3.6))):
        g.cone((CX - 11.6, CY + dy, 45.6), (CX - 13.4, CY + dy, 45.6 + h), 1.1, "horn")
    g.paint(lambda x, y, z: 26 < z < 33, "metal#vambrace", bones=("right_arm",))
    g.on("right_leg").paint(lambda x, y, z: 6 < z < 15 and y > CY + 0.4, "metal#greave", bones=("right_leg",))
    g.on("body")
    g.ellipsoid((CX - 3.2 * 1.15, CY + 2.6, 40.6), (3.8, 2.6, 3.4), "metal#breast")
    g.slab((CX, CY + 1.0, 28.0), (12.0, 9.0, 2.0), 0, "metal#belt", over=False)
    for x in (CX - 4.0, CX - 1.0):                                         # tassets over the thighs
        g.slab((x - 0.5, CY + 3.6, 24.4), (3.0, 1.0, 6.0), 8, "metal#tasset", over=False)
    wing(g, "wing_right", (CX - 3.0, 45), 22, 11, 7, CY - 6.4)
    g.mirror_x()
    for p, m in list(g.mat.items()):                                       # the eyes burn red
        if m == "eye":
            g.mat[p] = "eye_glow"
    for x in (CX - 3.8, CX + 3.6):
        g.front(x, 53.4, "eye_core_glow", bones=("head",))
    return g


def soldier():
    """The insect soldier: a six-legged war drone 0.9 x 0.6 blocks - armoured head with sickle mandibles, a ridged
    thorax, a heavy abdomen, legs splayed out."""
    g = Grid(40, 46, 24, seed=27)
    c, cy = 20, 24
    g.on("body")
    g.ellipsoid((c, cy, 10.5), (5.4, 6.0, 4.4), "chitin#thorax")
    g.ellipsoid((c, cy + 0.5, 13.6), (4.4, 5.0, 1.8), "chitin_dark#ridge")
    g.pivot("body", (c, cy, 10))
    g.on("head")
    g.ellipsoid((c, cy + 8.6, 10.6), (4.3, 3.8, 3.6), "chitin#head")
    g.ellipsoid((c - 3.0, cy + 10.2, 11.6), (1.5, 1.7, 1.7), "eye_glow")
    g.tube([(c - 1.8, cy + 11.6, 8.6), (c - 3.4, cy + 14.2, 8.2), (c - 1.8, cy + 16.4, 8.0), (c - 0.3, cy + 16.4, 8.0)],
           [1.1, 0.9, 0.6, 0.35], "mandible", squash=(1, 1, 0.7))
    g.tube([(c - 1.2, cy + 11.0, 13.4), (c - 3.0, cy + 15.0, 17.4), (c - 4.6, cy + 18.0, 18.4)], [0.5, 0.45, 0.4], "antenna")
    g.pivot("head", (c, cy + 5.6, 10.6))
    g.on("tail")
    g.capsule((c, cy - 5.4, 10.6), (c, cy - 16.5, 9.6), 6.0, 3.4, "chitin#gaster", squash=(1, 1, 0.85))
    g.paint(lambda x, y, z: int(cy - y) % 4 == 0 and y < cy - 6, "chitin_dark", bones=("tail",))
    g.cone((c, cy - 18.6, 9.4), (c, cy - 21.5, 8.2), 1.0, "sting")
    g.pivot("tail", (c, cy - 5, 10.6))
    for i, (dy, spread) in enumerate(((3.4, 0.6), (0.0, 0.0), (-3.4, -0.6))):          # legs 1, 3, 5 on the right
        bone = f"leg_{2 * i + 1}"
        g.on(bone)
        y0 = cy + dy
        g.tube([(c - 4.4, y0, 9.4), (c - 9.4, y0 + spread * 3, 13.2), (c - 13.4, y0 + spread * 6, 6.0), (c - 14.4, y0 + spread * 7, 0.4)],
               [1.4, 1.2, 0.9, 0.5], "chitin#leg")
        g.ellipsoid((c - 9.4, y0 + spread * 3, 13.2), (1.3, 1.3, 1.3), "joint")
        g.pivot(bone, (c - 4.4, y0, 9.4))
    g.mirror_x()
    return g


def pal(chitin, dark, joint, eye, extra=None):
    out = {"chitin": chitin, "chitin_dark": dark, "joint": joint, "eye": eye, "eye_shine": [(236, 240, 240)],
           "claw": [(30, 26, 26), (44, 40, 38), (62, 58, 54)], "mandible": [dark[0], dark[1], dark[-1]],
           "antenna": [dark[0], dark[1]], "wing": [(206, 222, 230, 170), (220, 232, 238, 180), (232, 240, 244, 190)],
           "vein": [(88, 84, 72, 220), (110, 104, 90, 220)], "sting": [(24, 22, 20), (40, 36, 32)]}
    out.update(extra or {})
    return out


GLOSS = ("chitin", "chitin_dark", "shell", "horn", "metal", "spike", "gold", "blade", "eye", "tegmen")
INSECT_PARENTS = {"antenna_right": "head", "antenna_left": "head", "tail": "body", "wing_right": "body", "wing_left": "body",
                  "wing_right_low": "body", "wing_left_low": "body"}

BEETLE = pal([(16, 24, 46), (24, 36, 66), (32, 50, 88), (44, 68, 114), (62, 92, 144), (96, 132, 186), (150, 186, 226)],
             [(10, 14, 28), (16, 22, 40), (24, 32, 56), (36, 46, 74)],
             [(28, 30, 36), (40, 42, 50), (54, 56, 64)],
             [(120, 190, 230), (150, 214, 244), (196, 236, 252)],
             {"shell": [(14, 30, 62), (20, 44, 92), (28, 62, 124), (40, 86, 160), (60, 118, 196), (110, 170, 230), (180, 222, 250)],
              "shell_rim": [(150, 170, 190), (180, 196, 212)],
              "horn": [(18, 22, 34), (30, 36, 52), (46, 54, 76), (80, 92, 120), (140, 156, 186)]})
MANTIS = pal([(40, 70, 26), (54, 92, 34), (70, 116, 44), (88, 140, 56), (110, 164, 70), (150, 198, 98), (200, 232, 150)],
             [(30, 54, 22), (40, 70, 28), (52, 88, 36), (66, 106, 44)],
             [(98, 120, 60), (120, 142, 74), (142, 162, 90)],
             [(150, 170, 60), (186, 204, 84), (222, 232, 130)],
             {"blade": [(120, 150, 90), (160, 190, 120), (200, 224, 160), (232, 244, 210)],
              "blade_dark": [(52, 70, 34), (70, 90, 44)],
              "tegmen": [(60, 110, 40), (76, 132, 50), (94, 152, 60), (116, 174, 78), (150, 200, 110)],
              "tegmen_vein": [(150, 186, 96), (176, 206, 120)]})
WASP = pal([(14, 12, 10), (22, 20, 16), (32, 28, 22), (46, 40, 30), (70, 62, 48), (120, 110, 90)],
           [(10, 8, 6), (18, 16, 12), (28, 24, 18), (40, 34, 26)],
           [(60, 46, 20), (80, 62, 28), (100, 78, 36)],
           [(110, 30, 20), (150, 44, 26), (190, 70, 36)],
           {"stripe": [(150, 98, 10), (190, 132, 16), (222, 168, 28), (240, 196, 54), (250, 222, 110)],
            "wing": [(200, 186, 150, 165), (214, 202, 168, 178), (228, 218, 190, 190)], "vein": [(60, 48, 24, 230), (84, 66, 34, 230)]})
ANT = pal([(52, 16, 10), (76, 24, 14), (100, 34, 20), (124, 46, 26), (150, 62, 36), (184, 96, 60), (220, 150, 110)],
          [(36, 12, 8), (50, 18, 10), (66, 24, 14), (84, 32, 18)],
          [(40, 22, 16), (54, 30, 22), (70, 40, 28)],
          [(20, 16, 16), (36, 30, 30), (60, 52, 52)],
          {"mandible_dark": [(26, 10, 6), (36, 14, 8)]})
QUEEN = pal([(36, 16, 40), (52, 24, 58), (70, 34, 78), (92, 46, 100), (116, 62, 124), (152, 96, 160), (200, 150, 206)],
            [(24, 10, 28), (36, 16, 40), (50, 24, 54), (64, 32, 70)],
            [(60, 40, 30), (84, 58, 40), (108, 78, 52)],
            [(200, 150, 40), (230, 184, 60), (250, 220, 120)],
            {"gold": [(120, 84, 20), (160, 116, 30), (198, 152, 44), (226, 186, 70), (246, 220, 130)],
             "wing": [(200, 170, 220, 165), (214, 190, 232, 178), (228, 210, 242, 190)], "vein": [(140, 100, 60, 230), (176, 132, 70, 230)]})
LORD = pal([(10, 10, 12), (16, 16, 20), (24, 24, 30), (34, 34, 42), (50, 50, 60), (80, 80, 94)],
           [(6, 6, 8), (12, 12, 16), (20, 20, 26), (30, 30, 38)],
           [(40, 20, 20), (58, 28, 26), (76, 36, 32)],
           [(150, 20, 20)],
           {"metal": [(44, 46, 54), (62, 66, 76), (84, 88, 100), (108, 114, 128), (140, 146, 160), (186, 192, 206), (226, 230, 240)],
            "horn": [(30, 28, 30), (50, 46, 46), (80, 74, 70), (130, 122, 112), (190, 182, 168)],
            "eye_glow": [(170, 20, 16), (200, 30, 22), (230, 52, 30)], "eye_core_glow": [(255, 170, 90)],
            "wing": [(30, 26, 40, 170), (40, 34, 54, 180), (52, 44, 70, 190)], "vein": [(14, 12, 18, 240), (24, 20, 30, 240)]})
SOLDIER = pal(ANT["chitin"], ANT["chitin_dark"], ANT["joint"], ANT["eye"],
              {"eye_glow": [(200, 120, 30), (240, 170, 50)]})



def grown(palette, metal, spike, core, **more):
    """A greater kind's palette: its own, with metal plates, spikes and a glowing core."""
    return {**palette, "metal": metal, "spike": spike, "core_glow": core, **more}


GOLD = [(120, 84, 20), (160, 116, 30), (198, 152, 44), (226, 186, 70), (246, 220, 130)]
STEEL = [(60, 64, 74), (84, 90, 102), (112, 120, 134), (146, 154, 170), (190, 198, 212), (228, 234, 244)]
BONE = [(110, 100, 84), (150, 138, 116), (190, 178, 152), (226, 216, 192)]
GREATER = {
    "beetle": grown(BEETLE, GOLD, [(150, 170, 200), (190, 208, 230), (226, 238, 250)], [(90, 220, 255), (180, 244, 255)],
                    shell_rim=[(226, 186, 70), (246, 220, 130)],
                    horn=[(120, 84, 20), (170, 124, 34), (210, 164, 54), (238, 200, 92), (252, 230, 150)]),
    "mantis": grown(MANTIS, [(20, 60, 50), (28, 84, 68), (40, 110, 88), (58, 140, 110), (96, 180, 146), (160, 220, 190)],
                    [(110, 20, 40), (150, 32, 52), (190, 54, 70), (226, 96, 100)], [(255, 90, 110), (255, 170, 170)],
                    blade=[(120, 26, 44), (160, 40, 58), (200, 70, 82), (236, 130, 130)], blade_dark=[(70, 14, 28), (94, 22, 38)]),
    "wasp": grown(WASP, GOLD, [(30, 26, 22), (56, 48, 40), (96, 84, 70)], [(255, 120, 40), (255, 200, 110)],
                  stripe=[(120, 20, 10), (160, 32, 14), (200, 50, 20), (228, 80, 34), (246, 130, 70)],
                  wing=[(232, 170, 120, 165), (244, 190, 142, 178), (252, 212, 172, 190)], vein=[(90, 24, 12, 230), (120, 36, 16, 230)]),
    "ant": grown(ANT, STEEL, BONE, [(255, 70, 40), (255, 160, 110)], blade=STEEL[2:]),
}

MODELS = {
    "beetle_insectar": dict(vpb=32, hitbox=(0.7, 1.9), grid=beetle, palettes=BEETLE, gloss=GLOSS, parents=INSECT_PARENTS),
    "mantis_insectar": dict(vpb=32, hitbox=(0.6, 2.0), grid=mantis, palettes=MANTIS, gloss=GLOSS, parents=INSECT_PARENTS),
    "wasp_insectar": dict(vpb=32, hitbox=(0.6, 1.8), grid=wasp, palettes=WASP, gloss=GLOSS, parents=INSECT_PARENTS),
    "ant_insectar": dict(vpb=32, hitbox=(0.6, 1.8), grid=ant, palettes=ANT, gloss=GLOSS, parents=INSECT_PARENTS),
    "greater_beetle_insectar": dict(vpb=32, hitbox=(0.8, 2.1), grid=lambda: beetle(True), palettes=GREATER["beetle"], gloss=GLOSS, parents=INSECT_PARENTS),
    "greater_mantis_insectar": dict(vpb=32, hitbox=(0.7, 2.2), grid=lambda: mantis(True), palettes=GREATER["mantis"], gloss=GLOSS, parents=INSECT_PARENTS),
    "greater_wasp_insectar": dict(vpb=32, hitbox=(0.7, 2.0), grid=lambda: wasp(True), palettes=GREATER["wasp"], gloss=GLOSS, parents=INSECT_PARENTS),
    "greater_ant_insectar": dict(vpb=32, hitbox=(0.7, 2.0), grid=lambda: ant(True), palettes=GREATER["ant"], gloss=GLOSS, parents=INSECT_PARENTS),
    "insect_queen": dict(vpb=28, hitbox=(0.8, 2.3), grid=queen, palettes=QUEEN, gloss=GLOSS, parents=INSECT_PARENTS),
    "insect_lord": dict(vpb=32, hitbox=(0.8, 2.2), grid=lord, palettes=LORD, gloss=GLOSS, parents=INSECT_PARENTS),
    "insect_soldier": dict(vpb=32, hitbox=(0.9, 0.6), grid=soldier, palettes=SOLDIER, gloss=GLOSS,
                           parents={"head": "body", "tail": "body", **{f"leg_{i}": "body" for i in range(1, 7)}}),
}
