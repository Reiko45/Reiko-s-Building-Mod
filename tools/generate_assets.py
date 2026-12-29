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
DECKING = ["treated_decking", "cedar_decking", "composite_decking"]
SKIRT = ["white_lattice", "cedar_lattice"]
CEILING = ["drywall", "taped", "white_paint", "popcorn", "beadboard"]
ROOF = ["decking", "underlayment", "charcoal_shingle", "brown_shingle", "standing_seam", "clay_tile", "slate", "cedar_shake"]
SOFFIT = ["white_soffit", "wood_soffit", "beadboard"]
INSULATION = ["fiberglass", "mineral_wool", "spray_foam"]
COUNTER = ["butcher_block", "white_quartz", "marble", "brown_granite", "black_granite"]
SINK = ["stainless_sink", "farmhouse_sink", "vanity_sink"]
TUB_TILE = ["subway_tile", "ceramic_tile", "marble_tile"]
CABINET = ["walnut_stain", *[c + "_paint" for c in INTERIOR_PAINTS]]
APPLIANCE = CABINET[1:]
MASONRY = ["red_brick", "stone_veneer", "stucco", *CABINET[1:]]
HEARTH = ["brick_hearth", "slate_hearth", "marble_hearth"]
CHIMNEY_CAP = ["clay_chimney_pot", "steel_chimney_cap", "copper_chimney_cap"]
VENTS = {"white_vent": "White Vent", "black_vent": "Black Vent", "brass_vent": "Brass Vent"}
GARAGE_DOORS = ["garage_door", "carriage_garage_door"]
PAVING = {"concrete": "Concrete", "aggregate": "Exposed Aggregate", "stamped": "Stamped Concrete"}


# ---------------------------------------------------------------- textures

def make_textures():
    """Paints and saves every block texture. The doors come back whole as well, for their item icons."""
    t = {**textures.make(INTERIOR_PAINTS), **textures.fixtures(), **textures.hearths(INTERIOR_PAINTS), **textures.garage(INTERIOR_PAINTS), **textures.paving()}
    t.update(textures.garage_controls(t["vinyl"]))
    t.update(textures.climate(t["vinyl"]))
    for door, picture in textures.doors().items():
        t[door + "_top"], t[door + "_bottom"] = picture[:textures.N], picture[textures.N:]
        icon = np.concatenate([picture, np.full((*picture.shape[:2], 1), 255.0)], 2)
        if door == "entry_door":
            for x, y, w, h in textures.door_panels(door)[::2]:
                icon[y:y + h, x:x + w] = (176, 206, 222, 255)
        save("item/" + door, np.array(to_image(icon).resize((16, 32), Image.BOX).crop((-8, 0, 24, 32)), float))
    for name, a in t.items():
        save("block/" + name, a)
    save("gui/stove", textures.stove_window())
    dump(ASSETS / "textures/block/water_stream.png.mcmeta", {"animation": {"frametime": 1}})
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


def coil_icon(color):
    """A loop of cable with both ends sticking out."""
    im = Image.new("RGBA", (N, N))
    d = ImageDraw.Draw(im)
    d.line([20, 24, 29, 28], fill=shade(color, .7), width=2)
    d.line([24, 7, 28, 3], fill=shade(color, .85), width=2)
    d.line([28, 28, 30, 29], fill=(208, 132, 84, 255), width=1)
    d.line([28, 3, 29, 2], fill=(208, 132, 84, 255), width=1)
    for k, f in ((0, .55), (1, .8), (2, 1.0), (3, .72), (4, .95), (5, 1.08), (6, .7)):
        d.ellipse([3 + k, 5 + k * .8, 27 - k, 27 - k * .8], outline=shade(color, f), width=1)
    for y0, y1 in ((3, 10), (22, 29)):
        d.line([15, y0 + 1, 15, y1 - 1], fill=(52, 54, 58, 255), width=2)
    return im


def plate_icon(tex, lever=False):
    """The middle of a wall plate, straight from its picture."""
    im = Image.new("RGBA", (N, N))
    d = ImageDraw.Draw(im)
    d.rectangle([6, 1, 26, 30], fill=(150, 148, 140, 255))
    im.paste(to_image(tex[..., :3]).crop((24, 20, 40, 44)).resize((19, 28), Image.BICUBIC), (6, 1))
    if lever:
        d.rectangle([13, 9, 18, 16], fill=(252, 251, 246, 255), outline=(168, 165, 156, 255))
        d.line([13, 17, 18, 17], fill=(110, 107, 100, 255))
    return im


def electrical_box_icon():
    im = Image.new("RGBA", (N, N))
    d = ImageDraw.Draw(im)
    d.polygon([(6, 8), (12, 3), (28, 3), (22, 8)], fill=(84, 138, 212, 255))
    d.polygon([(22, 8), (28, 3), (28, 23), (22, 29)], fill=(28, 66, 126, 255))
    d.rectangle([5, 8, 22, 29], fill=(48, 100, 180, 255), outline=(28, 66, 126, 255))
    d.rectangle([8, 11, 19, 26], fill=(20, 30, 48, 255))
    d.line([8, 11, 19, 11], fill=(12, 18, 30, 255))
    for x, c in ((10, (226, 226, 220, 255)), (13, (60, 60, 62, 255)), (16, (208, 132, 84, 255))):
        d.line([x, 12, x + 1, 20], fill=c, width=1)
    d.rectangle([12, 7, 15, 9], fill=(120, 170, 232, 255))
    d.rectangle([12, 27, 15, 30], fill=(120, 170, 232, 255))
    return im


def remote_icon():
    im = Image.new("RGBA", (N, N))
    d = ImageDraw.Draw(im)
    d.arc([12, 1, 19, 9], 180, 0, fill=(150, 154, 160, 255), width=2)
    d.rounded_rectangle([8, 6, 23, 29], 4, fill=(58, 61, 67, 255), outline=(26, 28, 31, 255))
    d.line([10, 8, 10, 26], fill=(92, 96, 104, 255))
    d.rounded_rectangle([11, 13, 20, 24], 2, fill=(196, 200, 204, 255), outline=(30, 32, 36, 255))
    d.polygon([15.5, 15, 18, 18, 13, 18], fill=(58, 61, 67, 255))
    d.polygon([13, 20, 18, 20, 15.5, 23], fill=(58, 61, 67, 255))
    d.ellipse([14, 9, 17, 11], fill=(214, 60, 48, 255))
    return im


def vent_icon(color):
    """A register with slats, from the front."""
    im = Image.new("RGBA", (N, N))
    d = ImageDraw.Draw(im)
    d.rounded_rectangle([1, 6, 30, 25], 1, fill=shade(color, .98), outline=shade(color, .55))
    d.line([2, 7, 29, 7], fill=shade(color, 1.18))
    d.rectangle([4, 9, 27, 22], fill=(24, 25, 28, 255))
    for y in range(9, 22, 3):
        d.line([4, y, 27, y], fill=shade(color, 1.1))
        d.line([4, y + 1, 27, y + 1], fill=shade(color, .78))
    d.rectangle([15, 9, 16, 22], fill=shade(color, .92))
    d.rectangle([28, 13, 29, 16], fill=shade(color, .6))
    return im


def garage_door_icon(carriage):
    """Seen from the front, in its frame, with windows."""
    im = Image.new("RGBA", (N, N))
    d = ImageDraw.Draw(im)
    white, light, shade, dark, glass = (232, 232, 228, 255), (250, 250, 248, 255), (186, 187, 186, 255), (122, 124, 126, 255), (150, 186, 212, 255)
    d.rectangle([0, 2, 31, 30], fill=light, outline=dark)
    d.rectangle([3, 5, 28, 30], fill=white, outline=dark)
    if carriage:
        for left in (4, 16):
            right = left + 11
            d.rectangle([left, 6, right, 29], fill=shade)
            d.line([left + 1, 13, right - 1, 28], fill=light, width=2)
            d.line([right - 1, 13, left + 1, 28], fill=light, width=2)
            for box in ([left, 6, right, 7], [left, 11, right, 12], [left, 28, right, 29], [left, 6, left + 1, 29], [right - 1, 6, right, 29]):
                d.rectangle(box, fill=white)
            for x in (left + 2, left + 5, left + 8):
                d.rectangle([x, 8, x + 1, 10], fill=glass)
        d.line([15, 6, 15, 29], fill=dark)
        d.rectangle([13, 18, 13, 22], fill=(44, 46, 50, 255))
        d.rectangle([17, 18, 17, 22], fill=(44, 46, 50, 255))
        for y in (12, 28):
            d.line([4, y, 7, y], fill=(44, 46, 50, 255))
            d.line([24, y, 27, y], fill=(44, 46, 50, 255))
    else:
        for row in range(4):
            y = 6 + 6 * row
            for x in (5, 13, 21):
                if row == 0:
                    d.rectangle([x, y + 1, x + 5, y + 3], fill=glass)
                    d.line([x, y + 1, x + 5, y + 1], fill=dark)
                    d.line([x + 3, y + 1, x + 3, y + 3], fill=white)
                else:
                    d.rectangle([x, y + 1, x + 5, y + 4], fill=light, outline=shade)
            if row:
                d.line([4, y - 1, 27, y - 1], fill=dark if row == 1 else shade)
        d.rectangle([14, 28, 17, 28], fill=(44, 46, 50, 255))
    return im


