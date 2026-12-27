"""The awakened forms' looks: sculpted parts drawn over the player's own model while a form is held (forms/client/
FormLookLayer), built with the race sculpt kit (scripts/races: sculpt.py shapes, bodykit.py export) from the
hand-placed sprites on the Design canvas "SlimePack Awakened Forms"
(its artboard Main is FormParts.dc.html beside this file: sprites as JSON between /*SPRITES*/ and /*END*/, plus
"glow" - characters that light up - and "thick" - characters extruded two voxels deep instead of one).

  python -P scripts/forms/looks.py [look ...]      every (or the named) look ->
        assets/tensura_anotherworld/geometry/look/<look>.json, textures/entity/look/<look>.png (+ _glow.png), and
        previews in <PREVIEWS>: <look>.png (front, side, back, 3/4 - at rest and in flight) on Steve's skin. The
        previews are the game's own output: gradle runs FormLookDumpTest (JsonModel + FormLookLayer.pose + ModelPart's
        transforms, vertices caught to build/look-quads/), and this draws those quads - nothing is re-posed here.

Root bones are named for the player part they follow (head, body, right_arm, left_arm) and pivot where it does;
FormLookLayer poses the children: wing_right/_left (+ _tip) folded down the back at rest, spread and beating in flight;
halo floats.
"""
import json
import math
import os
import pathlib
import subprocess
import sys
import zipfile

sys.dont_write_bytecode = True
HERE = pathlib.Path(__file__).resolve().parent
REPO = HERE.parent.parent
sys.path.insert(0, str(REPO / "scripts/races"))

from PIL import Image  # noqa: E402

import bodykit  # noqa: E402
from sculpt import Grid, noise  # noqa: E402

ASSETS = REPO / "src/main/resources/assets/tensura_anotherworld"
PREVIEWS = pathlib.Path(os.environ.get("PREVIEWS", REPO / "build/previews")) / "forms"   # set PREVIEWS to draw them elsewhere
VPB = 32                     # voxels a block: half a model pixel each, so textures are 32x
V = 16 / VPB
W, L, H = 112, 40, 96        # grid: wide enough for spread wings, tall enough for a halo
CX, CY = W / 2, L / 2


def g_at(mx, my, mz):
    """Model pixels (x the creature's left, y down from the neck, z backward) -> grid units (voxel corners)."""
    return (mx / V + CX, CY - mz / V, (24 - my) / V)


def sprites():
    text = (HERE / "FormParts.dc.html").read_text(encoding="utf-8")
    start, end = text.index("/*SPRITES*/") + len("/*SPRITES*/"), text.index("/*END*/")
    return {s["name"]: s for s in json.loads(text[start:end])}


def colour(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in range(0, len(h), 2)) + ((255,) if len(h) == 6 else ())


class LookGrid(Grid):
    """A grid whose sprite voxels keep the colour that was placed for them (sculpted materials take palettes)."""

    def __init__(self):
        super().__init__(W, L, H)
        self.rgb = {}

    def sprite(self, s, at, bone):
        """Places sprite s: at(col, row, depth) -> grid voxel; each pixel one voxel, two deep where "thick"."""
        pal = {k: colour(v) for k, v in s["pal"].items()}
        for row, line in enumerate(s["rows"]):
            for col, ch in enumerate(line):
                if ch not in pal:
                    continue
                for depth in range(2 if ch in s.get("thick", "") else 1):
                    p = at(col, row, depth)
                    self.mat[p] = "sprite_glow" if ch in s.get("glow", "") else "sprite"
                    self.bone[p] = bone
                    self.rgb[p] = pal[ch]
        return self

    def mirror_x(self):
        for (x, y, z), c in list(self.rgb.items()):
            if x < self.W / 2:
                self.rgb[(self.W - 1 - x, y, z)] = c
        return super().mirror_x()

    def colours(self, palettes, **kw):
        out = super().colours(dict(palettes, sprite=[(0, 0, 0)], sprite_glow=[(0, 0, 0)]), **kw)
        out.update({p: c for p, c in self.rgb.items() if p in self.mat and self.mat[p].startswith("sprite")})
        return out


def tube_model(g, pts, radii, mat):
    """A tapered tube through model-pixel points (radii in model pixels)."""
    g.tube([g_at(*p) for p in pts], [r / V for r in radii], mat)


# ---- the Demon Lord: horns, wings ------------------------------------------------------------------------------------

