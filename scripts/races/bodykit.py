"""The race bodies and creatures of Tensura: Another World, sculpted in voxels (sculpt.py; one file a body family in
bodies/) and built here into the JSON models BodyModel draws (races/client/JsonModel): greedy boxes per bone, each face
its own texel rect (one texel a voxel, so the texture is the sculpt's own colours), faces the bone's own voxels cover
left out, a glow texture where a material glows (`*_glow`).

  python -P scripts/races/bodykit.py build [model ...]     every (or the named) model ->
        assets/tensura_anotherworld/geometry/<model>.json, textures/entity/<model>.png (+ <model>_glow.png),
        previews <PREVIEWS>/<model>.png (front, right, back, 3/4 front, 3/4 back, top - drawn from the exported model and
        texture, so the export is what's checked - with the hitbox outlined) and <model>_pose.png (walking, swinging,
        the head turned, wings flapping: BodyModel's animation), and contact.png (every model at one scale)
  python -P scripts/races/bodykit.py armour <client jar>   where worn armour sits on each body ("armor" in its geometry;
        build writes it too), with a preview of all of them in iron: <PREVIEWS>/armour.png

A body file defines MODELS = {name: dict(vpb=voxels a block, hitbox=(width, height) blocks at render scale 1,
grid=fn -> sculpted Grid, palettes={material: [colour dark .. light]} (RGB or RGBA), gloss=(materials shaded
smooth and glossy), calm=(materials shaded by form only), parents={bone: parent bone},
floating=bool (BodyModel bobs the body and beats the wings fast))}.

Model space (Minecraft's): x toward the creature's left, y DOWN (the feet on y 24), z backward (it faces -z), in
model pixels (1/16 block). Face keys name the box side by model axis: "x-" (its right), "x+", "y-" (top), "y+"
(bottom), "z-" (front), "z+" (back). A face's texel rect [u, v, w, h] runs along FACE_AXES - JsonModel maps the
corners the same way.
"""
import importlib.util
import json
import math
import os
import pathlib
import sys

sys.dont_write_bytecode = True

from PIL import Image, ImageDraw

HERE = pathlib.Path(__file__).resolve().parent
REPO = HERE.parent.parent
ASSETS = REPO / "src/main/resources/assets/tensura_anotherworld"
PREVIEWS = pathlib.Path(os.environ.get("PREVIEWS", REPO / "build/previews")) / "bodies"   # set PREVIEWS to draw them elsewhere

# face -> (normal axis, side, (u axis, u sign), (v axis, v sign)): u and v run from the box's low (sign +) or high (-)
# end of that model axis. Seen from outside, front/back/sides read upright (v down the model's y, which points down).
FACE_AXES = {
    "z-": (2, -1, (0, 1), (1, 1)),
    "z+": (2, 1, (0, -1), (1, 1)),
    "x-": (0, -1, (2, -1), (1, 1)),
    "x+": (0, 1, (2, 1), (1, 1)),
    "y-": (1, -1, (0, 1), (2, -1)),
    "y+": (1, 1, (0, 1), (2, -1)),
}
# model face -> the grid step past it (grid: x across = model x, y front = model -z, z up = model -y)
GRID_STEP = {"x-": (-1, 0, 0), "x+": (1, 0, 0), "y-": (0, 0, 1), "y+": (0, 0, -1), "z-": (0, 1, 0), "z+": (0, -1, 0)}


def load_models(names):
    out = {}
    sys.path.insert(0, str(HERE))
    for path in sorted((HERE / "bodies").glob("*.py")):
        spec = importlib.util.spec_from_file_location(path.stem, path)
        mod = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(mod)
        for name, m in mod.MODELS.items():
            if not names or name in names:
                out[name] = m
    missing = set(names) - set(out)
    if missing:
        raise SystemExit(f"no such model: {', '.join(sorted(missing))}")
    return out


# ---- voxels -> boxes ------------------------------------------------------------------------------------------------