def make_icons(t):
    for name in GARAGE_DOORS:
        save("item/" + name, garage_door_icon(name.startswith("carriage")))
    save("item/garage_remote", remote_icon())
    for name, rgb in {"white_vent": (226, 227, 226), "black_vent": (58, 60, 65), "brass_vent": (206, 172, 98)}.items():
        save("item/" + name, vent_icon(rgb))
    tool_icons()
    for name, rgb in textures.CABLES.items():
        save(f"item/{name}_cable", coil_icon(rgb))
    save("item/electrical_box", electrical_box_icon())
    save("item/outlet", plate_icon(t["outlet"]))
    save("item/light_switch", plate_icon(t["light_switch"], lever=True))
    save("item/lumber", bars_icon((214, 178, 122), 2, 5))
    save("item/metal_stud", bars_icon((178, 184, 190), 2, 5, True))
    save("item/rebar", bars_icon((134, 86, 64), 3, 2))
    save("item/ready_mix", tub_icon((122, 122, 120), (150, 154, 160), (150, 154, 160)))
    save("item/damp_proofing", tub_icon((38, 38, 42), (92, 96, 102)))
    for item, tex in {"osb_sheathing": "sheathing", "drywall_sheet": "drywall"}.items():
        save("item/" + item, sheet_icon(t[tex], (190, 160, 116)))
    for n in EXTERIOR[2:-1] + ROOF[2:] + ["shiplap", "wainscoting", "wood_paneling", "subway_tile", *SOFFIT] + FLOOR + DECKING:
        if "carpet" not in n:
            save("item/" + n, sheet_icon(t[n], tuple(t[n][..., :3].reshape(-1, 3).mean(0))))
    for n in COUNTER:
        save("item/" + n, sheet_icon(t[n], tuple(t[n].reshape(-1, 3).mean(0)), 4))
    save("item/walnut_stain", tub_icon((92, 58, 38), (206, 200, 188)))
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
    return name if ":" in name else f"{MOD}:block/{name}"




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
    """A C-shaped channel: a punched web, two flanges and their returned lips. It stands a hair inside the tracks, or
    the two would flicker where they overlap."""
    return [box((x, 1, 2.02), (x + .4, 15, 13.98), "stud", omit=("up", "down"), east="web", west="web")] + [
        box((x + .4, 1, z), (x + 2, 15, z + .4), "stud", omit=("up", "down", "west")) for z in (2.02, 13.58)] + [
        box((x + 1.6, 1, z), (x + 2, 15, z + .8), "stud", omit=("up", "down")) for z in (2.42, 12.78)]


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
                finish(f"{kind}_{n}{suffix}", n, t, relief.panel(n, corner, wall=True), **RELIEF)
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
    # Around a stairwell the edge of a finished floor shows, so it is painted like the ceiling.
    child("floor_joists_painted", tex("floor_joists_closed"), {"stud": "vinyl", "particle": "vinyl"})
    painted = {"floor": "|".join(FLOOR[1:]), "ceiling": "|".join(CEILING[2:])}
    parts = []
    for a, y in (("z", 0), ("x", 90)):
        frame, closed, *insulated = framing({"axis": a}, ("floor", "ceiling"), use("floor_joists", y), use("floor_joists_closed"), {n: use(f"insulation_{n}_floor", y) for n in INSULATION})
        rough = {"OR": [{**closed["when"], "floor": "subfloor"}, {**closed["when"], "ceiling": "|".join(CEILING[:2])}]}
        parts += [frame, {**closed, "when": rough}, {"when": {"axis": a, **painted}, "apply": use("floor_joists_painted")}, *insulated]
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
    """One model draws every roof block, because slopes, trim and ridges depend on the blocks around it, see RoofModel."""
    pictures = ["sheathing", *[n + e for n in ROOF if n != "decking" for e in ("", *(EXTRAS if n in VARIED else ()))],
                *SOFFIT, "roof_underside", "lumber", "lumber_vertical", "vinyl", "treated_lumber", "cedar_lumber"]
    path = ASSETS / "models/block/roof.json"
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps({"loader": f"{MOD}:roof", "parent": "minecraft:block/block",
                                "textures": {**{n: tex(n) for n in pictures}, "flashing": tex("steel"), "particle": tex("lumber")},
                                "caps": relief.ROOF_CAPS, "panels": relief.ROOF_PANELS}, separators=(",", ":")) + "\n")
    blockstate("roof_rafters", {"variants": {"": use("roof")}})
    item_model("roof_rafters", tex("roof"))
    blockstate("porch_rafters", {"variants": {"": use("roof")}})
    dump(ASSETS / "models/block/porch_rafters.json", {"loader": f"{MOD}:roof", "parent": "minecraft:block/block", "low": True, "caps": {}, "panels": {},
                                                      "textures": {"lumber": tex("lumber"), "lumber_vertical": tex("lumber_vertical"), "particle": tex("lumber")}})
    item_model("porch_rafters", tex("porch_rafters"))


RAILINGS = {
    # What is under the handrail, whether it stands on a bottom rail, whether posts and rails are thin bars, and the pictures.
    "oak_railing": ("turned", False, False, {"rail": "oak_tread", "post": "oak_tread", "baluster": "vinyl", "bracket": "brass"}),
    "walnut_railing": ("iron", False, False, {"rail": "walnut_tread", "post": "walnut_tread", "baluster": "black_metal", "bracket": "black_metal"}),
    "white_railing": ("turned", True, False, {"rail": "vinyl", "post": "vinyl", "baluster": "vinyl", "bracket": "chrome"}),
    "iron_railing": ("iron", True, True, {"rail": "black_metal", "post": "black_metal", "baluster": "black_metal", "bracket": "black_metal"}),
    "glass_railing": ("glass", False, True, {"rail": "chrome", "post": "chrome", "glass": "glass", "bracket": "chrome"})}


def built_model(name, loader, pictures, **extra):
    """A model that the game builds from code, because it depends on the blocks around it."""
    dump(ASSETS / f"models/block/{name}.json", {"loader": f"{MOD}:{loader}", "parent": "minecraft:block/block", **extra,
                                                "textures": {k: tex(v) for k, v in pictures.items()}})
    blockstate(name, {"variants": {"": use(name)}})
    item_model(name, tex(name))


def make_stairs():
    """See StairModel and RailingModel."""
    built_model("stair_stringers", "stairs", {**{n: n for n in ["lumber", "vinyl", "steel", "subfloor", "oak_tread", "walnut_tread", *FLOOR[3:], *CEILING, *DECKING, "treated_lumber", "cedar_lumber", "composite_lumber"]}, "particle": "lumber"})
    for name, (filling, bottom_rail, slim, pictures) in RAILINGS.items():
        built_model(name, "railing", {**pictures, "particle": pictures["rail"]}, filling=filling, bottom_rail=bottom_rail, slim=slim)


GUTTERS = ["white", "bronze", "copper"]


def make_porches():
    """See DeckModel, PostModel, BeamModel, LatticeModel, GutterModel and DownspoutModel. Porch rafters are drawn like other roofs."""
    same = lambda *names: {n: n for n in names}
    lumber = same("treated_lumber", "cedar_lumber", "composite_lumber", "vinyl")
    built_model("deck_joists", "deck", {**lumber, **same(*DECKING, *SKIRT, "concrete"), "particle": "treated_lumber"})
    built_model("deck_post", "post", {**same("treated_lumber", "concrete", "steel"), "particle": "treated_lumber"}, kind="deck")
    built_model("cedar_post", "post", {**same("cedar_lumber", "black_metal"), "particle": "cedar_lumber"}, kind="cedar")
    built_model("square_column", "post", {**same("vinyl"), "particle": "vinyl"}, kind="square")
    built_model("round_column", "post", {**same("vinyl"), "particle": "vinyl"}, kind="round")
    for n, wood in {"cedar": "cedar_lumber", "white": "vinyl"}.items():
        built_model(n + "_beam", "beam", {"beam": wood, "particle": wood})
        built_model(n + "_lattice", "lattice", {"lattice": n + "_lattice", "frame": wood, "particle": wood})
    for n, metal in {"white": "vinyl", "bronze": "bronze_gutter", "copper": "copper_gutter"}.items():
        built_model(n + "_gutter", "gutter", {"metal": metal, "particle": metal})
        # It hangs outside the block of the roof, so its icon has to be moved to the middle.
        dump(ASSETS / f"models/item/{n}_gutter.json", {"parent": tex(n + "_gutter"),
                                                       "display": {"gui": {"rotation": [30, 225, 0], "translation": [-4.7, 2.3, 0], "scale": [0.625] * 3}}})
        built_model(n + "_downspout", "downspout", {"metal": metal, "dark": "black_metal", "concrete": "concrete", "particle": metal})


def make_foundation():
    child("compacted_gravel", "minecraft:block/cube_all", {"all": "compacted_gravel"})
    blockstate("compacted_gravel", {"variants": {"": use("compacted_gravel")}})
    item_model("compacted_gravel", tex("compacted_gravel"))
    child("poured_concrete", "minecraft:block/cube_all", {"all": "concrete"})
    child("reinforced_concrete", "minecraft:block/cube_all", {"all": "concrete_reinforced"})
    finish("cinder_block", "cinder_block", {"front": "cinder_block", "top": "cinder_block_top", "core": "cinder_block_core"},
           relief.masonry_block(), **RELIEF, along_walls=True)
    child("cinder_block_sealed", tex("cinder_block"), {"front": "cinder_block_sealed", "particle": "cinder_block_sealed"})
    blockstate("cinder_block", {"variants": {"sealed=false": pick("cinder_block", "cinder_block"), "sealed=true": use("cinder_block_sealed")}})
    item_model("cinder_block", tex("cinder_block"))
    for name in ("poured_concrete", "reinforced_concrete"):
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


def door_knob(flip, away):
    """A knob on one side of a door. The function turns a distance from that side into a model coordinate."""
    z = 1.8 if flip else 14.2
    part = lambda near, far, y0, y1, half: box((min(away(near), away(far)), y0, z - half), (max(away(near), away(far)), y1, z + half), "knob")
    return [part(-.1, .3, 13.6, 15.6, .8), part(.3, 1, 14.3, 14.9, .3), part(1, 1.9, 13.9, 15.3, .7)]


def door_leaf(door, half, flip):
    """Half a door, 3 units thick at x 0-3, with sunken panels. Without flip the picture's left edge is at z 0."""
    top = 0 if half == "upper" else 16
    side = lambda l, r: (r, l) if flip else (l, r)

    def block(l, t, r, b, x0, x1, edges="tblr"):
        z0, z1 = (16 - r, 16 - l) if flip else (l, r)
        near, far = side(l, r)
        faces = {"west": relief.face("door", near, t, far, b), "east": relief.face("door", far, t, near, b)}
        # The ends take their colour from the outermost row of pixels.
        e = .25
        left, right = ("l", (l, t, l + e, b)), ("r", (r - e, t, r, b))
        ends = {"up": ("t", (l, t, r, t + e)), "down": ("b", (l, b - e, r, b)), "north": right if flip else left, "south": left if flip else right}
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
        out += door_knob(flip, lambda x: 3 + x)
    # The hinges sit in a hair from the end of the door, or they would flicker against it.
    z = side(.4, 15.6)[0]
    out += [box((2.8, y, z - .35), (3.4, y + 2, z + .35), "knob") for y in ((2,) if half == "lower" else (3, 11))]
    glass = [box((1.35, 16 - t - h, min(side(l, 16 - l - w))), (1.65, 16 - t, min(side(l, 16 - l - w)) + w), "glass", omit=("north", "south", "up", "down")) for l in (l1, l2)]
    return out, glass if glazed else []