def demon_lord():
    g = LookGrid()
    sp = sprites()
    # horns: from the brow's top corners, swept back, the tips turned up
    g.on("head")
    g.pivot("head", g_at(0, 0, 0)).pivot("body", g_at(0, 0, 0))
    horn = [(-2.6, -7.4, -2.2), (-3.4, -9.0, -1.4), (-4.1, -10.5, 0.2), (-4.5, -11.5, 2.2), (-4.5, -12.0, 4.0),
            (-4.2, -12.9, 5.4), (-3.8, -14.2, 6.1)]
    tube_model(g, horn, [1.35, 1.2, 1.0, 0.85, 0.65, 0.45, 0.2], "horn")
    g.paint(lambda x, y, z: z * V > 24 + 12.4, "horn_tip", {"head"})                 # pale above y -12.4
    g.paint(lambda x, y, z: z * V < 24 + 8.6, "horn_base", {"head"})                 # dark ridged base
    g.paint(lambda x, y, z: 24 + 8.0 < z * V < 24 + 10.0 and noise(int(x), int(y), int(z)) < 0.14, "crack_glow", {"head"})   # magicule cracks
    # wing roots: bony mounts between the shoulder blades
    g.on("body")
    for mx in (-1.6,):
        c = g_at(mx, 1.6, 2.3)
        g.ellipsoid(c, (1.5 / V, 0.6 / V, 1.3 / V), "root")
    # the right wing from its sprite (seen from behind, root at column 0), membrane 0.5 px behind the back
    root_x, root_row = -1.0, 12

    def at(col, row, depth):
        return (int(CX + root_x / V) - 1 - col, int(CY - 3.0 / V) - depth, int((24 - 1.5) / V) - 1 - (row - root_row))
    g.sprite(sp["demon_wing"], at, "wing_right")
    g.rebone(lambda x, y, z, b: "wing_right_tip" if b == "wing_right" and x < CX + root_x / V - 20 else b)
    g.pivot("wing_right", g_at(root_x, 1.5, 3.0))
    g.pivot("wing_right_tip", g_at(root_x - 10.0, 1.5 - 4.0, 3.0))
    g.mirror_x()
    return dict(grid=g, vpb=VPB, hitbox=(0.6, 1.8),
                palettes={"horn": [(18, 10, 22), (31, 20, 38), (47, 34, 54), (67, 50, 72), (90, 69, 96)],
                          "horn_base": [(12, 6, 15), (22, 13, 27), (34, 22, 40), (46, 31, 52)],
                          "horn_tip": [(106, 90, 112), (143, 126, 138), (184, 169, 158), (220, 207, 189)],
                          "crack_glow": [(255, 58, 82)],
                          "root": [(27, 17, 33), (42, 30, 50), (59, 42, 71), (84, 64, 98)]},
                parents={"wing_right": "body", "wing_left": "body", "wing_right_tip": "wing_right", "wing_left_tip": "wing_left"})


# ---- the True Hero: halo, circlet, pauldrons, emblem -------------------------------------------------------------------

