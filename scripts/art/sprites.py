"""Tensura: Another World's block and item art, placed pixel by pixel on the Design canvas "SlimePack Block and Item
Art": each artboard beside this file (<board>.dc.html, a copy of
the canvas's) holds its sprites between /*SPRITES*/ and /*END*/ as JSON - name (path under textures/, no .png), w, h,
a palette (one character -> "#rrggbb" or "#rrggbbaa"; any character not in it is clear) and the rows. A sprite taller
than wide is an animation strip of square frames; its "anim" object (frametime, interpolate...) becomes the .mcmeta.
This writes them into the mod's textures and a contact sheet per artboard (each sprite at 4x, then at 1x and 2x on an
inventory slot) to build/previews/art. A name "<mod>:path" goes to that mod's textures instead (the
Character screen's rail icons of nations' pages, on the "SlimePack Screens" canvas's Rail board).

People (the "SlimePack People Outfits" canvas, boards Outfits and
OutfitsLooks): a name under "entity/person/" is a layer on the 64x64 player-skin layout (wide arms). An outfit layer is
written as <name>_wide.png and <name>_slim.png (slim arms 3 wide: each arm face's third column dropped); one marked
"one" (hair, the beard, the ears and tails sheet - nations' greyscale looks) is written once as it is. Their sheet goes
to build/previews/art, and people wearing them - drawn with the game's geometry by nations' scripts/people/gen-looks.py, front,
three-quarter and back - to build/previews/people (an outfit's "under" is the dress a job piece is shown over).

    python -P scripts/art/sprites.py [board ...]
"""
import importlib.util
import json
import os
import pathlib
import sys

from PIL import Image, ImageDraw

HERE = pathlib.Path(__file__).resolve().parent
TEXTURES = HERE.parents[1] / "src/main/resources/assets/tensura_anotherworld/textures"
MODS = HERE.parents[2]                                             # a sprite named "<mod>:..." lands in that mod
MOD_TEXTURES = {"nations": MODS / "nations/src/main/resources/assets/nations/textures"}
PREVIEWS = pathlib.Path(os.environ.get("PREVIEWS", HERE.parents[1] / "build/previews")) / "art"   # set PREVIEWS to draw them elsewhere
PEOPLE = PREVIEWS.parent / "people"


def sprites(board):
    text = board.read_text(encoding="utf-8")
    start, end = text.index("/*SPRITES*/") + len("/*SPRITES*/"), text.index("/*END*/")
    return json.loads(text[start:end])


def colour(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in range(0, len(h), 2)) + ((255,) if len(h) == 6 else ())


def image(s):
    img = Image.new("RGBA", (s["w"], s["h"]), (0, 0, 0, 0))
    pal = {k: colour(v) for k, v in s["pal"].items() if v}
    bad = [i for i, r in enumerate(s["rows"]) if len(r) != s["w"]]
    if len(s["rows"]) != s["h"] or bad:
        raise SystemExit(f"{s['name']}: rows must be {s['h']} of {s['w']} characters (got {len(s['rows'])}; bad rows {bad})")
    for y, row in enumerate(s["rows"]):
        for x, ch in enumerate(row):
            if ch in pal:
                img.putpixel((x, y), pal[ch])
    return img


def slot(img, k):
    """The sprite at k times on an inventory slot's grey."""
    out = Image.new("RGBA", (img.width * k + 4, img.height * k + 4), (55, 55, 55, 255))
    out.paste((139, 139, 139, 255), (2, 2, out.width - 2, out.height - 2))
    out.alpha_composite(img.resize((img.width * k, img.height * k), Image.NEAREST), (2, 2))
    return out


