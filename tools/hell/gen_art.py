"""Draws the 32x32 textures of Hell's blocks and its cloud sheet, and writes their models, tags, drops and texts.

Run from the repository root:  python3 tools/hell/gen_art.py   (needs Pillow and numpy)
"""
import json, math, os, random
import numpy as np
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'main', 'resources')
MOD = 'tensura_anotherworld'
A = os.path.join(ROOT, 'assets', MOD)
D = os.path.join(ROOT, 'data')
N = 32


def hexes(*c): return [tuple(int(x[i:i + 2], 16) for i in (0, 2, 4)) for x in c]


class Tile:
    """A canvas that wraps around at its edges, so every drawing tiles."""
    def __init__(s, base=(0, 0, 0), alpha=255, w=N, h=N):
        s.w, s.h = w, h
        s.p = [[(*base, alpha) for _ in range(w)] for _ in range(h)]
    def put(s, x, y, c, a=255): s.p[int(y) % s.h][int(x) % s.w] = (*c[:3], a)
    def get(s, x, y): return s.p[int(y) % s.h][int(x) % s.w]
    def save(s, name, folder='block'):
        im = Image.new('RGBA', (s.w, s.h)); im.putdata([c for row in s.p for c in row])
        path = os.path.join(A, 'textures', folder); os.makedirs(path, exist_ok=True); im.save(os.path.join(path, name + '.png'))


def plates(seeds, colours, stretch=(1.0, 1.0), seam=None, light=1.25):
    """Broken plates: each has a lit upper left edge, a body of its own shade and a dark seam."""
    t = Tile()
    def near(x, y):
        best = []
        for i, (sx, sy) in enumerate(seeds):
            dx = min(abs(x - sx), N - abs(x - sx)) * stretch[0]; dy = min(abs(y - sy), N - abs(y - sy)) * stretch[1]
            best.append((dx * dx + dy * dy, i))
        best.sort(); return best[0][1]
    own = [[near(x + .5, y + .5) for x in range(N)] for y in range(N)]
    o = lambda x, y: own[y % N][x % N]
    for y in range(N):
        for x in range(N):
            i = o(x, y); body = colours[1 + i % (len(colours) - 2)]
            if o(x + 1, y) != i or o(x, y + 1) != i: c = seam or colours[0]
            elif o(x - 1, y) != i or o(x, y - 1) != i: c = colours[-1]
            elif o(x - 2, y) != i and (x + y) % 2: c = colours[-1]
            else: c = body
            t.put(x, y, c)
    return t


# demon slate: plum-black plates lying over each other
t = plates([(4, 3), (17, 2), (28, 7), (9, 11), (21, 13), (3, 19), (14, 21), (27, 20), (8, 28), (20, 29)],
           hexes('15101c', '2a2034', '312540', '261c30', '4b3b5e'), (0.75, 1.35))
for x, y in [(12, 5), (13, 5), (24, 15), (25, 16), (6, 22), (17, 24), (29, 29), (2, 9)]: t.put(x, y, (62, 48, 80))
for x, y in [(19, 6), (20, 7), (10, 15), (11, 16), (30, 23), (5, 25), (23, 26)]: t.put(x, y, (24, 18, 32))
t.save('demon_slate')

# rainstone: dark blue rock in worn, wavy layers, with a few wet glints
t = Tile()
wet = hexes('0f1c38', '142446', '192c54', '1e3462', '284478')
for y in range(N):
    for x in range(N):
        u, v = 2 * math.pi * x / N, 2 * math.pi * y / N
        q = (y + 2.2 * math.sin(u + 0.8 * math.sin(v)) + 1.1 * math.sin(3 * u + 2 * v)) % 16 / 16
        q = abs(2 * q - 1) * 3.2 + 0.5 * math.sin(2 * u - 3 * v) + 0.35 * math.sin(5 * u + v)
        t.put(x, y, wet[max(0, min(3, int(q + 0.6)))])
for pts in ([(4, 6), (5, 7), (6, 7), (7, 8), (7, 9), (8, 10)], [(20, 2), (20, 3), (21, 4), (22, 4), (23, 5)], [(26, 18), (25, 19), (25, 20), (24, 21), (23, 21)], [(10, 23), (11, 24), (12, 24), (13, 25)]):
    for x, y in pts: t.put(x, y, hexes('0a142a')[0]); t.put(x + 1, y, wet[4])