def true_hero():
    g = LookGrid()
    sp = sprites()
    # pauldrons first (carving them must not touch the rest): three steel lames over the shoulder, gold-edged
    g.on("right_arm")
    for i, (c, r) in enumerate((((-6.2, 0.1, 0.0), (3.0, 1.7, 3.0)), ((-6.7, 1.4, 0.0), (3.0, 1.5, 3.1)),
                                ((-7.1, 2.7, 0.0), (2.7, 1.3, 3.0)))):
        g.ellipsoid(g_at(*c), tuple(v / V for v in r), f"steel#{i}", over=False)

    def under(x, y, z):
        mx, my, mz = (x - CX) * V, 24 - z * V, (CY - y) * V
        return (-8.5 <= mx <= -3.5 and my >= -0.5 and abs(mz) <= 2.5) or mx > -3.6 or my > 4.2
    g.carve(under)
    for p in [p for p, m in g.mat.items() if m.startswith("steel") and (p[0], p[1], p[2] - 1) not in g.mat]:
        g.mat[p] = "gold"                                                               # each lame's lower rim gilded
    g.paint(lambda x, y, z: 24 - z * V < 0.5 and (CX - x) * V > 5.7 and (CX - x) * V < 6.7 and abs((CY - y) * V) < 0.6,
            "gold", {"right_arm"})                                                      # a rivet on top
    # a circlet just outside the head, a sun-gold stone at the brow
    g.on("head")
    g.pivot("head", g_at(0, 0, 0)).pivot("body", g_at(0, 0, 0))
    lo, hi = g_at(-4.5, -5.0, 4.5), g_at(4.5, -6.0, -4.5)

    def band(x, y, z):
        mx, my, mz = (x - CX) * V, 24 - z * V, (CY - y) * V
        return -6.0 <= my <= -5.0 and 4.0 <= max(abs(mx), abs(mz)) <= 4.5
    g.fill(band, "gold", (lo, hi))
    for dx, dy in ((0, 0), (-0.5, 0), (0, -0.5), (-0.5, -0.5), (0, 0.5), (-0.5, 0.5)):
        g.put(tuple(int(v) for v in g_at(dx, -5.5 + dy, -4.5)), "stone_glow")
    # the halo, flat above the head (its sprite is seen from above)
    g.on("halo")
    s = sp["hero_halo"]
    g.sprite(s, lambda col, row, depth: (int(CX - s["w"] / 2) + col, int(CY + s["h"] / 2) - 1 - row, int((24 + 11.0) / V) - depth), "halo")
    g.pivot("halo", g_at(0, -11.0, 0))
    # the emblem on the chest
    e = sp["hero_emblem"]
    g.sprite(e, lambda col, row, depth: (int(CX - e["w"] / 2) + col, int(CY + 2.5 / V), int((24 - 1.0) / V) - 1 - row), "body")
    g.pivot("right_arm", g_at(-5, 2, 0))
    g.mirror_x()
    return dict(grid=g, vpb=VPB, hitbox=(0.6, 1.8),
                palettes={"gold": [(122, 78, 16), (176, 120, 24), (224, 165, 42), (255, 213, 74), (255, 238, 160)],
                          "stone_glow": [(255, 236, 140)],
                          "steel": [(70, 80, 94), (101, 112, 126), (138, 150, 164), (176, 187, 199), (214, 222, 231)]},
                parents={"halo": "head"})


LOOKS = {"demon_lord": demon_lord, "true_hero": true_hero}


# ---- previews: the look on Steve -----------------------------------------------------------------------------------

SKIN_BOXES = {  # part: (pivot, box origin rel. pivot, size, uv) - the wide player model
    "head": ((0, 0, 0), (-4, -8, -4), (8, 8, 8), (0, 0)), "body": ((0, 0, 0), (-4, 0, -2), (8, 12, 4), (16, 16)),
    "right_arm": ((-5, 2, 0), (-3, -2, -2), (4, 12, 4), (40, 16)), "left_arm": ((5, 2, 0), (-1, -2, -2), (4, 12, 4), (32, 48)),
    "right_leg": ((-1.9, 12, 0), (-2, 0, -2), (4, 12, 4), (0, 16)), "left_leg": ((1.9, 12, 0), (-2, 0, -2), (4, 12, 4), (16, 48))}


def skin():
    jar = next((REPO / "build/moddev/artifacts").glob("*client-extra*.jar"))
    with zipfile.ZipFile(jar) as z, z.open("assets/minecraft/textures/entity/player/wide/steve.png") as f:
        return Image.open(f).convert("RGBA")


def player_quads(img):
    """Steve as texel quads in bodykit.quads' world space (x the creature's left, y up from the feet, z toward the front)."""
    px = img.load()
    out = []
    for part, ((pvx, pvy, pvz), (ox, oy, oz), (w, h, d), (u, v)) in SKIN_BOXES.items():
        x0, y0, z0 = pvx + ox, pvy + oy, pvz + oz
        x1, y1, z1 = x0 + w, y0 + h, z0 + d
        # face: (texture origin, tw, th, fn(i, j) -> model point of texel corner (i along u, j along v), normal)
        faces = [((u + d, v + d), w, h, lambda i, j: (x0 + i, y0 + j, z0), (0, 0, -1)),                 # front
                 ((u + 2 * d + w, v + d), w, h, lambda i, j: (x1 - i, y0 + j, z1), (0, 0, 1)),          # back
                 ((u, v + d), d, h, lambda i, j: (x0, y0 + j, z1 - i), (-1, 0, 0)),                     # right side
                 ((u + d + w, v + d), d, h, lambda i, j: (x1, y0 + j, z0 + i), (1, 0, 0)),              # left side
                 ((u + d, v), w, d, lambda i, j: (x0 + i, y0, z1 - j), (0, -1, 0))]                     # top
        for (tu, tv), tw, th, at, n in faces:
            for j in range(th):
                for i in range(tw):
                    c = px[tu + i, tv + j]
                    if c[3] == 0:
                        continue
                    corners = [at(a, b) for a, b in ((i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1))]
                    out.append(([(p[0], 24 - p[1], -p[2]) for p in corners], c, (n[0], -n[1], -n[2])))
    return out


