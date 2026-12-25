"""Generates every texture, model, blockstate, recipe, loot table, tag and language entry.

Run from the project root after changing anything here:  python3 tools/generate_assets.py
Textures are painted in textures.py. Needs numpy and Pillow. Output replaces src/main/resources/assets and src/main/resources/data.
"""
import json, shutil
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

import relief
import textures
from textures import EXTRAS, VARIED

MOD = "reikosbuilding"
ROOT = Path("src/main/resources")
ASSETS = ROOT / "assets" / MOD
DATA = ROOT / "data"
N = 32  # item icons

INTERIOR_PAINTS = {"white": (238, 236, 230), "cream": (236, 222, 190), "gray": (178, 180, 181), "sage": (158, 173, 146),
                   "navy": (50, 66, 97), "terracotta": (189, 112, 83), "blush": (223, 184, 175), "charcoal": (72, 75, 80)}
INTERIOR = ["drywall", "taped", *[c + "_paint" for c in INTERIOR_PAINTS], "wallpaper", "shiplap", "wainscoting", "wood_paneling", "subway_tile"]
EXTERIOR = ["sheathing", "wrapped", "white_siding", "gray_siding", "blue_siding", "cedar_shingle", "board_batten", "red_brick", "stone_veneer", "stucco"]
FLOOR = ["subfloor", "oak_hardwood", "walnut_hardwood", "gray_carpet", "beige_carpet", "ceramic_tile", "marble_tile"]
CEILING = ["drywall", "taped", "white_paint", "popcorn", "beadboard"]
ROOF = ["decking", "underlayment", "charcoal_shingle", "brown_shingle", "standing_seam", "clay_tile", "slate", "cedar_shake"]
SOFFIT = ["white_soffit", "wood_soffit", "beadboard"]
INSULATION = ["fiberglass", "mineral_wool", "spray_foam"]


# ---------------------------------------------------------------- textures

def make_textures():
    """Paints and saves every block texture. The doors come back whole as well, for their item icons."""
    t = textures.make(INTERIOR_PAINTS)
    for door, picture in textures.doors().items():
        t[door + "_top"], t[door + "_bottom"] = picture[:textures.N], picture[textures.N:]
        icon = np.concatenate([picture, np.full((*picture.shape[:2], 1), 255.0)], 2)
        if door == "entry_door":
            for x, y, w, h in textures.door_panels(door)[::2]:
                icon[y:y + h, x:x + w] = (176, 206, 222, 255)
        save("item/" + door, np.array(to_image(icon).resize((16, 32), Image.BOX).crop((-8, 0, 24, 32)), float))
    for name, a in t.items():
        save("block/" + name, a)
    return t


def to_image(a):
    a = np.clip(np.asarray(a), 0, 255).astype("uint8")
    return Image.fromarray(a, "RGBA" if a.shape[2] == 4 else "RGB")


def save(path, a):
    p = ASSETS / "textures" / (path + ".png")
    p.parent.mkdir(parents=True, exist_ok=True)
    im = a if isinstance(a, Image.Image) else to_image(a)
    im.save(p)


# ---------------------------------------------------------------- item icons

def shade(c, f):
    return tuple(int(min(255, max(0, v * f))) for v in c[:3]) + (255,)


def sheet_icon(tex, edge, thick=3):
    """A board lying at an angle, showing its real surface."""
    im = Image.new("RGBA", (N, N))
    src = np.array(to_image(tex[..., :3]).resize((N, N), Image.BOX))
    px = im.load()
    for y in range(N):
        for x in range(N):
            for layer in range(thick + 1):
                # Top face: u runs right and down, v runs left and down.
                xx, yy = x - 15.5, y - 5 - layer
                u, v = (yy * 2 + xx) / 30, (yy * 2 - xx) / 30
                if 0 <= u < 1 and 0 <= v < 1:
                    if layer == 0:
                        px[x, y] = tuple(int(c) for c in src[int(v * N), int(u * N)]) + (255,)
                    elif px[x, y][3] == 0:
                        px[x, y] = shade(edge, .85 if xx < 0 else .68)
    return im


def roll_icon(color, core=(206, 190, 160), mark=None):
    im = Image.new("RGBA", (N, N))
    d = ImageDraw.Draw(im)
    for i in range(17):
        x, y = 6 + i, 21 - i * .62
        d.ellipse([x - 4, y - 6, x + 5, y + 6], fill=shade(color, .74 + .02 * i))
    for i in range(17):
        d.line([6 + i, 15 - i * .62, 6 + i, 18 - i * .62], fill=shade(color, 1.05))
    if mark:
        d.line([11, 19, 20, 13], fill=shade(mark, 1), width=2)
    d.ellipse([18, 5, 27, 17], fill=shade(color, 1.0), outline=shade(color, .6))
    d.ellipse([20, 8, 25, 14], fill=shade(core, .8))
    d.ellipse([21, 9, 24, 13], fill=shade(core, .4))
    return im


def tub_icon(color, body=(196, 200, 204), label=None):
    im = Image.new("RGBA", (N, N))
    d = ImageDraw.Draw(im)
    d.arc([5, 1, 26, 22], 180, 360, fill=(120, 124, 128, 255), width=1)
    d.ellipse([6, 22, 25, 30], fill=shade(body, .62))
    for x in range(6, 26):
        f = 1.05 - abs(x - 12) * .034
        d.line([x, 11, x, 26 - (abs(x - 15.5) > 8)], fill=shade(body, f))
        d.line([x, 15, x, 22], fill=shade(label or color, f))
    d.ellipse([6, 6, 25, 14], fill=shade(body, .8))
    d.ellipse([8, 7, 23, 13], fill=shade(color, 1))
    d.arc([8, 7, 23, 13], 180, 300, fill=shade(color, .78))
    return im


def batt_icon(tex):
    return sheet_icon(tex, tuple(tex.reshape(-1, tex.shape[2])[:, :3].mean(0)), 8)


def bars_icon(color, count, width, holes=False):
    im = Image.new("RGBA", (N, N))
    d = ImageDraw.Draw(im)
    for i in range(count):
        o = i * (width + 3) - (count - 1) * (width + 3) / 2
        d.line([4 + o, 27 + o * .4, 24 + o, 5 + o * .4], fill=shade(color, .62), width=width + 2)
        d.line([4 + o, 26 + o * .4, 24 + o, 4 + o * .4], fill=shade(color, 1.0 - .06 * i), width=width)
        if holes:
            for k in (.25, .5, .75):
                x, y = 4 + o + 20 * k, 26 + o * .4 - 22 * k
                d.point([x, y], fill=shade(color, .4))
    return im


