"""Voxel sculpting for the race bodies and creatures (ported from Path of Immortals' spirit beasts): shapes (ellipsoids,
tapered capsules, turned slabs) filled into a grid, each voxel holding a material and the bone it moves with; colour per
voxel from the material's palette (blotchy noise, lit from above); out through bodykit.py as a JSON model, one texel a
voxel.

Grid coords: x across (0..W, the creature's RIGHT side at low x - sculpt that half, mirror_x() makes the left), y front
to back (the face at high y), z up from the ground (the feet on z 0).

    g = Grid(40, 24, 64)
    g.on("right_leg").capsule((15, 12, 30), (15, 12, 2), 3.6, 3.0, "fur")      # bone first, then shapes
    g.on("head").ellipsoid((20, 13, 54), (7, 7, 7.5), "fur")
    g.pivot("head", (20, 12, 47))                                              # where a bone turns
    g.mirror_x()                                                               # the right half onto the left, bones swapped
"""
import math
import random
import zlib


def side(bone):
    """A right bone's left twin: right_arm -> left_arm, wing_right_low -> wing_left_low, leg_1 -> leg_2 (an insect's
    legs: odd on the right, even on the left)."""
    if bone.startswith("leg_") and bone[4:].isdigit():
        n = int(bone[4:])
        return f"leg_{n + 1 if n % 2 else n - 1}"
    parts = bone.split("_")
    return "_".join({"right": "left", "left": "right"}.get(p, p) for p in parts)


def noise(*key):
    """A steady number in [0, 1) for a key (the same every run, unlike hash())."""
    return zlib.crc32(repr(key).encode()) % 10007 / 10007


