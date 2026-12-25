"""Generates every texture, model, blockstate, recipe, loot table, tag and language entry.

Run from the project root after changing anything here:  python3 tools/generate_assets.py
Needs numpy and Pillow. Output replaces src/main/resources/assets and src/main/resources/data.
"""
import json, shutil
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

MOD = "reikosbuilding"
ROOT = Path("src/main/resources")
ASSETS = ROOT / "assets" / MOD
DATA = ROOT / "data"
N = 32

INTERIOR_PAINTS = {"white": (238, 236, 230), "cream": (236, 222, 190), "gray": (178, 180, 181), "sage": (158, 173, 146),
                   "navy": (50, 66, 97), "terracotta": (189, 112, 83), "blush": (223, 184, 175), "charcoal": (72, 75, 80)}
INTERIOR = ["drywall", "taped", *[c + "_paint" for c in INTERIOR_PAINTS], "wallpaper", "shiplap", "wainscoting", "wood_paneling", "subway_tile"]
EXTERIOR = ["sheathing", "wrapped", "white_siding", "gray_siding", "blue_siding", "cedar_shingle", "board_batten", "red_brick", "stone_veneer", "stucco"]
FLOOR = ["subfloor", "oak_hardwood", "walnut_hardwood", "gray_carpet", "beige_carpet", "ceramic_tile", "marble_tile"]
CEILING = ["drywall", "taped", "white_paint", "popcorn", "beadboard"]
ROOF = ["decking", "underlayment", "charcoal_shingle", "brown_shingle", "standing_seam", "clay_tile", "slate", "cedar_shake"]
INSULATION = ["fiberglass", "mineral_wool", "spray_foam"]


# ---------------------------------------------------------------- textures

def rng(name):
    return np.random.default_rng(sum(ord(c) * (i + 7) for i, c in enumerate(name)))


def flat(color):
    return np.ones((N, N, 3)) * np.array(color, float)


def smooth(r, passes=2):
    """Tileable soft noise, roughly -1..1."""
    a = r.standard_normal((N, N))
    for _ in range(passes):
        a = (a + np.roll(a, 1, 0) + np.roll(a, -1, 0) + np.roll(a, 1, 1) + np.roll(a, -1, 1)) / 5
    return a / (np.abs(a).max() + 1e-6)


def noise(name, color, fine=4, soft=6):
    r = rng(name)
    return flat(color) + (r.standard_normal((N, N)) * fine)[..., None] + (smooth(r) * soft)[..., None]


def grain(name, color, amount=10, vertical=False):
    r = rng(name)
    rows = np.repeat(r.standard_normal((N, 1)), N, 1) * .6 + smooth(r, 1) * .7
    a = flat(color) + (rows * amount)[..., None]
    return a.transpose(1, 0, 2) if vertical else a


def scale(a, ys, xs, f):
    a[ys, xs] = a[ys, xs] * f


def blocks(name, mortar, colors, cells, vary=8, bevel=True, base=None):
    """Fills rectangles (x, y, w, h, colour index), wrapping round the edges, over a mortar colour."""
    r = rng(name)
    a = noise(name + "m", mortar, 4, 3)
    for x, y, w, h, c in cells:
        col = np.array(colors[c % len(colors)], float) + r.normal(0, vary)
        for j in range(h):
            for i in range(w):
                f = 1.0
                if bevel:
                    f = 1.1 if j == 0 or i == 0 else .86 if j == h - 1 or i == w - 1 else 1
                a[(y + j) % N, (x + i) % N] = (col + r.normal(0, 4)) * f
    return a


def planks(name, color, h, vertical=False, gap=.55, amount=9, joints=True):
    r = rng(name)
    a = np.zeros((N, N, 3))
    for k in range(0, N, h):
        a[k:k + h] = grain(f"{name}{k}", np.array(color) * (1 + r.normal(0, .06)), amount)[k:k + h]
        scale(a, k + h - 1, slice(None), gap)
        scale(a, k, slice(None), 1.07)
        if joints:
            scale(a, slice(k, k + h), int(r.integers(2, N - 2)), gap)
    return a.transpose(1, 0, 2) if vertical else a