def tool_icons():
    im = Image.new("RGBA", (N, N))
    d = ImageDraw.Draw(im)
    d.line([6, 28, 20, 11], fill=(116, 74, 42, 255), width=4)
    d.line([6, 27, 20, 10], fill=(176, 122, 74, 255), width=2)
    d.line([13, 6, 26, 17], fill=(84, 88, 94, 255), width=7)
    d.line([13, 5, 26, 16], fill=(156, 162, 170, 255), width=5)
    d.line([13, 4, 9, 6], fill=(156, 162, 170, 255), width=2)
    save("item/framing_hammer", im)

    im = Image.new("RGBA", (N, N))
    d = ImageDraw.Draw(im)
    d.line([6, 27, 24, 8], fill=(26, 60, 96, 255), width=5)
    d.line([6, 26, 24, 7], fill=(58, 112, 166, 255), width=3)
    d.arc([18, 3, 29, 14], 200, 50, fill=(58, 112, 166, 255), width=3)
    d.line([3, 29, 8, 26], fill=(190, 196, 202, 255), width=3)
    save("item/pry_bar", im)

    im = Image.new("RGBA", (N, N))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([8, 3, 23, 29], 3, fill=(222, 164, 40, 255), outline=(136, 94, 20, 255))
    d.rectangle([11, 6, 20, 13], fill=(150, 184, 152, 255), outline=(56, 66, 58, 255))
    d.line([13, 10, 15, 8, 17, 11, 19, 8], fill=(36, 48, 40, 255))
    d.ellipse([12, 17, 19, 24], fill=(52, 54, 58, 255))
    d.line([15, 18, 17, 21], fill=(232, 232, 232, 255))
    save("item/inspection_meter", im)


def make_icons(t):
    tool_icons()
    save("item/lumber", bars_icon((214, 178, 122), 2, 5))
    save("item/metal_stud", bars_icon((178, 184, 190), 2, 5, True))
    save("item/rebar", bars_icon((134, 86, 64), 3, 2))
    save("item/ready_mix", tub_icon((122, 122, 120), (150, 154, 160), (150, 154, 160)))
    save("item/damp_proofing", tub_icon((38, 38, 42), (92, 96, 102)))
    for item, tex in {"osb_sheathing": "sheathing", "drywall_sheet": "drywall"}.items():
        save("item/" + item, sheet_icon(t[tex], (190, 160, 116)))
    for n in EXTERIOR[2:-1] + ROOF[2:] + ["shiplap", "wainscoting", "wood_paneling", "subway_tile", *SOFFIT] + FLOOR:
        if "carpet" not in n:
            save("item/" + n, sheet_icon(t[n], tuple(t[n][..., :3].reshape(-1, 3).mean(0))))
    save("item/house_wrap", roll_icon((232, 236, 240), mark=(96, 132, 178)))
    save("item/roofing_underlayment", roll_icon((70, 72, 77), mark=(120, 122, 126)))
    save("item/wallpaper", roll_icon((222, 214, 196), mark=(158, 170, 144)))
    save("item/gray_carpet", roll_icon((142, 142, 146)))
    save("item/beige_carpet", roll_icon((204, 188, 160)))
    save("item/fiberglass_batt", batt_icon(t["fiberglass"]))
    save("item/mineral_wool_batt", batt_icon(t["mineral_wool"]))
    save("item/spray_foam", tub_icon((236, 220, 160), (206, 92, 52)))
    save("item/joint_compound", tub_icon((240, 239, 233), (236, 236, 232), (74, 122, 88)))
    save("item/stucco", tub_icon((220, 206, 180), (150, 154, 160)))
    save("item/popcorn_texture", tub_icon((234, 232, 226), (196, 200, 204), (196, 168, 92)))
    for c, rgb in INTERIOR_PAINTS.items():
        save(f"item/{c}_paint", tub_icon(rgb))


# ---------------------------------------------------------------- models and blockstates

def dump(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, indent=2) + "\n")


def tex(name):
    return f"{MOD}:block/{name}"




def picture_window(side, a, b):
    """The game reads a face's part of the picture from its position, which runs off the picture for boxes that
    reach outside the block. Those get a part moved back inside; the rest return None."""
    (x0, y0, z0), (x1, y1, z1) = a, b
    u, v = {"down": ((x0, x1), (16 - z1, 16 - z0)), "up": ((x0, x1), (z0, z1)), "north": ((16 - x1, 16 - x0), (16 - y1, 16 - y0)),
            "south": ((x0, x1), (16 - y1, 16 - y0)), "west": ((z0, z1), (16 - y1, 16 - y0)), "east": ((16 - z1, 16 - z0), (16 - y1, 16 - y0))}[side]
    if min(*u, *v) >= 0 and max(*u, *v) <= 16:
        return None
    inside = [(0, 16) if hi - lo > 16 else (0, hi - lo) if lo < 0 else (16 - (hi - lo), 16) if hi > 16 else (lo, hi) for lo, hi in (u, v)]
    return [round(inside[0][0], 3), round(inside[1][0], 3), round(inside[0][1], 3), round(inside[1][1], 3)]


def box(a, b, default, cull=False, omit=(), **faces):
    """One cuboid. With cull, faces lying on the edge of the block hide behind neighbours."""
    out = {}
    flush = {"north": a[2] == 0, "south": b[2] == 16, "west": a[0] == 0, "east": b[0] == 16, "up": b[1] == 16, "down": a[1] == 0}
    for side in relief.SIDES:
        if side in omit:
            continue
        out[side] = {"texture": "#" + faces.get(side, default)}
        uv = picture_window(side, a, b)
        if uv:
            out[side]["uv"] = uv
        if cull and flush[side]:
            out[side]["cullface"] = side
    return {"from": list(a), "to": list(b), "faces": out}


def model(name, textures, elements, particle=None, **extra):
    textures = {k: tex(v) for k, v in textures.items()}
    textures["particle"] = tex(particle) if particle else next(iter(textures.values()))
    dump(ASSETS / f"models/block/{name}.json", {"parent": "minecraft:block/block", **extra, "textures": textures, "elements": elements})


def child(name, parent, textures, **extra):
    dump(ASSETS / f"models/block/{name}.json", {"parent": parent, **extra, "textures": {k: tex(v) for k, v in textures.items()}})


def finish(name, texture, textures, elements, **extra):
    """A model whose main picture has other paintings gets a copy for each of them."""
    model(name, textures, elements, texture, **extra)
    for e in EXTRAS if texture in VARIED else ():
        child(name + e, tex(name), {**{k: texture + e for k, v in textures.items() if v == texture}, "particle": texture + e})


def pick(name, texture, y=0, **extra):
    """What a blockstate should show for a finish: one model, or a choice made by position."""
    models = [use(name + e, y, **extra) for e in ("", *(EXTRAS if texture in VARIED else ()))]
    return models if len(models) > 1 else models[0]


RELIEF = {"loader": f"{MOD}:relief"}


def item_model(name, parent):
    dump(ASSETS / f"models/item/{name}.json", {"parent": parent})