def door_models():
    # Door jambs run the full wall depth like the window ones, with casing on both faces of the wall. The door shares
    # its ends, its top and, when open, its whole back with them. So the jambs are a hair shallower than the wall and
    # a hair wider and higher than the opening, and never lie in the same plane as the door. The casing closes the
    # hair that this leaves beside it.
    hair = .02
    a, b, out, over = hair, 16 - hair, -hair, 16 + hair
    lay = {"ambientocclusion": False}
    casing = lambda y0, z0, y1, z1: [box((x0, y0, z0), (x1, y1, z1), "trim") for x0, x1 in ((-1.1, .03), (15.97, 17.1))]
    for half, top in (("lower", 16), ("upper", 15)):
        reach = 16 if half == "lower" else 18.5
        # The end of the head jamb belongs to the side, as double doors have none between them.
        cap = lambda z0, z1: [box((a, 15, z0), (b, over, z1), "trim", omit=("down",))] if half == "upper" else []
        model(f"door_jamb_{half}_left", {"trim": "vinyl"}, [box((a, 0, out), (b, top, 1), "trim", omit=("up", "down")), *cap(out, 0), *casing(0, -2.5, reach, 0)], **lay)
        model(f"door_jamb_{half}_right", {"trim": "vinyl"}, [box((a, 0, 15), (b, top, over), "trim", omit=("up", "down")), *cap(16, over), *casing(0, 16, reach, 18.5)], **lay)
    model("door_jamb_head", {"trim": "vinyl"}, [box((a, 15, 0), (b, over, 16), "trim", omit=("north", "south")), *casing(HEAD, 0, 18.5, 16)], **lay)
    # An open door still reaches up to the wall above, so the head jamb gets a front that hides its two ends.
    model("door_jamb_head_open", {"trim": "vinyl"}, [box((x0, 15, 0), (x1, over, 16), "trim", omit=("north", "south", side))
                                                   for x0, x1, side in ((out, a, "east"), (b, over, "west"))], **lay)
    # The knob on the side that an open door turns to the wall. It would stick through the jamb, so it only shows on a
    # closed door.
    for flip in (False, True):
        model("door_knob" + ("_flipped" if flip else ""), {"knob": "brass"}, door_knob(flip, lambda x: -x), **lay)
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
            parts.append({"when": {"facing": facing, "half": "upper", "open": "true"}, "apply": use("door_jamb_head_open", r)})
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
                    if half == "lower":
                        parts.append({"when": {**either, "hinge": hinge, "open": "false"}, "apply": use("door_knob" + ("_flipped" if hinge == "right" else ""), r)})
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


# ---------------------------------------------------------------- electrical and plumbing

def turned(element, axis, angle, origin):
    return {**element, "rotation": {"axis": axis, "angle": angle, "origin": list(origin)}}


def glowing(*elements):
    return [{**e, "shade": False} for e in elements]


def enlarged(elements):
    """A copy that fills a block from its middle, for item icons. The pictures stay as they are on the placed piece."""
    lo = [min(e["from"][k] for e in elements) for k in range(3)]
    hi = [max(e["to"][k] for e in elements) for k in range(3)]
    f = min(2, 14 / max(b - a for a, b in zip(lo, hi)))
    move = lambda p: [round(8 + (c - (a + b) / 2) * f, 3) for c, a, b in zip(p, lo, hi)]
    out = []
    for e in elements:
        (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]
        own = {"down": (x0, 16 - z1, x1, 16 - z0), "up": (x0, z0, x1, z1), "north": (16 - x1, 16 - y1, 16 - x0, 16 - y0),
               "south": (x0, 16 - y1, x1, 16 - y0), "west": (z0, 16 - y1, z1, 16 - y0), "east": (16 - z1, 16 - y1, 16 - z0, 16 - y0)}
        copy = {**e, "from": move(e["from"]), "to": move(e["to"]),
                "faces": {s: {"uv": [round(c, 3) for c in own[s]], **{k: v for k, v in face.items() if k != "cullface"}} for s, face in e["faces"].items()}}
        if "rotation" in e:
            copy["rotation"] = {**e["rotation"], "origin": move(e["rotation"]["origin"])}
        out.append(copy)
    return out


def fixture_item(name, pictures, elements):
    model(name + "_item", pictures, enlarged(elements))
    item_model(name, tex(name + "_item"))


def make_devices():
    """What is mounted in a wall. These are made for the north side, and the game draws them with the wall, see RoughInLook."""
    x0, y0, z0, x1, y1, z1, w = 6, 5.5, .1, 10, 10.5, 4.4, .35
    model("electrical_box_open", {"box": "box_blue"}, [
        box((x0, y0, z0), (x0 + w, y1, z1), "box"), box((x1 - w, y0, z0), (x1, y1, z1), "box"),
        box((x0 + w, y0, z0), (x1 - w, y0 + w, z1), "box", omit=("west", "east")), box((x0 + w, y1 - w, z0), (x1 - w, y1, z1), "box", omit=("west", "east")),
        box((x0 + w, y0 + w, z1 - w), (x1 - w, y1 - w, z1), "box", omit=("west", "east", "up", "down"))])
    model("electrical_box_covered", {"front": "box_opening"}, [box((x0, y0, -.05), (x1, y1, 0), "front", omit=("south", "west", "east", "up", "down"))])
    plate = lambda front: box((6, 5, -.35), (10, 11, 0), "edge", omit=("south",), north=front)
    model("outlet", {"front": "outlet", "edge": "vinyl"}, [plate("front")])
    for state, angle in (("on", 22.5), ("off", -22.5)):
        model(f"light_switch_{state}", {"front": "light_switch", "edge": "vinyl"},
              [plate("front"), turned(box((7.45, 7.35, -1.7), (8.55, 8.65, -.2), "edge", omit=("south",)), "x", angle, (8, 8, 0))])


def make_panel():
    pictures = {"front": "breaker_panel", "body": "enamel", "dark": "black_metal", "handle": "vinyl", "off": "valve_red"}
    rim = [box((2.5, y0, 13), (13.5, y1, 13.5), "front") for y0, y1 in ((1, 1.8), (13.8, 15))] + [
        box((x0, 1.8, 13), (x1, 13.8, 13.5), "front", omit=("up", "down")) for x0, x1 in ((2.5, 3.8), (12.2, 13.5))]
    body = [box((2.5, 1, 13.5), (13.5, 15, 16), "body", omit=("south",), north="front"), *rim,
            *[box((x, 2.2, 13.2), (x + 3.3, 10.3, 13.5), "dark", omit=("south",), north="front") for x in (4.4, 8.3)],
            box((5.7, 11, 13.1), (10.3, 13.3, 13.5), "dark", omit=("south",), north="front")]
    for on in (True, False):
        # The main breaker is thrown up for on. Turned off, it shows its red mark.
        handle = [box((7, 12.1 if on else 11.3, 12.4), (9, 13 if on else 12.2, 13.1), "handle", omit=("south",)),
                  box((7, 11.3 if on else 12.2, 13), (9, 12.1 if on else 13, 13.1), "handle" if on else "off", omit=("south",))]
        model("breaker_panel" if on else "breaker_panel_off", pictures, body + handle)
        if on:
            fixture_item("breaker_panel", pictures, body + handle)
    blockstate("breaker_panel", {"variants": {f"facing={f},on={str(on).lower()}": use("breaker_panel" if on else "breaker_panel_off", y)
                                              for f, y in FACING_Y.items() for on in (True, False)}})


def make_lights():
    disc = lambda y0, y1, key, side: [box((5, y0, 4), (11, y1, 12), side, down=key), box((4, y0, 5), (5, y1, 11), side, omit=("east",), down=key),
                                      box((11, y0, 5), (12, y1, 11), side, omit=("west",), down=key)]
    for lit in (False, True):
        lamp = lambda name: name + ("_on" if lit else "")
        glass = glowing if lit else lambda *e: list(e)
        fixtures = {
            "recessed_light": ({"lens": lamp("recessed_light"), "trim": "vinyl"}, glass(*disc(15.4, 16, "lens", "trim"))),
            "ceiling_light": ({"lamp": lamp("lamp"), "metal": "brass"}, [
                box((3.4, 15.2, 3.4), (12.6, 16, 12.6), "metal"), *glass(box((4, 13.2, 4), (12, 15.2, 12), "lamp", omit=("up",)),
                                                                         box((5, 12.3, 5), (11, 13.2, 11), "lamp", omit=("up",))),
                box((7.6, 11.9, 7.6), (8.4, 12.3, 8.4), "metal", omit=("up",))]),
            "pendant_light": ({"lamp": lamp("lamp"), "metal": "black_metal", "accent": "brass"}, [
                box((6.2, 15.4, 6.2), (9.8, 16, 9.8), "metal"), box((7.8, 7.4, 7.8), (8.2, 15.4, 8.2), "metal", omit=("up", "down")),
                box((7.2, 6.4, 7.2), (8.8, 7.4, 8.8), "accent"), box((6, 5.4, 6), (10, 6.4, 10), "metal"),
                box((5, 4.2, 5), (11, 5.4, 11), "metal"), box((4.2, 2.8, 4.2), (4.7, 4.2, 11.8), "metal"), box((11.3, 2.8, 4.2), (11.8, 4.2, 11.8), "metal"),
                box((4.7, 2.8, 4.2), (11.3, 4.2, 4.7), "metal", omit=("west", "east")), box((4.7, 2.8, 11.3), (11.3, 4.2, 11.8), "metal", omit=("west", "east")),
                *glass(box((4.7, 4, 4.7), (11.3, 4.2, 11.3), "lamp", omit=("up", "north", "south", "west", "east")),
                       box((7, 2.4, 7), (9, 4, 9), "lamp", omit=("up",)))]),
            "wall_sconce": ({"lamp": lamp("lamp"), "metal": "brass"}, [
                box((6, 4.6, 15.3), (10, 10.6, 16), "metal"), box((7.4, 6, 12.2), (8.6, 7.2, 15.3), "metal", omit=("south",)),
                box((7.4, 7.2, 12.2), (8.6, 8, 13.4), "metal", omit=("down",)), box((6.4, 8, 11.2), (9.6, 8.6, 14.4), "metal"),
                *glass(box((5.8, 8.6, 10.6), (10.2, 11, 15), "lamp"), box((5.3, 11, 10.1), (10.7, 13, 15.5), "lamp"))]),
            "porch_light": ({"glass": lamp("lantern"), "metal": "black_metal"}, [
                box((6.4, 5, 15.3), (9.6, 12.4, 16), "metal"), box((7.5, 12.4, 11), (8.5, 13.2, 16), "metal"),
                box((5.2, 11, 8.4), (10.8, 11.7, 14), "metal"), box((6.2, 11.7, 9.4), (9.8, 12.4, 13), "metal", omit=("down",)),
                box((5.2, 3.8, 8.4), (10.8, 4.5, 14), "metal"), box((7, 3, 10.2), (9, 3.8, 12.2), "metal", omit=("up",)),
                *[box((x, 4.5, z), (x + .7, 11, z + .7), "metal", omit=("up", "down")) for x in (5.3, 10) for z in (8.5, 13.2)],
                *glass(box((5.7, 4.5, 8.9), (10.3, 11, 13.5), "glass", omit=("up", "down")))]),
        }
        for name, (pictures, elements) in fixtures.items():
            model(name + ("_lit" if lit else ""), pictures, elements)
            if lit:
                fixture_item(name, pictures, elements)
    for name in ("recessed_light", "ceiling_light", "pendant_light"):
        blockstate(name, {"variants": {"lit=false": use(name), "lit=true": use(name + "_lit")}})
    for name in ("wall_sconce", "porch_light"):
        blockstate(name, {"variants": {f"facing={f},lit={str(lit).lower()}": use(name + "_lit" * lit, y) for f, y in FACING_Y.items() for lit in (False, True)}})


