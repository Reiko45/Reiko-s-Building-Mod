"""Paints the block textures. Each one is a colour map lit from the top left by its own height map.

Everything wraps, so textures tile. Layouts that the models raise in 3D (bricks, stones, shingles) are kept
here as cells, (x, y, width, height) in texture pixels, so the painted joints and the modelled ones line up.
"""
import numpy as np

N = 64

# ---------------------------------------------------------------- layouts shared with the models


def running_bond(w, h, joint):
    return [(x + (y // h % 2) * w // 2, y, w - joint, h - joint) for y in range(0, N, h) for x in range(0, N, w)]


BRICK = running_bond(32, 16, 2)
SUBWAY = running_bond(32, 16, 1)
CMU = running_bond(64, 32, 2)
TILE = [(x, y, 30, 30) for y in (0, 32) for x in (0, 32)]
STONE = [(0, 0, 26, 18), (28, 0, 34, 10), (28, 12, 18, 18), (48, 12, 28, 18), (12, 20, 14, 10), (0, 32, 18, 14), (20, 32, 24, 20),
         (46, 32, 16, 14), (46, 48, 34, 14), (16, 54, 28, 8)]
SHAKE = [(o + x, y, w - 1, 16) for y, o, xs in ((0, 0, (14, 18, 12, 20)), (16, 7, (19, 13, 17, 15)), (32, 2, (12, 20, 15, 17)), (48, 11, (17, 14, 20, 13)))
         for x, w in zip(np.cumsum((0,) + xs[:-1]).tolist(), xs)]
LAP = 16
BATTENS = [(0, 8), (32, 8)]
BOARD = 16


# ---------------------------------------------------------------- building blocks

def rng(name):
    return np.random.default_rng(sum(ord(c) * (i + 7) for i, c in enumerate(name)))


def piece_rng(name, k, layout):
    """Chance for one brick or board. A piece cut by the edge of the texture looks the same in every painting of
    a finish, because its other half may come from a different one."""
    x, y, w, h = layout[k]
    whole = x + w <= N and y + h <= N
    return rng(f"{name if whole else name.removesuffix('_2').removesuffix('_3')} piece {k}")


def field(r, sx, sy=None):
    """Tileable soft noise with the given blur along x and y, normalised to a spread of 1."""
    sy = sx if sy is None else sy
    fy, fx = np.fft.fftfreq(N)[:, None], np.fft.fftfreq(N)[None]
    a = np.fft.ifft2(np.fft.fft2(r.standard_normal((N, N))) * np.exp(-2 * np.pi ** 2 * ((fx * sx) ** 2 + (fy * sy) ** 2))).real
    return (a - a.mean()) / a.std()


def fractal(r, size=8, octaves=4):
    a = sum(field(r, size / 2 ** i) / 1.7 ** i for i in range(octaves))
    return a / a.std()


def ramp(v, *colors):
    """Maps 0..1 onto a run of colours."""
    c = np.array(colors, float)
    p = np.clip(v, 0, 1) * (len(c) - 1)
    i = np.minimum(p.astype(int), len(c) - 2)
    return c[i] + (c[i + 1] - c[i]) * (p - i)[..., None]


def tint(color, v):
    return np.ones((N, N, 3)) * np.array(color, float) * v[..., None]


def blur(a, n=2):
    for _ in range(n):
        a = (a + np.roll(a, 1, 0) + np.roll(a, -1, 0) + np.roll(a, 1, 1) + np.roll(a, -1, 1)) / 5
    return a


def lit(color, height, bump=.2, shadow=.35):
    """Edges facing up and left catch light, the others fall into shade, and hollows go darker."""
    down, right = height - np.roll(height, 1, 0), height - np.roll(height, 1, 1)
    light = 1 + bump * np.clip(down, -1, 1) + bump * .6 * np.clip(right, -1, 1)
    hollow = np.clip(blur(height, 3) - height, 0, 1)
    return color * (light * (1 - shadow * hollow))[..., None]


def cells(layout, radius=2, edge=2):
    """For each pixel: which cell it is in (-1 for joints), and a height rounded off toward the cell's edge."""
    index, height = np.full((N, N), -1), np.zeros((N, N))
    for k, (x, y, w, h) in enumerate(layout):
        i, j = np.meshgrid(np.arange(w), np.arange(h))
        dx, dy = np.minimum(i, w - 1 - i) + .5, np.minimum(j, h - 1 - j) + .5
        d = np.where((dx < radius) & (dy < radius), radius - np.hypot(radius - dx, radius - dy), np.minimum(dx, dy))
        on = d > 0
        yy, xx = (y + j) % N, (x + i) % N
        index[yy[on], xx[on]] = k
        height[yy[on], xx[on]] = np.clip(d[on] / edge, 0, 1) * .5 + .5
    return index, height


def pebbles(r, count):
    """Voronoi cells: index of the nearest point, and how far inside its cell a pixel is."""
    pts = r.random((count, 2)) * N
    yy, xx = np.mgrid[0:N, 0:N] + .5
    dy, dx = np.abs(yy[..., None] - pts[:, 0]), np.abs(xx[..., None] - pts[:, 1])
    d = np.hypot(np.minimum(dy, N - dy), np.minimum(dx, N - dx))
    near = np.sort(d, 2)
    return d.argmin(2), near[..., 1] - near[..., 0]


# ---------------------------------------------------------------- materials

def wood(name, dark, light, knots=0, contrast=1.0, vertical=False, rings=5):
    """Growth rings bent around knots, with fine pores along the grain."""
    r = rng(name)
    yy, xx = np.mgrid[0:N, 0:N].astype(float)
    warp = field(r, 22, 5) * 2.2
    centre = np.zeros((N, N))
    for _ in range(knots):
        cy, cx, s = r.uniform(8, N - 8), r.uniform(8, N - 8), r.uniform(1.6, 2.8)
        dy, dx = (yy - cy + N / 2) % N - N / 2, (xx - cx + N / 2) % N - N / 2
        warp += np.sign(dy + 1e-9) * 7 * np.exp(-(dx / (s * 4)) ** 2 - (dy / (s * 2.4)) ** 2)
        centre = np.maximum(centre, np.clip(1.4 - np.hypot(dx / 1.5, dy) / s, 0, 1))
    ring = .5 + .5 * np.sin((yy + warp) / N * 2 * np.pi * rings + field(r, 26, 3) * .8)
    v = .5 + contrast * (.2 * (ring - .5) + .13 * field(r, 24, 1.1) + .05 * field(r, 7, .5))
    v -= np.clip(field(r, 5, .4) - 1.7, 0, 1) * .3 * contrast + centre * .75
    a = ramp(v, np.array(dark) * .72, dark, light, np.minimum(np.array(light) * 1.07, 255))
    return a.transpose(1, 0, 2) if vertical else a


def boards(name, dark, light, size, vertical=False, joints=False, groove=.45, vary=.08, contrast=.9, knots=1, bevel=.16):
    """Boards laid side by side along the grain, each cut from different wood."""
    a, height = np.zeros((N, N, 3)), np.ones((N, N))
    for k in range(0, N, size):
        # Rows alternate between a joint on the edge of the texture and boards that run across it.
        crossing = k // size % 2 == 1
        r = piece_rng(name, 0, [(0, 0, N + crossing, N)] if joints else [(0, 0, N, N)])
        tone = 1 + r.normal(0, vary, N // size + 1)
        a[k:k + size] = wood(f"{name}{k}", dark, light, knots, contrast)[k:k + size] * tone[k // size]
        height[k + size - 1] = 0
        if joints:
            x = int(rng(f"{name}{k}").integers(22, 42)) if not crossing else int(rng(f"{name}{k}").integers(4, N - 4))
            height[k:k + size, x] = 0
            if not crossing:
                height[k:k + size, 0] = 0
                a[k:k + size, x:] *= 1 + rng(f"{name}{k}").normal(0, vary)
    a = lit(a, height, bevel, 0)
    a[height == 0] *= groove
    return a.transpose(1, 0, 2) if vertical else a


def masonry(name, layout, colors, mortar, radius=3, rough=.07, pits=1.9, joint_noise=.06, variation=.05):
    r = rng(name)
    index, height = cells(layout, radius)
    pick = np.array([np.array(colors[int(p.integers(len(colors)))], float) * (1 + p.normal(0, variation))
                     for p in (piece_rng(name, k, layout) for k in range(len(layout)))])
    mottle = fractal(r, 7, 4)
    a = pick[index] * (1 + rough * mottle + .035 * r.standard_normal((N, N)))[..., None]
    grit = tint(mortar, 1 + joint_noise * r.standard_normal((N, N)) + .04 * field(r, 3))
    surface = height + .12 * mottle * (index >= 0)
    hole = (field(r, .8) > pits) & (index >= 0) & (height > .9)
    a = np.where((index >= 0)[..., None], a, grit)
    surface[hole] -= .5
    return lit(a, surface, .3, .55)


def siding(name, color):
    r = rng(name)
    y = np.arange(N) % LAP
    emboss = field(r, 16, .8) * .016 + field(r, 5, .5) * .009
    shade = 1.03 - .05 * y / LAP
    shade = np.where(y < 3, shade * np.array([.7, .84, .94] + [1] * 13)[y], shade)
    shade = np.where(y == LAP - 1, 1.1, shade)
    return tint(color, shade[:, None] * (1 + emboss))


def shingles(name, layout, colors, granules=.09, grain=0, butt=2, gap=.45, fade=.2):
    """Overlapping courses: each piece has its own colour, a shadow from the one above and a worn lower edge."""
    r = rng(name)
    a = np.zeros((N, N, 3))
    streak = field(r, .7, 12)
    speck = r.standard_normal((N, N)) * granules + field(r, 1.2) * granules * .5
    for k, (x, y, w, h) in enumerate(layout):
        p = piece_rng(name, k, layout)
        color = np.array(colors[int(p.integers(len(colors)))], float) * (1 + p.normal(0, .05))
        short = int(p.integers(0, butt + 1))
        shift = int(p.integers(N))
        for j in range(h):
            down = 1.08 - fade * (1 - j / h) if j > 2 else (.5, .66, .82)[j]
            if j >= h - 1 - short:
                down = .5 if j > h - 1 - short else 1.16
            for i in range(-1, w + 1):
                yy, xx = (y + j) % N, (x + i) % N
                side = gap if i in (-1, w) else 1.1 if i == 0 else .9 if i == w - 1 else 1
                a[yy, xx] = color * down * side * (1 + speck[yy, xx] + grain * streak[(yy + shift) % N, xx])
    return a


def tabs(w, h):
    return [(x + (y // h % 2) * w // 2, y, w - 1, h) for y in range(0, N, h) for x in range(0, N, w)]


def osb(name):
    """Hundreds of overlapping wood strands, each a little lighter or darker and casting an edge."""
    r = rng(name)
    a = tint((186, 146, 92), 1 + .05 * field(r, 3))
    yy, xx = np.mgrid[0:N, 0:N] + .5
    for _ in range(330):
        cy, cx, t, l, w = r.uniform(0, N), r.uniform(0, N), r.normal(0, .75), r.uniform(5, 14), r.uniform(1.2, 3.4)
        dy, dx = (yy - cy + N / 2) % N - N / 2, (xx - cx + N / 2) % N - N / 2
        u, v = dx * np.cos(t) + dy * np.sin(t), dy * np.cos(t) - dx * np.sin(t)
        on = (np.abs(u) < l) & (np.abs(v) < w)
        c = np.array((206, 166, 108)) * r.uniform(.76, 1.16) * np.array((1, r.uniform(.95, 1.02), r.uniform(.86, 1.04)))
        grain = 1 + .06 * np.sin(v * 2.6 + r.uniform(0, 6))
        edge = np.where(v > w - .9, .8, np.where(v < -w + .9, 1.09, 1))
        a[on] = (c * (grain * edge)[..., None])[on]
    return a


def carpet(name, color):
    r = rng(name)
    tuft = field(r, .9)
    return lit(tint(color, 1 + .05 * fractal(r, 10, 2) + .05 * r.standard_normal((N, N))), tuft * .45, .3, .5)


def screws(a, points, dimple=True):
    for x, y in points:
        if dimple:
            a[y - 1:y + 2, x - 1:x + 2] *= .93
        a[y, x] = (104, 106, 110)
        a[y - 1, x] *= 1.04
    return a


def drywall_screws():
    return [(x, y) for x in (16, 48) for y in (8, 32, 56)]


def paint(name, color):
    """Roller stipple, faint enough to read as flat paint from across the room."""
    r = rng(name)
    return lit(tint(color, 1 + .006 * fractal(r, 14, 2)), field(r, .8) * .14, .16, .1)


def floral():
    r = rng("wp")
    a = tint((226, 218, 200), 1 + .012 * field(r, .5, 9))
    yy, xx = np.mgrid[0:N, 0:N] + .5

    def leaf(cy, cx, t, l, w, color):
        dy, dx = (yy - cy + N / 2) % N - N / 2, (xx - cx + N / 2) % N - N / 2
        u, v = dx * np.cos(t) + dy * np.sin(t), dy * np.cos(t) - dx * np.sin(t)
        on = (u / l) ** 2 + (v / w) ** 2 < 1
        a[on] = np.array(color) * (1.06 - .14 * (v[on] > 0) - .08 * (np.abs(v[on]) < .5))[:, None]

    for cx, cy in ((16, 20), (48, 52)):
        for k in range(-13, 16):
            a[(cy + k) % N, (cx + round(1.6 * np.sin(k / 4))) % N] = (128, 142, 116)
        for i, k in enumerate((-8, -3, 3, 8, 13)):
            s = 1 if i % 2 else -1
            leaf(cy + k - 1, cx + s * 5, -s * .55, 4.6, 1.9, (150, 166, 134) if i % 3 else (134, 152, 122))
        for t in np.arange(5) / 5 * 2 * np.pi:
            leaf(cy - 14 + 2.6 * np.sin(t), cx + 2.6 * np.cos(t), t, 2.6, 1.8, (196, 128, 118))
        leaf(cy - 14, cx, 0, 1.4, 1.4, (232, 200, 140))
    for cx, cy in ((48, 20), (16, 52)):
        leaf(cy, cx, .7, 2.4, 1.1, (150, 166, 134))
        leaf(cy, cx, -.8, 2.4, 1.1, (196, 150, 140))
    return a


# Finishes that would show an obvious repeat get three paintings, which the game picks between by position.
VARIED = {
    "cedar_shingle": lambda n: shingles(n, SHAKE, [(178, 120, 74), (158, 104, 62), (192, 136, 88), (144, 96, 60), (168, 118, 82)], .03, .11, 2),
    "red_brick": lambda n: masonry(n, BRICK, [(164, 80, 60), (146, 66, 51), (178, 95, 70), (126, 60, 50), (156, 74, 58)], (186, 178, 166), 2.5),
    "stone_veneer": lambda n: masonry(n, STONE, [(160, 153, 142), (136, 131, 125), (180, 166, 146), (122, 122, 122), (150, 138, 122)], (118, 113, 106), 4, .13),
    "oak_hardwood": lambda n: boards(n, (164, 112, 62), (208, 158, 98), 16, joints=True, groove=.42, vary=.07, contrast=1.05, bevel=.1),
    "walnut_hardwood": lambda n: boards(n, (76, 48, 32), (126, 86, 58), 16, joints=True, groove=.42, vary=.09, contrast=1.1, bevel=.12),
    "charcoal_shingle": lambda n: shingles(n, tabs(16, 16), [(68, 70, 75), (82, 84, 89), (58, 60, 65), (74, 74, 78)], .15, 0, 0),
    "brown_shingle": lambda n: shingles(n, tabs(16, 16), [(112, 86, 66), (128, 99, 75), (94, 71, 55), (104, 84, 70)], .13, 0, 0),
    "slate": lambda n: shingles(n, tabs(32, 16), [(90, 100, 112), (78, 88, 100), (104, 110, 118), (94, 94, 106), (86, 98, 100)], .05, .03, 1, fade=.12),
    "cedar_shake": lambda n: shingles(n, SHAKE, [(156, 126, 94), (138, 110, 82), (172, 141, 107), (126, 106, 86)], .04, .15, 3),
}
EXTRAS = ("_2", "_3")


def make(paints):
    """Every block texture except doors, by name."""
    t = {name + extra: painter(name + extra) for name, painter in VARIED.items() for extra in ("", *EXTRAS)}
    LUMBER = (196, 152, 96), (226, 190, 134)
    t["lumber"] = wood("lumber", *LUMBER, knots=1)
    t["lumber_vertical"] = wood("lumber v", *LUMBER, knots=1, vertical=True)
    yy, xx = np.mgrid[0:N, 0:N] + .5
    rings = np.sin(np.hypot(yy % 32 - 40, xx % 32 - 14) * 1.5 + field(rng("end"), 4) * .5)
    t["lumber_end"] = ramp(.55 + .22 * rings + .07 * field(rng("end2"), .6), (150, 106, 62), (196, 150, 96), (222, 184, 130))
    galv = lambda name: tint((178, 184, 189), 1 + .03 * rng(name).standard_normal(26)[pebbles(rng(name), 26)[0]] + .012 * field(rng(name), 14, .6))
    t["steel"] = galv("steel")
    t["steel_vertical"] = galv("steel").transpose(1, 0, 2)
    # Studs have a punched hole for wires and pipes.
    t["steel_web"] = t["steel_vertical"].copy()
    inside = np.maximum(np.abs(xx - 32) / 7, np.abs(yy - 32) / 13)
    t["steel_web"][inside < 1.25] *= 1.1
    t["steel_web"][inside < 1] = (62, 65, 70)
    r = rng("beam")
    t["steel_beam"] = lit(tint((124, 62, 48), 1 + .07 * fractal(r, 9, 4) + .03 * r.standard_normal((N, N))), field(r, 1) * .15, .25, .2)
    t["lvl_side"] = wood("lvl", (176, 128, 74), (212, 168, 110), 0, 1.15, rings=7)
    ply = np.repeat(rng("ply").uniform(.72, 1.1, N // 4), 4)[:, None] * np.ones((1, N))
    ply[::4] *= .7
    t["lvl_end"] = wood("lvl end", (166, 120, 70), (204, 160, 104), 0, .5) * ply[..., None]

    # Insulation
    r = rng("fg")
    fluff = fractal(r, 7, 4)
    t["fiberglass"] = lit(ramp(.5 + .13 * fluff + .05 * field(r, 2, .8), (204, 108, 134), (238, 152, 174), (250, 198, 211)), fluff * .55 + field(r, 1.5, .8) * .14, .22, .5)
    r = rng("mw")
    fibre = field(r, 4, .5) + field(r, 1.5, .7)
    t["mineral_wool"] = lit(ramp(.5 + .1 * fibre + .08 * fractal(r, 9, 3), (108, 104, 80), (150, 144, 113), (180, 174, 142)), field(r, 4, 1) * .4, .25, .5)
    r = rng("sf")
    bubble = blur(np.sqrt(np.clip(pebbles(r, 30)[1] / 11, 0, 1)), 5) + .06 * field(r, 1.5)
    t["spray_foam"] = lit(ramp(.2 + .8 * bubble, (206, 182, 118), (234, 216, 158), (246, 236, 196)), bubble * 2.4, .3, .5)

    # Interior
    r = rng("dw")
    board = tint((204, 202, 194), 1 + .008 * r.standard_normal((N, N)) + .01 * field(r, 9, 2))
    t["drywall"] = screws(board.copy(), drywall_screws())
    for s in (np.s_[:, 0], np.s_[0, :]):
        t["drywall"][s] *= .72
    for s in (np.s_[:, 1], np.s_[1, :], np.s_[:, -1], np.s_[-1, :]):
        t["drywall"][s] *= .9
    r = rng("dwb")
    t["drywall_back"] = tint((166, 150, 128), 1 + .03 * field(r, 6, .6) + .02 * r.standard_normal((N, N)))
    # Mud is feathered: thick over the tape and the screws, thinning to nothing.
    r = rng("mud")
    edge = np.minimum(np.minimum(xx, N - xx), np.minimum(yy, N - yy))
    mud = np.clip((9 + 1.6 * field(r, 4) - edge) / 4, 0, 1)
    for x, y in drywall_screws():
        mud = np.maximum(mud, np.clip((4.6 + field(r, 2) * .5 - np.hypot(xx - x, yy - y)) / 2, 0, 1))
    sweep = 1 + .014 * field(r, 9, 1) + .008 * r.standard_normal((N, N))
    t["taped"] = board * (1 - mud[..., None]) + tint((241, 240, 234), sweep) * mud[..., None]
    t["taped"][np.abs(edge - 4) < .6] *= .985
    for c, rgb in paints.items():
        t[c + "_paint"] = paint(c, rgb)
    t["wallpaper"] = floral()
    white = (224, 221, 212), (242, 240, 233)
    t["shiplap"] = boards("ship", *white, BOARD, groove=.5, vary=.012, contrast=.45, knots=0, bevel=.07)
    wc = tint((238, 236, 230), 1 + .006 * field(rng("wc"), .6, 8))
    height = np.full((N, N), .5)
    height[:7] = 1
    height[56:] = .8
    for x in (7, 39):
        height[13:50, x:x + 18] = .1
        height[17:46, x + 4:x + 14] = .7
    t["wainscoting"] = lit(wc, height, .28, .35)
    t["wood_paneling"] = boards("panel", (104, 62, 34), (158, 104, 62), BOARD, True, groove=.4, vary=.07, contrast=1.2, bevel=.2)
    r = rng("subway")
    index, height = cells(SUBWAY, 1.5, 2)
    glaze = (.965 + .035 * rng("glaze").random(len(SUBWAY)))[index] * (1.02 - .05 * (yy % 16) / 16) + .006 * field(r, 5)
    t["subway_tile"] = lit(np.where((index >= 0)[..., None], tint((244, 245, 242), glaze), tint((176, 174, 168), 1 + .04 * r.standard_normal((N, N)))), height, .16, .3)
    r = rng("pc")
    lump = np.clip(field(r, 1.3) + .4, 0, 2)
    t["popcorn"] = lit(tint((236, 234, 228), 1 + .01 * field(r, 3)), lump, .22, .3)
    t["beadboard"] = boards("bead", *white, 8, True, groove=.62, vary=.008, contrast=.35, knots=0, bevel=.1)

    # Exterior
    t["sheathing"] = osb("osb")
    r = rng("wrap")
    t["wrapped"] = lit(tint((233, 237, 241), 1 + .012 * field(r, .5, .5)), field(r, 7, 3) * .5 + field(r, 2, 6) * .25, .12, .2)
    for x, y in ((6, 12), (38, 44)):
        for k in range(8):
            t["wrapped"][y + k, x + 8 - k:x + 9 + k] = (88, 126, 176)
        t["wrapped"][y + 8:y + 14, x + 5:x + 12] = (88, 126, 176)
        for k, w in ((18, 17), (21, 12)):
            t["wrapped"][(y + k) % N, x:x + w] = (150, 172, 202)
    t["white_siding"] = siding("ws", (238, 239, 236))
    t["gray_siding"] = siding("gs", (146, 153, 159))
    t["blue_siding"] = siding("bs", (94, 121, 148))
    bb = wood("bb", (208, 205, 196), (232, 230, 223), 0, .5, True)
    height = np.zeros((N, N))
    for x, w in BATTENS:
        height[:, x:x + w] = 1
    t["board_batten"] = lit(bb, height, .22, .5)
    r = rng("st")
    t["stucco"] = lit(tint((224, 210, 184), 1 + .02 * fractal(r, 14, 3)), field(r, 1.1) * .4 + field(r, 3) * .3, .22, .35)

    # Floors
    t["subfloor"] = screws(wood("ply", (192, 154, 102), (222, 188, 138), 2, .85, rings=3), [(8, y) for y in (12, 44)] + [(40, y) for y in (12, 44)], False)
    for s, f in ((np.s_[0, :], .6), (np.s_[:, 0], .6), (np.s_[1, :], .9), (np.s_[:, 1], .9)):
        t["subfloor"][s] *= f
    t["gray_carpet"] = carpet("gc", (146, 146, 151))
    t["beige_carpet"] = carpet("bc", (208, 193, 166))
    t["ceramic_tile"] = masonry("ct", TILE, [(208, 198, 182), (202, 191, 174), (214, 204, 188)], (150, 144, 136), 2, .035, 9, variation=.015)
    r = rng("mt")
    index, height = cells(TILE, 1, 1.5)
    vein = np.abs(fractal(r, 12, 4) + np.roll(field(r, 9), 11, 1) * .4)
    marble = ramp(np.clip(vein * 2.6, 0, 1) * .6 + np.clip(.4 + .1 * fractal(r, 16, 2), 0, .4), (158, 160, 166), (214, 215, 218), (240, 240, 241))
    t["marble_tile"] = lit(np.where((index >= 0)[..., None], marble, tint((190, 190, 192), np.ones((N, N)))), height, .12, .25)

    # Roof
    r = rng("ul")
    t["underlayment"] = tint((62, 64, 68), 1 + .06 * r.standard_normal((N, N)) + .03 * field(r, 9, 2))
    for y in (20, 52):
        t["underlayment"][y:y + 2] = tint((116, 118, 122), 1 + .1 * r.standard_normal((N, N)))[:2]
    r = rng("ss")
    t["standing_seam"] = tint((92, 105, 114), 1 + .02 * field(r, .5, 18) + .03 * field(r, 10))
    for x in (0, 32):
        for k, f in enumerate((1.3, 1.45, 1.2, .62, .8, .92)):
            t["standing_seam"][:, x + k] *= f
    clay = shingles("cl", [(x, y, 15, 32) for y in (0, 32) for x in range(0, N, 16)], [(188, 100, 64), (204, 116, 76), (170, 88, 58), (194, 108, 74)], .05, 0, 0)
    t["clay_tile"] = clay * (.8 + .34 * np.sin((np.arange(N) % 16 + .5) / 16 * np.pi))[None, :, None]
    under = t["sheathing"] * .82
    for x in (12, 44):
        under[:, x:x + 8] = t["lumber_vertical"][:, x:x + 8] * .95
        under[:, x + 8:x + 11] *= np.array([.55, .7, .86])[None, :, None]
        under[:, x - 1] *= .7
    t["roof_underside"] = under

    # Foundation
    r = rng("cg")
    index, depth = pebbles(r, 150)
    tone = r.uniform(.72, 1.18, 150)[index][..., None] * np.array([(146, 139, 130), (128, 124, 119), (158, 146, 128)])[r.integers(0, 3, 150)][index]
    t["compacted_gravel"] = lit(tone * (1 + .05 * r.standard_normal((N, N)))[..., None], np.sqrt(np.clip(depth / 4, 0, 1)), .3, .6)

    def concrete(name, color):
        r = rng(name)
        a = tint(color, 1 + .035 * fractal(r, 14, 4) + .014 * r.standard_normal((N, N)))
        hole = field(r, .7) > 2.6
        a[hole] *= .68
        a[np.roll(hole, 1, 0) & ~hole] *= 1.06
        a[N - 1] *= .88
        a[0] *= 1.05
        return a

    t["concrete"] = concrete("con", (174, 173, 168))
    t["concrete_reinforced"] = concrete("conr", (156, 157, 155))
    for name in ("concrete", "concrete_reinforced"):
        for x in (12, 52):
            d = np.hypot(xx - x, yy - 32)
            t[name][d < 2.2] *= .5
            t[name][(d >= 2.2) & (d < 3.4)] *= .86
    r = rng("wet")
    t["wet_concrete"] = lit(tint((112, 112, 110), 1 + .05 * fractal(r, 10, 3)), field(r, 5, 2) * .5, .25, .3)
    t["cinder_block"] = masonry("cmu", CMU, [(160, 159, 155), (152, 151, 147)], (126, 125, 121), 1.5, .05, 1.35, variation=.02)
    r = rng("cmut")
    cap = tint((156, 155, 151), 1 + .05 * fractal(r, 5, 3) + .04 * r.standard_normal((N, N)))
    hole = np.zeros((N, N))
    for x in (8, 36):
        hole[16:48, x:x + 20] = 1
    t["cinder_block_top"] = lit(np.where(hole[..., None] > 0, cap * .32, cap), 1 - hole, .3, .5)
    r = rng("dp")
    t["damp_proofing"] = lit(tint((40, 40, 44), 1 + .08 * fractal(r, 8, 3)), field(r, 9, 1.3) * .6, .4, .3)
    t["formwork"] = boards("fw", (170, 128, 78), (212, 172, 118), 32, groove=.4, contrast=1.0)
    r = rng("rbr")
    t["rebar"] = tint((130, 80, 58), 1 + .13 * field(r, 1.5) + .06 * r.standard_normal((N, N)))
    t["rebar"][::4] *= 1.25
    t["rebar"][2::4] *= .7

    # Openings
    # Soffit: every other panel has rows of slots that let the attic breathe.
    t["white_soffit"] = boards("soffit", (226, 227, 226), (242, 243, 242), BOARD, groove=.5, vary=.008, contrast=.2, knots=0, bevel=.07)
    for y in range(BOARD, N, 2 * BOARD):
        for row in (3, 6, 9, 12):
            for x in range(1, N, 6):
                t["white_soffit"][y + row, x:x + 4] = (92, 94, 98)
                t["white_soffit"][y + row + 1, x:x + 4] = (250, 250, 249)
    t["wood_soffit"] = boards("wood soffit", (150, 98, 54), (204, 150, 94), BOARD, groove=.42, vary=.07, contrast=1.1, bevel=.18)
    t["vinyl"] = tint((242, 243, 243), 1 + .006 * field(rng("vn"), .6, 8))
    t["brass"] = ramp(.55 + .1 * field(rng("brass"), 2), (150, 118, 58), (206, 172, 98), (240, 214, 150))
    glass = np.zeros((N, N, 4))
    glass[..., :3] = (206, 226, 236)
    glass[..., 3] = 26
    sheen = (xx + yy) % N
    glass[(np.abs(sheen - 30) < 5) | (np.abs(sheen - 42) < 1.6), 3] = 58
    t["glass"] = glass
    return t


def doors():
    """Front view of each door as one 64x128 picture: flat stiles and rails, sunken panels with raised fields."""
    out = {}
    for name, rgb in (("interior_door", (240, 239, 234)), ("entry_door", (128, 40, 36))):
        r = rng(name)
        a = np.ones((2 * N, N, 3)) * np.array(rgb, float)
        a *= 1 + .01 * np.concatenate([field(r, .6, 9), field(r, .6, 9)])[..., None]
        height = np.ones((2 * N, N))
        for x, y, w, h in door_panels(name):
            height[y:y + h, x:x + w] = .2
            if (name, y) != ("entry_door", 10):
                height[y + 4:y + h - 4, x + 4:x + w - 4] = .7
        down, right = height - np.roll(height, 1, 0), height - np.roll(height, 1, 1)
        a *= (1 + .3 * down + .2 * right)[..., None]
        for s in (np.s_[0], np.s_[-1], np.s_[:, 0], np.s_[:, -1]):
            a[s] *= .8
        out[name] = a
    return out


def door_panels(name):
    """Panels as (x, y, width, height). The upper pair of the entry door is glass."""
    return [(x, y, 20, h) for x in (9, 35) for y, h in ((10, 46), (72, 46))]