def flat_item(name):
    dump(ASSETS / f"models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"{MOD}:item/{name}"}})


def use(name, y=0, **extra):
    out = {"model": tex(name)}
    if y % 360:
        out["y"] = y % 360
    out.update(extra)
    return out


def blockstate(name, obj):
    dump(ASSETS / f"blockstates/{name}.json", obj)


FACING_Y = {"north": 0, "east": 90, "south": 180, "west": 270}


def steel_stud(x):
    """A C-shaped channel: a punched web, two flanges and their returned lips."""
    return [box((x, 1, 2), (x + .4, 15, 14), "stud", omit=("up", "down"), east="web", west="web")] + [
        box((x + .4, 1, z), (x + 2, 15, z + .4), "stud", omit=("up", "down", "west")) for z in (2, 13.6)] + [
        box((x + 1.6, 1, z), (x + 2, 15, z + .8), "stud", omit=("up", "down")) for z in (2.4, 12.8)]


def steel_track(x0, x1, z0=2, z1=14):
    out = []
    for y, web in ((0, 0), (14, 1.6)):
        out.append(box((x0, y + web, z0), (x1, y + web + .4, z1), "plate"))
        out += [box((x0, y, z), (x1, y + 2, z + .4), "plate") for z in (z0, z1 - .4)]
    return out


def wall_models():
    # Everything is modelled for FACING=north: the FACING side is z 0-2, the framing z 2-14.
    stud = lambda x, z=2, d=12: box((x, 2, z), (x + 2, 14, z + d), "stud", omit=("up", "down"))
    model("wood_frame", {"plate": "lumber", "stud": "lumber_vertical", "end": "lumber_end"}, [
        *[box((0, y, 2), (16, y + 2, 14), "plate", west="end", east="end") for y in (0, 14)], stud(3), stud(11)])
    posts = [(12, 2), (2, 2), (12, 12), (2, 12)]
    model("wood_corner_frame", {"plate": "lumber", "stud": "lumber_vertical", "end": "lumber_end"}, [
        e for y in (0, 14) for e in (box((0, y, 2), (14, y + 2, 14), "plate", west="end"), box((2, y, 14), (14, y + 2, 16), "plate", omit=("north",), south="end"))]
        + [stud(x, z, 2) for x, z in posts])
    steel = {"plate": "steel", "stud": "steel_vertical", "web": "steel_web"}
    model("steel_frame", steel, steel_track(0, 16) + steel_stud(3) + steel_stud(11))
    model("steel_corner_frame", steel, steel_track(0, 14) + [box((2, y, 14), (14, y + .4, 16), "plate", omit=("north",)) for y in (0, 15.6)]
          + [stud(x, z, 2) for x, z in posts])
    def puffs(y0, y1):
        out = [{**box((x0, y0, 2.35), (x1, y1, 3), "batt", omit=("south",)), "front": "north"} for x0, x1 in ((0, 2.5), (5.6, 10.4), (13.6, 16))]
        for face in (f for e in out for f in e["faces"].values()):
            face["cullface"] = "north"
        return out
    for n in INSULATION:
        # Batts fill the bays either side of each stud and bulge a little on whichever sides are still open.
        model(f"insulation_{n}", {"batt": n}, [box((0, 2, 3), (16, 14, 13), "batt", omit=("up", "down"))])
        model(f"insulation_{n}_puffs", {"batt": n}, puffs(2.7, 13.3), **RELIEF)
        model(f"insulation_{n}_corner", {"batt": n}, [box((0, 2, 3), (13, 14, 13), "batt", omit=("up", "down")),
                                                     box((3, 2, 13), (13, 14, 16), "batt", omit=("up", "down", "north"))])
        model(f"insulation_{n}_floor", {"batt": n}, [box((0, 3, .05), (16, 13, 15.95), "batt")])
        for side, turn in (("up", relief.facing_up), ("down", relief.facing_down)):
            model(f"insulation_{n}_puffs_{side}", {"batt": n}, turn(puffs(0, 16)), **RELIEF)
    for kind, names, core, back in [("interior", INTERIOR, "drywall", "drywall_back"), ("exterior", EXTERIOR, "sheathing", "sheathing")]:
        for n in names:
            t = {"front": n, "core": core, "back": back, **({"trim": "vinyl"} if n in relief.CORNER_BOARDS else {})}
            for suffix, corner in (("", None), ("_corner_a", "a"), ("_corner_b", "b")):
                finish(f"{kind}_{n}{suffix}", n, t, relief.panel(n, corner), **RELIEF)
        model(f"{kind}_back", {"back": back}, relief.back())
    model("wood_frame_closed", {"stud": "lumber_vertical", "plate": "lumber"}, relief.closed())
    model("steel_frame_closed", {"stud": "steel_vertical", "plate": "steel"}, relief.closed())


def framing(when, covers, frame, closed, insulation):
    """Parts for the framing and insulation, or for their ends alone once both covers are on."""
    if not covers:
        return [{"when": when, "apply": frame}] + [{"when": {**when, "insulation": n}, "apply": m} for n, m in insulation.items()]
    is_open = lambda **more: {"OR": [{**when, **more, c: "none"} for c in covers]}
    return [{"when": is_open(), "apply": frame}, {"when": {**when, **{c: "!none" for c in covers}}, "apply": closed}] + [
        {"when": is_open(insulation=n), "apply": m} for n, m in insulation.items()]


def wall_state(name, frame, sides, corner):
    """sides: (property, model prefix, layer names, rotation from FACING)."""
    parts = []
    c = "_corner" if corner else ""
    for facing, y in FACING_Y.items():
        # A wall covered on both sides hides its framing, so it is left out: most walls in a world are finished ones.
        parts += framing({"facing": facing}, () if corner else [side[0] for side in sides], use(frame, y), use(f"{frame}_closed", y),
                         {n: use(f"insulation_{n}{c}", y) for n in INSULATION})
        if not corner:
            (front, kind, *_), (rear, rear_kind, *_) = sides
            parts += [{"when": {"facing": facing, front: "!none", rear: "none"}, "apply": use(f"{kind}_back", y)},
                      {"when": {"facing": facing, front: "none", rear: "!none"}, "apply": use(f"{rear_kind}_back", y + 180)}]
            parts += [{"when": {"facing": facing, side: "none", "insulation": n}, "apply": use(f"insulation_{n}_puffs", y + turn)}
                      for n in INSULATION for side, turn in ((front, 0), (rear, 180))]
        for prop, prefix, names, turn, suffix in sides:
            for n in names:
                parts.append({"when": {"facing": facing, prop: n}, "apply": pick(f"{prefix}_{n}{suffix}", n, y + turn)})
    blockstate(name, {"multipart": parts})


def make_walls():
    wall_models()
    for m in ("wood", "steel"):
        wall_state(f"{m}_wall_frame", f"{m}_frame", [("exterior", "exterior", EXTERIOR, 0, ""), ("interior", "interior", INTERIOR, 180, "")], False)
        wall_state(f"{m}_partition_frame", f"{m}_frame", [("opposite", "interior", INTERIOR, 0, ""), ("interior", "interior", INTERIOR, 180, "")], False)
        for kind, surface, names in [("outside", "exterior", EXTERIOR), ("inside", "interior", INTERIOR)]:
            wall_state(f"{m}_{kind}_corner", f"{m}_corner_frame",
                       [(surface, surface, names, 0, "_corner_a"), (surface, surface, names, 90, "_corner_b")], True)
        # Item models carry a hint of what goes on each side, so the four frames can be told apart.
        t = {**({"plate": "lumber", "stud": "lumber_vertical", "end": "lumber_end"} if m == "wood" else {"plate": "steel", "stud": "steel_vertical", "web": "steel_web"}),
             "out": "sheathing", "in": "drywall"}
        straight = json.loads((ASSETS / f"models/block/{m}_frame.json").read_text())["elements"]
        corner = json.loads((ASSETS / f"models/block/{m}_corner_frame.json").read_text())["elements"]
        strip = lambda z0, z1, key: box((0, 0, z0), (16, 5, z1), key)
        side = lambda key: [box((0, 0, 0), (16, 5, 2), key), box((14, 0, 2), (16, 5, 16), key)]
        model(f"{m}_wall_frame_item", t, straight + [strip(0, 2, "out"), strip(14, 16, "in")])
        model(f"{m}_partition_frame_item", t, straight + [strip(0, 2, "in"), strip(14, 16, "in")])
        model(f"{m}_outside_corner_item", t, corner + side("out"))
        model(f"{m}_inside_corner_item", t, corner + side("in"))
        for k in ("wall_frame", "partition_frame", "outside_corner", "inside_corner"):
            item_model(f"{m}_{k}", tex(f"{m}_{k}_item"))


def make_floor():
    model("floor_joists", {"joist": "lumber", "end": "lumber_end"}, [box((x, 2, 0), (x + 2, 14, 16), "joist", north="end", south="end") for x in (3, 11)])
    model("floor_joists_closed", {"stud": "lumber"}, relief.facing_up([{**e, "faces": {s: {**f, "texture": "#stud"} for s, f in e["faces"].items()}} for e in relief.closed()]))
    parts = []
    for a, y in (("z", 0), ("x", 90)):
        parts += framing({"axis": a}, ("floor", "ceiling"), use("floor_joists", y), use("floor_joists_closed"), {n: use(f"insulation_{n}_floor", y) for n in INSULATION})
        parts += [{"when": {"axis": a, side: "none", "insulation": n}, "apply": use(f"insulation_{n}_puffs_{way}", y)}
                  for n in INSULATION for side, way in (("floor", "up"), ("ceiling", "down"))]
    model("floor_back", {"back": "subfloor"}, relief.facing_up(relief.back()))
    model("ceiling_back", {"back": "drywall_back"}, relief.facing_down(relief.back()))
    parts += [{"when": {"floor": "!none", "ceiling": "none"}, "apply": use("floor_back")}, {"when": {"floor": "none", "ceiling": "!none"}, "apply": use("ceiling_back")}]
    for n in FLOOR:
        finish(f"floor_{n}", n, {"front": n, "core": "subfloor", "back": "subfloor"}, relief.facing_up(relief.panel(n)), **RELIEF)
        parts.append({"when": {"floor": n}, "apply": pick(f"floor_{n}", n)})
    for n in CEILING:
        model(f"ceiling_{n}", {"front": n, "core": "drywall", "back": "drywall_back"}, relief.facing_down(relief.panel(n)), **RELIEF)
        parts.append({"when": {"ceiling": n}, "apply": use(f"ceiling_{n}")})
    blockstate("floor_joists", {"multipart": parts})
    item_model("floor_joists", tex("floor_joists"))


def make_roof():
    parts = []
    quarters = {"east": 0, "south": 90, "west": 180, "north": 270}
    halves = {"bottom": {}, "top": {"x": 180}}
    for cover in ["rafters", *ROOF]:
        for shape in ("", "_inner", "_outer"):
            if cover == "rafters":
                model(f"roof_rafters{shape}", {"board": "lumber", "end": "lumber_end"}, relief.rafters(shape))
            else:
                surface = "sheathing" if cover == "decking" else cover
                side = "sheathing" if cover == "decking" else cover if cover == "underlayment" else "vinyl"
                finish(f"roof_{cover}{shape}", surface, {"top": surface, "side": side}, relief.roof(cover, shape))
        for facing, r in quarters.items():
            for half, flip in halves.items():
                for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                    y = r
                    if half == "bottom" and shape.endswith("left"):
                        y -= 90
                    if half == "top" and shape.endswith("right"):
                        y += 90
                    kind = "" if shape == "straight" else "_" + shape.split("_")[0]
                    where = {"facing": facing, "half": half, "shape": shape}
                    parts.append({"when": {**where, "cover": cover}, "apply": pick(f"roof_{cover}{kind}", cover, y, **flip)})
                    if cover == "rafters":
                        parts += [{"when": {**where, "cover": "!rafters", "soffit": n}, "apply": use(f"roof_back_{n}{kind}", y, **flip)} for n in ("none", *SOFFIT)]
    for shape in ("", "_inner", "_outer"):
        model(f"roof_back_none{shape}", {"back": "roof_underside"}, relief.roof_back(shape))
        for n in SOFFIT:
            # Turned so that the boards carry on upward from the underside.
            model(f"roof_back_{n}{shape}", {"back": n}, relief.roof_back(shape, **({} if n == "beadboard" else {"rotation": 90})))
    model("roof_underside", {"bottom": "roof_underside"}, relief.underside())
    for n in SOFFIT:
        model(f"soffit_{n}", {"front": n}, relief.soffit(n), **RELIEF)
        model(f"soffit_{n}_rim", {"rim": "wood_soffit" if n == "wood_soffit" else "vinyl", "back": "sheathing"}, relief.soffit_rim(n))
    for facing, r in quarters.items():
        for half, flip in halves.items():
            where = {"facing": facing, "half": half}
            parts.append({"when": {**where, "soffit": "none", "cover": "!rafters"}, "apply": use("roof_underside", r, **flip)})
            # Panels run from the wall out to the eave. Beadboard is drawn the other way round.
            for n in SOFFIT:
                turn = r + (90 if n == "beadboard" else 0)
                parts += [{"when": {**where, "soffit": n}, "apply": use(f"soffit_{n}", turn, **flip)},
                          {"when": {**where, "soffit": n, "cover": "rafters"}, "apply": use(f"soffit_{n}_rim", turn, **flip)}]
    blockstate("roof_rafters", {"multipart": parts})
    item_model("roof_rafters", tex("roof_rafters"))


def make_foundation():
    child("compacted_gravel", "minecraft:block/cube_all", {"all": "compacted_gravel"})
    blockstate("compacted_gravel", {"variants": {"": use("compacted_gravel")}})
    item_model("compacted_gravel", tex("compacted_gravel"))
    child("poured_concrete", "minecraft:block/cube_all", {"all": "concrete"})
    child("reinforced_concrete", "minecraft:block/cube_all", {"all": "concrete_reinforced"})
    model("cinder_block", {"front": "cinder_block", "end": "cinder_block_top"}, relief.masonry_block(), **RELIEF)
    for name in ("poured_concrete", "reinforced_concrete", "cinder_block"):
        blockstate(name, {"variants": {"sealed=false": use(name), "sealed=true": use("damp_proofed")}})
        item_model(name, tex(name))
    child("damp_proofed", "minecraft:block/cube_all", {"all": "damp_proofing"})
    walls = [box((0, 0, 0), (16, 16, 1), "form"), box((0, 0, 15), (16, 16, 16), "form"),
             box((0, 0, 1), (1, 16, 15), "form", omit=("north", "south")), box((15, 0, 1), (16, 16, 15), "form", omit=("north", "south"))]
    bars = [e for p in (5, 10) for e in (box((p, 0, p), (p + 1, 16, p + 1), "bar"), box((15 - p, 0, p), (16 - p, 16, p + 1), "bar"),
                                         box((1, p, 4), (15, p + 1, 5), "bar"), box((4, p, 1), (5, p + 1, 15), "bar"))]
    # Snap ties hold the two faces of the form apart until the pour.
    ties = [box((5.7 + k * 4, 7.7, 1), (6.1 + k * 4, 8.1, 15), "tie") for k in (0, 1)]
    fill = lambda: [box((1, 0, 1), (15, 15, 15), "fill", omit=("north", "south", "west", "east"))]
    model("concrete_form_empty", {"form": "formwork", "tie": "steel"}, walls + ties)
    model("concrete_form_rebar", {"form": "formwork", "bar": "rebar", "tie": "steel"}, walls + ties + bars)
    model("concrete_form_wet", {"form": "formwork", "fill": "wet_concrete"}, walls + fill())
    model("concrete_form_cured", {"form": "formwork", "fill": "concrete"}, walls + fill())
    blockstate("concrete_form", {"variants": {f"stage={s}": use("concrete_form_" + s.replace("_rebar", "")) for s in
                                              ("empty", "rebar", "wet", "wet_rebar", "cured", "cured_rebar")}})
    item_model("concrete_form", tex("concrete_form_empty"))


def make_beams():
    child("lvl_beam", "minecraft:block/cube_column", {"side": "lvl_side", "end": "lvl_end"})
    model("steel_beam", {"steel": "steel_beam"}, [box((1, 0, 1), (15, 16, 3), "steel"), box((1, 0, 13), (15, 16, 15), "steel"),
                                                 box((7, 0, 3), (9, 16, 13), "steel", omit=("north", "south"))])
    for n in ("lvl_beam", "steel_beam"):
        blockstate(n, {"variants": {"axis=x": use(n, 90, x=90), "axis=y": use(n), "axis=z": use(n, x=90)}})
        item_model(n, tex(n))


# Casing over an opening starts a hair below the block above, or it would flicker against a roof or ceiling there.
HEAD = 15.9


def window_models():
    # A thin jamb runs the full wall depth so the studs and insulation beside the opening stay hidden. Casing
    # laps over the wall around it, on both faces.
    casing = lambda a, b, thick=.9: [box((a[0], a[1], z), (b[0], b[1], z + thick), "vinyl") for z in (-thick, 16)]
    sill = lambda x0, x1: [box((x0, -.6, -1.9), (x1, .6, 0), "vinyl"), box((x0, -.6, 16), (x1, .6, 17.9), "vinyl")]
    sides = {
        "up": [box((0, 14, 5), (16, 16, 11), "vinyl"), box((0, 13, 6.6), (16, 14, 9.4), "vinyl"), box((0, 15, 0), (16, 16, 16), "vinyl"), *casing((0, HEAD), (16, 18.5))],
        "down": [box((0, 0, 5), (16, 2, 11), "vinyl"), box((0, 2, 6.6), (16, 3, 9.4), "vinyl"), box((0, 0, 0), (16, 1, 16), "vinyl"), *casing((0, -2.6), (16, -.6)), *sill(0, 16)],
        "left": [box((0, 0, 5), (2, 16, 11), "vinyl"), box((2, 0, 6.6), (3, 16, 9.4), "vinyl"), box((0, 0, 0), (1, 16, 16), "vinyl"), *casing((-2.5, 0), (0, 16))],
        "right": [box((14, 0, 5), (16, 16, 11), "vinyl"), box((13, 0, 6.6), (14, 16, 9.4), "vinyl"), box((15, 0, 0), (16, 16, 16), "vinyl"), *casing((16, 0), (18.5, 16))]}
    corners = {("left", "up"): casing((-2.5, HEAD), (0, 18.5)), ("right", "up"): casing((16, HEAD), (18.5, 18.5)),
               ("left", "down"): casing((-2.5, -2.6), (0, -.6)) + sill(-3, 0), ("right", "down"): casing((16, -2.6), (18.5, -.6)) + sill(16, 19)}
    pane = box((0, 0, 7.8), (16, 16, 8.2), "glass", omit=("west", "east", "up", "down"))
    grille = [box((7.6, 0, 7.4), (8.4, 16, 8.6), "vinyl", omit=("up", "down")), box((0, 7.6, 7.4), (16, 8.4, 8.6), "vinyl", omit=("west", "east"))]
    flat = {"ambientocclusion": False}
    model("vinyl_window_glass", {"glass": "glass"}, [pane], "vinyl", render_type="minecraft:translucent", **flat)
    model("vinyl_window_grille", {"vinyl": "vinyl"}, grille, **flat)
    parts = [{"when": {"facing": f}, "apply": use(m, y)} for m in ("vinyl_window_glass", "vinyl_window_grille") for f, y in FACING_Y.items()]
    for names, elements in [((side,), e) for side, e in sides.items()] + list(corners.items()):
        m = "vinyl_window_" + "_".join(names)
        model(m, {"vinyl": "vinyl"}, elements, **flat)
        parts += [{"when": {"facing": f, **{side: "false" for side in names}}, "apply": use(m, y)} for f, y in FACING_Y.items()]
    blockstate("vinyl_window", {"multipart": parts})
    frame = [box((0, 14, 5), (16, 16, 11), "vinyl"), box((0, 0, 5), (16, 2, 11), "vinyl"), box((0, 2, 5), (2, 14, 11), "vinyl"), box((14, 2, 5), (16, 14, 11), "vinyl")]
    model("vinyl_window_item", {"vinyl": "vinyl", "glass": "glass"}, [pane, *grille, *frame], render_type="minecraft:translucent")
    item_model("vinyl_window", tex("vinyl_window_item"))


def door_leaf(door, half, flip):
    """Half a door, 3 units thick at x 0-3, with sunken panels. Without flip the picture's left edge is at z 0."""
    top = 0 if half == "upper" else 16
    side = lambda l, r: (r, l) if flip else (l, r)

    def block(l, t, r, b, x0, x1, edges="tblr"):
        z0, z1 = (16 - r, 16 - l) if flip else (l, r)
        near, far = side(l, r)
        faces = {"west": relief.face("door", near, t, far, b), "east": relief.face("door", far, t, near, b)}
        ends = {"up": ("t", (l, t, r, t + .4)), "down": ("b", (l, b - .4, r, b)), "north": ("r" if flip else "l", (l, t, l + .4, b)), "south": ("l" if flip else "r", (r - .4, t, r, b))}
        faces.update({name: relief.face("door", *uv) for name, (edge, uv) in ends.items() if edge in edges})
        return {"from": [x0, 16 - b, z0], "to": [x1, 16 - t, z1], "faces": faces}

    (l1, _, w, _), *_ = panels = textures.door_panels(door)
    l2 = panels[-1][0]
    spans = sorted({(y / 4 - top, h / 4) for _, y, _, h in panels if 0 <= y / 4 - top < 16})
    (t, h), = spans
    l1, l2, w = l1 / 4, l2 / 4, w / 4
    out = [block(0, 0, 16, t, 0, 3), block(0, t + h, 16, 16, 0, 3)]
    out += [block(a, t, b, t + h, 0, 3, "lr") for a, b in ((0, l1), (l1 + w, l2), (l2 + w, 16))]
    glazed = door == "entry_door" and half == "upper"
    for l in (l1, l2):
        if glazed:
            out.append(block(l, t + h / 2 - .4, l + w, t + h / 2 + .4, .8, 2.2, "tb"))
        else:
            out += [block(l, t, l + w, t + h, .8, 2.2, ""), block(l + 1, t + 1, l + w - 1, t + h - 1, .45, 2.55)]
    if half == "lower":
        z = side(14.2, 1.8)[0]
        plain = lambda a, b: box(a, b, "knob")
        out += [plain((-.3, 13.6, z - .8), (3.3, 15.6, z + .8)), plain((-1, 14.3, z - .3), (4, 14.9, z + .3)), plain((-1.9, 13.9, z - .7), (-1, 15.3, z + .7)), plain((4, 13.9, z - .7), (4.9, 15.3, z + .7))]
    z = side(.35, 15.65)[0]
    out += [box((2.8, y, z - .35), (3.4, y + 2, z + .35), "knob") for y in ((2,) if half == "lower" else (3, 11))]
    glass = [box((1.35, 16 - t - h, min(side(l, 16 - l - w))), (1.65, 16 - t, min(side(l, 16 - l - w)) + w), "glass", omit=("north", "south", "up", "down")) for l in (l1, l2)]
    return out, glass if glazed else []


def door_models():
    # Door jambs run the full wall depth like the window ones, with casing on both faces of the wall. They are
    # set in a hair so they never fight with an open door.
    a, b = .02, 15.98
    lay = {"ambientocclusion": False}
    casing = lambda y0, z0, y1, z1: [box((x, y0, z0), (x + 1.1, y1, z1), "trim") for x in (-1.1, 16)]
    for half, top in (("lower", 16), ("upper", 15)):
        reach = 16 if half == "lower" else 18.5
        model(f"door_jamb_{half}_left", {"trim": "vinyl"}, [box((a, 0, 0), (b, top, 1), "trim", omit=("up", "down")), *casing(0, -2.5, reach, 0)], **lay)
        model(f"door_jamb_{half}_right", {"trim": "vinyl"}, [box((a, 0, 15), (b, top, 16), "trim", omit=("up", "down")), *casing(0, 16, reach, 18.5)], **lay)
    model("door_jamb_head", {"trim": "vinyl"}, [box((a, 15, 0), (b, 16, 16), "trim"), *casing(HEAD, 0, 18.5, 16)], **lay)
    for door in ("interior_door", "entry_door"):
        parts = []
        for half, picture in (("lower", "_bottom"), ("upper", "_top")):
            for flip in (False, True):
                m = f"{door}_{half}" + ("_flipped" if flip else "")
                leaf, glass = door_leaf(door, half, flip)
                model(m, {"door": door + picture, "knob": "brass"}, leaf, **lay)
                if glass:
                    model(m + "_glass", {"glass": "glass"}, glass, "vinyl", render_type="minecraft:translucent", **lay)
        for facing, r in {"east": 0, "south": 90, "west": 180, "north": 270}.items():
            parts.append({"when": {"facing": facing, "half": "upper"}, "apply": use("door_jamb_head", r)})
            for half in ("lower", "upper"):
                for hinge in ("left", "right"):
                    # The jamb on the latch side is left out between double doors.
                    either = {"facing": facing, "half": half}
                    parts.append({"when": {"OR": [{**either, "hinge": hinge}, {**either, "paired": "false"}]}, "apply": use(f"door_jamb_{half}_{hinge}", r)})
                    for is_open in (False, True):
                        # Opening swings the leaf a quarter turn, which shows the picture from its other side.
                        m = f"{door}_{half}" + ("_flipped" if (hinge == "right") != is_open else "")
                        turn = (90 if hinge == "left" else 270) if is_open else 0
                        for glass in ("", "_glass") if door == "entry_door" and half == "upper" else ("",):
                            parts.append({"when": {**either, "hinge": hinge, "open": str(is_open).lower()}, "apply": use(m + glass, r + turn)})
        blockstate(door, {"multipart": parts})
        flat_item(door)


def make_openings():
    window_models()
    door_models()
    for trim, elements in {
        "baseboard": [box((0, 0, 0), (16, 2.6, 1), "trim"), box((0, 2.6, 0), (16, 3.3, .7), "trim"), box((0, 3.3, 0), (16, 4, .35), "trim"),
                      box((0, 0, 1), (16, .8, 1.5), "trim")],
        "chair_rail": [box((0, 8, 0), (16, 10, .6), "trim"), box((0, 8.4, .6), (16, 9.6, 1.1), "trim"), box((0, 8.8, 1.1), (16, 9.3, 1.5), "trim")],
        "crown_molding": [box((0, y, 0), (16, y + .5, d), "trim", omit=("north",) if y == 15.5 else ("north", "up")) for y, d in ((13, .5), (13.5, .7), (14, 1.1), (14.5, 1.6), (15, 2.2), (15.5, 2.5))],
    }.items():
        model(trim, {"trim": "vinyl"}, elements)
        blockstate(trim, {"multipart": [{"when": {f: "true"}, "apply": use(trim, y)} for f, y in FACING_Y.items()]})
        item_model(trim, tex(trim + "_item"))
        # Centred and thickened, because the placed piece is too thin to read as an icon.
        lo = min(e["from"][1] for e in elements)
        model(trim + "_item", {"trim": "vinyl"}, [box((0, 6 + (e["from"][1] - lo) * 1.5, 6), (16, 6 + (e["to"][1] - lo) * 1.5, 6 + e["to"][2] * 3), "trim") for e in elements])


# ---------------------------------------------------------------- names, recipes, loot, tags

WOOD = ["wall_frame", "partition_frame", "outside_corner", "inside_corner"]
BLOCKS = {
    "compacted_gravel": "Compacted Gravel", "concrete_form": "Concrete Form", "poured_concrete": "Poured Concrete",
    "reinforced_concrete": "Reinforced Concrete", "cinder_block": "Cinder Block", "lvl_beam": "LVL Beam", "steel_beam": "Steel I-Beam",
    "wood_wall_frame": "Wood Stud Wall", "wood_partition_frame": "Wood Stud Partition", "wood_outside_corner": "Wood Stud Outside Corner",
    "wood_inside_corner": "Wood Stud Inside Corner", "steel_wall_frame": "Steel Stud Wall", "steel_partition_frame": "Steel Stud Partition",
    "steel_outside_corner": "Steel Stud Outside Corner", "steel_inside_corner": "Steel Stud Inside Corner", "floor_joists": "Floor Joists",
    "roof_rafters": "Roof Rafters", "vinyl_window": "Vinyl Window", "interior_door": "Interior Door", "entry_door": "Entry Door",
    "baseboard": "Baseboard", "chair_rail": "Chair Rail", "crown_molding": "Crown Molding"}
ITEMS = {
    "framing_hammer": "Framing Hammer", "pry_bar": "Pry Bar", "inspection_meter": "Inspection Meter", "lumber": "2x4 Lumber",
    "metal_stud": "Metal Stud", "rebar": "Rebar", "ready_mix": "Ready-Mix Concrete", "damp_proofing": "Damp-Proofing",
    "osb_sheathing": "OSB Sheathing", "house_wrap": "House Wrap", "roofing_underlayment": "Roofing Underlayment",
    "fiberglass_batt": "Fiberglass Batt", "mineral_wool_batt": "Mineral Wool Batt", "spray_foam": "Spray Foam Kit",
    "drywall_sheet": "Drywall Sheet", "joint_compound": "Joint Compound and Tape", "stucco": "Stucco", "popcorn_texture": "Popcorn Ceiling Texture",
    "subfloor": "Plywood Subfloor", "white_siding": "White Lap Siding", "gray_siding": "Gray Lap Siding", "blue_siding": "Blue Lap Siding",
    "cedar_shingle": "Cedar Shingle Siding", "board_batten": "Board and Batten Siding", "red_brick": "Brick Veneer", "stone_veneer": "Stone Veneer",
    "charcoal_shingle": "Charcoal Asphalt Shingles", "brown_shingle": "Brown Asphalt Shingles", "standing_seam": "Standing Seam Metal Roofing",
    "clay_tile": "Clay Roof Tiles", "slate": "Slate Roof Tiles", "cedar_shake": "Cedar Shakes",
    "white_soffit": "White Vented Soffit", "wood_soffit": "Wood Soffit"}


def title(n):
    return n.replace("_", " ").title()


for _n in [c + "_paint" for c in INTERIOR_PAINTS] + ["wallpaper", "shiplap", "wainscoting", "wood_paneling", "subway_tile", "beadboard"] + FLOOR[1:]:
    ITEMS[_n] = title(_n)


def make_lang():
    lang = {f"itemGroup.{MOD}": "Reiko's Building Mod"}
    lang.update({f"block.{MOD}.{k}": v for k, v in BLOCKS.items()})
    lang.update({f"item.{MOD}.{k}": v for k, v in ITEMS.items()})
    layer = lambda s, k, v: lang.__setitem__(f"layer.{MOD}.{s}.{k}", v)
    for s, names in [("interior", INTERIOR), ("exterior", EXTERIOR), ("floor", FLOOR), ("ceiling", CEILING), ("roof", ROOF), ("soffit", SOFFIT), ("insulation", INSULATION)]:
        layer(s, "none", "open studs" if s in ("interior", "exterior") else "no insulation" if s == "insulation" else "no soffit" if s == "soffit" else "open joists")
        for n in names:
            layer(s, n, ITEMS.get(n, title(n)).lower().replace("osb", "OSB"))
        if "taped" in names:
            layer(s, "taped", "taped and mudded drywall")
        if "drywall" in names:
            layer(s, "drywall", "bare drywall")
    layer("exterior", "sheathing", "OSB sheathing")
    layer("exterior", "wrapped", "house wrap")
    layer("roof", "rafters", "open rafters")
    layer("roof", "decking", "roof decking (OSB)")
    layer("roof", "underlayment", "roofing underlayment")
    for k, v in {"wrong_side": "That doesn't go on this side", "cavity_closed": "Both sides are closed up. Pry one open to insulate",
                 "already_covered": "Already finished with %s. Use a pry bar to change it", "needs_first": "Needs %s first", "r_value": "R-%s"}.items():
        lang[f"message.{MOD}.{k}"] = v
    for k, v in {"insulation": "Fits between studs or joists while one side is open", "interior": "Interior wall, over %s", "exterior": "Exterior wall, over %s",
                 "floor": "Floor, over %s", "ceiling": "Ceiling, over %s", "roof": "Roof, over %s", "soffit": "Underside of a roof", "r_value": "R-%s"}.items():
        lang[f"tooltip.{MOD}.{k}"] = v
    dump(ASSETS / "lang/en_us.json", lang)


def ingredient(s):
    return {"tag": s[1:]} if s.startswith("#") else {"item": s if ":" in s else f"{MOD}:{s}"}


def shaped(name, count, pattern, **keys):
    dump(DATA / MOD / f"recipe/{name}.json", {"type": "minecraft:crafting_shaped", "category": "building", "pattern": pattern,
                                              "key": {k: ingredient(v) for k, v in keys.items()}, "result": {"id": f"{MOD}:{name}", "count": count}})


def shapeless(name, count, *parts):
    dump(DATA / MOD / f"recipe/{name}.json", {"type": "minecraft:crafting_shapeless", "category": "building",
                                              "ingredients": [ingredient(p) for p in parts], "result": {"id": f"{MOD}:{name}", "count": count}})


def make_recipes():
    m = "minecraft:"
    iron, nug, planks_, paper, stick = m + "iron_ingot", m + "iron_nugget", "#minecraft:planks", m + "paper", m + "stick"
    shaped("framing_hammer", 1, ["IIN", " S ", " S "], I=iron, N=nug, S=stick)
    shaped("pry_bar", 1, ["II", " I", " I"], I=iron)
    shaped("inspection_meter", 1, ["GIG", "IRI", " I "], G=m + "glass_pane", I=iron, R=m + "redstone")
    shaped("lumber", 6, ["P", "P", "P"], P=planks_)
    shaped("metal_stud", 6, ["I", "I", "I"], I=iron)
    shaped("rebar", 8, ["  N", " N ", "N  "], N=iron)
    shapeless("ready_mix", 4, m + "water_bucket", "#minecraft:sand", m + "gravel", m + "clay_ball")
    shapeless("compacted_gravel", 4, m + "gravel", m + "gravel", m + "gravel", m + "gravel")
    shaped("concrete_form", 4, ["PLP", "L L", "PLP"], P=planks_, L="lumber")
    shaped("cinder_block", 8, ["SGS", "G G", "SGS"], S=m + "smooth_stone", G=m + "gravel")
    shapeless("damp_proofing", 1, m + "bucket", m + "coal", m + "coal", m + "slime_ball")
    shaped("lvl_beam", 4, ["LLL", "LHL", "LLL"], L="lumber", H=m + "honeycomb")
    shaped("steel_beam", 6, ["III", " I ", "III"], I=iron)
    for mat, stud in (("wood", "lumber"), ("steel", "metal_stud")):
        shaped(f"{mat}_wall_frame", 4, ["LLL", "L L", "LLL"], L=stud)
        shapeless(f"{mat}_partition_frame", 1, f"{mat}_wall_frame")
        shapeless(f"{mat}_outside_corner", 1, f"{mat}_partition_frame")
        shapeless(f"{mat}_inside_corner", 1, f"{mat}_outside_corner")
        dump(DATA / MOD / f"recipe/{mat}_wall_frame_from_corner.json", {
            "type": "minecraft:crafting_shapeless", "category": "building", "ingredients": [ingredient(f"{mat}_inside_corner")],
            "result": {"id": f"{MOD}:{mat}_wall_frame", "count": 1}})
    shaped("floor_joists", 4, ["LLL", "   ", "LLL"], L="lumber")
    shaped("roof_rafters", 4, ["L  ", "LL ", "LLL"], L="lumber")
    shaped("osb_sheathing", 8, ["SSS", "SHS", "SSS"], S=planks_, H=m + "slime_ball")
    shaped("subfloor", 8, ["SSS", "SHS", "SSS"], S=planks_, H=m + "honeycomb")
    shaped("house_wrap", 8, ["PPP", "PSP", "PPP"], P=paper, S=m + "string")
    shaped("roofing_underlayment", 8, ["PPP", "PCP", "PPP"], P=paper, C=m + "coal")
    shaped("fiberglass_batt", 8, ["GPG", "GDG", "GPG"], G=m + "glass", P=paper, D="#c:dyes/pink")
    shaped("mineral_wool_batt", 8, ["BPB", "B B", "BPB"], B=m + "basalt", P=paper)
    shapeless("spray_foam", 1, m + "slime_ball", m + "honeycomb", m + "glass_bottle", m + "sugar")
    shaped("drywall_sheet", 8, ["PPP", "QQQ", "PPP"], P=paper, Q=m + "calcite")
    shapeless("joint_compound", 1, m + "bucket", m + "calcite", m + "clay_ball", paper)
    for c, dye in {"white": "white", "cream": "yellow", "gray": "light_gray", "sage": "green", "navy": "blue", "terracotta": "orange",
                   "blush": "pink", "charcoal": "black"}.items():
        parts = [m + "bucket", "#c:dyes/" + dye, m + "clay_ball"] + (["#c:dyes/white"] if c in ("cream", "sage", "blush") else [])
        shapeless(c + "_paint", 1, *parts)
    shaped("wallpaper", 8, ["PPP", "PFP", "PPP"], P=paper, F="#minecraft:small_flowers")
    shaped("shiplap", 8, ["LLL", "LWL", "LLL"], L="lumber", W="#c:dyes/white")
    shaped("wainscoting", 6, ["LLL", "LWL", "L L"], L="lumber", W="#c:dyes/white")
    shaped("wood_paneling", 8, ["LLL", "LWL", "LLL"], L="lumber", W="#c:dyes/brown")
    shaped("subway_tile", 8, ["BBB", "BWB", "BBB"], B=m + "brick", W="#c:dyes/white")
    shapeless("popcorn_texture", 1, m + "bucket", m + "calcite", m + "snowball", m + "clay_ball")
    shaped("beadboard", 8, ["L L", "LWL", "L L"], L="lumber", W="#c:dyes/white")
    for c, dye in {"white": "white", "gray": "gray", "blue": "blue"}.items():
        shaped(c + "_siding", 8, ["LLL", " D ", "LLL"], L="lumber", D="#c:dyes/" + dye)
    shaped("cedar_shingle", 8, ["LL", "LL"], L="lumber")
    shaped("board_batten", 8, ["L L", "LDL", "LLL"], L="lumber", D="#c:dyes/white")
    shaped("red_brick", 8, ["BB", "BB"], B=m + "bricks")
    shaped("stone_veneer", 8, ["AC", "CA"], A=m + "andesite", C=m + "cobblestone")
    shapeless("stucco", 1, m + "bucket", "#minecraft:sand", m + "clay_ball", m + "calcite")
    shaped("charcoal_shingle", 8, ["GGG", "PCP"], G=m + "gravel", P=paper, C=m + "coal")
    shaped("brown_shingle", 8, ["GGG", "PCP"], G=m + "gravel", P=paper, C="#c:dyes/brown")
    shaped("standing_seam", 8, ["III"], I=iron)
    shaped("clay_tile", 8, ["B B", " B ", "B B"], B=m + "brick")
    shaped("slate", 8, ["DD", "DD"], D=m + "deepslate_tiles")
    shaped("white_soffit", 8, ["LLL", "LDL"], L="lumber", D="#c:dyes/white")
    shaped("wood_soffit", 8, ["LLL", "LDL"], L="lumber", D="#c:dyes/brown")
    shaped("cedar_shake", 8, ["L ", "LL", " L"], L="lumber")
    for wood, dye in {"oak": m + "oak_planks", "walnut": m + "dark_oak_planks"}.items():
        shaped(wood + "_hardwood", 8, ["PPP", " H "], P=dye, H=m + "honeycomb")
    shaped("gray_carpet", 8, ["CCC"], C=m + "gray_wool")
    shaped("beige_carpet", 8, ["CCC"], C=m + "white_wool")
    shaped("ceramic_tile", 8, ["BB", "BB"], B=m + "terracotta")
    shaped("marble_tile", 8, ["BB", "BB"], B=m + "polished_diorite")
    shaped("vinyl_window", 4, ["LLL", "GGG", "LLL"], L="lumber", G=m + "glass_pane")
    shaped("interior_door", 3, ["LL", "PP", "LL"], L="lumber", P=planks_)
    shaped("entry_door", 3, ["LL", "GP", "LL"], L="lumber", G=m + "glass_pane", P=planks_)
    shaped("baseboard", 8, ["LLL"], L="lumber")
    shaped("chair_rail", 8, [" L ", "L L"], L="lumber")
    shaped("crown_molding", 8, ["LLL", " L "], L="lumber")


def make_loot():
    entry = lambda n: [{"type": "minecraft:item", "name": f"{MOD}:{n}"}]
    state = lambda n, **p: {"condition": "minecraft:block_state_property", "block": f"{MOD}:{n}", "properties": p}
    survives = {"condition": "minecraft:survives_explosion"}
    for n in BLOCKS:
        if n.endswith("_door"):
            pools = [{"rolls": 1, "entries": entry(n), "conditions": [survives, state(n, half="lower")]}]
        elif n in ("baseboard", "chair_rail", "crown_molding"):
            pools = [{"rolls": 1, "entries": entry(n), "conditions": [survives, state(n, **{side: "true"})]} for side in FACING_Y]
        else:
            pools = [{"rolls": 1, "entries": entry(n), "conditions": [survives]}]
        dump(DATA / MOD / f"loot_table/blocks/{n}.json", {"type": "minecraft:block", "pools": pools})


def make_tags():
    pick = ["poured_concrete", "reinforced_concrete", "cinder_block", "steel_beam", *["steel_" + k for k in WOOD]]
    shovel = ["compacted_gravel"]
    axe = [b for b in BLOCKS if b not in pick + shovel + ["vinyl_window"]]
    tag = lambda path, names: dump(DATA / "minecraft/tags" / f"{path}.json", {"values": [f"{MOD}:{n}" for n in names]})
    tag("block/mineable/pickaxe", pick)
    tag("block/mineable/shovel", shovel)
    tag("block/mineable/axe", axe)
    for kind in ("block", "item"):
        tag(f"{kind}/wooden_doors", ["interior_door", "entry_door"])


def main():
    shutil.rmtree(ROOT / "assets", ignore_errors=True)
    shutil.rmtree(DATA, ignore_errors=True)
    textures = make_textures()
    make_icons(textures)
    make_walls()
    make_floor()
    make_roof()
    make_foundation()
    make_beams()
    make_openings()
    for name in ITEMS:
        flat_item(name)
    make_lang()
    make_recipes()
    make_loot()
    make_tags()


if __name__ == "__main__":
    main()