def greedy(cells):
    """Disjoint boxes covering the cells, each ((x, y, z), (x1, y1, z1)) half-open: from each uncovered cell the box
    grown along the three axes in whichever order makes it biggest."""
    left = set(cells)
    out = []

    def grow(c, order):
        lo, hi = list(c), [v + 1 for v in c]
        for ax in order:
            while True:
                rng = [range(lo[a], hi[a]) if a != ax else (hi[ax],) for a in range(3)]
                if all((a, b, k) in left for a in rng[0] for b in rng[1] for k in rng[2]):
                    hi[ax] += 1
                else:
                    break
        return lo, hi
    for c in sorted(cells, key=lambda c: (c[2], c[1], c[0])):
        if c not in left:
            continue
        lo, hi = max((grow(c, o) for o in ((0, 1, 2), (1, 0, 2), (0, 2, 1), (2, 0, 1), (1, 2, 0), (2, 1, 0))),
                     key=lambda b: (b[1][0] - b[0][0]) * (b[1][1] - b[0][1]) * (b[1][2] - b[0][2]))
        for a in range(lo[0], hi[0]):
            for b in range(lo[1], hi[1]):
                for k in range(lo[2], hi[2]):
                    left.discard((a, b, k))
        out.append((tuple(lo), tuple(hi)))
    return out


def hidden(g, bone, lo, hi, face):
    """Whether the bone's own voxels cover every voxel just past this face of a grid box (then it can't be seen)."""
    step = GRID_STEP[face]
    ax = next(i for i in range(3) if step[i])
    k = hi[ax] if step[ax] > 0 else lo[ax] - 1
    others = [a for a in range(3) if a != ax]
    for a in range(lo[others[0]], hi[others[0]]):
        for b in range(lo[others[1]], hi[others[1]]):
            p = [0, 0, 0]
            p[ax], p[others[0]], p[others[1]] = k, a, b
            if g.bone.get(tuple(p)) != bone:
                return False
    return True