class Grid:
    def __init__(self, W, L, H, k=1.0, seed=7):
        """A W x L x H grid in sculpt units; k scales everything after (a form k times the size of the one drawn)."""
        self.k = k
        self.W, self.L, self.H = (int(math.ceil(v * k)) for v in (W, L, H))
        self.mat = {}                       # (x, y, z) -> material
        self.bone = {}                      # (x, y, z) -> bone
        self.pivots = {}                    # bone -> (x, y, z) in voxels
        self.cur = "body"
        self.rng = random.Random(seed)

    # ---- shapes ----------------------------------------------------------------------------------------------------

    def on(self, bone):
        """Shapes after this belong to `bone`."""
        self.cur = bone
        return self

    def fill(self, inside, mat, box, over=True):
        (x0, y0, z0), (x1, y1, z1) = box
        for x in range(max(0, int(math.floor(x0))), min(self.W, int(math.ceil(x1)))):
            for y in range(max(0, int(math.floor(y0))), min(self.L, int(math.ceil(y1)))):
                for z in range(max(0, int(math.floor(z0))), min(self.H, int(math.ceil(z1)))):
                    if inside(x + 0.5, y + 0.5, z + 0.5) and (over or (x, y, z) not in self.mat):
                        self.mat[(x, y, z)] = mat
                        self.bone[(x, y, z)] = self.cur
        return self

    def ellipsoid(self, c, r, mat, over=True):
        cx, cy, cz = (v * self.k for v in c)
        rx, ry, rz = (v * self.k for v in r)
        return self.fill(lambda x, y, z: ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 + ((z - cz) / rz) ** 2 <= 1,
                         mat, ((cx - rx, cy - ry, cz - rz), (cx + rx, cy + ry, cz + rz)), over)

    def capsule(self, a, b, ra, rb, mat, over=True, squash=(1, 1, 1)):
        """A tapered capsule from a (radius ra) to b (radius rb); squash scales the radius per axis (x, y, z)."""
        k = self.k
        a, b, ra, rb = [v * k for v in a], [v * k for v in b], ra * k, rb * k
        ax, ay, az = a
        dx, dy, dz = b[0] - ax, b[1] - ay, b[2] - az
        L2 = dx * dx + dy * dy + dz * dz or 1e-9
        sx, sy, sz = squash

        def inside(x, y, z):
            t = max(0.0, min(1.0, ((x - ax) * dx + (y - ay) * dy + (z - az) * dz) / L2))
            r = ra + (rb - ra) * t
            return ((x - ax - dx * t) / sx) ** 2 + ((y - ay - dy * t) / sy) ** 2 + ((z - az - dz * t) / sz) ** 2 <= r * r
        m = max(ra, rb) * max(squash)
        return self.fill(inside, mat, ((min(ax, b[0]) - m, min(ay, b[1]) - m, min(az, b[2]) - m),
                                       (max(ax, b[0]) + m, max(ay, b[1]) + m, max(az, b[2]) + m)), over)

    def tube(self, points, radii, mat, over=True, squash=(1, 1, 1)):
        """Capsules through a run of points (a tail, a neck, a horn's curve), the radius going point to point."""
        for k in range(len(points) - 1):
            self.capsule(points[k], points[k + 1], radii[k], radii[k + 1], mat, over, squash)
        return self

    def slab(self, c, size, tilt, mat, yaw=0.0, roll=0.0, over=True):
        """A box (w across, l along, h up) centred at c, tipped back by tilt degrees (its top toward low y), turned by
        yaw (about z), rolled by roll (about y)."""
        c, (w, l, h) = [v * self.k for v in c], [v * self.k for v in size]
        t, yw, rl = math.radians(tilt), math.radians(yaw), math.radians(roll)

        def inside(x, y, z):
            px, py, pz = x - c[0], y - c[1], z - c[2]
            px, py = px * math.cos(yw) + py * math.sin(yw), -px * math.sin(yw) + py * math.cos(yw)
            py, pz = py * math.cos(t) - pz * math.sin(t), py * math.sin(t) + pz * math.cos(t)
            px, pz = px * math.cos(rl) + pz * math.sin(rl), -px * math.sin(rl) + pz * math.cos(rl)
            return abs(px) <= w / 2 and abs(py) <= l / 2 and abs(pz) <= h / 2
        m = max(w, l, h)
        return self.fill(inside, mat, ((c[0] - m, c[1] - m, c[2] - m), (c[0] + m, c[1] + m, c[2] + m)), over)

    def cone(self, base, tip, r, mat, over=True):
        """A cone (a horn, a claw, a spike) from a round base of radius r to a point."""
        return self.capsule(base, tip, r, 0.35 / self.k, mat, over)

    def sheet(self, pts, y, mat, thick=1.0, over=True):
        """A flat sheet one plane across (y from `y` to y + thick): the polygon pts [(x, z), ...] filled - a wing, a
        petal, a cape seen from behind. Flat on the grid, so it costs few boxes."""
        xs, zs = [p[0] for p in pts], [p[1] for p in pts]

        def inside(x, y_, z):
            if not (y <= y_ / 1 < y + thick):
                return False
            hit = False
            for i in range(len(pts)):
                (x0, z0), (x1, z1) = pts[i], pts[i - 1]
                if (z0 > z) != (z1 > z) and x < x0 + (z - z0) * (x1 - x0) / (z1 - z0):
                    hit = not hit
            return hit
        k = self.k
        return self.fill(lambda x, y_, z: inside(x / k, y_ / k, z / k), mat,
                         ((min(xs) * k, y * k, min(zs) * k), (max(xs) * k, (y + thick) * k, max(zs) * k)), over)

    def lines(self, segs, mat, r=0.5, bones=None, plane=None):
        """Voxels within r of any segment ((x, y, z), (x, y, z)) repainted (veins on a wing, a seam, a scar); with
        plane="xz" the distance ignores y (a vein through a sheet)."""
        def near(x, y, z):
            for a, b in segs:
                d = [b[i] - a[i] for i in range(3)]
                q = [x - a[0], y - a[1], z - a[2]]
                if plane == "xz":
                    d[1] = q[1] = 0
                L2 = sum(v * v for v in d) or 1e-9
                t = max(0.0, min(1.0, sum(q[i] * d[i] for i in range(3)) / L2))
                if sum((q[i] - d[i] * t) ** 2 for i in range(3)) <= r * r:
                    return True
            return False
        return self.paint(near, mat, bones)

    def paint(self, inside, mat, bones=None):
        """Recolour voxels already there where inside(x, y, z) holds (stripes, veins, a belly) - the shape stays; only
        the named bones' voxels if given. inside() gets sculpt units."""
        for p in list(self.mat):
            if (bones is None or self.bone[p] in bones) and inside(*((v + 0.5) / self.k for v in p)):
                self.mat[p] = mat
        return self

    def put(self, p, mat):
        """One voxel (sculpt units, scaled; a grid voxel exactly when k is 1)."""
        p = tuple(int(v * self.k) for v in p)
        if all(0 <= p[i] < (self.W, self.L, self.H)[i] for i in range(3)):
            self.mat[p] = mat
            self.bone.setdefault(p, self.cur)
        return self

    def carve(self, inside, bones=None):
        """Voxels removed where inside(x, y, z) holds (a mouth line, the cleft of a hoof, eye sockets); sculpt units;
        only the named bones' voxels if given."""
        for p in [p for p in self.mat if (bones is None or self.bone[p] in bones) and inside(*((v + 0.5) / self.k for v in p))]:
            del self.mat[p]
            del self.bone[p]
        return self

    def rebone(self, fn):
        """Bones reassigned after sculpting: fn(x, y, z, bone) -> bone, sculpt units (a serpent's body cut into
        segments along its length, a leg split at the knee)."""
        for p, b in list(self.bone.items()):
            self.bone[p] = fn(*((v + 0.5) / self.k for v in p), b)
        return self

    def pivot(self, bone, p):
        self.pivots[bone] = tuple(v * self.k for v in p)
        return self

    def mirror_x(self):
        """Made symmetric: the right half (x < W/2) copied onto the left, right bones named for their twins."""
        for (x, y, z), m in list(self.mat.items()):
            if x < self.W / 2:
                q = (self.W - 1 - x, y, z)
                self.mat[q] = m
                self.bone[q] = side(self.bone[(x, y, z)])
        for b, (x, y, z) in list(self.pivots.items()):
            if side(b) != b:
                self.pivots[side(b)] = (self.W - x, y, z)
        return self

    def front(self, x, z, mat, depth=0, bones=None):
        """The voxel `depth` in from the front-most one at sculpt column (x, z) painted (an eye, a mouth line, a button);
        with depth > 0 the ones in front of it carved away (set back into a socket). Only `bones` if given."""
        gx, gz = int(x * self.k), int(z * self.k)
        ys = sorted((p[1] for p in self.mat if p[0] == gx and p[2] == gz and (bones is None or self.bone[p] in bones)), reverse=True)
        if len(ys) <= depth:
            return self
        for y in ys[:depth]:
            del self.mat[(gx, y, gz)]
            del self.bone[(gx, y, gz)]
        self.mat[(gx, ys[depth], gz)] = mat
        return self

    def top(self, x, y, bones=None):
        """The z (sculpt units) just above the highest voxel at sculpt column (x, y), or None."""
        gx, gy = int(x * self.k), int(y * self.k)
        zs = [p[2] for p in self.mat if p[0] == gx and p[1] == gy and (bones is None or self.bone[p] in bones)]
        return (max(zs) + 1) / self.k if zs else None

    def outline(self, mat, of, against=None):
        """Voxels of material `of` (base name) that touch the outside (or a voxel of another material when `against`)
        repainted `mat` - a seam, an outline on a pattern."""
        hits = []
        for p, m in self.mat.items():
            if m.partition("#")[0] != of:
                continue
            for d in ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1)):
                q = self.mat.get((p[0] + d[0], p[1] + d[1], p[2] + d[2]))
                if (q is None and not against) or (against and q is not None and q.partition("#")[0] in against):
                    hits.append(p)
                    break
        for p in hits:
            self.mat[p] = mat
        return self

    def surface(self, y, z, left=True, mat=None):
        """Paint the outermost voxel on one side at sculpt (y, z) (a mark on a flank); its grid x or None."""
        y, z = int(y * self.k), int(z * self.k)
        xs = [x for x in range(self.W) if (x, y, z) in self.mat and ((x < self.W / 2) == left)]
        if not xs:
            return None
        x = min(xs) if left else max(xs)
        if mat:
            self.mat[(x, y, z)] = mat
        return x

    # ---- colour ----------------------------------------------------------------------------------------------------

    def colours(self, palettes, light=0.12, patch=2, gloss=(), calm=()):
        """Material -> colours (listed dark to light). Each voxel's shade from blotchy noise (patches of `patch` voxels,
        some per-voxel jitter), lighter open to the sky, darker underneath. Materials named `<base>#<n>` (one plate, one
        scale) take their base's palette at a tone of their own, lit on top and darker where they meet another piece.
        `gloss` bases (chitin, lacquer, metal) shade smooth: dark in the middle of the ramp, a bright rim where the
        surface turns up or forward, dark underneath and where another material meets them. `calm` bases (a spirit's
        body, smooth skin) shade by the form alone with only broad, faint mottling - no speckle at a distance."""
        out, tone = {}, {}
        for (x, y, z), m in sorted(self.mat.items()):
            base, _, piece = m.partition("#")
            pal = palettes[base]
            if base in calm:
                k = 0.42 + 0.14 * noise(x // 5, y // 5, z // 4, base)
                k += 0.28 * ((x, y, z + 1) not in self.mat) + 0.1 * ((x, y + 1, z) not in self.mat)
                if (x, y, z - 1) not in self.mat:
                    k -= 0.22
                if piece:
                    k += 0.3 * (noise(m) - 0.5)
            elif base in gloss:
                k = 0.38 + 0.1 * noise(x // 3, y // 3, z // 3, base) + 0.06 * noise(x, y, z)
                up, fwd = (x, y, z + 1) not in self.mat, (x, y + 1, z) not in self.mat
                side = (x + 1, y, z) not in self.mat or (x - 1, y, z) not in self.mat
                k += 0.42 * up + 0.2 * fwd + 0.08 * side
                if (x, y, z - 1) not in self.mat:
                    k -= 0.25
                if any(self.mat.get((x + dx, y + dy, z + dz), m).partition("#")[0] not in (base,) for dx, dy, dz in
                       ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))):
                    k -= 0.2
                if piece:
                    k += 0.25 * (noise(m) - 0.5)
                    if any(self.mat.get((x + dx, y + dy, z + dz), m) != m for dx, dy, dz in
                           ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, 1), (0, 0, -1))):
                        k -= 0.3
            elif piece:
                t = tone.setdefault(m, 0.25 + 0.5 * noise(m))
                k = t + 0.12 * (noise(x, y, z) - 0.5)
                if (x, y, z + 1) not in self.mat:
                    k += 0.3
                if any(self.mat.get((x + dx, y + dy, z + dz), m) != m for dx, dy, dz in
                       ((1, 0, 0), (-1, 0, 0), (0, 1, 0), (0, -1, 0), (0, 0, -1))):
                    k -= 0.35
            else:
                k = 0.7 * noise(x // patch, y // patch, z // patch, base) + 0.3 * noise(x, y, z)
                if (x, y, z + 1) not in self.mat:
                    k += light
                if (x, y, z - 1) not in self.mat:
                    k -= 0.2
            out[(x, y, z)] = tuple(pal[min(len(pal) - 1, max(0, int(k * len(pal))))])
        return out


def wing(g, bone, base, span, height, droop, y, low=False, mat="wing", vein="vein"):
    """A membrane wing flat across the back (one voxel thick at y): a long leaf from the root at base (x, z) out to the
    tip span away, `height` deep, the tip dropped by droop; veins from the root. Right side (mirror after); a negative droop lifts the tip."""
    bx, bz = base
    n = 14
    top, bot = [], []
    for i in range(n + 1):
        t = i / n
        w = height * (math.sin(math.pi * min(1.0, t * 1.15)) * 0.5 + 0.08) * (1 - 0.35 * t)
        cx_, cz_ = bx - span * t, bz - droop * t * t
        top.append((cx_, cz_ + w * (0.35 if low else 0.65)))
        bot.append((cx_, cz_ - w * (0.65 if low else 0.35)))
    g.on(bone).sheet(top + bot[::-1], y, mat)
    tipx, tipz = bx - span, bz - droop
    segs = [((bx, y, bz), (tipx + span * 0.08, y, tipz + height * 0.06 * (1 if not low else -1)))]
    for f, dz in ((0.55, 0.32), (0.75, -0.25), (0.4, -0.3)):
        segs.append(((bx - span * 0.15, y, bz), (bx - span * f, y, bz - droop * f * f + height * dz)))
    g.lines(segs, vein, r=0.55, bones=(bone,), plane="xz")
    rim = [q for q, m in g.mat.items() if m == mat and g.bone[q] == bone and any(
        (q[0] + dx, q[1], q[2] + dz) not in g.mat for dx, dz in ((1, 0), (-1, 0), (0, 1), (0, -1)))]
    for q in rim:                                               # the wing's edge, a vein all round
        g.mat[q] = vein
    g.pivot(bone, (bx + 0.5, y, bz))