def dumped(name, state, tex):
    """FormLookDumpTest's quads for a look in one state, as bodykit.quads gives them (texel quads, world space)."""
    verts = json.loads((REPO / f"build/look-quads/{name}_{state}.json").read_text())["vertices"]
    px, (TW, TH) = tex.load(), tex.size
    out = []
    for q in range(0, len(verts), 4):
        c = [(v[0] * 16, v[1] * 16, v[2] * 16, v[3] * TW, v[4] * TH) for v in verts[q:q + 4]]
        e1, e3 = [c[1][k] - c[0][k] for k in range(3)], [c[3][k] - c[0][k] for k in range(3)]
        n = (e1[1] * e3[2] - e1[2] * e3[1], e1[2] * e3[0] - e1[0] * e3[2], e1[0] * e3[1] - e1[1] * e3[0])
        ln = math.sqrt(sum(v * v for v in n)) or 1
        n = (n[0] / ln, -n[1] / ln, -n[2] / ln)
        su = max(1, round(math.hypot(c[1][3] - c[0][3], c[1][4] - c[0][4])))
        sv = max(1, round(math.hypot(c[3][3] - c[0][3], c[3][4] - c[0][4])))

        def at(s, t):                                   # bilinear over the quad: corners 0 (0,0) 1 (1,0) 2 (1,1) 3 (0,1)
            w = ((1 - s) * (1 - t), s * (1 - t), s * t, (1 - s) * t)
            return [sum(w[i] * c[i][k] for i in range(4)) for k in range(5)]
        for j in range(sv):
            for i in range(su):
                m = at((i + 0.5) / su, (j + 0.5) / sv)
                col = px[min(TW - 1, int(m[3])), min(TH - 1, int(m[4]))]
                if col[3] == 0:
                    continue
                corners = [at(a / su, b / sv) for a, b in ((i, j), (i + 1, j), (i + 1, j + 1), (i, j + 1))]
                out.append(([(p[0], 24 - p[1], -p[2]) for p in corners], col, n))
    return out


def dump():
    """Runs FormLookDumpTest, which writes the game's own quads for every look and state to build/look-quads/."""
    gradle = REPO / ("gradlew.bat" if sys.platform == "win32" else "gradlew")
    r = subprocess.run([str(gradle), "test", "--tests", "*FormLookDumpTest", "--rerun", "-q"], cwd=REPO)
    if r.returncode:
        raise SystemExit("FormLookDumpTest failed (see build/reports/tests)")


def previews(name, tex, glow):
    PREVIEWS.mkdir(parents=True, exist_ok=True)
    body = player_quads(skin())
    lit = Image.alpha_composite(tex, glow) if glow.getbbox() else tex
    rows = []
    for state in range(3):                              # at rest, then two moments of a wingbeat (FormLookDumpTest.STATES)
        qs = body + dumped(name, state, lit)
        views = [bodykit.render(qs, yaw, pitch, 7, bounds=(-30, 30, -2, 46)) for yaw, pitch in ((0, 0), (90, 0), (180, 0), (-35, 15), (210, 15))]
        rows.append(bodykit.strip(views))
    sheet = Image.new("RGBA", (max(r.width for r in rows), sum(r.height for r in rows)), (60, 60, 70, 255))
    y = 0
    for r in rows:
        sheet.paste(r, (0, y))
        y += r.height
    sheet.convert("RGB").save(PREVIEWS / f"{name}.png")


def main(names):
    built = []
    for name in names or LOOKS:
        m = LOOKS[name]()
        model, tex, glow, stats, _ = bodykit.export(name, dict(m, grid=lambda g=m["grid"]: g))
        bodykit.write_json(ASSETS / f"geometry/look/{name}.json", model)
        (ASSETS / "textures/entity/look").mkdir(parents=True, exist_ok=True)
        tex.save(ASSETS / f"textures/entity/look/{name}.png", optimize=True)
        mask = ASSETS / f"textures/entity/look/{name}_glow.png"
        if glow.getbbox():
            glow.save(mask, optimize=True)
        else:
            mask.unlink(missing_ok=True)
        built.append((name, tex, glow))
        print(f"{name}: {stats}")
    dump()
    for name, tex, glow in built:
        previews(name, tex, glow)


if __name__ == "__main__":
    main(sys.argv[1:])