def lap(name, color, h=8):
    a = grain(name, color, 3)
    for k in range(0, N, h):
        for j in range(h):
            scale(a, k + j, slice(None), 1.04 - .012 * j)
        scale(a, k + h - 1, slice(None), .66)
        scale(a, k, slice(None), 1.03)
    return a


def shingles(name, colors, h, w, gap=.5, ragged=0):
    r = rng(name)
    a = np.zeros((N, N, 3))
    for row, y in enumerate(range(0, N, h)):
        off = (row % 2) * (w // 2)
        for i, x in enumerate(range(0, N, w)):
            col = np.array(colors[int(r.integers(len(colors)))], float)
            drop = int(r.integers(0, ragged + 1))
            for j in range(h):
                for k in range(w):
                    f = 1.08 - .16 * j / h
                    if j >= h - 1 - drop:
                        f = gap
                    if k == w - 1:
                        f *= .72
                    a[y + j, (x + k + off) % N] = (col + r.normal(0, 5)) * f
    return a


def osb(name, color):
    r = rng(name)
    im = Image.fromarray(np.clip(flat(color), 0, 255).astype("uint8"))
    d = ImageDraw.Draw(im)
    for _ in range(150):
        x, y, t, l = r.uniform(0, N), r.uniform(0, N), r.uniform(0, np.pi), r.uniform(2, 5)
        f = r.uniform(.78, 1.15)
        c = tuple(int(v * f) for v in color)
        for ox in (-N, 0, N):
            for oy in (-N, 0, N):
                d.line([x + ox, y + oy, x + ox + l * np.cos(t), y + oy + l * np.sin(t)], fill=c, width=int(r.integers(1, 3)))
    return np.array(im, float)


def tiles(name, color, grout, size, vary=4, veins=False):
    cells = [(x, y, size - 1, size - 1, 0) for y in range(0, N, size) for x in range(0, N, size)]
    a = blocks(name, grout, [color], cells, vary, True)
    if veins:
        v = smooth(rng(name + "v"), 5)
        a[np.abs(v) < .07] *= .86
    return a


def make_textures():
    t = {}
    t["lumber"] = grain("lumber", (214, 178, 122), 9)
    t["lumber_vertical"] = grain("lumber", (214, 178, 122), 9, True)
    t["steel"] = grain("steel", (172, 178, 184), 4)
    t["steel_vertical"] = grain("steel", (172, 178, 184), 4, True)
    for y in (6, 22):
        t["steel_vertical"][y:y + 4, 14:18] = (92, 96, 102)
    t["steel_beam"] = noise("beam", (120, 62, 48), 3, 7)
    t["lvl_side"] = grain("lvl", (196, 152, 96), 12)
    t["lvl_end"] = grain("lvlend", (186, 142, 90), 5)
    for y in range(0, N, 3):
        scale(t["lvl_end"], y, slice(None), .72)

    # Insulation
    t["fiberglass"] = noise("fg", (240, 158, 178), 9, 22)
    t["mineral_wool"] = noise("mw", (150, 146, 118), 11, 18)
    foam = noise("sf", (236, 220, 160), 3, 5)
    bump = smooth(rng("foam"), 4)
    t["spray_foam"] = foam * (1 + .13 * (np.roll(bump, 1, 0) - np.roll(bump, -1, 0) + bump * .6))[..., None]

    # Interior
    t["drywall"] = noise("dw", (206, 204, 196), 1.5, 2)
    t["drywall_back"] = noise("dwb", (164, 148, 126), 3, 4)
    for x, y in [(8, 4), (24, 4), (8, 16), (24, 16), (8, 28), (24, 28)]:
        t["drywall"][y, x] = (120, 120, 120)
    t["drywall"][:, 0] *= .84
    t["drywall"][0, :] *= .84
    tp = noise("dw", (206, 204, 196), 1.5, 2)
    mud = np.array((240, 239, 233))
    wob = rng("mud").integers(-1, 2, N)
    for i in range(N):
        tp[i, :4 + wob[i]] = mud
        tp[i, N - 3 + wob[i]:] = mud
        tp[:3 + wob[i], i] = mud
        tp[N - 3 + wob[i]:, i] = mud
    for x, y in [(8, 9), (24, 9), (8, 16), (24, 16), (8, 23), (24, 23)]:
        tp[y - 1:y + 2, x - 1:x + 2] = mud
    t["taped"] = tp + rng("t2").normal(0, 1.2, (N, N, 1))
    for c, rgb in INTERIOR_PAINTS.items():
        t[c + "_paint"] = noise(c, rgb, 1.3, 2)
    wp = noise("wp", (222, 214, 196), 1, 2)
    im = Image.fromarray(np.clip(wp, 0, 255).astype("uint8"))
    d = ImageDraw.Draw(im)
    for cx, cy in [(8, 9), (24, 24)]:
        d.line([cx, cy - 7, cx, cy + 7], fill=(140, 152, 128))
        for k in (-5, -1, 3):
            d.ellipse([cx - 5, cy + k, cx - 1, cy + k + 2], fill=(158, 170, 144))
            d.ellipse([cx + 1, cy + k - 1, cx + 5, cy + k + 1], fill=(158, 170, 144))
        d.ellipse([cx - 2, cy - 9, cx + 2, cy - 5], fill=(190, 134, 122))
    t["wallpaper"] = np.array(im, float)
    t["shiplap"] = planks("ship", (232, 230, 223), 8, gap=.66, amount=2.5, joints=False)
    wc = flat((236, 234, 228)) + rng("wc").normal(0, 1, (N, N, 1))
    wc[:3] *= 1.02
    scale(wc, 3, slice(None), .74)
    wc[28:] *= .98
    scale(wc, 27, slice(None), .8)
    for x0 in (3, 19):
        wc[7:24, x0:x0 + 10] *= .95
        scale(wc, 7, slice(x0, x0 + 10), .76)
        scale(wc, slice(7, 24), x0, .8)
        scale(wc, 23, slice(x0, x0 + 10), 1.1)
        scale(wc, slice(7, 24), x0 + 9, 1.1)
    t["wainscoting"] = wc
    t["wood_paneling"] = planks("panel", (142, 94, 58), 8, True, .5, 11, False)
    t["subway_tile"] = blocks("subway", (190, 188, 182), [(240, 241, 238)],
                              [(x + (y // 8 % 2) * 8, y, 15, 7, 0) for y in range(0, N, 8) for x in (0, 16)], 3)
    pc = noise("pc", (234, 232, 226), 2, 2)
    dots = rng("pcd").random((N, N))
    pc[dots > .72] *= 1.05
    pc[np.roll(dots, 1, 0) > .72] *= .87
    t["popcorn"] = pc
    t["beadboard"] = planks("bead", (236, 234, 227), 4, True, .78, 1.5, False)

    # Exterior
    t["sheathing"] = osb("osb", (202, 162, 104))
    ww = noise("wrap", (232, 236, 240), 1.5, 5)
    im = Image.fromarray(np.clip(ww, 0, 255).astype("uint8"))
    d = ImageDraw.Draw(im)
    for x, y in [(3, 7), (19, 23)]:
        d.polygon([(x, y + 3), (x + 4, y - 1), (x + 8, y + 3)], fill=(96, 132, 178))
        d.rectangle([x + 2, y + 3, x + 6, y + 5], fill=(96, 132, 178))
    t["wrapped"] = np.array(im, float)
    t["white_siding"] = lap("ws", (232, 233, 230))
    t["gray_siding"] = lap("gs", (142, 149, 155))
    t["blue_siding"] = lap("bs", (98, 124, 150))
    t["cedar_shingle"] = shingles("cs", [(172, 118, 74), (156, 104, 64), (186, 132, 86), (146, 98, 64)], 8, 8, .5, 1)
    bb = grain("bb", (222, 220, 212), 4, True)
    for x in (0, 16):
        bb[:, x:x + 4] *= 1.05
        scale(bb, slice(None), x + 4, .66)
        scale(bb, slice(None), (x - 1) % N, .84)
    t["board_batten"] = bb
    t["red_brick"] = blocks("rb", (182, 174, 162), [(158, 78, 60), (142, 66, 52), (170, 90, 68), (128, 62, 52)],
                            [(x + (y // 8 % 2) * 8, y, 15, 7, int(rng(f"rb{x}{y}").integers(4))) for y in range(0, N, 8) for x in (0, 16)], 6)
    t["stone_veneer"] = blocks("sv", (112, 108, 102), [(158, 152, 142), (134, 130, 124), (176, 164, 146), (120, 120, 120)],
                               [(0, 0, 13, 9, 0), (14, 0, 17, 5, 1), (14, 6, 9, 9, 2), (24, 6, 14, 9, 3), (6, 10, 7, 5, 1),
                                (0, 16, 9, 7, 2), (10, 16, 12, 10, 3), (23, 16, 8, 7, 0), (23, 24, 17, 7, 1), (8, 27, 14, 4, 2), (8, 24, 1, 2, 0)], 6)
    t["stucco"] = noise("st", (220, 206, 180), 6, 8)

    # Floors
    t["subfloor"] = grain("ply", (210, 176, 126), 7)
    scale(t["subfloor"], 0, slice(None), .74)
    scale(t["subfloor"], slice(None), 0, .74)
    t["oak_hardwood"] = planks("oak", (186, 138, 84), 8)
    t["walnut_hardwood"] = planks("wal", (104, 70, 48), 8)
    t["gray_carpet"] = noise("gc", (142, 142, 146), 10, 4)
    t["beige_carpet"] = noise("bc", (204, 188, 160), 10, 4)
    t["ceramic_tile"] = tiles("ct", (206, 196, 180), (148, 142, 134), 16)
    t["marble_tile"] = tiles("mt", (236, 236, 236), (184, 184, 186), 16, 2, True)

    # Roof
    t["underlayment"] = noise("ul", (58, 60, 64), 3, 3)
    for y in (10, 26):
        t["underlayment"][y] = (108, 110, 114)
    t["charcoal_shingle"] = shingles("ch", [(66, 68, 72), (76, 78, 82), (58, 60, 64)], 8, 8)
    t["brown_shingle"] = shingles("br", [(104, 80, 62), (118, 92, 70), (92, 70, 54)], 8, 8)
    seam = noise("ss", (86, 98, 106), 1.5, 3)
    for x in (0, 16):
        scale(seam, slice(None), x, 1.35)
        scale(seam, slice(None), x + 1, 1.15)
        scale(seam, slice(None), x + 2, .7)
    t["standing_seam"] = seam
    clay = shingles("cl", [(184, 98, 64), (196, 110, 72), (170, 88, 58)], 16, 8, .5)
    t["clay_tile"] = clay * (1 + .24 * np.sin((np.arange(N) % 8 + .5) / 8 * np.pi) - .14)[None, :, None]
    t["slate"] = shingles("sl", [(88, 98, 110), (76, 86, 98), (100, 106, 114), (92, 92, 104)], 8, 16)
    t["cedar_shake"] = shingles("ck", [(150, 122, 92), (134, 108, 82), (166, 136, 104)], 16, 8, .45, 3)
    under = t["sheathing"] * .9
    for x in (6, 22):
        under[:, x:x + 4] = t["lumber_vertical"][:, x:x + 4]
        scale(under, slice(None), x + 4, .7)
    t["roof_underside"] = under
    open_rafters = np.zeros((N, N, 4))
    for x in (6, 22):
        open_rafters[:, x:x + 4, :3] = t["lumber_vertical"][:, x:x + 4]
        open_rafters[:, x:x + 4, 3] = 255
    open_rafters[:3, :, :3] = t["lumber"][:3]
    open_rafters[:3, :, 3] = 255
    open_rafters[-3:, :, :3] = t["lumber"][-3:]
    open_rafters[-3:, :, 3] = 255
    t["rafters"] = open_rafters

    # Foundation
    t["compacted_gravel"] = noise("cg", (138, 132, 124), 17, 10)
    t["concrete"] = noise("con", (170, 169, 164), 3, 6)
    for x, y in [(5, 5), (26, 5), (5, 26), (26, 26)]:
        t["concrete"][y, x] *= .7
    t["concrete_reinforced"] = noise("conr", (152, 153, 151), 3, 6)
    t["concrete_reinforced"][0] *= .85
    t["wet_concrete"] = noise("wet", (112, 112, 110), 4, 9)
    t["cinder_block"] = blocks("cmu", (120, 119, 116), [(156, 155, 151)], [(0, 0, 31, 15, 0), (16, 16, 31, 15, 0)], 5)
    t["cinder_block_top"] = noise("cmut", (150, 149, 145), 6, 4)
    for x in (4, 18):
        t["cinder_block_top"][8:24, x:x + 10] = (56, 56, 56)
    t["damp_proofing"] = noise("dp", (38, 38, 42), 4, 8)
    t["formwork"] = planks("fw", (190, 150, 98), 16, joints=False)
    t["rebar"] = noise("rbr", (124, 78, 58), 9, 5)
    t["rebar"][::4] *= .7

    # Openings
    t["vinyl"] = noise("vn", (240, 241, 241), 1, 1)
    glass = np.zeros((N, N, 4))
    for k in range(9):
        for off in (6, 7, 11):
            glass[4 + k + off, 27 - k - off if 27 - k - off >= 0 else 0] = (226, 240, 248, 255)
    t["glass"] = glass
    t.update(door_textures())
    for name, a in t.items():
        save("block/" + name, a)
    return t


def door_textures():
    out = {}
    for name, rgb, lite in [("interior_door", (238, 237, 232), False), ("entry_door", (122, 44, 40), True)]:
        a = np.zeros((64, N, 4))
        a[..., :3] = np.array(rgb) + rng(name).normal(0, 1.5, (64, N, 1))
        a[..., 3] = 255
        edge = lambda s, f: a.__setitem__(s, np.concatenate([a[s][..., :3] * f, a[s][..., 3:]], -1))
        for s in [np.s_[0:1, :], np.s_[63:64, :], np.s_[:, 0:1], np.s_[:, 31:32]]:
            edge(s, .72)
        panels = [(5, 34, 10, 24), (18, 34, 9, 24)] + ([] if lite else [(5, 5, 10, 24), (18, 5, 9, 24)])
        for x, y, w, h in panels:
            edge(np.s_[y:y + 1, x:x + w], .7)
            edge(np.s_[y:y + h, x:x + 1], .76)
            edge(np.s_[y + h - 1:y + h, x:x + w], 1.12)
            edge(np.s_[y:y + h, x + w - 1:x + w], 1.08)
        if lite:
            a[5:27, 6:26] = 0
            for s in [np.s_[5:27, 15:17], np.s_[15:17, 6:26]]:
                a[s] = (*[int(v * 1.1) for v in rgb], 255)
        a[31:34, 27:30] = (196, 170, 96, 255)
        out[name + "_top"], out[name + "_bottom"] = a[:32], a[32:]
        save("item/" + name, np.array(to_image(a).resize((16, 32), Image.BOX).crop((-8, 0, 24, 32)), float))
    return out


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
    src = np.clip(tex[..., :3], 0, 255)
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
    for n in EXTERIOR[2:-1] + ROOF[2:] + ["shiplap", "wainscoting", "wood_paneling", "subway_tile", "beadboard"] + FLOOR:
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


SIDES = ["north", "south", "west", "east", "up", "down"]


def box(a, b, default, cull=False, omit=(), **faces):
    """One cuboid. With cull, faces lying on the edge of the block hide behind neighbours."""
    out = {}
    flush = {"north": a[2] == 0, "south": b[2] == 16, "west": a[0] == 0, "east": b[0] == 16, "up": b[1] == 16, "down": a[1] == 0}
    for side in SIDES:
        if side in omit:
            continue
        out[side] = {"texture": "#" + faces.get(side, default)}
        if cull and flush[side]:
            out[side]["cullface"] = side
    return {"from": list(a), "to": list(b), "faces": out}


def model(name, textures, elements, particle=None, **extra):
    textures = {k: tex(v) for k, v in textures.items()}
    textures["particle"] = tex(particle) if particle else next(iter(textures.values()))
    dump(ASSETS / f"models/block/{name}.json", {"parent": "minecraft:block/block", **extra, "textures": textures, "elements": elements})


def child(name, parent, textures, **extra):
    dump(ASSETS / f"models/block/{name}.json", {"parent": parent, **extra, "textures": {k: tex(v) for k, v in textures.items()}})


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


def wall_models():
    # Everything is modelled for FACING=north: the FACING side is z 0-2, the framing z 2-14.
    for m, h, v in [("wood", "lumber", "lumber_vertical"), ("steel", "steel", "steel_vertical")]:
        t = {"plate": h, "stud": v}
        model(f"{m}_frame", t, [
            box((0, 0, 2), (16, 2, 14), "plate"), box((0, 14, 2), (16, 16, 14), "plate"),
            box((3, 2, 2), (5, 14, 14), "stud", omit=("up", "down")), box((11, 2, 2), (13, 14, 14), "stud", omit=("up", "down"))])
        plates = [e for y in (0, 14) for e in (box((0, y, 2), (14, y + 2, 14), "plate"), box((2, y, 14), (14, y + 2, 16), "plate", omit=("north",)))]
        posts = [box((x, 2, z), (x + 2, 14, z + 2), "stud", omit=("up", "down")) for x, z in [(12, 2), (2, 2), (12, 12), (2, 12)]]
        model(f"{m}_corner_frame", t, plates + posts)
    for n in INSULATION:
        model(f"insulation_{n}", {"batt": n}, [box((0, 2, 3), (16, 14, 13), "batt", omit=("up", "down"))])
        model(f"insulation_{n}_corner", {"batt": n}, [box((0, 2, 3), (13, 14, 13), "batt", omit=("up", "down")),
                                                     box((3, 2, 13), (13, 14, 16), "batt", omit=("up", "down", "north"))])
        model(f"insulation_{n}_floor", {"batt": n}, [box((0, 3, 0), (16, 13, 16), "batt")])
    for kind, names, core, back in [("interior", INTERIOR, "drywall", "drywall_back"), ("exterior", EXTERIOR, "sheathing", "sheathing")]:
        for n in names:
            t = {"front": n, "core": core, "back": back}
            model(f"{kind}_{n}", t, [box((0, 0, 0), (16, 16, 2), "core", True, north="front", south="back")])
            # At corners two panels overlap. The first keeps the overlap; the second only faces it.
            model(f"{kind}_{n}_corner_a", t, [box((0, 0, 0), (16, 16, 2), "core", True, ("east",), north="front", south="back")])
            model(f"{kind}_{n}_corner_b", t, [box((2, 0, 0), (16, 16, 2), "core", True, ("west",), north="front", south="back"),
                                              box((0, 0, 0), (2, 16, 2), "front", True, ("south", "west", "east", "up", "down"))])


def wall_state(name, frame, sides, corner):
    """sides: (property, model prefix, layer names, rotation from FACING)."""
    parts = []
    c = "_corner" if corner else ""
    for facing, y in FACING_Y.items():
        parts.append({"when": {"facing": facing}, "apply": use(frame, y)})
        for n in INSULATION:
            parts.append({"when": {"facing": facing, "insulation": n}, "apply": use(f"insulation_{n}{c}", y)})
        for prop, prefix, names, turn, suffix in sides:
            for n in names:
                parts.append({"when": {"facing": facing, prop: n}, "apply": use(f"{prefix}_{n}{suffix}", y + turn)})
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
        t = {"plate": "lumber" if m == "wood" else "steel", "stud": "lumber_vertical" if m == "wood" else "steel_vertical", "out": "sheathing", "in": "drywall"}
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
    model("floor_joists", {"joist": "lumber"}, [box((3, 2, 0), (5, 14, 16), "joist"), box((11, 2, 0), (13, 14, 16), "joist")])
    parts = [{"when": {"axis": a}, "apply": use("floor_joists", y)} for a, y in (("z", 0), ("x", 90))]
    parts += [{"when": {"insulation": n}, "apply": use(f"insulation_{n}_floor")} for n in INSULATION]
    for n in FLOOR:
        model(f"floor_{n}", {"top": n, "core": "subfloor"}, [box((0, 14, 0), (16, 16, 16), "core", True, up="top")])
        parts.append({"when": {"floor": n}, "apply": use(f"floor_{n}")})
    for n in CEILING:
        model(f"ceiling_{n}", {"bottom": n, "core": "drywall", "back": "drywall_back"}, [box((0, 0, 0), (16, 2, 16), "core", True, down="bottom", up="back")])
        parts.append({"when": {"ceiling": n}, "apply": use(f"ceiling_{n}")})
    blockstate("floor_joists", {"multipart": parts})
    item_model("floor_joists", tex("floor_joists"))


def make_roof():
    variants = {}
    for cover in ["rafters", *ROOF]:
        surface = "sheathing" if cover == "decking" else cover
        t = {k: surface for k in ("top", "side")}
        t["bottom"] = "rafters" if cover == "rafters" else "roof_underside"
        extra = {"render_type": "minecraft:cutout"} if cover == "rafters" else {}
        for shape, parent in [("", "stairs"), ("_inner", "inner_stairs"), ("_outer", "outer_stairs")]:
            child(f"roof_{cover}{shape}", f"minecraft:block/{parent}", t, **extra)
        for facing, r in {"east": 0, "south": 90, "west": 180, "north": 270}.items():
            for half in ("bottom", "top"):
                for shape in ("straight", "inner_left", "inner_right", "outer_left", "outer_right"):
                    y = r
                    if half == "bottom" and shape.endswith("left"):
                        y -= 90
                    if half == "top" and shape.endswith("right"):
                        y += 90
                    kind = "" if shape == "straight" else "_" + shape.split("_")[0]
                    apply = use(f"roof_{cover}{kind}", y)
                    if half == "top":
                        apply["x"] = 180
                    if len(apply) > 1:
                        apply["uvlock"] = True
                    variants[f"cover={cover},facing={facing},half={half},shape={shape}"] = apply
    blockstate("roof_rafters", {"variants": variants})
    item_model("roof_rafters", tex("roof_rafters"))


def make_foundation():
    child("compacted_gravel", "minecraft:block/cube_all", {"all": "compacted_gravel"})
    blockstate("compacted_gravel", {"variants": {"": use("compacted_gravel")}})
    item_model("compacted_gravel", tex("compacted_gravel"))
    for name, side, top in [("poured_concrete", "concrete", "concrete"), ("reinforced_concrete", "concrete_reinforced", "concrete_reinforced"),
                            ("cinder_block", "cinder_block", "cinder_block_top")]:
        child(name, "minecraft:block/cube_column", {"side": side, "end": top})
        blockstate(name, {"variants": {"sealed=false": use(name), "sealed=true": use("damp_proofed")}})
        item_model(name, tex(name))
    child("damp_proofed", "minecraft:block/cube_all", {"all": "damp_proofing"})
    walls = [box((0, 0, 0), (16, 16, 1), "form"), box((0, 0, 15), (16, 16, 16), "form"),
             box((0, 0, 1), (1, 16, 15), "form", omit=("north", "south")), box((15, 0, 1), (16, 16, 15), "form", omit=("north", "south"))]
    bars = [e for p in (5, 10) for e in (box((p, 0, p), (p + 1, 16, p + 1), "bar"), box((15 - p, 0, p), (16 - p, 16, p + 1), "bar"),
                                         box((1, p, 4), (15, p + 1, 5), "bar"), box((4, p, 1), (5, p + 1, 15), "bar"))]
    fill = lambda: [box((1, 0, 1), (15, 15, 15), "fill", omit=("north", "south", "west", "east"))]
    model("concrete_form_empty", {"form": "formwork"}, walls)
    model("concrete_form_rebar", {"form": "formwork", "bar": "rebar"}, walls + bars)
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


def make_openings():
    bars = {"up": ((0, 14, 5), (16, 16, 11)), "down": ((0, 0, 5), (16, 2, 11)), "left": ((0, 0, 5), (2, 16, 11)), "right": ((14, 0, 5), (16, 16, 11))}
    # A thin jamb runs the full wall depth so the studs and insulation beside the opening stay hidden.
    jambs = {"up": ((0, 15, 0), (16, 16, 16)), "down": ((0, 0, 0), (16, 1, 16)), "left": ((0, 0, 0), (1, 16, 16)), "right": ((15, 0, 0), (16, 16, 16))}
    pane = box((0, 0, 7.5), (16, 16, 8.5), "glass", omit=("west", "east", "up", "down"))
    model("vinyl_window_glass", {"glass": "glass"}, [pane], "vinyl", render_type="minecraft:cutout")
    parts = [{"when": {"facing": f}, "apply": use("vinyl_window_glass", y)} for f, y in FACING_Y.items()]
    for side, (a, b) in bars.items():
        model(f"vinyl_window_{side}", {"vinyl": "vinyl"}, [box(a, b, "vinyl"), box(*jambs[side], "vinyl")])
        parts += [{"when": {"facing": f, side: "false"}, "apply": use(f"vinyl_window_{side}", y)} for f, y in FACING_Y.items()]
    blockstate("vinyl_window", {"multipart": parts})
    model("vinyl_window_item", {"vinyl": "vinyl", "glass": "glass"}, [pane, *[box(a, b, "vinyl") for a, b in bars.values()]],
          render_type="minecraft:cutout")
    item_model("vinyl_window", tex("vinyl_window_item"))

    # Door jambs run the full wall depth like the window ones. Set in a hair so they never fight with an open door.
    a, b = .02, 15.98
    for half, top in (("lower", 16), ("upper", 15)):
        model(f"door_jamb_{half}_left", {"trim": "vinyl"}, [box((a, 0, 0), (b, top, 1), "trim", omit=("up", "down"))])
        model(f"door_jamb_{half}_right", {"trim": "vinyl"}, [box((a, 0, 15), (b, top, 16), "trim", omit=("up", "down"))])
    model("door_jamb_head", {"trim": "vinyl"}, [box((a, 15, 0), (b, 16, 16), "trim")])
    for door in ("interior_door", "entry_door"):
        parts = []
        for facing, r in {"east": 0, "south": 90, "west": 180, "north": 270}.items():
            parts.append({"when": {"facing": facing, "half": "upper"}, "apply": use("door_jamb_head", r)})
            for half, part in (("lower", "bottom"), ("upper", "top")):
                for hinge in ("left", "right"):
                    # The jamb on the latch side is left out between double doors.
                    either = {"facing": facing, "half": half}
                    parts.append({"when": {"OR": [{**either, "hinge": hinge}, {**either, "paired": "false"}]}, "apply": use(f"door_jamb_{half}_{hinge}", r)})
                    for is_open in (False, True):
                        m = f"{part}_{hinge}" + ("_open" if is_open else "")
                        child(f"{door}_{m}", f"minecraft:block/door_{m}", {"bottom": door + "_bottom", "top": door + "_top"}, render_type="minecraft:cutout")
                        turn = (90 if hinge == "left" else 270) if is_open else 0
                        parts.append({"when": {**either, "hinge": hinge, "open": str(is_open).lower()}, "apply": use(f"{door}_{m}", r + turn)})
        blockstate(door, {"multipart": parts})
        flat_item(door)

    for trim, elements in {
        "baseboard": [box((0, 0, 0), (16, 3, 1), "trim"), box((0, 3, 0), (16, 4, .5), "trim")],
        "chair_rail": [box((0, 8, 0), (16, 10, 1), "trim"), box((0, 8.5, 1), (16, 9.5, 1.4), "trim")],
        "crown_molding": [box((0, 13, 0), (16, 14, .7), "trim"), box((0, 14, 0), (16, 15, 1.4), "trim"), box((0, 15, 0), (16, 16, 2.2), "trim")],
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
    "clay_tile": "Clay Roof Tiles", "slate": "Slate Roof Tiles", "cedar_shake": "Cedar Shakes"}


def title(n):
    return n.replace("_", " ").title()


for _n in [c + "_paint" for c in INTERIOR_PAINTS] + ["wallpaper", "shiplap", "wainscoting", "wood_paneling", "subway_tile", "beadboard"] + FLOOR[1:]:
    ITEMS[_n] = title(_n)


def make_lang():
    lang = {f"itemGroup.{MOD}": "Reiko's Building Mod"}
    lang.update({f"block.{MOD}.{k}": v for k, v in BLOCKS.items()})
    lang.update({f"item.{MOD}.{k}": v for k, v in ITEMS.items()})
    layer = lambda s, k, v: lang.__setitem__(f"layer.{MOD}.{s}.{k}", v)
    for s, names in [("interior", INTERIOR), ("exterior", EXTERIOR), ("floor", FLOOR), ("ceiling", CEILING), ("roof", ROOF), ("insulation", INSULATION)]:
        layer(s, "none", "open studs" if s in ("interior", "exterior") else "no insulation" if s == "insulation" else "open joists")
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
                 "floor": "Floor, over %s", "ceiling": "Ceiling, over %s", "roof": "Roof, over %s", "r_value": "R-%s"}.items():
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