def pack(rects):
    """Shelf packing, tallest first: (width, height, {key: (u, v)})."""
    area = sum(w * h for _, w, h in rects)
    for side in (64, 128, 256, 512, 1024, 2048):
        if side * side < area:
            continue
        x = y = shelf = 0
        at, ok = {}, True
        for key, w, h in sorted(rects, key=lambda r: (-r[2], -r[1])):
            if w > side:
                ok = False
                break
            if x + w > side:
                x, y, shelf = 0, y + shelf, 0
            at[key] = (x, y)
            x += w
            shelf = max(shelf, h)
        if ok and y + shelf <= side:
            return side, max(16, -(-(y + shelf) // 16) * 16), at
    raise SystemExit("too many faces for a 2048 atlas")


def num(v):
    v = round(v, 4)
    return int(v) if float(v).is_integer() else v


def export(name, m):
    """A sculpt -> (model json, texture, glow, stats)."""
    g = m["grid"]()
    colours = g.colours(m["palettes"], gloss=m.get("gloss", ()), calm=m.get("calm", ()))
    V = 16 / m["vpb"]
    cx, cy = g.W / 2, g.L / 2

    def to_model(x, y, z):
        return ((x - cx) * V, 24 - z * V, (cy - y) * V)

    def to_grid(mx, my, mz):
        return (int(math.floor(mx / V + cx)), int(math.floor(cy - mz / V)), int(math.floor((24 - my) / V)))

    by_bone = {}
    for p, b in g.bone.items():
        by_bone.setdefault(b, set()).add(p)
    parents = m.get("parents", {})
    for b in by_bone:
        if b in parents and parents[b] not in by_bone and parents[b] is not None:
            raise SystemExit(f"{name}: bone {b}'s parent {parents[b]} has no voxels")
    boxes, rects = [], []
    for b, cells in sorted(by_bone.items()):
        for lo, hi in greedy(cells):
            a, c = to_model(*lo), to_model(*hi)
            mlo, mhi = [min(a[i], c[i]) for i in range(3)], [max(a[i], c[i]) for i in range(3)]
            i = len(boxes)
            boxes.append((b, lo, hi, mlo, mhi))
            for f, (n, _, (ua, _), (va, _)) in FACE_AXES.items():
                if hidden(g, b, lo, hi, f):
                    continue
                dims = [round((mhi[k] - mlo[k]) / V) for k in range(3)]
                rects.append(((i, f), dims[ua], dims[va]))
    W, H, at = pack(rects)
    tex = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    tp, gp = tex.load(), glow.load()
    translucent = False
    for (i, f), w, h in rects:
        b, lo, hi, mlo, mhi = boxes[i]
        u0, v0 = at[(i, f)]
        n, ns, (ua, us), (va, vs) = FACE_AXES[f]
        for ty in range(h):
            for tx in range(w):
                p = [0.0, 0.0, 0.0]
                p[ua] = mlo[ua] + (tx + 0.5) * V if us > 0 else mhi[ua] - (tx + 0.5) * V
                p[va] = mlo[va] + (ty + 0.5) * V if vs > 0 else mhi[va] - (ty + 0.5) * V
                p[n] = mhi[n] - V / 2 if ns > 0 else mlo[n] + V / 2
                q = to_grid(*p)
                c = colours[q]
                c = c if len(c) == 4 else c + (255,)
                translucent |= c[3] < 255
                tp[u0 + tx, v0 + ty] = c
                if g.mat[q].partition("#")[0].endswith("_glow"):
                    gp[u0 + tx, v0 + ty] = c[:3] + (255,)
    # bones: pivots in model space (g.pivot(), else the parent's, else the feet), nested by parent
    pivots = {}

    def pivot_of(b):
        if b not in pivots:
            if b in g.pivots:
                pivots[b] = to_model(*g.pivots[b])
            elif parents.get(b):
                pivots[b] = pivot_of(parents[b])
            else:
                pivots[b] = (0.0, 24.0, 0.0)
        return pivots[b]

    def bone_json(b):
        p = pivot_of(b)
        pp = pivot_of(parents[b]) if parents.get(b) else (0.0, 0.0, 0.0)
        out = {"name": b, "pivot": [num(p[k] - pp[k]) for k in range(3)], "boxes": []}
        for i, (bb, lo, hi, mlo, mhi) in enumerate(boxes):
            if bb != b:
                continue
            faces = {f: [at[(i, f)][0], at[(i, f)][1], w, h] for (j, f), w, h in rects if j == i}
            if faces:
                out["boxes"].append({"box": [num(mlo[k] - p[k]) for k in range(3)] + [num(mhi[k] - p[k]) for k in range(3)], "faces": faces})
        kids = sorted(c for c in by_bone if parents.get(c) == b)
        if kids:
            out["children"] = [bone_json(c) for c in kids]
        return out
    roots = [b for b in sorted(by_bone) if not parents.get(b)]
    model = {"texture": [W, H], "translucent": translucent, "bones": [bone_json(b) for b in roots]}
    fit = armour_fit(model)
    if fit:
        model["armor"] = fit
    ys = [p[2] for p in g.mat]
    stats = (f"{len(by_bone)} bones, {len(boxes)} boxes, {len(rects)} faces, texture {W}x{H}, "
             f"{round((max(ys) + 1) * V / 16, 2)} blocks tall")
    return model, tex, glow, stats, len(rects)


# ---- armour ------------------------------------------------------------------------------------------------------------

# a human's parts (vanilla's HumanoidModel): the box armour is cut for, from the part's pivot
HUMAN = {"head": (-4, -8, -4, 4, 0, 4), "body": (-4, 0, -2, 4, 12, 2), "right_arm": (-3, -2, -2, 1, 10, 2),
         "left_arm": (-1, -2, -2, 3, 10, 2), "right_leg": (-2, 0, -2, 2, 12, 2), "left_leg": (-2, 0, -2, 2, 12, 2)}


def armour_fit(model):
    """Where a human's armour sits on this body: part -> its box from the bone's own pivot, the way HUMAN's boxes are from
    theirs. Each part's box is its main mass - slices under a third of its thickest (horns, claws, wings) don't count - the
    body's cut at the legs, the legs' run to the ground. None for a body without a human's parts (a creature)."""
    at, boxes = {}, {}

    def walk(b, off):
        p = [off[i] + b["pivot"][i] for i in range(3)]
        at[b["name"]], boxes[b["name"]] = p, [x["box"] for x in b.get("boxes", [])]
        for c in b.get("children", []):
            walk(c, p)
    for b in model["bones"]:
        walk(b, [0, 0, 0])
    if any(p not in boxes for p in HUMAN):
        return None

    def extent(bs, axis, share=0.34):
        """The interval of the axis whose slices are thick enough: the run around the thickest one."""
        cuts = sorted({v for b in bs for v in (b[axis], b[axis + 3])})
        o = [a for a in range(3) if a != axis]
        area = [sum((b[o[0] + 3] - b[o[0]]) * (b[o[1] + 3] - b[o[1]]) for b in bs if b[axis] <= lo and b[axis + 3] >= hi)
                for lo, hi in zip(cuts, cuts[1:])]
        i = j = max(range(len(area)), key=lambda k: area[k])
        least = area[i] * share
        while i > 0 and area[i - 1] >= least:
            i -= 1
        while j < len(area) - 1 and area[j + 1] >= least:
            j += 1
        return cuts[i], cuts[j + 1]

    def cut(bs, lo, hi):
        return [b[:1] + [max(b[1], lo)] + b[2:4] + [min(b[4], hi)] + b[5:] for b in bs if min(b[4], hi) > max(b[1], lo)]
    legs = at["right_leg"][1]
    out = {}
    for part in HUMAN:
        bs, py = boxes[part], at[part][1]
        if part == "body":
            bs = cut(bs, at["head"][1] - py, legs - py)
        elif part == "head":
            bs = cut(bs, -99, 0.5)
        y = extent(bs, 1)
        if part == "body":
            y = (at["head"][1] - py, legs - py)
        elif part.endswith("leg"):
            y = (0, 24 - py)
        elif part.endswith("arm"):
            y = (min(b[1] for b in bs), max(b[4] for b in bs))
        bs = cut(bs, *y)
        x, z = extent(bs, 0), extent(bs, 2)
        if part.endswith("arm") and z[1] - z[0] > 2 * (x[1] - x[0]):          # held folded in front (a mantis's): only the shoulder is clad
            z = (-(x[1] - x[0]) / 2, (x[1] - x[0]) / 2)
        out[part] = [num(v) for v in (x[0], y[0], z[0], x[1], y[1], z[1])]
    return out


def armour_quads(model, posed, layers):
    """Vanilla's armour on the body as FittedArmor puts it there; layers = (layer_1, layer_2) textures."""
    fit, out, at = model["armor"], [], {}

    def walk(b, off):
        d = (posed or {}).get(b["name"], (0,) * 6)
        p = [off[i] + b["pivot"][i] + d[i] for i in range(3)]
        at[b["name"]] = (p, d[3:])
        for c in b.get("children", []):
            walk(c, p)
    for b in model["bones"]:
        walk(b, [0, 0, 0])
    uv = {"head": (0, 0), "body": (16, 16), "right_arm": (40, 16), "left_arm": (40, 16), "right_leg": (0, 16), "left_leg": (0, 16)}
    pieces = [(0, 1.0, ("head", "body", "right_arm", "left_arm", "right_leg", "left_leg")), (1, 0.5, ("body", "right_leg", "left_leg"))]
    for tex, grow, parts in pieces:
        px = layers[tex].convert("RGBA").load()
        for part in parts:
            h, f = HUMAN[part], fit[part]
            s = [(f[i + 3] - f[i]) / (h[i + 3] - h[i]) for i in range(3)]
            c = [(f[i + 3] + f[i]) / 2 - s[i] * (h[i + 3] + h[i]) / 2 for i in range(3)]
            (p, a), (w, t, d), (u, v) = at[part], [h[i + 3] - h[i] for i in range(3)], uv[part]
            R = rot(*a)
            left = part.startswith("left")
            sides = {"y-": (u + d, v, w, d), "y+": (u + d + w, v, w, d), "x+" if left else "x-": (u, v + d, d, t), "z-": (u + d, v + d, w, t),
                     "x-" if left else "x+": (u + d + w, v + d, d, t), "z+": (u + 2 * d + w, v + d, w, t)}
            lo, hi = [h[i] - grow for i in range(3)], [h[i + 3] + grow for i in range(3)]
            for face, (fu, fv, fw, fh) in sides.items():
                n, ns, (ua, us), (va, vs) = FACE_AXES[face]
                nrm = [ns * R[i][n] for i in range(3)]
                for ty in range(fh):
                    for tx in range(fw):
                        col = px[fu + (fw - 1 - tx if left else tx), fv + ty]
                        if col[3] == 0:
                            continue
                        corners = []
                        for a1, b1 in ((tx, ty), (tx + 1, ty), (tx + 1, ty + 1), (tx, ty + 1)):
                            q = [0.0] * 3
                            q[ua] = lo[ua] + (hi[ua] - lo[ua]) * a1 / fw if us > 0 else hi[ua] - (hi[ua] - lo[ua]) * a1 / fw
                            q[va] = lo[va] + (hi[va] - lo[va]) * b1 / fh if vs > 0 else hi[va] - (hi[va] - lo[va]) * b1 / fh
                            q[n] = hi[n] if ns > 0 else lo[n]
                            q = [c[i] + s[i] * q[i] for i in range(3)]
                            q = [p[i] + sum(R[i][k] * q[k] for k in range(3)) for i in range(3)]
                            corners.append((q[0], 24 - q[1], -q[2]))
                        out.append((corners, col, (nrm[0], -nrm[1], -nrm[2])))
    return out


# ---- the exported model drawn back (what JsonModel and BodyModel make of it) -------------------------------------------

def rot(xr, yr, zr):
    """ModelPart's rotation: Z * Y * X (radians), as a 3x3 row list."""
    cx, sx, cy, sy, cz, sz = math.cos(xr), math.sin(xr), math.cos(yr), math.sin(yr), math.cos(zr), math.sin(zr)
    X = [[1, 0, 0], [0, cx, -sx], [0, sx, cx]]
    Y = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    Z = [[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]
    mul = lambda A, B: [[sum(A[i][k] * B[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
    return mul(mul(Z, Y), X)


def pose(model, state, floating):
    """BodyModel.setupAnim's pose for a state (limb swing, amount, age, head yaw/pitch in degrees, attack): bone ->
    (dx, dy, dz, xRot, yRot, zRot) added to the rest pose."""
    ls, amt, age, hy, hp, atk = (state.get(k, 0) for k in ("swing", "amount", "age", "yaw", "pitch", "attack"))
    s, a = math.cos(ls * 0.6662), math.cos(ls * 0.6662 + math.pi)
    p = {"head": (0, 0, 0, math.radians(hp), math.radians(hy), 0),
         "right_arm": (0, 0, 0, a * amt - math.sin(math.sqrt(atk) * math.pi) * 1.4 if atk else a * amt, 0, math.cos(age * 0.09) * 0.05 + 0.05),
         "left_arm": (0, 0, 0, s * amt, 0, -math.cos(age * 0.09) * 0.05 - 0.05),
         "right_arm_low": (0, 0, 0, s * amt * 0.6, 0, 0.04), "left_arm_low": (0, 0, 0, a * amt * 0.6, 0, -0.04),
         "right_leg": (0, 0, 0, s * 1.4 * amt, 0, 0), "left_leg": (0, 0, 0, a * 1.4 * amt, 0, 0),
         "tail": (0, 0, 0, 0, math.sin(age * 0.1) * 0.3, 0),
         "antenna_right": (0, 0, 0, math.sin(age * 0.13) * 0.08, 0, math.sin(age * 0.07) * 0.06),
         "antenna_left": (0, 0, 0, math.sin(age * 0.13 + 1) * 0.08, 0, -math.sin(age * 0.07 + 1) * 0.06)}
    for i in range(1, 7):
        p[f"leg_{i}"] = (0, 0, 0, 0, (s if i % 2 == 0 else a) * 0.6 * amt, 0)
    flap = math.sin(age * (1.6 if floating else 0.6)) * (0.45 if floating else 0.15)
    p["wing_right"], p["wing_left"] = (0, 0, 0, 0, -flap, 0), (0, 0, 0, 0, flap, 0)
    p["wing_right_low"], p["wing_left_low"] = (0, 0, 0, 0, -flap * 0.8, 0), (0, 0, 0, 0, flap * 0.8, 0)
    p["shards"] = (0, math.sin(age * 0.08), 0, 0, age * 0.06, 0)
    if floating:
        p["body"] = (0, math.sin(age * 0.1) * 1.2, 0, 0, 0, 0)
    return p


def quads(model, tex, posed=None, hide=()):
    """Every texel of every face as a world quad: [(corners [(x, y, z)] - x the creature's left, y up from its feet,
    z toward its front - colour RGBA, shade)]."""
    px = tex.load()
    W, H = model["texture"]
    out = []

    def walk(bone, M, T):
        if bone["name"] in hide:
            return
        d = (posed or {}).get(bone["name"], (0, 0, 0, 0, 0, 0))
        piv = [bone["pivot"][k] + d[k] for k in range(3)]
        R = rot(*d[3:])
        M2 = [[sum(M[i][k] * R[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
        T2 = [T[i] + sum(M[i][k] * piv[k] for k in range(3)) for i in range(3)]
        tf = lambda v: [T2[i] + sum(M2[i][k] * v[k] for k in range(3)) for i in range(3)]
        for box in bone.get("boxes", []):
            lo, hi = box["box"][:3], box["box"][3:]
            for f, (u, v, w, h) in box["faces"].items():
                n, ns, (ua, us), (va, vs) = FACE_AXES[f]
                nrm = [0, 0, 0]
                nrm[n] = ns
                nw = [sum(M2[i][k] * nrm[k] for k in range(3)) for i in range(3)]
                for ty in range(h):
                    for tx in range(w):
                        c = px[u + tx, v + ty]
                        if c[3] == 0:
                            continue
                        corners = []
                        for fu, fv in ((tx, ty), (tx + 1, ty), (tx + 1, ty + 1), (tx, ty + 1)):
                            p = [0.0, 0.0, 0.0]
                            p[ua] = lo[ua] + (hi[ua] - lo[ua]) * fu / w if us > 0 else hi[ua] - (hi[ua] - lo[ua]) * fu / w
                            p[va] = lo[va] + (hi[va] - lo[va]) * fv / h if vs > 0 else hi[va] - (hi[va] - lo[va]) * fv / h
                            p[n] = hi[n] if ns > 0 else lo[n]
                            q = tf(p)
                            corners.append((q[0], 24 - q[1], -q[2]))
                        out.append((corners, c, (nw[0], -nw[1], -nw[2])))
        for child in bone.get("children", []):
            walk(child, M2, T2)
    for b in model["bones"]:
        walk(b, [[1, 0, 0], [0, 1, 0], [0, 0, 1]], [0, 0, 0])
    return out


def render(qs, yaw, pitch, scale, hitbox=None, bounds=None):
    """The quads seen from yaw (degrees; 0 = from the front, 90 = from the creature's right) and pitch (down onto it),
    orthographic, `scale` image pixels a model pixel, back faces culled, painter-sorted."""
    cy, sy = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
    cp, sp = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))

    def view(p):
        x, y, z = p                                      # facing us, its left on our right
        x, z = x * cy + z * sy, -x * sy + z * cy
        y, z = y * cp - z * sp, y * sp + z * cp
        return x, y, z
    light = lambda n: 0.62 + 0.38 * max(0.0, n[1]) + 0.12 * max(0.0, n[2]) - 0.12 * max(0.0, -n[1])
    polys = []
    for corners, c, n in qs:
        vn = view(n)
        if vn[2] <= 1e-6:
            continue
        pts = [view(p) for p in corners]
        k = light(n)
        polys.append((sum(p[2] for p in pts) / 4, [(p[0], p[1]) for p in pts], tuple(min(255, int(v * k)) for v in c[:3]) + (c[3],)))
    boxed = hitbox and pitch == 0 and yaw % 90 == 0
    xs = [p[0] for _, q, _ in polys for p in q] + ([-hitbox[0] * 8, hitbox[0] * 8] if boxed else [])
    ys = [p[1] for _, q, _ in polys for p in q] + ([0, hitbox[1] * 16] if boxed else [])
    x0, x1, y0, y1 = bounds or (min(xs), max(xs), min(ys), max(ys))
    img = Image.new("RGBA", (int((x1 - x0) * scale) + 24, int((y1 - y0) * scale) + 24), (226, 226, 222, 255))
    d = ImageDraw.Draw(img, "RGBA")
    for _, q, col in sorted(polys, key=lambda t: t[0]):
        d.polygon([((a - x0) * scale + 12, (y1 - b) * scale + 12) for a, b in q], fill=col)
    if boxed:
        w, h = hitbox[0] * 8, hitbox[1] * 16
        d.rectangle([(-w - x0) * scale + 12, (y1 - h) * scale + 12, (w - x0) * scale + 12, (y1 - 0) * scale + 12], outline=(220, 40, 40, 255))
    return img


def strip(images, height=None, bg=(60, 60, 70, 255)):
    height = height or max(i.height for i in images)
    out = Image.new("RGBA", (sum(i.width for i in images) + 10 * (len(images) + 1), height + 20), bg)
    x = 10
    for i in images:
        out.paste(i, (x, 10 + height - i.height))
        x += i.width + 10
    return out


def previews(name, m, model, tex):
    hit = m["hitbox"]
    qs = quads(model, tex)
    s = max(4, min(14, int(480 / max(hit[1] * 16, max(p[1] for c, _, _ in qs for p in c)))))
    views = [render(qs, yaw, pitch, s, hit) for yaw, pitch in ((0, 0), (90, 0), (180, 0), (-35, 20), (215, 20), (0, 90))]
    strip(views).convert("RGB").save(PREVIEWS / f"{name}.png")
    states = [dict(swing=1.2, amount=0.9, age=4, yaw=30, pitch=-10), dict(swing=3.6, amount=0.9, age=11, yaw=-25, attack=0.5),
              dict(age=20)]
    posed = [render(quads(model, tex, p), -35, 15, s) for p in m.get("poses") or [pose(model, st, m.get("floating", False)) for st in states]]
    strip(posed).convert("RGB").save(PREVIEWS / f"{name}_pose.png")
    return render(qs, -30, 10, 7)


def write_json(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data, separators=(",", ":")) + "\n", encoding="utf-8", newline="\n")


def cmd_build(names):
    PREVIEWS.mkdir(parents=True, exist_ok=True)
    sheet = []
    for name, m in load_models(names).items():
        model, tex, glow, stats, _ = export(name, m)
        write_json(ASSETS / f"geometry/{name}.json", model)
        tex.save(ASSETS / f"textures/entity/{name}.png", optimize=True)
        mask = ASSETS / f"textures/entity/{name}_glow.png"
        if glow.getbbox():
            glow.save(mask, optimize=True)
        else:
            mask.unlink(missing_ok=True)
        print(f"{name}: {stats}")
        sheet.append(previews(name, m, model, tex))
    if not names:
        strip(sheet).convert("RGB").save(PREVIEWS / "contact.png")


def cmd_armour(jar):
    """The armour's fit written into every exported body (geometry only, nothing sculpted anew), and drawn on it:
    <PREVIEWS>/armour.png, in the iron armour of a Minecraft client jar."""
    import io
    import zipfile
    with zipfile.ZipFile(jar) as z:
        layers = [Image.open(io.BytesIO(z.read(f"assets/minecraft/textures/models/armor/iron_layer_{i}.png"))) for i in (1, 2)]
    rows = []
    for path in sorted((ASSETS / "geometry").glob("*.json")):
        model = json.loads(path.read_text(encoding="utf-8"))
        fit = armour_fit(model)
        if not fit:
            continue
        model["armor"] = fit
        write_json(path, model)
        print(path.stem, fit)
        tex = Image.open(ASSETS / f"textures/entity/{path.stem}.png").convert("RGBA")
        state = pose(model, dict(swing=1.2, amount=0.6, age=4, yaw=20), False)
        views = []
        for posed, yaw, pitch in ((None, 0, 0), (None, 90, 0), (state, -35, 15)):
            views.append(render(quads(model, tex, posed) + armour_quads(model, posed, layers), yaw, pitch, 7 if path.stem != "pixie" else 20))
        rows.append(strip(views))
    PREVIEWS.mkdir(parents=True, exist_ok=True)
    half = -(-len(rows) // 3)
    cols = [rows[i:i + half] for i in range(0, len(rows), half)]
    sheet = Image.new("RGB", (sum(max(r.width for r in c) for c in cols), max(sum(r.height for r in c) for c in cols)), (60, 60, 70))
    x = 0
    for c in cols:
        y = 0
        for row in c:
            sheet.paste(row.convert("RGB"), (x, y))
            y += row.height
        x += max(r.width for r in c)
    sheet.save(PREVIEWS / "armour.png")


if __name__ == "__main__":
    a = sys.argv[1:]
    if a and a[0] == "build":
        cmd_build(a[1:])
    elif len(a) == 2 and a[0] == "armour":
        cmd_armour(a[1])
    else:
        print(__doc__)