def make_plumbing():
    # The main joins the pipes above and behind it, which run through the middle of their blocks.
    pictures = {"pipe": "copper_pipe", "body": "bronze", "dial": "water_meter", "handle": "valve_red", "metal": "chrome"}
    # They end a hair inside the nuts around them.
    line = [box((7, .02, 7), (9, 5.4, 9), "pipe", omit=("up",)), box((7, 10.6, 7), (9, 15.98, 9), "pipe"), box((7, 7, 11), (9, 9, 15.98), "pipe"),
            box((6.3, 14.6, 6.3), (9.7, 16, 9.7), "body"), box((6.3, 6.3, 14.6), (9.7, 9.7, 16), "body"), box((6.3, 0, 6.3), (9.7, 1.2, 9.7), "body"),
            box((5, 5.4, 5), (11, 10.6, 11), "body"), box((5.6, 6, 4.3), (10.4, 10, 5), "body", omit=("south",), north="dial"),
            box((6.4, 11.6, 6.4), (9.6, 13.8, 9.6), "metal"), box((7.4, 12.1, 5.6), (8.6, 13.3, 6.4), "metal")]
    open_, closed = box((7.5, 12.2, 5), (8.5, 15.9, 5.6), "handle"), box((7.5, 12.2, 5), (12.4, 13.2, 5.6), "handle")
    model("water_main", pictures, line + [open_])
    model("water_main_closed", pictures, line + [closed])
    fixture_item("water_main", pictures, line + [open_])
    blockstate("water_main", {"variants": {f"facing={f},open={o}": use("water_main" if o == "true" else "water_main_closed", y)
                                           for f, y in FACING_Y.items() for o in ("true", "false")}})

    chrome = {"metal": "chrome", "cold": "box_blue", "hot": "valve_red", "nozzles": "shower_nozzles"}
    def handle(x, mark, on):
        w, h = (1.7, .45) if on else (.45, 1.7)
        return [box((x - .5, 7.1, 13.9), (x + .5, 8.1, 15.2), "metal"), box((x - w, 7.6 - h, 13), (x + w, 7.6 + h, 13.9), "metal"),
                box((x - .35, 7.25, 12.9), (x + .35, 7.95, 13), mark, omit=("south",))]
    spout = [box((4, 6.2, 15.2), (12, 9, 16), "metal"), box((7.3, 7, 7.3), (8.7, 8.2, 15.2), "metal"), box((7.3, 5.6, 7.3), (8.7, 7, 8.7), "metal", omit=("up",)),
             box((7.1, 5.3, 7.1), (8.9, 5.6, 8.9), "metal")]
    head = [box((6.4, 11.4, 15.2), (9.6, 14.6, 16), "metal"), box((7.5, 12.5, 7.5), (8.5, 13.5, 15.2), "metal"), box((7.5, 11, 7.5), (8.5, 12.5, 8.5), "metal", omit=("up",)),
            box((6.6, 10.4, 6.6), (9.4, 11, 9.4), "metal"), box((5.4, 9.6, 5.4), (10.6, 10.4, 10.6), "metal", down="nozzles")]
    valve = [box((6, 2, 15.4), (10, 6, 16), "metal"), box((7.2, 3.2, 14), (8.8, 4.8, 15.4), "metal")]
    lever = box((7.6, 1.4, 13.6), (8.4, 4.4, 14.2), "metal")
    for on in (False, True):
        model("faucet" + "_running" * on, chrome, spout + handle(5.3, "hot", on) + handle(10.7, "cold", on))
        model("shower_head" + "_running" * on, chrome, head + valve + [turned(lever, "z", 45, (8, 4, 14)) if on else lever])
    fixture_item("faucet", chrome, spout + handle(5.3, "hot", False) + handle(10.7, "cold", False))
    fixture_item("shower_head", chrome, head + valve + [lever])
    # A faucet's stream reaches a little into the sink below, and further down into a tub. A shower's water is all falling
    # drops, see WaterFixtureBlock.
    for deep, end in (("", -4), ("_deep", -12.5)):
        model("faucet_water" + deep, {"water": "water_stream"}, [{**box((7.5, end, 7.5), (8.5, 5.3, 8.5), "water", omit=("up",)), "shade": False}],
              render_type="minecraft:translucent", ambientocclusion=False)
    for name, water in (("faucet", [{"when": {"running": "true", "deep": d}, "apply": use("faucet_water" + m)} for d, m in (("false", ""), ("true", "_deep"))]), ("shower_head", [])):
        blockstate(name, {"multipart": [{"when": {"facing": f, "running": r}, "apply": use(name + ("_running" if r == "true" else ""), y)}
                                        for f, y in FACING_Y.items() for r in ("false", "true")] + water})


# ---------------------------------------------------------------- cabinets, sinks, toilet and tubs

CABINETS = {"base_cabinet": "doors", "drawer_cabinet": "drawers", "wall_cabinet": "wall", "glass_wall_cabinet": "glass"}
BATHROOM = ["pedestal_sink", "toilet", "alcove_bathtub", "clawfoot_bathtub"]


def make_fixtures():
    """See CabinetModel and FixtureModel."""
    wet = {"porcelain": "porcelain", "stainless": "stainless", "chrome": "chrome", "water": "water_stream"}
    pictures = {"oak": "oak_tread", "walnut": "walnut_tread", **{f"{c}_paint": f"cabinet_{c}_paint" for c in INTERIOR_PAINTS}, "inside": "cabinet_inside",
                "brass": "brass", "chrome": "chrome", "black_metal": "black_metal", "particle": "oak_tread"}
    for name, style in CABINETS.items():
        own = {"glass": "glass"} if style == "glass" else {} if style == "wall" else {**{n: n for n in COUNTER}, **(wet if style == "doors" else {})}
        built_model(name, "cabinet", {**pictures, **own}, style=style)
    # A sink on its own only exists as an item.
    for name in SINK:
        dump(ASSETS / f"models/item/{name}.json", {"loader": f"{MOD}:cabinet", "parent": "minecraft:block/block", "sink": name,
                                                   "textures": {k: tex(v) for k, v in {**wet, "oak": "oak_tread", "black_metal": "black_metal", "particle": "porcelain"}.items()}})
    for name in BATHROOM:
        pictures = {k: v for k, v in wet.items() if k != "stainless"} | {"still": "still_water", "particle": "porcelain"} | ({n: n for n in TUB_TILE} if name == "alcove_bathtub" else {})
        built_model(name, "fixture", pictures, kind=name, **(half_size([0, 1.5, 0]) if "tub" in name else {}))


def half_size(place):
    """What is two blocks long or tall needs a smaller scale to fit a slot or a hand."""
    return {"display": {"gui": {"rotation": [30, 225, 0], "translation": place, "scale": [.42, .42, .42]},
                        "ground": {"translation": [0, 3, 0], "scale": [.17, .17, .17]}, "fixed": {"scale": [.34, .34, .34]},
                        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [.26, .26, .26]},
                        "firstperson_righthand": {"rotation": [0, 45, 0], "scale": [.28, .28, .28]},
                        "firstperson_lefthand": {"rotation": [0, 225, 0], "scale": [.28, .28, .28]}}}


def make_appliances():
    """See ApplianceModel, and StoveRenderer and DishwasherRenderer for what changes while they are in use."""
    same = lambda *names: {n: n for n in names}
    pictures = {**{f"{c}_paint": f"cabinet_{c}_paint" for c in INTERIOR_PAINTS}, **same("stainless", "chrome", "brass", "black_metal"), "particle": "stainless"}
    built_model("stove", "appliance", {**pictures, **same("cooktop", "black_glass", "oven_inside", "oven_hot", "oven_rack", "oven_element", "oven_glass", "burner_glow", "vinyl")}, kind="stove")
    built_model("fridge", "appliance", {**pictures, **same("fridge_inside", "fridge_bin", "glass")}, kind="fridge", **half_size([0, 0, 0]))
    built_model("range_hood", "appliance", {**pictures, **same("black_glass", "hood_filter", "hood_buttons", "hood_buttons_on", "lamp", "lamp_on")}, kind="range_hood")
    built_model("dishwasher", "appliance", {**pictures, "inside": "cabinet_inside", **same("black_glass", "display_glow", "dish_rack", "dish_pegs", *COUNTER)}, kind="dishwasher")
    dump(ASSETS / "models/block/frying_pan.json", {"loader": f"{MOD}:appliance", "kind": "frying_pan", "textures": {"black_metal": tex("black_metal"), "stainless": tex("stainless"), "chrome": tex("chrome"), "particle": tex("black_metal")}})


# ---------------------------------------------------------------- fireplaces and chimneys