def contact(group, items, scale=4, cols=6):
    cw, ch = 32 * scale + 32 + 64 + 40, 32 * scale + 30
    rows = (len(items) + cols - 1) // cols
    sheet = Image.new("RGBA", (cw * min(cols, len(items)), ch * rows), (40, 42, 48, 255))
    d = ImageDraw.Draw(sheet)
    for i, (name, img) in enumerate(items):
        x, y = (i % cols) * cw + 8, (i // cols) * ch + 6
        frames = img.height // img.width
        big = img.resize((img.width * scale, img.width * scale * frames), Image.NEAREST)
        if frames > 1:                                    # an animation: its frames side by side, smaller
            k = scale // 2
            strip = Image.new("RGBA", (img.width * k * 2 + 4, img.width * k * 2 + 4), (0, 0, 0, 0))
            for f in range(min(frames, 4)):
                fr = img.crop((0, f * img.width, img.width, (f + 1) * img.width)).resize((img.width * k, img.width * k), Image.NEAREST)
                strip.alpha_composite(fr, ((f % 2) * (img.width * k + 4), (f // 2) * (img.width * k + 4)))
            big, img = strip, img.crop((0, 0, img.width, img.width))
        sheet.alpha_composite(Image.new("RGBA", big.size, (139, 139, 139, 255)), (x, y))
        sheet.alpha_composite(big, (x, y))
        sheet.alpha_composite(slot(img, 1), (x + 32 * scale + 8, y))
        sheet.alpha_composite(slot(img, 2), (x + 32 * scale + 8, y + 40))
        d.text((x, y + 32 * scale + 6), name.split("/")[-1][:30], fill=(225, 225, 225, 255))
    PREVIEWS.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEWS / f"{group}.png")


# ---- people ------------------------------------------------------------------------------------------------------

ARMS = ((40, 16), (32, 48), (40, 32), (48, 48))           # the arm boxes (u, v) whose faces narrow for slim arms


def arm_faces(u, v, w):
    return {"top": (u + 4, v, w, 4), "bottom": (u + 4 + w, v, w, 4), "right": (u, v + 4, 4, 12), "front": (u + 4, v + 4, w, 12),
            "left": (u + 4 + w, v + 4, 4, 12), "back": (u + 8 + w, v + 4, w, 12)}


def slim(img):
    """The slim-armed layout of a wide one: each arm face 3 wide (its third column dropped), the sides moved in."""
    out = img.copy()
    for u, v in ARMS:
        out.paste((0, 0, 0, 0), (u, v, u + 16, v + 16))
        wide, thin = arm_faces(u, v, 4), arm_faces(u, v, 3)
        for side, (wx, wy, ww, wh) in wide.items():
            tx, ty = thin[side][:2]
            for i, c in enumerate(range(ww) if ww == thin[side][2] else (0, 1, 3)):
                out.paste(img.crop((wx + c, wy, wx + c + 1, wy + wh)), (tx + i, ty))
    return out


# front and back of a layer on a bare body: (part u, v, w, d) faces placed at (x, y) of a 16x32 figure
BOXES = {"head": (0, 0, 8, 8), "body": (16, 16, 8, 4), "rarm": (40, 16, 4, 4), "larm": (32, 48, 4, 4), "rleg": (0, 16, 4, 4),
         "lleg": (16, 48, 4, 4), "hat": (32, 0, 8, 8), "jacket": (16, 32, 8, 4), "rsleeve": (40, 32, 4, 4),
         "lsleeve": (48, 48, 4, 4), "rpants": (0, 32, 4, 4), "lpants": (0, 48, 4, 4)}
VIEWS = {"front": (("head", 4, 0), ("body", 4, 8), ("rarm", 0, 8), ("larm", 12, 8), ("rleg", 4, 20), ("lleg", 8, 20)),
         "back": (("head", 4, 0), ("body", 4, 8), ("larm", 0, 8), ("rarm", 12, 8), ("lleg", 4, 20), ("rleg", 8, 20))}
OUTER = {"head": "hat", "body": "jacket", "rarm": "rsleeve", "larm": "lsleeve", "rleg": "rpants", "lleg": "lpants"}


def view(layers, side):
    fig = Image.new("RGBA", (16, 32), (0, 0, 0, 0))
    for outer in (False, True):                      # the outer layer stands proud of every base layer
        for im in ([] if outer else [None]) + layers:
            for part, x, y in VIEWS[side]:
                p = OUTER[part] if outer else part
                u, v, w, d = BOXES[p]
                fx = u + d if side == "front" else u + 2 * d + w
                face = (fx, v + d, fx + w, v + d + (8 if p in ("head", "hat") else 12))
                if im is None:
                    fig.paste((217, 168, 119, 255), (x, y, x + w, y + face[3] - face[1]))
                else:
                    fig.alpha_composite(im.crop(face), (x, y))
    return fig


def wardrobe(group, layers, k=5):
    """Each layer: its layout, then front and back on a bare body (over its "under" dress)."""
    cw, ch = 64 * 3 + 16 * k * 2 + 40, 32 * k + 30
    cols = 3
    sheet = Image.new("RGBA", (cw * cols, ch * ((len(layers) + cols - 1) // cols)), (40, 42, 48, 255))
    d = ImageDraw.Draw(sheet)
    for i, layer in enumerate(layers):
        img = layer["img"]
        x, y = (i % cols) * cw + 8, (i // cols) * ch + 6
        sheet.alpha_composite(Image.new("RGBA", (192, img.height * 3), (90, 90, 96, 255)), (x, y))
        sheet.alpha_composite(img.resize((192, img.height * 3), Image.NEAREST), (x, y))
        if img.height == 64:
            for j, side in enumerate(("front", "back")):
                fig = view(([layer["under"]] if layer["under"] else []) + [img], side)
                sheet.alpha_composite(fig.resize((16 * k, 32 * k), Image.NEAREST), (x + 200 + j * (16 * k + 8), y))
        d.text((x, y + 32 * k + 6), layer["short"], fill=(225, 225, 225, 255))
    PREVIEWS.mkdir(parents=True, exist_ok=True)
    sheet.save(PREVIEWS / f"{group}.png")


# who wears each dress in the previews (the races' own colours, scripts/people/gen-data.py); a job piece is shown on
# whoever wears its "under" dress, the elders' shawl on a grey-haired elder, a hair style on a human in the dress of
# their sex (with an animal's ears and tail)
MODELS = {
    "human_tunic": dict(sex="male", skin="#E0AC69", hair="#3B2416", eyes="#2E5E9E", style="short"),
    "human_dress": dict(sex="female", skin="#F1C9A5", hair="#B03A2E", eyes="#3A7D44", style="long"),
    "elf_robe": dict(sex="male", skin="#F1D2BB", hair="#F2E6A0", eyes="#5CB8B2", style="parted", parts="elf"),
    "elf_gown": dict(sex="female", skin="#F6E3D3", hair="#D7D7D7", eyes="#3A7D44", style="braids", parts="elf"),
    "dwarf_tunic": dict(sex="male", skin="#C68642", hair="#B03A2E", eyes="#5B3A1E", style="receding", beard=True),
    "dwarf_dress": dict(sex="female", skin="#D9A066", hair="#6A4E2A", eyes="#5B3A1E", style="braids"),
    "beast_vest": dict(sex="male", skin="#C68642", hair="#7A7A7A", eyes="#C9A227", style="messy", parts="wolf"),
    "beast_wrap": dict(sex="female", skin="#F6D7C3", hair="#C2601E", eyes="#C9A227", style="ponytail", parts="fox"),
    "otherworlder_gakuran": dict(sex="male", skin="#F1C9A5", hair="#1B1B1B", eyes="#2F2F2F", style="messy"),
    "otherworlder_sailor": dict(sex="female", skin="#F6D7C3", hair="#1B1B1B", eyes="#5B3A1E", style="bob"),
}
FEMALE_STYLES = {"long", "bob", "braids", "bun", "fringe"}
ANIMALS = {"messy": "wolf", "ponytail": "fox", "bob": "cat", "spiky": "tiger", "bun": "rabbit", "buzz": "bear", "braids": "elf"}
ELDER_HAIR = "#BDB8B0"


def gen_looks():
    sys.dont_write_bytecode = True                          # no __pycache__ left in the nations repo
    spec = importlib.util.spec_from_file_location("gen_looks", MODS / "nations/scripts/people/gen-looks.py")
    m = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(m)
    return m


def tinted(img, hexrgb):
    t = colour(hexrgb)
    r, g, b, a = img.convert("RGBA").split()
    return Image.merge("RGBA", (r.point(lambda v: v * t[0] // 255), g.point(lambda v: v * t[1] // 255),
                                b.point(lambda v: v * t[2] // 255), a))


def render(gl, who, outfit, scale=6, angles=(0, 35, 180)):
    """A person as Looks.of composes them (skin, eyes, iris, outfit layers, beard, hair; ears and tail), drawn by gen-looks."""
    tex = MOD_TEXTURES["nations"] / "entity/person"
    load = lambda n: Image.open(tex / f"{n}.png").convert("RGBA")
    female = who["sex"] == "female"
    skin = tinted(load("skin_slim" if female else "skin_wide"), who["skin"])
    skin.alpha_composite(load("eyes"))
    skin.alpha_composite(tinted(load("iris"), who["eyes"]))
    for layer in outfit:
        skin.alpha_composite(slim(layer) if female else layer)
    if who.get("beard"):
        skin.alpha_composite(tinted(load("beard"), who["hair"]))
    skin.alpha_composite(tinted(load("hair/" + who["style"]), who["hair"]))

    def img(pil):
        out = gl.Img(pil.width, pil.height)
        px = pil.load()
        for y in range(pil.height):
            for x in range(pil.width):
                p = px[x, y]
                if p[3]:
                    out.px[y][x] = p[:3]
        return out
    quads = []
    t = img(skin)
    for pivot, frm, size, uv, grow in gl.model(female):
        quads += gl.cube_quads(lambda p, pv=pivot: tuple(p[i] + pv[i] for i in range(3)), frm, size, uv, grow, t)
    looks = json.loads((MOD_TEXTURES["nations"].parent / "looks.json").read_text(encoding="utf-8"))
    parts = {k: img(tinted(load("parts"), who[k])) for k in ("skin", "hair")}
    for part in looks["parts"].get(who.get("parts", ""), []):
        for c in part["cubes"]:
            def tr(p, part=part):
                q = gl.rot(p, part["rotation"])
                return tuple(q[i] + part["pivot"][i] for i in range(3))
            quads += gl.cube_quads(tr, c["from"], c["size"], c["uv"], 0, parts[part["tint"]])
    cw, ch = 26 * scale, 40 * scale
    canvas = gl.Img(cw * len(angles), ch)
    canvas.px = [[(196, 206, 214)] * canvas.w for _ in range(ch)]
    for j, a in enumerate(angles):
        gl.draw(canvas, quads, a, cw * j + cw // 2, 13 * scale, scale)
    out = Image.new("RGBA", (canvas.w, ch))
    px = out.load()
    for y, row in enumerate(canvas.px):
        for x, p in enumerate(row):
            px[x, y] = (*p, 255)
    return out


def people(group, layers):
    """People wearing the board's layers, one image each and a sheet of them all."""
    gl = gen_looks()
    entries = []
    for layer in layers:
        short, path = layer["short"], layer["path"]
        if path.startswith("entity/person/outfit/"):
            who = dict(MODELS[layer["under_short"] or short])
            if short.startswith("elder"):
                who["hair"] = ELDER_HAIR
            outfit = ([layer["under"]] if layer["under"] else []) + [layer["img"]]
        elif path.startswith("entity/person/hair/"):
            female = short in FEMALE_STYLES
            who = dict(MODELS["human_dress" if female else "human_tunic"], style=short, parts=ANIMALS.get(short, ""))
            dress = TEXTURES / "entity/person/outfit" / ("human_dress_wide.png" if female else "human_tunic_wide.png")
            outfit = [Image.open(dress).convert("RGBA")] if dress.exists() else []
        else:
            continue
        pic = render(gl, who, outfit)
        PEOPLE.mkdir(parents=True, exist_ok=True)
        pic.save(PEOPLE / f"{short}.png")
        entries.append((short, pic))
    if not entries:
        return
    w, h = entries[0][1].size
    cols = 3
    sheet = Image.new("RGBA", (w * cols, (h + 18) * ((len(entries) + cols - 1) // cols)), (40, 42, 48, 255))
    d = ImageDraw.Draw(sheet)
    for i, (label, pic) in enumerate(entries):
        x, y = (i % cols) * w, (i // cols) * (h + 18)
        sheet.alpha_composite(pic, (x, y))
        d.text((x + 6, y + h + 3), label, fill=(230, 230, 230, 255))
    sheet.save(PEOPLE / f"{group}.png")


def main(groups):
    boards = [HERE / f"{g}.dc.html" for g in groups] if groups else sorted(HERE.glob("*.dc.html"))
    for board in boards:
        items, layers = [], []
        all_ = sprites(board)
        images = {s["name"]: image(s) for s in all_}
        for s in all_:
            img = images[s["name"]]
            mod, _, rest = s["name"].rpartition(":")
            path = (MOD_TEXTURES[mod] if mod else TEXTURES) / f"{rest}.png"
            path.parent.mkdir(parents=True, exist_ok=True)
            if rest.startswith("entity/person/"):              # a person's layer: wide and slim, or one as it is
                if s.get("one"):
                    img.save(path, optimize=True)
                else:
                    img.save(path.with_name(path.stem + "_wide.png"), optimize=True)
                    slim(img).save(path.with_name(path.stem + "_slim.png"), optimize=True)
                under = s.get("under")
                layers.append({"path": rest, "short": rest.split("/")[-1], "img": img, "under": images.get(under),
                               "under_short": under.split("/")[-1] if under else None})
                continue
            img.save(path, optimize=True)
            meta = path.with_name(path.name + ".mcmeta")
            if "anim" in s:
                meta.write_text(json.dumps({"animation": s["anim"]}, indent=1) + "\n", encoding="utf-8", newline="\n")
            elif meta.exists():
                meta.unlink()
            items.append((s["name"], img))
        group = board.name.replace(".dc.html", "")
        if items:
            contact(group, items)
        if layers:
            wardrobe(group, layers)
            people(group, layers)
        print(f"{board.name}: {len(items) + len(layers)} sprites")


if __name__ == "__main__":
    main(sys.argv[1:])