for x, y in [(15, 12), (29, 9), (3, 17), (18, 28), (27, 27)]: t.put(x, y, (86, 128, 186)); t.put(x + 1, y, wet[4])
t.save('rainstone')

# rain shingle: round wet pebbles in dark blue sand
t = Tile(hexes('121f3e')[0])
r = random.Random(23)
for k in range(64):
    cx, cy, a = (k * 13 + r.randrange(4)) % N, (k * 7 + k // 32 * 3 + r.randrange(4)) % N, 1.6 + r.random() * 1.7
    body = hexes('1d3158', '24395f', '192a4d', '2c4672')[k % 4]
    for y in range(-4, 5):
        for x in range(-4, 5):
            d = math.hypot(x / 1.25, y)
            if d <= a: t.put(cx + x, cy + y, tuple(min(255, int(v * (1.45 if x + y < -a * .7 else .68 if x + y > a * .8 else 1.0))) for v in body))
    if k % 6 == 0: t.put(cx - 1, cy - 1, (118, 158, 206))
t.save('rain_shingle')

# demon ash: soft clumps with a few live embers
t = Tile(hexes('2b2129')[0])
r = random.Random(11)
for k in range(46):
    x, y = r.randrange(N), r.randrange(N); c = hexes('241b23', '352933', '3e313b', '1f171e')[k % 4]
    for dx, dy in [(0, 0), (1, 0), (2, 0), (0, 1), (1, 1), (-1, 0)][:3 + k % 4]: t.put(x + dx, y + dy, c)
    if k % 4 == 1: t.put(x, y - 1, hexes('4d3e49')[0])
for x, y in [(6, 9), (23, 4), (15, 20), (28, 26), (4, 29)]:
    t.put(x, y, (201, 92, 38)); t.put(x + 1, y, (112, 45, 30)); t.put(x, y + 1, (84, 36, 30))
t.save('demon_ash')

# gilded sand: wind ripples
t = Tile()
gold = hexes('c08e22', 'd6a430', 'e3b43d', 'efc552', 'f8d875')
for y in range(N):
    for x in range(N):
        v = (y + 1.8 * math.sin(2 * math.pi * x / N) + 1.1 * math.sin(4 * math.pi * x / N + 1.3)) % 8
        t.put(x, y, gold[0 if v < 1 else 1 if v < 2.2 else 2 if v < 5 else 3 if v < 7 else 4])
for x, y in [(3, 5), (11, 13), (22, 8), (29, 18), (7, 24), (18, 27), (26, 1), (14, 2)]: t.put(x, y, gold[0]); t.put(x, y - 1, gold[4])
t.save('gilded_sand')

# gilded rock: scored from top to bottom like the crags of the yellow wastes
t = Tile()
rockc = hexes('7a5a18', 'a47a24', 'bd9132', 'cfa443', 'e2bd62')
edge = [0, 5, 9, 15, 20, 26]
for y in range(N):
    for x in range(N):
        off = round(1.2 * math.sin(2 * math.pi * y / N) + 0.9 * math.sin(6 * math.pi * y / N + 1))
        xx = (x + off) % N; i = max(k for k, e in enumerate(edge) if e <= xx); d = xx - edge[i]; w = (edge + [N])[i + 1] - edge[i]
        c = rockc[4] if d == 1 else rockc[0] if d == 0 else rockc[1] if d == w - 1 else rockc[3 if (i % 2) else 2]
        t.put(x, y, c)
for x, y, l in [(2, 6, 3), (11, 14, 4), (17, 3, 3), (22, 21, 4), (28, 11, 3), (6, 26, 3), (13, 28, 2)]:
    for k in range(l): t.put(x + k, y + k // 2, rockc[0]); t.put(x + k, y + k // 2 + 1, rockc[4])
t.save('gilded_rock')

# fluted column: four flutes, violet in the shade
t = Tile()
fl = hexes('6f67a0', '9a94c6', 'c3c0e2', 'e4e3f4', 'f8f8ff', 'e4e3f4', 'b6b1d9', '8781b6')
for y in range(N):
    for x in range(N): t.put(x, y, fl[x % 8])
for x, y, l in [(3, 4, 5), (12, 17, 6), (20, 9, 4), (28, 24, 5), (19, 27, 3)]:
    for k in range(l): t.put(x + (k % 3 == 2), y + k, fl[0])
for x, y in [(4, 14), (5, 14), (4, 15), (21, 22), (22, 22), (13, 2), (14, 2), (29, 11)]: t.put(x, y, fl[1])
t.save('fluted_column')
t = Tile()
for y in range(N):
    for x in range(N):
        d = math.hypot(x - 15.5, y - 15.5); a = math.atan2(y - 15.5, x - 15.5)
        rim = 14.6 + 0.9 * math.cos(16 * a)
        t.put(x, y, fl[0] if d > rim else fl[2] if d > rim - 2 else fl[7] if 8.4 < d < 9.4 else fl[3] if d < 3 else fl[4 if (x + y) % 9 else 3])
t.save('fluted_column_top')

# palace stone: big pale slabs with a hairline joint
pal = hexes('a9a6b8', 'd2d0dc', 'e2e1e9', 'ecebf1', 'f7f7fb')
t = Tile()
for y in range(N):
    for x in range(N):
        row = y // 16; xx = (x + 11 * row) % N; yy = y % 16
        c = pal[2 + ((xx // 16 + row) % 2)]
        if yy == 15 or xx % 16 == 15: c = pal[0]
        elif yy == 0 or xx % 16 == 0: c = pal[4]
        t.put(x, y, c)
for pts in ([(3, 4), (4, 5), (5, 5), (6, 6), (7, 7)], [(19, 9), (20, 9), (21, 8), (22, 8)], [(9, 22), (10, 23), (11, 23), (12, 24), (13, 25)], [(25, 27), (26, 26), (27, 26)]):
    for x, y in pts: t.put(x, y, pal[1])
t.save('palace_stone')
# relief: the sweeping curls cut into the palace's bowl
t = Tile(pal[3])
for y in range(N):
    for x in range(N):
        c = pal[3]
        for cx, cy, s in ((9, 10, 1), (24, 23, -1)):
            dx, dy = x - cx, y - cy; d = math.hypot(dx, dy); a = math.atan2(dy, dx) * s
            if d < 9.5:
                v = (d - a / (2 * math.pi) * 4.0) % 4.0
                c = pal[0] if v < 1.0 else pal[4] if v < 2.0 else pal[2]
        t.put(x, y, c)
for x in range(N):
    y = 16 + round(3.5 * math.sin(2 * math.pi * x / N))
    if t.get(x, y)[:3] in (pal[3], pal[2]): t.put(x, y, pal[0]); t.put(x, y + 1, pal[4])
for x in range(N): t.put(x, 0, pal[4]); t.put(x, 31, pal[0])
t.save('palace_relief')

# thornroot: cords twisted round each other
bark = hexes('17140f', '2c271e', '3d372a', '514936', '6b6147')
t = Tile()
for y in range(N):
    for x in range(N):
        v = (x + 3.2 * math.sin(2 * math.pi * y / N) + y * 0.5) % 8
        c = bark[0] if v < 1 else bark[1] if v < 2.5 else bark[2] if v < 4.6 else bark[3] if v < 6.2 else bark[4] if v < 7 else bark[2]
        t.put(x, y, c)
for x, y in [(5, 3), (18, 11), (27, 19), (10, 25), (22, 29)]:
    for dx, dy, c in [(0, 0, 0), (1, 0, 0), (0, 1, 0), (1, 1, 1), (-1, 0, 4), (0, -1, 4), (2, 1, 3)]: t.put(x + dx, y + dy, bark[c])
for x, y in [(14, 6), (3, 17), (25, 8), (17, 22)]: t.put(x, y, (46, 110, 98)); t.put(x, y + 1, (30, 72, 66))
t.save('thornroot')
t = Tile()
for y in range(N):
    for x in range(N):
        dx, dy = x - 15.5, y - 15.5; d = math.hypot(dx, dy) + 1.2 * math.sin(3 * math.atan2(dy, dx) + 1)
        t.put(x, y, bark[0] if d > 15 or int(d) % 5 == 0 else bark[4 - int(d) % 3] if d < 12 else bark[2])
t.save('thornroot_top')

# thorn: hooked black spines
t = Tile(alpha=0)
def spine(x0, y0, x1, y1, bend, w):
    for k in range(61):
        q = k / 60; x = x0 + (x1 - x0) * q + bend * math.sin(math.pi * q); y = y0 + (y1 - y0) * q; r = w * (1 - q) + 0.35
        for dx in range(-3, 4):
            for dy in range(-1, 2):
                if abs(dx) <= r and abs(dy) <= r and 0 <= x + dx < N and 0 <= y + dy < N:
                    t.put(x + dx, y + dy, bark[4] if dx < -r * 0.2 else bark[1] if dx > r * 0.4 else bark[2])
for a in [(16, 31, 13, 2, 3, 2.2), (15, 31, 3, 11, -3, 1.6), (17, 31, 29, 9, 3, 1.7), (14, 31, 7, 20, -2, 1.2), (18, 31, 24, 19, 1, 1.2)]: spine(*a)
for x, y in [(13, 2), (3, 11), (29, 9), (7, 20), (24, 19)]: t.put(x, y, (94, 196, 176))
t.save('thorn')

# mire moss: teal light between dark cushions
t = plates([(5, 5), (15, 3), (26, 6), (9, 14), (20, 15), (30, 17), (4, 24), (14, 25), (25, 27)],
           hexes('3fc7ae', '0f3d39', '134a44', '0c332f', '1d6a5f'), (1.0, 1.0))
for x, y in [(8, 7), (18, 5), (12, 16), (23, 18), (6, 27), (28, 9), (17, 28), (2, 15)]:
    t.put(x, y, (142, 246, 222)); t.put(x + 1, y, (63, 199, 174)); t.put(x, y + 1, (42, 140, 124))
t.save('mire_moss')

# rot cap: sickly green hide with pale blisters
t = Tile()
g = hexes('4d5f12', '6c8219', '80991f', '93ad2b')
for y in range(N):
    for x in range(N):
        v = math.sin(2 * math.pi * x / N + 1.7 * math.sin(2 * math.pi * y / N)) + math.sin(4 * math.pi * y / N + x * math.pi / 8)
        t.put(x, y, g[0 if v < -1.2 else 1 if v < -0.2 else 2 if v < 1 else 3])
for cx, cy, r0 in [(7, 7, 4), (22, 5, 3), (15, 18, 5), (28, 20, 3), (5, 25, 3), (23, 28, 3)]:
    for y in range(-6, 7):
        for x in range(-6, 7):
            d = math.hypot(x, y)
            if d <= r0 + .4: t.put(cx + x, cy + y, (240, 243, 176) if d < r0 * .45 and x <= 0 and y <= 0 else (214, 222, 130) if d < r0 - .7 else (166, 178, 74) if x + y < 0 else (58, 72, 14))
t.save('rot_cap')

# blood lotus: layered petals on a dark stem
t = Tile(alpha=0)
for y in range(19, N): t.put(15 + (y % 7 == 3), y, (40, 92, 62)); t.put(16 + (y % 7 == 3), y, (26, 66, 46))
for s in (-1, 1):
    for k in range(9): 
        for w in range(max(1, 3 - abs(k - 4) // 2)): t.put(16 + s * (k + 1), 29 - k // 3 - w, (47, 110, 72) if w else (30, 76, 52))
def petal(cx, cy, ang, length, wide, cols):
    for k in range(41):
        q = k / 40
        for u in range(-10, 11):
            v = u / 10; half = wide * math.sin(math.pi * min(1, q * .85 + .12)) ** .8
            x = cx + math.cos(ang) * length * q - math.sin(ang) * v * half; y = cy + math.sin(ang) * length * q + math.cos(ang) * v * half
            if 0 <= x < N and 0 <= y < N: t.put(x, y, cols[0] if abs(v) > .86 else cols[2] if q > .7 else cols[1])
red = hexes('5c0716', 'b0142a', 'e2384a'); deep = hexes('45040f', '8c0d20', 'b81c32'); pink = hexes('8c1428', 'e24a5c', 'ff9aa0')
for a in (-8, 188): petal(16, 19, math.radians(a), 13, 3.4, deep)
for a in (-38, 218): petal(16, 19, math.radians(a), 14, 3.6, red)
for a in (-64, 244): petal(16, 19, math.radians(a), 14, 3.4, red)
petal(16, 20, math.radians(-90), 14, 3.4, pink)
for x, y in [(15, 17), (16, 16), (17, 17), (16, 18)]: t.put(x, y, (255, 206, 98))
t.save('blood_lotus')

# nihility: a slow whirl of nothing, eight frames
F = 8
t = Tile(h=N * F)
void = hexes('000000', '08040e', '140a22', '27123f', '4a2478')
for f in range(F):
    ph = 2 * math.pi * f / F
    for y in range(N):
        for x in range(N):
            u, v = 2 * math.pi * x / N, 2 * math.pi * y / N
            q = math.sin(u + 1.4 * math.sin(v + ph)) + math.sin(v * 2 - 1.1 * math.sin(u - ph)) + 0.6 * math.sin(u * 2 + v - ph)
            t.put(x, y + f * N, void[0 if q < .5 else 1 if q < 1.1 else 2 if q < 1.6 else 3 if q < 2.1 else 4])
t.save('nihility')
json.dump({'animation': {'frametime': 6, 'interpolate': True}}, open(os.path.join(A, 'textures/block/nihility.png.mcmeta'), 'w'))

# the cloud sheet: torn banks, wrapping on both sides
S = 512
rng = np.random.default_rng(5)
fx = np.fft.fftfreq(S)[:, None] * S; fy = np.fft.fftfreq(S)[None, :] * S
k = np.hypot(fx * 1.0, fy * 0.55); k[0, 0] = 1
spec = np.where((k >= 1.5) & (k < 90), k ** -1.75, 0) * np.exp(2j * np.pi * rng.random((S, S)))
z = np.fft.ifft2(spec).real; z = (z - z.mean()) / z.std()
cover = np.clip((z + 0.05) / 1.1, 0, 1); alpha = cover * cover * (3 - 2 * cover)
shade = np.clip(0.80 + 0.22 * (np.roll(z, 6, 0) - z) + 0.10 * z, 0.45, 1.0)
rgba = np.dstack([shade * 255] * 3 + [alpha * 235]).astype(np.uint8)
os.makedirs(os.path.join(A, 'textures/environment'), exist_ok=True)
Image.fromarray(rgba, 'RGBA').save(os.path.join(A, 'textures/environment/hell_clouds.png'))


# --- models, drops, tags, texts ------------------------------------------------------------------------------------
def write(base, path, obj):
    p = os.path.join(base, path + '.json'); os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'w', newline='\n') as f: json.dump(obj, f, indent=2); f.write('\n')
def b(n): return f'{MOD}:block/{n}'
def model(n, parent, tex, **extra): write(A, 'models/block/' + n, {'parent': parent, **extra, 'textures': tex})
def state(n, variants): write(A, 'blockstates/' + n, {'variants': variants})
def item(n, parent=None): write(A, 'models/item/' + n, {'parent': parent or b(n)})

for n in ('demon_ash', 'demon_slate', 'gilded_sand', 'gilded_rock', 'palace_stone', 'palace_relief', 'mire_moss', 'rot_cap', 'nihility', 'rainstone', 'rain_shingle'):
    model(n, 'minecraft:block/cube_all', {'all': b(n)}); item(n)
    turned = n in ('demon_ash', 'mire_moss', 'rot_cap', 'demon_slate', 'rain_shingle')
    state(n, {'': [{'model': b(n), 'y': y} for y in (0, 90, 180, 270)] if turned else {'model': b(n)}})
for n in ('fluted_column', 'thornroot'):
    tex = {'end': b(n + '_top'), 'side': b(n)}
    model(n, 'minecraft:block/cube_column', tex); model(n + '_horizontal', 'minecraft:block/cube_column_horizontal', tex); item(n)
    state(n, {'axis=y': {'model': b(n)}, 'axis=z': {'model': b(n + '_horizontal'), 'x': 90}, 'axis=x': {'model': b(n + '_horizontal'), 'x': 90, 'y': 90}})
for n in ('thorn', 'blood_lotus'):
    model(n, 'minecraft:block/cross', {'cross': b(n)}, render_type='minecraft:cutout'); state(n, {'': {'model': b(n)}})
    write(A, 'models/item/' + n, {'parent': 'minecraft:item/generated', 'textures': {'layer0': b(n)}})
tex = {k: b('palace_stone') for k in ('bottom', 'top', 'side')}
for suffix, parent in (('', 'stairs'), ('_inner', 'inner_stairs'), ('_outer', 'outer_stairs')): model('palace_stone_stairs' + suffix, 'minecraft:block/' + parent, tex)
v = {}
for facing, base in (('east', 0), ('south', 90), ('west', 180), ('north', 270)):
    for half in ('bottom', 'top'):
        for shape in ('straight', 'inner_left', 'inner_right', 'outer_left', 'outer_right'):
            y = base + (270 if shape.endswith('left') and half == 'bottom' else 90 if shape.endswith('right') and half == 'top' else 0)
            e = {'model': b('palace_stone_stairs' + {'s': '', 'i': '_inner', 'o': '_outer'}[shape[0]])}
            if half == 'top': e['x'] = 180
            if y % 360: e['y'] = y % 360
            if len(e) > 1: e['uvlock'] = True
            v[f'facing={facing},half={half},shape={shape}'] = e
state('palace_stone_stairs', v); item('palace_stone_stairs')
model('palace_stone_slab', 'minecraft:block/slab', tex); model('palace_stone_slab_top', 'minecraft:block/slab_top', tex); item('palace_stone_slab')
state('palace_stone_slab', {'type=bottom': {'model': b('palace_stone_slab')}, 'type=top': {'model': b('palace_stone_slab_top')}, 'type=double': {'model': b('palace_stone')}})

NAMES = {'demon_ash': 'Demon Ash', 'demon_slate': 'Demon Slate', 'gilded_sand': 'Gilded Sand', 'gilded_rock': 'Gilded Rock', 'fluted_column': 'Fluted Column',
         'palace_stone': 'Palace Stone', 'palace_stone_stairs': 'Palace Stone Stairs', 'palace_stone_slab': 'Palace Stone Slab', 'palace_relief': 'Palace Relief',
         'thornroot': 'Thornroot', 'thorn': 'Black Thorns', 'mire_moss': 'Mire Moss', 'rot_cap': 'Rot Cap', 'rainstone': 'Rainstone', 'rain_shingle': 'Rain Shingle', 'blood_lotus': 'Blood Lotus', 'nihility': 'Nihility', 'veil': 'Veil'}
for n in NAMES:
    if n in ('nihility', 'veil'): continue
    entry = {'type': 'minecraft:item', 'name': f'{MOD}:{n}'}
    if n == 'palace_stone_slab':
        entry['functions'] = [{'function': 'minecraft:set_count', 'count': 2, 'add': False, 'conditions': [{'condition': 'minecraft:block_state_property',
                               'block': f'{MOD}:{n}', 'properties': {'type': 'double'}}]}]
    write(D, f'{MOD}/loot_table/blocks/{n}', {'type': 'minecraft:block', 'pools': [{'rolls': 1, 'bonus_rolls': 0.0,
          'conditions': [{'condition': 'minecraft:survives_explosion'}], 'entries': [entry]}]})
def tag(ns, path, *v):  # adds to what the mod's other parts already put in the same tag
    p = os.path.join(D, ns, 'tags', path + '.json')
    old = json.load(open(p, encoding='utf-8')) if os.path.exists(p) else {'values': []}
    old['values'] += [x for x in (x if ':' in x else f'{MOD}:{x}' for x in v) if x not in old['values']]
    write(D, f'{ns}/tags/{path}', old)
ROCK = ['demon_slate', 'gilded_rock', 'rainstone']
tag(MOD, 'block/hell_rock', *ROCK, 'minecraft:blackstone', 'minecraft:netherrack', 'minecraft:red_sandstone')
CUT = ['fluted_column', 'palace_stone', 'palace_stone_stairs', 'palace_stone_slab', 'palace_relief']
tag('minecraft', 'block/overworld_carver_replaceables', *ROCK, 'demon_ash', 'rain_shingle', 'gilded_sand', 'mire_moss', 'thornroot', 'minecraft:netherrack', 'minecraft:blackstone')
tag('minecraft', 'block/mineable/pickaxe', *ROCK, *CUT)
tag('minecraft', 'block/mineable/shovel', 'demon_ash', 'gilded_sand', 'rain_shingle')
tag('minecraft', 'block/mineable/axe', 'thornroot', 'thorn')
tag('minecraft', 'block/mineable/hoe', 'mire_moss', 'rot_cap')
tag('minecraft', 'block/sand', 'gilded_sand'); tag('minecraft', 'item/sand', 'gilded_sand')
tag('minecraft', 'block/stairs', 'palace_stone_stairs'); tag('minecraft', 'item/stairs', 'palace_stone_stairs')
tag('minecraft', 'block/slabs', 'palace_stone_slab'); tag('minecraft', 'item/slabs', 'palace_stone_slab')
tag('minecraft', 'block/small_flowers', 'blood_lotus'); tag('minecraft', 'item/small_flowers', 'blood_lotus')
def recipe(n, obj): write(D, f'{MOD}/recipe/hell/{n}', obj)
I = lambda n: {'item': n if ':' in n else f'{MOD}:{n}'}
R = lambda n, c: {'id': n if ':' in n else f'{MOD}:{n}', 'count': c}
shaped = lambda pat, key, out, c, cat='building': {'type': 'minecraft:crafting_shaped', 'category': cat, 'pattern': pat, 'key': {k: I(v) for k, v in key.items()}, 'result': R(out, c)}
cut = lambda a, out, c: {'type': 'minecraft:stonecutting', 'ingredient': I(a), 'result': R(out, c)}
recipe('palace_stone_stairs', shaped(['#  ', '## ', '###'], {'#': 'palace_stone'}, 'palace_stone_stairs', 4))
recipe('palace_stone_slab', shaped(['###'], {'#': 'palace_stone'}, 'palace_stone_slab', 6))
recipe('palace_relief', shaped(['#', '#'], {'#': 'palace_stone_slab'}, 'palace_relief', 1))
recipe('fluted_column', shaped(['#', '#'], {'#': 'palace_stone'}, 'fluted_column', 2))
for out, c in (('palace_stone_stairs', 1), ('palace_stone_slab', 2), ('palace_relief', 1), ('fluted_column', 1)): recipe(out + '_cutting', cut('palace_stone', out, c))
recipe('palace_stone', shaped(['##', '##'], {'#': 'minecraft:quartz_block'}, 'palace_stone', 4))
recipe('red_dye_from_blood_lotus', {'type': 'minecraft:crafting_shapeless', 'category': 'misc', 'group': 'red_dye', 'ingredients': [I('blood_lotus')], 'result': R('minecraft:red_dye', 1)})

# the false mountain over Blanc's domain: one sheet for each side it can show
def face(side, tex):
    model('veil_' + side, 'minecraft:block/block', {'particle': b(tex), 'all': b(tex)}, elements=[
        {'from': [0, 0, 0], 'to': [16, 16, 16], 'faces': {side: {'texture': '#all'}}}])
for side, tex in (('up', 'demon_ash'), ('north', 'demon_slate')):
    face(side, tex)
write(A, 'blockstates/veil', {'multipart': [{'when': {'up': 'true'}, 'apply': {'model': b('veil_up')}}] + [
    {'when': {side: 'true'}, 'apply': {'model': b('veil_north'), 'y': turn}} for side, turn in (('north', 0), ('east', 90), ('south', 180), ('west', 270))]})

T = {f'block.{MOD}.{k}': v for k, v in NAMES.items()}
T[f'itemGroup.{MOD}.hell'] = 'Another World: Hell'
T[f'item.{MOD}.blanc_note'] = "A Daemon's Note"
for i, v in enumerate(("Blanc's domain is on no map.", 'Look for a mountain with red lotuses at its foot.', 'The mountain is not there. Walk on.')): T[f'item.{MOD}.blanc_note.{i}'] = v
for k, v in {'hell_yellow_wastes': 'Yellow Wastes', 'hell_blood_meadow': 'Blood Lotus Meadow', 'hell_thorn_depths': 'Thorn Depths', 'hell_glacier': 'Still Rain',
             'hell_green_rot': 'Green Rot', 'hell_abyss': 'Abyss'}.items(): T[f'biome.{MOD}.{k}'] = v
with open(os.path.join(os.path.dirname(__file__), 'lang.json'), 'w', newline='\n') as f: json.dump(T, f, indent=2); f.write('\n')
lang = os.path.join(A, 'lang/en_us.json')
if os.path.exists(lang):
    all_ = json.load(open(lang, encoding='utf-8')); all_.update(T)
    with open(lang, 'w', encoding='utf-8', newline='\n') as f: json.dump(all_, f, indent=2, ensure_ascii=False); f.write('\n')

# what the lords keep in their chests
def e(n, w, lo=1, hi=1, fn=None):
    r = {'type': 'minecraft:item', 'name': n, 'weight': w}; fs = []
    if hi > 1: fs.append({'function': 'minecraft:set_count', 'count': {'type': 'minecraft:uniform', 'min': lo, 'max': hi}})
    fs += fn or []
    if fs: r['functions'] = fs
    return r
MAP = [{'function': 'minecraft:exploration_map', 'destination': 'tensura:on_hell_gate_explorer_maps', 'decoration': 'minecraft:red_x', 'skip_existing_chunks': False},
       {'function': 'minecraft:set_name', 'name': {'translate': 'tensura.map.hell_gate'}, 'target': 'item_name'}]
TOME = [{'function': 'tensura:apply_skill_data', 'tag': 'tensura:hell_treasure_tome'}]
OWN = {'white_palace': [e(f'{MOD}:palace_relief', 10, 4, 12), e(f'{MOD}:blood_lotus', 10, 2, 6), e('minecraft:diamond', 8, 1, 3)],
       'thorn_shrine': [e(f'{MOD}:thornroot', 10, 6, 16), e('minecraft:amethyst_shard', 10, 4, 12), e('minecraft:ender_pearl', 8, 1, 4)],
       'broken_throne': [e(f'{MOD}:fluted_column', 10, 4, 12), e('minecraft:gold_ingot', 10, 3, 9), e('minecraft:tnt', 8, 2, 6)],
       'crimson_keep': [e('minecraft:obsidian', 10, 4, 10), e('minecraft:blaze_rod', 10, 2, 6), e('minecraft:gold_block', 4)],
       'still_spire': [e('minecraft:prismarine_crystals', 10, 4, 12), e('minecraft:lapis_block', 8, 1, 4), e('minecraft:diamond', 8, 1, 3)],
       'hollow_cap': [e(f'{MOD}:rot_cap', 10, 4, 12), e('minecraft:emerald', 10, 2, 6), e('minecraft:golden_apple', 6, 1, 2)],
       'empty_seat': [e('minecraft:cake', 8), e('minecraft:black_dye', 6, 2, 6), e('minecraft:diamond', 8, 1, 3)]}
# only the way to the white palace is hidden, so everybody else's chests may hold a word about it
NOTE = [{'function': 'minecraft:set_name', 'name': {'translate': f'item.{MOD}.blanc_note'}, 'target': 'item_name'},
        {'function': 'minecraft:set_lore', 'mode': 'append', 'lore': [{'translate': f'item.{MOD}.blanc_note.{i}', 'color': 'gray'} for i in range(3)]}]
def note(k): return [] if k == 'white_palace' else [{'rolls': 1, 'bonus_rolls': 0.0, 'entries': [
    *([] if k == 'empty_seat' else [{'type': 'minecraft:empty', 'weight': 1}]), e('minecraft:paper', 1, fn=NOTE)]}]
for k, own in OWN.items():
    write(D, f'{MOD}/loot_table/chests/hell/{k}', {'type': 'minecraft:chest', 'pools': [
        {'rolls': {'type': 'minecraft:uniform', 'min': 2, 'max': 4}, 'bonus_rolls': 0.0, 'entries': own},
        {'rolls': {'type': 'minecraft:uniform', 'min': 2, 'max': 3}, 'bonus_rolls': 0.0, 'entries': [
            e('tensura:magic_ore_shard', 12, 2, 6), e('tensura:daemon_essence', 10, 1, 2), e('minecraft:netherite_scrap', 4), e('tensura:magic_tome', 6, fn=TOME)]},
        {'rolls': 1, 'bonus_rolls': 0.0, 'entries': [{'type': 'minecraft:empty', 'weight': 2}, e('minecraft:map', 1, fn=MAP)]}, *note(k)]})
print('art ok')