def make_fireplaces():
    """See MasonryModel and SurroundModel. Mantels, hearths and chimney caps on their own only exist as items."""
    same = lambda *names: {n: n for n in names}
    pictures = {"bare": "cinder_block", **same("red_brick", "stone_veneer", "stucco"), **{f"{c}_paint": f"painted_brick_{c}" for c in INTERIOR_PAINTS}}
    pictures.update({k + e: v + e for k, v in pictures.items() if v in VARIED for e in EXTRAS})
    facings = {n: relief.facing(n) for n in ("bare", "red_brick", "stone_veneer", "stucco")}
    flue = same("flue_clay", "soot", "black_metal", "copper_gutter", "spark_mesh", "concrete", "crown")
    built_model("chimney", "masonry", {**pictures, **flue, **same("flue", "limestone"), "particle": "cinder_block"}, facings=facings)
    built_model("fireplace", "masonry", {**pictures, **same("flue", "limestone", "firebrick", "firebrick_lit", "soot", "embers", "black_metal", "concrete"),
                                         "fire": "minecraft:block/campfire_fire", "log": "minecraft:block/oak_log", "particle": "cinder_block"}, facings=facings, fireplace=True)
    part = lambda name, loader, pictures, **extra: dump(ASSETS / f"models/item/{name}.json", {
        "loader": f"{MOD}:{loader}", "parent": "minecraft:block/block", **extra, "textures": {k: tex(v) for k, v in pictures.items()}})
    for name, particle in zip(CHIMNEY_CAP, ("flue_clay", "black_metal", "copper_gutter")):
        part(name, "masonry", {"bare": "cinder_block", **flue, "particle": particle}, facings={"bare": facings["bare"]}, cap=name,
             display={"gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [1, 1, 1]}})
    wood = {"oak": "oak_tread", "walnut_stain": "walnut_tread", **{f"{c}_paint": f"cabinet_{c}_paint" for c in INTERIOR_PAINTS}}
    stone = {"brick_hearth": "brick_hearth", "slate_hearth": "slate_hearth", "marble_hearth": "marble"}
    built_model("fireplace_surround", "surround", {**wood, **stone, "particle": "oak_tread"}, mantel="oak", hearth="brick_hearth")
    part("fireplace_mantel", "surround", {"oak": "oak_tread", "particle": "oak_tread"}, mantel="oak")
    for name in HEARTH:
        part(name, "surround", {name: stone[name], "particle": stone[name]}, hearth=name)


# ---------------------------------------------------------------- garage

def make_garage():
    """The frame around a garage door, its opener and the button on the wall. GarageDoorRenderer draws the door and its tracks."""
    # Everything is made for a door that faces north. Seen from there, left is where x is 16. The door hangs at the south side.
    lay = {"ambientocclusion": False}
    hair = .02
    for left in (True, False):
        for right in (True, False):
            for top in (True, False):
                parts = []
                x0, x1 = (.4 if right else 0), (15.6 if left else 16)
                y1 = 15.6 if top else 16
                for there, a, b, c, d, inner in ((left, 15.6, 16 - hair, 14.4, 15.6, "east"), (right, hair, .4, .4, 1.6, "west")):
                    if there:
                        outer = "west" if inner == "east" else "east"
                        parts += [box((a, 0, -hair), (b, 16 - hair * top, 16), "trim", omit=(inner, "south", "up", "down")),
                                  box((c, 0, 12), (d, y1, 13.7), "trim", omit=(inner, "up", "down"))]
                        # The casing in front of the wall. Its head lies on the two at the sides.
                        x = (15.97, 18) if outer == "west" else (-2, .03)
                        parts.append(box((x[0], 0, -2.5), (x[1], 15.97 if top else 16, 0), "trim", omit=("south",) if top else ("south", "up")))
                if top:
                    parts += [box((x0, 15.6, -hair), (x1, 16 - hair, 16), "trim", omit=("up", "south", "west", "east")),
                              box((1.6 if right else 0, 14.4, 12), (14.4 if left else 16, 15.6, 13.7), "trim", omit=("up", *(() if right else ("west",)), *(() if left else ("east",)))),
                              box((-2 if right else 0, 15.97, -2.5), (18 if left else 16, 18, 0), "trim", omit=("south", *(() if right else ("west",)), *(() if left else ("east",))))]
                model(garage_frame(left, right, top), {"trim": "vinyl"}, parts, **lay)
    flag = lambda b: str(b).lower()
    for name in GARAGE_DOORS:
        flat_item(name)
        blockstate(name, {"variants": {f"facing={f},left={flag(a)},right={flag(b)},top={flag(c)}": use(garage_frame(a, b, c), y)
                                       for f, y in FACING_Y.items() for a in (True, False) for b in (True, False) for c in (True, False)}})
    pictures = lambda lit: {"body": "enamel", "dark": "black_metal", "strap": "steel", "lamp": "lamp_on" if lit else "lamp"}
    for lit in (False, True):
        glass = glowing if lit else lambda *e: list(e)
        motor = [box((3.5, 10.2, 6), (12.5, 14.7, 14.5), "body"), box((4, 10.8, 5.5), (12, 14.2, 6), "dark", omit=("south",)), box((4, 10.8, 14.5), (12, 14.2, 15), "dark", omit=("north",)),
                 *glass(box((4.2, 9, 6.8), (11.8, 10.2, 13.7), "lamp", omit=("up",))),
                 box((11.3, 7.2, 14.1), (11.5, 10.2, 14.3), "dark", omit=("up",)),
                 *[box((x, 14.7, 10.3), (x + .8, 16, 10.8), "strap", omit=("up", "down")) for x in (4.6, 10.6)]]
        end = "_lit" if lit else ""
        model("garage_opener" + end, pictures(lit), motor, **lay)
        aside = [{**e, "from": [e["from"][0] - 8, *e["from"][1:]], "to": [e["to"][0] - 8, *e["to"][1:]],
                  "faces": {side: {"uv": picture_window(side, e["from"], e["to"]) or {"up": (e["from"][0], e["from"][2], e["to"][0], e["to"][2]), "down": (e["from"][0], 16 - e["to"][2], e["to"][0], 16 - e["from"][2]),
                                                                                      "north": (16 - e["to"][0], 16 - e["to"][1], 16 - e["from"][0], 16 - e["from"][1]),
                                                                                      "south": (e["from"][0], 16 - e["to"][1], e["to"][0], 16 - e["from"][1])}.get(side, None), **face} for side, face in e["faces"].items()}} for e in motor]
        for e in aside:
            for face in e["faces"].values():
                if face["uv"] is None:
                    del face["uv"]
        model("garage_opener_shifted" + end, pictures(lit), aside, **lay)
    fixture_item("garage_opener", pictures(False), motor)
    blockstate("garage_opener", {"variants": {f"facing={f},lit={flag(lit)},shifted={flag(aside)}": use("garage_opener" + "_shifted" * aside + "_lit" * lit, y)
                                              for f, y in FACING_Y.items() for lit in (True, False) for aside in (True, False)}})

    pictures = {"front": "garage_button", "body": "vinyl"}
    for pressed in (False, True):
        out = 14.75 if pressed else 14.4
        plate = [box((5.75, 5, 15), (10.25, 12, 16), "body", omit=("south",)), box((6.4, 7.9, out), (9.6, 11.3, 15), "body", omit=("south",), north="front"),
                 box((6.4, 5.7, 14.6), (9.6, 7.3, 15), "body", omit=("south",), north="front")]
        model("garage_button" + "_pressed" * pressed, pictures, plate)
        if not pressed:
            fixture_item("garage_button", pictures, plate)
    blockstate("garage_button", {"variants": {f"facing={f},pressed={flag(p)}": use("garage_button" + "_pressed" * p, y) for f, y in FACING_Y.items() for p in (False, True)}})


def make_climate():
    """See ClimateModel, DuctModel and DuctMesher. The numbers on the thermostat are up to its renderer."""
    same = lambda *names: {n: n for n in names}
    built_model("central_furnace", "climate", {"case": "furnace_case", "front": "furnace_front", "flames": "furnace_flames", "particle": "furnace_case",
                                               **same("steel", "black_metal", "black_glass", "brass", "copper_pipe", "vinyl", "valve_red", "lamp_green")}, kind="central_furnace", **half_size([0, 0, 0]))
    built_model("air_conditioner", "climate", {"case": "condenser_case", "louvers": "condenser_louvers", "grille": "condenser_grille", "label": "condenser_label", "particle": "condenser_case",
                                               **same("steel", "black_metal", "concrete", "copper_pipe")}, kind="air_conditioner")
    built_model("duct", "duct", {**same("steel", "black_metal", "vinyl", "brass"), "particle": "steel"})
    pictures = {"front": "thermostat_front", "body": "vinyl", "screen": "black_glass"}
    # Seen from the room, left is where x is large.
    plate = [box((3.5, 5, 14.8), (12.5, 11, 16), "body", omit=("south",), north="front"), box((6.8, 5.7, 14.77), (11.8, 10.3, 14.8), "screen", omit=("south", "west", "east", "up", "down"))]
    model("thermostat", pictures, plate)
    fixture_item("thermostat", {**pictures, "screen": "thermostat_screen"}, plate)
    blockstate("thermostat", {"variants": {f"facing={f}": use("thermostat", y) for f, y in FACING_Y.items()}})


def make_paving():
    """See PavingModel."""
    for n in PAVING:
        pictures = {"surface": n + "_paving", "smooth": "paving_smooth", "joint": "paving_joint", "side": "paving_side", "particle": "paving_side"}
        for part, kind in (("driveway", "driveway"), ("driveway_slope", "slope"), ("walkway", "walkway")):
            built_model(f"{n}_{part}", "paving", pictures, kind=kind, joints=n != "stamped")


def garage_frame(left, right, top):
    return "garage_frame" + "_left" * left + "_right" * right + "_top" * top


# ---------------------------------------------------------------- names, recipes, loot, tags

WOOD = ["wall_frame", "partition_frame", "outside_corner", "inside_corner"]
BLOCKS = {
    "compacted_gravel": "Compacted Gravel", "concrete_form": "Concrete Form", "poured_concrete": "Poured Concrete",
    "reinforced_concrete": "Reinforced Concrete", "cinder_block": "Cinder Block", "lvl_beam": "LVL Beam", "steel_beam": "Steel I-Beam",
    "wood_wall_frame": "Wood Stud Wall", "wood_partition_frame": "Wood Stud Partition", "wood_outside_corner": "Wood Stud Outside Corner",
    "wood_inside_corner": "Wood Stud Inside Corner", "steel_wall_frame": "Steel Stud Wall", "steel_partition_frame": "Steel Stud Partition",
    "steel_outside_corner": "Steel Stud Outside Corner", "steel_inside_corner": "Steel Stud Inside Corner", "floor_joists": "Floor Joists",
    "roof_rafters": "Roof Rafters", "stair_stringers": "Stair Stringers", "oak_railing": "Oak Railing", "walnut_railing": "Walnut and Iron Railing",
    "white_railing": "White Railing", "iron_railing": "Iron Railing", "glass_railing": "Glass Railing", "breaker_panel": "Breaker Panel", "recessed_light": "Recessed Light", "ceiling_light": "Ceiling Light",
    "pendant_light": "Pendant Light", "wall_sconce": "Wall Sconce", "porch_light": "Porch Light", "water_main": "Water Main",
    "faucet": "Faucet", "shower_head": "Shower Head", "base_cabinet": "Base Cabinet", "drawer_cabinet": "Drawer Cabinet", "wall_cabinet": "Wall Cabinet",
    "glass_wall_cabinet": "Glass Wall Cabinet", "pedestal_sink": "Pedestal Sink", "toilet": "Toilet", "alcove_bathtub": "Alcove Bathtub",
    "clawfoot_bathtub": "Clawfoot Bathtub", "stove": "Stove", "fridge": "Fridge", "range_hood": "Range Hood", "dishwasher": "Dishwasher",
    "central_furnace": "Central Furnace", "air_conditioner": "Air Conditioner", "thermostat": "Thermostat", "duct": "Air Duct", "vinyl_window": "Vinyl Window", "interior_door": "Interior Door", "entry_door": "Entry Door",
    "baseboard": "Baseboard", "chair_rail": "Chair Rail", "crown_molding": "Crown Molding",
    "deck_joists": "Deck Joists", "white_lattice": "White Lattice", "cedar_lattice": "Cedar Lattice", "deck_post": "Deck Post", "cedar_post": "Cedar Porch Post",
    "square_column": "White Square Column", "round_column": "White Round Column", "cedar_beam": "Cedar Porch Beam", "white_beam": "White Porch Beam",
    "porch_rafters": "Porch Rafters", "white_gutter": "White Gutter", "bronze_gutter": "Bronze Gutter", "copper_gutter": "Copper Gutter",
    "white_downspout": "White Downspout", "bronze_downspout": "Bronze Downspout", "copper_downspout": "Copper Downspout",
    "chimney": "Chimney", "fireplace": "Fireplace", "fireplace_surround": "Fireplace Surround",
    "garage_door": "Garage Door", "carriage_garage_door": "Carriage House Garage Door", "garage_opener": "Garage Door Opener", "garage_button": "Garage Door Button",
    **{f"{n}_{part}": f"{name} {title}" for part, title in (("driveway", "Driveway"), ("driveway_slope", "Driveway Slope"), ("walkway", "Walkway")) for n, name in PAVING.items()}}
FIXTURES = ["breaker_panel", "recessed_light", "ceiling_light", "pendant_light", "wall_sconce", "porch_light", "water_main", "faucet", "shower_head"]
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
    "white_soffit": "White Vented Soffit", "wood_soffit": "Wood Soffit",
    "yellow_cable": "Yellow Cable (Power)", "red_cable": "Red Cable (Switched)", "blue_cable": "Blue Cable (Switched)", "white_cable": "White Cable (Switched)",
    "garage_remote": "Garage Remote", **VENTS, "electrical_box": "Electrical Box", "outlet": "Outlet", "light_switch": "Light Switch", "walnut_stain": "Walnut Stain",
    "butcher_block": "Butcher Block Countertop", "white_quartz": "White Quartz Countertop", "marble": "Marble Countertop",
    "brown_granite": "Brown Granite Countertop", "black_granite": "Black Granite Countertop"}
# These have an item model of their own.
MODELED = {"stainless_sink": "Stainless Kitchen Sink", "farmhouse_sink": "Farmhouse Sink", "vanity_sink": "Vanity Sink",
           "clay_chimney_pot": "Clay Chimney Pot", "steel_chimney_cap": "Steel Chimney Cap", "copper_chimney_cap": "Copper Chimney Cap",
           "fireplace_mantel": "Fireplace Mantel", "brick_hearth": "Brick Hearth", "slate_hearth": "Slate Hearth", "marble_hearth": "Marble Hearth"}


def title(n):
    return n.replace("_", " ").title()


for _n in [c + "_paint" for c in INTERIOR_PAINTS] + ["wallpaper", "shiplap", "wainscoting", "wood_paneling", "subway_tile", "beadboard"] + FLOOR[1:] + DECKING:
    ITEMS[_n] = title(_n)


def make_lang():
    lang = {f"itemGroup.{MOD}": "Reiko's Building Mod"}
    lang.update({f"block.{MOD}.{k}": v for k, v in BLOCKS.items()})
    lang.update({f"item.{MOD}.{k}": v for k, v in {**ITEMS, **MODELED}.items()})
    layer = lambda s, k, v: lang.__setitem__(f"layer.{MOD}.{s}.{k}", v)
    for s, names in [("interior", INTERIOR), ("exterior", EXTERIOR), ("floor", FLOOR), ("decking", DECKING), ("ceiling", CEILING), ("roof", ROOF), ("soffit", SOFFIT), ("insulation", INSULATION),
                     ("cabinet", CABINET), ("counter", COUNTER), ("sink", SINK), ("tub", TUB_TILE), ("appliance", APPLIANCE), ("skirt", SKIRT),
                     ("masonry", MASONRY), ("mantel", CABINET), ("hearth", HEARTH), ("chimney_cap", CHIMNEY_CAP), ("garage_door", CABINET)]:
        bare = {"interior": "open studs", "exterior": "open studs", "insulation": "no insulation", "soffit": "no soffit", "counter": "no countertop", "sink": "no sink", "tub": "white porcelain", "skirt": "no lattice",
                "mantel": "no mantel", "hearth": "no hearth", "chimney_cap": "no cap", "garage_door": "factory white"}
        layer(s, "none", bare.get(s, "open framing"))
        for n in names:
            layer(s, n, {**ITEMS, **MODELED}.get(n, title(n)).lower().replace("osb", "OSB"))
        if "taped" in names:
            layer(s, "taped", "taped and mudded drywall")
        if "drywall" in names:
            layer(s, "drywall", "bare drywall")
    layer("garage_door", "factory_white", "factory white")
    layer("garage_windows", "none", "no windows")
    layer("garage_windows", "glass", "windows")
    layer("cabinet", "oak", "natural oak")
    layer("mantel", "oak", "natural oak")
    layer("masonry", "bare", "bare block")
    layer("appliance", "stainless", "stainless steel")
    layer("exterior", "sheathing", "OSB sheathing")
    layer("exterior", "wrapped", "house wrap")
    layer("roof", "rafters", "open rafters")
    layer("roof", "decking", "roof decking (OSB)")
    layer("roof", "underlayment", "roofing underlayment")
    for k, v in {"wrong_side": "That doesn't go on this side", "cavity_closed": "Both sides are closed up. Pry one open to insulate",
                 "no_room_for_slope": "Something is in the way of the other slope",
                 "already_covered": "Already finished with %s. Use a pry bar to change it", "needs_first": "Needs %s first", "r_value": "R-%s",
                 "wall_closed": "Both sides are closed up. Pry one open to get into the wall", "cable_present": "%s already runs through here",
                 "switch_controls": "This switch now controls the %s", "no_box_here": "Boxes go on the flat side of a stud wall",
                 "box_taken": "There is already a box here", "needs_box": "Needs an electrical box, which goes in before the drywall",
                 "box_too_late": "This side is covered. Boxes go on the open studs", "light_without_cable": "No cable in the frame behind this light yet, so it will stay dark",
                 "cable_live": "%s: live", "cable_dead": "%s: off", "pipe": "%s: %s", "pipe_dry": "empty", "pipe_present": "There is already a pipe in here",
                 "no_water": "No water. It needs a fluid pipe in the wall right behind it that leads to an open water main",
                 "not_enough_water": "The water is still coming in, try again in a moment",
                 "needs_counter": "Needs a countertop first", "tank_filling": "The tank is still filling", "tub_full": "The tub is full. Sneak and use it to pull the plug",
                 "tub_empty": "The tub is empty", "tub_draining": "You pull the plug", "tub_plugged": "You put the plug back in",
                 "no_power": "No power. It needs live yellow cable or an outlet in the wall behind it or the floor below, or a redstone signal",
                 "dishwasher_dry": "No water. It needs a fluid pipe behind or below it, or a bucket of water", "tank_full": "It has all the water it needs",
                 "has_power": "The power is on", "no_eave": "Gutters go along the low edge of a roof",
                 "no_wall_below": "A downspout needs a wall or a post below the gutter",
                 "not_chimney_top": "This goes on the very top of a chimney", "paint_needs_brick": "Only brick takes paint",
                 "chimney_blocked": "The chimney can't go up through %s", "needs_logs": "Put some logs in first",
                 "paving_blocked": "%s is in the way", "no_garage_opening": "A garage door fits an opening %s to %s blocks wide and up to %s high, with wall on both sides and above",
                 "garage_door_in_the_way": "Somebody is standing in the way", "no_garage_door": "There is no garage door near enough", "has_opener": "This garage door already has an opener",
                 "no_room_for_opener": "The opener needs %s free blocks under the ceiling behind the door",
                 "opener_without_power": "The opener has no power. It needs live yellow cable in the ceiling over it or in the wall over the door, or a redstone signal",
                 "opener_without_door": "The opener has lost its door", "button_without_opener": "There is no garage door opener within %s blocks",
                 "door_without_opener": "This door has no opener yet", "remote_paired": "The remote now works this garage door", "remote_unpaired": "Use the remote on a garage door with an opener first",
                 "remote_out_of_range": "The garage door is too far away", "remote_opener_gone": "The opener is gone",
                 "duct_present": "There is already a duct in here. Sneak to put one in front", "wall_closed_to_duct": "Both sides are closed up. Pry one open to get into the wall, or sneak to put the duct in front",
                 "pipe_in_the_way": "The pipe in here leaves no room for a duct", "duct_in_the_way": "The duct in here leaves no room for a pipe",
                 "no_vent_here": "A vent doesn't fit on this side", "needs_duct": "Needs a duct behind it", "box_in_the_way": "The electrical box is in the way",
                 "vent_present": "There is already a vent like this here", "vent_in_the_way": "The vent is in the way",
                 "duct_still": "duct: idle", "duct_warm": "duct: warm air", "duct_cool": "duct: cool air",
                 "furnace_still": "Ready. %s of %s vents open. A thermostat turns it on", "furnace_warm": "Heating. %s of %s vents open", "furnace_cool": "Cooling. %s of %s vents open",
                 "furnace_without_vents": "Its ducts don't lead to any vents yet. They start at the top, back or sides of the upper half, or right below",
                 "furnace_without_power": "The furnace has no power", "vents_without_furnace": "The vents in here don't lead to a furnace",
                 "conditioner_ready": "Ready. It runs when a furnace within 32 blocks has to cool", "conditioner_running": "Cooling",
                 "conditioner_without_power": "The air conditioner has no power. It needs live yellow cable in the wall behind it or the floor below, or a redstone signal",
                 "conditioner_blocked": "The air conditioner needs a free block above it", "no_conditioner": "Needs an air conditioner outdoors, within 32 blocks of the furnace",
                 "thermostat_auto": "Auto, set to %s", "thermostat_heat": "Heat, set to %s", "thermostat_cool": "Cool, set to %s", "thermostat_off": "Off",
                 "thermostat_now": "%s inside, %s outside", "thermostat_measuring": "It is still measuring the room", "thermostat_heating": "Heating", "thermostat_cooling": "Cooling",
                 "thermostat_without_vents": "No vent opens into this room", "vents_shut": "All vents in here are shut",
                 "room": "%s blocks of air | %s of %s vents open", "room_endless": "the space goes on and on", "room_openings": "%s openings to the outdoors",
                 "room_needs": "vents needed to keep it warm in a frost: %s",
                 "no_chimney": "The smoke comes into the room. It needs a chimney above it that ends under the open sky"}.items():
        lang[f"message.{MOD}.{k}"] = v
    for k, v in {"insulation": "Fits between studs or joists while one side is open", "interior": "Interior wall, over %s", "exterior": "Exterior wall, over %s",
                 "floor": "Floor or stairs, over %s", "ceiling": "Ceiling or underside of stairs, over %s", "roof": "Roof, over %s", "soffit": "Underside of a roof", "r_value": "R-%s",
                 "power_cable.1": "Runs from the breaker panel through open studs and joists", "power_cable.2": "Feeds outlets, switches and lights without a switch",
                 "switched_cable.1": "Runs from a switch to its lights through open studs and joists", "switched_cable.2": "Use it on a switch to pick the cable that switch controls",
                 "box": "Goes on open studs, before the drywall", "outlet": "Goes on an electrical box. Gives a redstone signal while it has power",
                 "switch": "Goes on an electrical box, with yellow and one other cable behind it",
                 "breaker_panel": "Hang it on a stud wall with yellow cable in it. Use it to turn the power on and off",
                 "light": "Goes on a wall or ceiling that has a cable inside", "water_main": "Gives endless water to the fluid pipes behind and above it. Use it to open and close",
                 "stair_stringers": "Rises away from you. Use it on stairs to add the next step up. Takes the same plywood and finishes as a floor",
                 "railing": "Goes on the edge of a floor or stairs nearest to where you click. Use it on a railing to carry on",
                 "water_fixture": "Goes on a wall with a BuildCraft Reborn fluid pipe inside",
                 "cabinet": "Finish for cabinets, over any other", "counter": "Top of a base cabinet or drawer cabinet", "sink": "Goes in the countertop of a base cabinet. Its pipe comes from behind or below",
                 "tub": "Front and rim of an alcove bathtub",
                 "base_cabinet": "Holds items. Takes any paint, a countertop and a sink", "drawer_cabinet": "Holds items. Takes any paint and a countertop",
                 "wall_cabinet": "Holds items. Shorter when it hangs right above a countertop",
                 "floor_fixture": "Goes against a wall. Its fluid pipe comes from behind or below",
                 "appliance": "Finish for kitchen appliances",
                 "stove.1": "Runs on power: live yellow cable or an outlet behind or below it, or a redstone signal",
                 "stove.2": "Use the front to open the oven, food on a burner to fry it, and a knob to turn a burner on or off",
                 "fridge.1": "Two blocks tall, with shelves behind the doors and a freezer drawer below",
                 "fridge.2": "Its light needs power: live yellow cable or an outlet behind or below it, or a redstone signal",
                 "range_hood.1": "Hangs over a stove and runs on its power. Another one on top carries the chimney on",
                 "range_hood.2": "Use the left half for the light, and the right half for the fan that clears the steam",
                 "dishwasher.1": "Stands under the countertop between base cabinets. Needs power, and water from a fluid pipe or a bucket",
                 "dishwasher.2": "Use the button at the top right to start it. A wash takes the dye out of glass, terracotta, leather and more",
                 "decking": "Deck joists or outside steps, right on the framing",
                 "deck_joists": "Use it on a deck to carry on the way you look. Takes decking, and steps made of stair stringers",
                 "lattice": "Closes the gap under a low deck. Between porch posts it reaches from one to the other and up to the roof",
                 "deck_post": "Use it on a post to make that taller. A beam goes over any two in line under a deck",
                 "porch_post": "Use it on a post to make that taller. A beam goes over any two in line under porch rafters",
                 "porch_beam": "Goes on posts, for a porch under a steep roof",
                 "masonry": "Chimney or fireplace, over %s", "mantel": "Mantel of a fireplace, over %s", "chimney_cap": "Top of a chimney",
                 "chimney.1": "Stands on a fireplace, or on the ground beside a house. Use it on either one to add the next block on top",
                 "chimney.2": "Goes up through framed floors and roofs. Sneak to place it exactly where you point",
                 "fireplace.1": "Goes against a wall. Two side by side share one wide opening",
                 "fireplace.2": "Burns up to four logs of any wood. Light it with flint and steel, and put it out with water or a shovel",
                 "fireplace.3": "Needs a chimney, or it smokes up the room. On netherrack the logs never burn away",
                 "fireplace_mantel": "Goes in front of a fireplace. Takes walnut stain and any paint for cabinets",
                 "hearth": "Goes on the floor in front of a fireplace, with or without a mantel",
                 "porch_rafters.1": "A low roof that rises one block over eight. Use it on the eave of a roof, or on the wall behind that, to start a porch there",
                 "porch_rafters.2": "Use it on the lower or upper half of a porch roof to add the next row there. A framing hammer makes the whole roof steeper or flatter",
                 "gutter": "Use it on a roof to hang it along the nearest eave, or on a gutter to carry on the way you look",
                 "downspout": "Use it on a gutter to start on the wall below, then on itself to lead it down. Fills a cauldron when it rains",
                 "driveway.1": "Use it on the ground to dig it in, level with the grass", "driveway.2": "Use it on a driveway to carry on the way you look. Sneak to place it like any other block",
                 "driveway_slope.1": "Rises one block over four, away from you. In front of a floor it starts at the top",
                 "driveway_slope.2": "Use it on a slope to carry on up, down or sideways, the way you look",
                 "walkway.1": "A narrower path with grass on both sides. Use it on the ground to dig it in", "walkway.2": "It curves around corners and joins driveways, steps and doors. Use it on a walkway to carry on",
                 "garage_door": "Garage door, over %s",
                 "garage_door.1": "Fills an opening in a wall, 2 to 9 blocks wide and 2 to 6 high, with one door", "garage_door.2": "Open it by hand, with redstone or with an opener",
                 "garage_door.3": "Takes walnut stain and any paint, and a glass pane for windows in the top row",
                 "garage_opener.1": "Use it on a garage door. It hangs itself under the ceiling behind it", "garage_opener.2": "Needs live yellow cable in the ceiling over it or in the wall over the door, or a redstone signal",
                 "garage_opener.3": "Its lamp stays on for a minute after each use",
                 "garage_button.1": "Works the nearest garage door opener within 16 blocks", "garage_button.2": "Sneak and use it for the lamp of the opener",
                 "garage_remote.1": "Use it on a garage door with an opener to pair them", "garage_remote.paired": "Paired with the opener at %s, %s, %s", "garage_remote.2": "Works up to %s blocks away",
                 "central_furnace.1": "Two blocks tall. Blows warm air into ducts at its top, back and sides or below it, or cool air with an air conditioner outdoors",
                 "central_furnace.2": "Runs on power: live yellow cable behind or below it, or a redstone signal. A thermostat turns it on",
                 "air_conditioner.1": "Stands outdoors within 32 blocks of a furnace, with a free block above it", "air_conditioner.2": "Runs on power: live yellow cable behind or below it, or a redstone signal",
                 "thermostat.1": "Hang it in a room with vents. It turns the furnace on and off to keep the temperature", "thermostat.2": "Use the arrows to set the temperature, and the screen for auto, heat, cool or off",
                 "thermostat.3": "Sneak and use it to change between Fahrenheit and Celsius",
                 "duct.1": "Runs from a furnace to the vents, through open studs and joists or out in the open", "duct.2": "Sneak to place it in front of a stud wall instead of in it",
                 "vent.1": "Goes on any wall, floor or ceiling with a duct inside, or on a duct in the open", "vent.2": "Use it to open or shut it",
                 "bathtub": "Two blocks long. The taps go where you click, with a fluid pipe behind, below or at that end. Sneak and use it to pull the plug"}.items():
        lang[f"tooltip.{MOD}.{k}"] = v
    for k, v in {"breaker_panel.on": "Power on", "breaker_panel.off": "Power off", "water_main.open": "Water on", "water_main.closed": "Water off"}.items():
        lang[f"block.{MOD}.{k}"] = v
    lang[f"container.{MOD}.freezer"] = "Freezer"
    lang.update({f"display.{MOD}.{k}": v for k, v in {"ready": "Ready", "done": "Done", "auto": "AUTO", "heat": "HEAT", "cool": "COOL", "off": "OFF"}.items()})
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
    shaped("stair_stringers", 4, ["L  ", "LL ", " LL"], L="lumber")
    shaped("oak_railing", 6, ["PPP", "SSS"], P=m + "oak_planks", S=stick)
    shaped("walnut_railing", 6, ["PPP", "BBB"], P=m + "dark_oak_planks", B=m + "iron_bars")
    shaped("white_railing", 6, ["LLL", "SDS", "LLL"], L="lumber", S=stick, D="#c:dyes/white")
    shaped("iron_railing", 6, ["I I", "BBB"], I=iron, B=m + "iron_bars")
    shaped("glass_railing", 6, ["III", "GGG"], I=iron, G=m + "glass_pane")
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
    red, cop, glow = m + "redstone", m + "copper_ingot", m + "glowstone_dust"
    shaped("breaker_panel", 1, ["III", "RLR", "III"], I=iron, R=red, L=m + "lever")
    for c in textures.CABLES:
        shaped(c + "_cable", 16, [" D ", "CCC", " P "], D="#c:dyes/" + c, C=cop, P=paper)
    shaped("electrical_box", 4, ["N N", "NDN"], N=nug, D="#c:dyes/blue")
    shapeless("outlet", 2, "electrical_box", m + "calcite", cop)
    shapeless("light_switch", 1, m + "calcite", m + "lever", cop)
    shaped("recessed_light", 2, ["NIN", "NGN"], N=nug, I=iron, G=glow)
    shaped("ceiling_light", 2, ["III", "GSG", " G "], I=m + "gold_nugget", G=m + "glass_pane", S=glow)
    shaped("pendant_light", 2, [" C ", " I ", "IGI"], C=m + "chain", I=iron, G=glow)
    shaped("wall_sconce", 2, ["PGP", " N "], P=m + "glass_pane", G=glow, N=m + "gold_ingot")
    shaped("porch_light", 2, ["NIN", "PGP", "NIN"], N=nug, I=iron, P=m + "glass_pane", G=glow)
    shaped("water_main", 1, [" C ", "RWC", " C "], C=cop, R="#c:dyes/red", W=m + "water_bucket")
    shaped("faucet", 1, ["I I", "NIN", " N "], I=iron, N=nug)
    shaped("shower_head", 1, ["II ", " I ", "NNN"], I=iron, N=nug)
    shaped("base_cabinet", 2, ["LPL", "P P", "LPL"], L="lumber", P=planks_)
    shaped("drawer_cabinet", 2, ["LPL", "PPP", "LPL"], L="lumber", P=planks_)
    shaped("wall_cabinet", 2, ["PPP", "L L", "PPP"], L="lumber", P=planks_)
    shaped("glass_wall_cabinet", 2, ["PPP", "LGL", "PPP"], L="lumber", P=planks_, G=m + "glass_pane")
    shapeless("walnut_stain", 1, m + "bucket", "#c:dyes/brown", m + "honeycomb")
    shaped("butcher_block", 4, ["LLL", "LHL"], L="lumber", H=m + "honeycomb")
    for n, stone in {"white_quartz": "quartz_block", "marble": "polished_diorite", "brown_granite": "polished_granite", "black_granite": "polished_blackstone"}.items():
        shaped(n, 4, ["SSS", "CCC"], S=m + stone, C=m + "calcite")
    clay = m + "white_terracotta"
    shaped("stainless_sink", 1, ["IFI", "III"], I=iron, F="faucet")
    shaped("farmhouse_sink", 1, ["CFC", "CCC"], C=clay, F="faucet")
    shaped("vanity_sink", 1, [" F ", "CCC"], C=clay, F="faucet")
    shaped("pedestal_sink", 1, ["CFC", " C ", " C "], C=clay, F="faucet")
    shaped("toilet", 1, ["CN ", "CCC", " C "], C=clay, N=nug)
    shaped("alcove_bathtub", 1, ["CFC", "C C", "CCC"], C=clay, F="faucet")
    shaped("clawfoot_bathtub", 1, ["CFC", "CCC", "I I"], C=clay, F="faucet", I=iron)
    shaped("stove", 1, ["III", "PFP", "IRI"], I=iron, P=m + "glass_pane", F=m + "furnace", R=m + "redstone")
    shaped("fridge", 1, ["III", "ICI", "IRI"], I=iron, C=m + "chest", R=m + "redstone")
    shaped("range_hood", 2, [" I ", "III", "GRG"], I=iron, G=m + "glowstone_dust", R=m + "redstone")
    shaped("dishwasher", 1, ["III", "IBI", "IRI"], I=iron, B=m + "bucket", R=m + "redstone")
    shaped("vinyl_window", 4, ["LLL", "GGG", "LLL"], L="lumber", G=m + "glass_pane")
    shaped("interior_door", 3, ["LL", "PP", "LL"], L="lumber", P=planks_)
    shaped("entry_door", 3, ["LL", "GP", "LL"], L="lumber", G=m + "glass_pane", P=planks_)
    shaped("baseboard", 8, ["LLL"], L="lumber")
    shaped("chair_rail", 8, [" L ", "L L"], L="lumber")
    shaped("crown_molding", 8, ["LLL", " L "], L="lumber")
    dye = lambda c: "#c:dyes/" + c
    shaped("deck_joists", 4, ["LLL", " D ", "LLL"], L="lumber", D=dye("green"))
    for n, c in {"treated": "green", "cedar": "orange", "composite": "gray"}.items():
        shaped(n + "_decking", 8, ["LLL", "LDL"], L="lumber", D=dye(c))
    for n, c in {"white": "white", "cedar": "orange"}.items():
        shaped(n + "_lattice", 6, ["SDS", " S ", "S S"], S=stick, D=dye(c))
    shaped("deck_post", 4, ["LL", "LL", "LL"], L="lumber")
    shaped("cedar_post", 4, ["LL", "DL", "LL"], L="lumber", D=dye("orange"))
    shaped("square_column", 4, ["LL", "DL", "LL"], L="lumber", D=dye("white"))
    shaped("round_column", 4, [" L ", "LDL", " L "], L="lumber", D=dye("white"))
    shaped("cedar_beam", 6, ["LLL", "LDL", "LLL"], L="lumber", D=dye("orange"))
    shaped("white_beam", 8, ["BBB", "BDB", "BBB"], B="cedar_beam", D=dye("white"))
    shaped("porch_rafters", 4, ["L  ", "LLL"], L="lumber")
    for n, c in {"white": "white", "bronze": "brown"}.items():
        shaped(n + "_gutter", 8, ["IDI", "III"], I=iron, D=dye(c))
        shaped(n + "_downspout", 6, ["DI", " I", " I"], I=iron, D=dye(c))
    shaped("copper_gutter", 8, ["C C", "CCC"], C=cop)
    shaped("copper_downspout", 6, ["CC", " C", " C"], C=cop)
    brick = m + "brick"
    shaped("chimney", 4, ["CBC", "B B", "CBC"], C="cinder_block", B=brick)
    shaped("fireplace", 1, ["BBB", "BIB", "BBB"], B=brick, I=m + "iron_bars")
    shaped("clay_chimney_pot", 1, ["B B", "B B", "BBB"], B=brick)
    shaped("steel_chimney_cap", 1, [" I ", "III", "S S"], I=iron, S="metal_stud")
    shaped("copper_chimney_cap", 1, [" C ", "CCC", "S S"], C=cop, S="metal_stud")
    shaped("fireplace_mantel", 2, ["LLL", "L L", "L L"], L="lumber")
    for n, stone in {"brick": "red_brick", "slate": "slate", "marble": "marble_tile"}.items():
        shapeless(n + "_hearth", 2, stone, stone, "ready_mix")


def make_garage_recipes():
    m = "minecraft:"
    iron, nug, red = m + "iron_ingot", m + "iron_nugget", m + "redstone"
    shaped("garage_door", 1, ["III", "ICI", "III"], I=iron, C=m + "chain")
    shaped("carriage_garage_door", 1, ["LLL", "LGL", "NLN"], L="lumber", G="garage_door", N=nug)
    shaped("garage_opener", 1, ["III", "CRC", " G "], I=iron, C=m + "chain", R=red, G=m + "glowstone_dust")
    shapeless("garage_button", 2, m + "calcite", m + "stone_button", red)
    shaped("garage_remote", 1, ["N", "B", "R"], N=nug, B=m + "stone_button", R=red)
    shaped("concrete_driveway", 4, ["RR", "GG"], R="ready_mix", G="compacted_gravel")
    shaped("aggregate_driveway", 4, ["PP", "DD"], P=m + "gravel", D="concrete_driveway")
    shaped("stamped_driveway", 4, ["PP", "DD"], P=m + "stone_bricks", D="concrete_driveway")
    for n in PAVING:
        shaped(n + "_driveway_slope", 4, ["D  ", "DD "], D=n + "_driveway")
        shaped(n + "_walkway", 4, ["D", "D", "D"], D=n + "_driveway")


def make_climate_recipes():
    m = "minecraft:"
    iron, cop, red, bars = m + "iron_ingot", m + "copper_ingot", m + "redstone", m + "iron_bars"
    shaped("central_furnace", 1, ["IDI", "CFC", "IRI"], I=iron, D="duct", C=cop, F=m + "furnace", R=red)
    shaped("air_conditioner", 1, ["IBI", "CRC", "IBI"], I=iron, B=bars, C=cop, R=red)
    shaped("thermostat", 1, ["GC", "RQ"], G=m + "glass_pane", C=cop, R=red, Q=m + "quartz")
    shaped("duct", 8, [" I ", "I I", " I "], I=iron)
    shapeless("white_vent", 4, bars, bars, m + "white_dye")
    shapeless("black_vent", 4, bars, bars, m + "black_dye")
    shapeless("brass_vent", 4, bars, bars, m + "gold_nugget", m + "gold_nugget")


def make_loot():
    entry = lambda n: [{"type": "minecraft:item", "name": f"{MOD}:{n}"}]
    state = lambda n, **p: {"condition": "minecraft:block_state_property", "block": f"{MOD}:{n}", "properties": p}
    survives = {"condition": "minecraft:survives_explosion"}
    for n in BLOCKS:
        if n == "fireplace_surround":
            # Gives back its mantel and hearth, see FireplaceSurroundBlock.
            continue
        if n.endswith("_door") and n not in GARAGE_DOORS or n in ("fridge", "central_furnace"):
            pools = [{"rolls": 1, "entries": entry(n), "conditions": [survives, state(n, half="lower")]}]
        elif n.endswith("_bathtub"):
            pools = [{"rolls": 1, "entries": entry(n), "conditions": [survives, state(n, taps="true")]}]
        elif n in ("baseboard", "chair_rail", "crown_molding", *RAILINGS) or n.endswith(("_gutter", "_lattice")):
            pools = [{"rolls": 1, "entries": entry(n), "conditions": [survives, state(n, **{side: "true"})]} for side in FACING_Y]
        else:
            pools = [{"rolls": 1, "entries": entry(n), "conditions": [survives]}]
        dump(DATA / MOD / f"loot_table/blocks/{n}.json", {"type": "minecraft:block", "pools": pools})


def make_tags():
    pick = ["poured_concrete", "reinforced_concrete", "cinder_block", "steel_beam", *["steel_" + k for k in WOOD], *FIXTURES, *BATHROOM, "stove", "fridge", "range_hood", "dishwasher", "central_furnace", "air_conditioner", "thermostat", "duct", "iron_railing", "glass_railing", "chimney", "fireplace", *GARAGE_DOORS, "garage_opener", "garage_button", *[f"{n}_{part}" for n in PAVING for part in ("driveway", "driveway_slope", "walkway")],
            *[f"{n}_{part}" for n in GUTTERS for part in ("gutter", "downspout")]]
    shovel = ["compacted_gravel"]
    axe = [b for b in BLOCKS if b not in pick + shovel + ["vinyl_window"]]
    tag = lambda path, names: dump(DATA / "minecraft/tags" / f"{path}.json", {"values": [f"{MOD}:{n}" for n in names]})
    tag("block/mineable/pickaxe", pick)
    tag("block/mineable/shovel", shovel)
    tag("block/mineable/axe", axe)
    dump(DATA / MOD / "tags/block/paving_ground.json", {"values": [
        "#minecraft:dirt", "#minecraft:sand", "minecraft:gravel", "minecraft:clay", "minecraft:dirt_path", "minecraft:farmland", f"{MOD}:compacted_gravel"]})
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
    make_stairs()
    make_porches()
    make_foundation()
    make_beams()
    make_openings()
    make_devices()
    make_panel()
    make_lights()
    make_plumbing()
    make_fixtures()
    make_appliances()
    make_fireplaces()
    make_garage()
    make_climate()
    make_paving()
    for name in ITEMS:
        flat_item(name)
    make_lang()
    make_recipes()
    make_garage_recipes()
    make_climate_recipes()
    make_loot()
    make_tags()


if __name__ == "__main__":
    main()
