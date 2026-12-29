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
# The upright joints straddle the edge of the texture, so that both ends of a wall look the same.
CMU = [(1, 0, 62, 30), (33, 32, 62, 30)]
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


def cinder(name, layout, coat=None):
    """Dry-cast concrete: coarse grains with open pores between them, and mortar struck smooth. A coat of tar hides all
    but the shape."""
    r = rng(name)
    index, height = cells(layout, 1.5)
    tone = np.array([1 + p.normal(0, .035) for p in (piece_rng(name, k, layout) for k in range(len(layout)))])
    grain = 1 + .035 * r.standard_normal((N, N)) + .03 * field(r, .8) + .015 * field(r, 3)
    pore = r.random((N, N))
    grain = np.where(pore < .07, grain * .84, np.where(pore > .96, grain * 1.07, grain))
    grain[field(r, .7) > 2.4] *= .74
    block = tint((165, 164, 160), grain * tone[index])
    mortar = tint((150, 148, 143), 1 + .025 * r.standard_normal((N, N)) + .02 * field(r, 2))
    if coat is not None:
        return lit(coat, height + .25 * (grain - 1), .35, .4)
    return lit(np.where((index >= 0)[..., None], block, mortar), height, .16, .5)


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


def decking(name, dark, light, contrast=1.0, vary=.06):
    """Three boards to a block with open joints between them, each held by a pair of screws at every joist."""
    a, height = np.zeros((N, N, 3)), np.ones((N, N))
    for k, (y, h) in enumerate(((0, 21), (21, 21), (42, 22))):
        a[y:y + h] = wood(f"{name}{k}", dark, light, 1 if contrast > .5 else 0, contrast)[y:y + h] * (1 + rng(f"{name} tone {k}").normal(0, vary))
        height[y + h - 2:y + h] = 0
        height[y + h - 3] = height[y] = .6
    a = lit(a, height, .2, 0)
    a[height == 0] *= .22
    for y in (0, 21, 42):
        for x in (15, 47):
            for dy in (5, 14):
                a[y + dy, x] = np.array((86, 82, 76)) if contrast > .5 else a[y + dy, x] * .8
    return a


def lattice(name, color):
    """Slats that cross at right angles. What lies between them is clear."""
    r = rng(name)
    yy, xx = np.mgrid[0:N, 0:N] + .5
    a = np.zeros((N, N, 4))
    a[..., :3] = np.array(color, float) * .8
    for turn, tone in ((xx - yy, .88), (xx + yy, 1.0)):
        at = turn % 16
        slat = at < 7
        light = tone * np.where(at < 1, 1.08, np.where(at > 6, .74, 1)) * (1 + .03 * field(r, 3))
        a[slat, :3] = (np.array(color, float) * light[..., None])[slat]
        a[slat, 3] = 255
    return a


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


def satin(name, color):
    """Paint on a cabinet: brushed on, and smoother than on a wall."""
    r = rng(name)
    return tint(color, 1 + .008 * field(r, 12, .7) + .004 * field(r, 9))


def granite(name, *colors):
    """Crystals of the first two colours with a few of the others in between."""
    r = rng(name)
    index, _ = pebbles(r, 900)
    pick = r.choice(4, 900, p=(.42, .3, .18, .1))
    stone = np.array(colors, float)[pick][index] * (.94 + .12 * r.random(900))[index][..., None]
    return stone * (1 + .04 * fractal(r, 12, 3))[..., None]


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
    "cinder_block": lambda n: cinder(n, CMU),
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
        t[f"cabinet_{c}_paint"] = satin(c, rgb)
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
    # Treads and handrails are single planed boards.
    t["oak_tread"] = wood("oak tread", (166, 114, 64), (208, 158, 98), 0, .8, rings=4)
    t["walnut_tread"] = wood("walnut tread", (78, 50, 33), (124, 84, 56), 0, .85, rings=4)
    # Outdoors: pressure-treated pine keeps a green tinge, and the composite is moulded, so its grain is faint.
    for n, dark, light, contrast in (("treated", (156, 136, 98), (194, 175, 132), .9), ("cedar", (148, 94, 60), (192, 136, 92), 1.0), ("composite", (122, 121, 121), (154, 152, 150), .45)):
        t[n + "_decking"] = decking(n + " decking", dark, light, contrast, .06 if contrast > .5 else .012)
        t[n + "_lumber"] = wood(n + " lumber", dark, light, 0, contrast * .9, rings=4)
    t["white_lattice"] = lattice("white lattice", (240, 241, 240))
    t["cedar_lattice"] = lattice("cedar lattice", (184, 122, 78))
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
    t["cinder_block_top"] = cinder("cmu top", [(1, 0, 62, 64)])
    # The walls of the cores, which get no light at the bottom.
    depth = np.arange(N) / N
    t["cinder_block_core"] = cinder("cmu core", [(0, 0, 64, 31), (0, 32, 64, 31)]) * (.1 + .75 * (1 - depth) ** 1.7)[:, None, None]
    r = rng("dp")
    t["damp_proofing"] = lit(tint((40, 40, 44), 1 + .08 * fractal(r, 8, 3)), field(r, 9, 1.3) * .6, .4, .3)
    t["cinder_block_sealed"] = cinder("cinder_block", CMU, t["damp_proofing"])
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


CABLES = {"yellow": (232, 190, 44), "red": (196, 50, 42), "blue": (46, 104, 188), "white": (232, 231, 224)}


# The burners of the stove, as the place of the middle and the radius in sixteenths of a block. StoveBlock and StoveRenderer have the same.
BURNERS = [(4.3, 4.4, 2.5), (4.3, 10.7, 3), (11.7, 4.4, 3), (11.7, 10.7, 2.5)]


def rounded(x, y, w, h, r):
    """1 inside a rounded rectangle, soft at its rim."""
    yy, xx = np.mgrid[0:N, 0:N] + .5
    dx, dy = np.abs(xx - x - w / 2) - w / 2 + r, np.abs(yy - y - h / 2) - h / 2 + r
    d = np.hypot(np.maximum(dx, 0), np.maximum(dy, 0)) + np.minimum(np.maximum(dx, dy), 0) - r
    return np.clip(.5 - d, 0, 1)[..., None]


def paste(a, color, mask):
    a[:] = a * (1 - mask) + np.array(color, float) * mask


def hearths(paints):
    """Fireplaces and chimneys: painted brick, the inside of the firebox, the flue and the stones in front."""
    t = {}
    yy, xx = np.mgrid[0:N, 0:N] + .5
    for c, rgb in paints.items():
        color = np.array(rgb, float)
        t[f"painted_brick_{c}"] = masonry(f"painted brick {c}", BRICK, [color, color * .985, color * 1.012], color * .93, 2.5, .022, 2.6, .012, .008)
    # Firebrick is pale and laid with thin joints. Smoke has darkened it, most of all near the top.
    r = rng("firebrick")
    fire = running_bond(32, 16, 1)
    clean = masonry("firebrick", fire, [(204, 178, 136), (190, 160, 118), (214, 190, 150), (198, 166, 128)], (150, 134, 110), 1.5, .06, 2.1)
    smoke = np.clip(.62 - .007 * yy + .16 * fractal(r, 11, 3), .12, .85)[..., None]
    t["firebrick"] = clean * (1 - smoke) + np.array((38, 34, 31)) * smoke
    # By the light of the fire: warm, and brightest low down.
    glow = np.clip(.3 + .011 * yy + .05 * field(r, 9), 0, 1)[..., None]
    t["firebrick_lit"] = t["firebrick"] * (1 - .55 * glow) + clean * np.array((1.16, .8, .5)) * .62 * glow
    r = rng("soot")
    t["soot"] = tint((36, 33, 31), 1 + .16 * fractal(r, 8, 4) + .05 * r.standard_normal((N, N)))
    r = rng("embers")
    a = t["embers"] = np.zeros((N, N, 4))
    index, inside = pebbles(r, 420)
    heat = np.clip(r.random(420)[index] * .6 + .24 * field(r, 7) + .1, 0, 1)
    a[..., :3] = ramp(heat, (46, 38, 35), (92, 40, 26), (206, 66, 18), (255, 142, 40), (255, 214, 118)) * np.clip(.6 + inside / 3, 0, 1)[..., None]
    a[..., 3] = 255
    r = rng("flue clay")
    t["flue_clay"] = tint((184, 104, 72), 1 + .05 * fractal(r, 9, 4) + .025 * r.standard_normal((N, N)))
    # The top of a chimney that goes on under something else: a crown of mortar, a clay flue and the hole in it.
    top = np.maximum(np.abs(xx - 32), np.abs(yy - 32))
    r = rng("flue")
    a = t["flue"] = tint((168, 165, 158), 1 + .05 * fractal(r, 8, 4) + .02 * r.standard_normal((N, N)))
    a[top < 15] *= .62
    a[top < 14] = t["flue_clay"][top < 14]
    a[top < 10] = t["soot"][top < 10] * np.clip(.45 + .055 * top[top < 10], 0, 1)[..., None]
    r = rng("crown")
    t["crown"] = lit(tint((172, 169, 162), 1 + .05 * fractal(r, 9, 4) + .025 * r.standard_normal((N, N))), .2 * field(r, 1.2), .18, .2)
    r = rng("limestone")
    t["limestone"] = lit(tint((198, 188, 168), 1 + .045 * fractal(r, 12, 4) + .02 * r.standard_normal((N, N))), .2 * fractal(r, 3, 2), .22, .3)
    # The courses of the hearth are shifted, so that its narrow edge shows brick instead of a joint.
    header = [(x, (y - 6) % N, w, h) for x, y, w, h in running_bond(32, 16, 2)]
    t["brick_hearth"] = masonry("brick hearth", header, [(164, 80, 60), (146, 66, 51), (176, 94, 70), (134, 64, 52), (156, 74, 58)], (178, 170, 158), 2.5)
    r = rng("slate hearth")
    cleft = fractal(r, 16, 4)
    t["slate_hearth"] = lit(ramp(.5 + .13 * cleft + .03 * r.standard_normal((N, N)), (62, 68, 76), (82, 89, 98), (104, 112, 120)), np.round(cleft * 1.6) / 2.4, .13, .25)
    a = t["spark_mesh"] = np.zeros((N, N, 4))
    a[..., :3] = tint((58, 58, 60), 1 + .1 * field(rng("mesh"), 3))
    a[..., 3] = 255 * ((xx.astype(int) % 4 == 1) | (yy.astype(int) % 4 == 1))
    return t


def fixtures():
    """Cables, devices, lights and plumbing. Fronts are painted where the part sits on the block, seen from the front."""
    t = {}
    yy, xx = np.mgrid[0:N, 0:N] + .5
    metal = lambda name, *colors: ramp(.5 + .07 * field(rng(name), .7, 9) + .04 * field(rng(name + " 2"), 5), *colors)
    for name, rgb in CABLES.items():
        # Four pixels are the width of a cable. Every now and then there is print on the jacket.
        round_ = np.array([.8, 1.04, 1.0, .72])[(yy.astype(int)) % 4]
        t[name + "_cable"] = tint(rgb, round_ * (1 - .14 * ((xx.astype(int) % 23 < 9) & (xx.astype(int) % 2 == 0) & (yy.astype(int) % 4 == 1))))
    t["chrome"] = metal("chrome", (164, 170, 178), (218, 222, 227), (252, 253, 254))
    t["black_metal"] = metal("black", (30, 31, 34), (46, 47, 51), (66, 68, 72))
    t["copper_pipe"] = metal("copper", (150, 82, 50), (194, 116, 76), (226, 156, 112))
    t["bronze"] = tint((190, 156, 84), 1 + .05 * fractal(rng("bronze"), 6, 3))
    t["bronze_gutter"] = metal("bronze gutter", (54, 44, 36), (72, 59, 49), (92, 77, 65))
    t["copper_gutter"] = ramp(.5 + .05 * field(rng("copper gutter"), 7) + .02 * field(rng("copper gutter 2"), 1.5), (150, 88, 66), (194, 122, 94), (226, 162, 134))
    t["valve_red"] = metal("valve", (150, 26, 24), (190, 38, 34), (214, 66, 58))
    t["enamel"] = metal("enamel", (124, 129, 133), (146, 151, 155), (160, 165, 169))
    t["box_blue"] = metal("box", (30, 72, 138), (44, 94, 170), (70, 122, 196))

    # An empty box in finished drywall: its rim, a dark inside and the ends of the wires.
    a = t["box_opening"] = t["box_blue"].copy()
    paste(a, (22, 30, 44), rounded(25.2, 23.2, 13.6, 17.6, 1))
    for x, rgb in ((28, (222, 222, 216)), (31, (40, 40, 42)), (34, (196, 120, 70))):
        a[26:36, x:x + 2] = rgb
        a[34:36, x:x + 2] = (206, 128, 82)

    plastic = lambda: tint((243, 241, 234), 1 + .008 * field(rng("plate"), 4))
    a = t["outlet"] = plastic()
    for y in (22, 33):
        paste(a, (196, 193, 184), rounded(26, y, 12, 9.4, 3.4))
        paste(a, (250, 249, 244), rounded(26.6, y + .6, 10.8, 8.2, 3))
        a[y + 2:y + 5, 29] = a[y + 2:y + 5, 34] = (40, 38, 36)
        a[y + 6:y + 8, 31:33] = (58, 55, 52)
    paste(a, (150, 150, 148), rounded(31, 31, 2, 2, 1))
    a = t["light_switch"] = plastic()
    paste(a, (190, 187, 178), rounded(28.5, 26.5, 7, 11, 1))
    paste(a, (120, 117, 110), rounded(29.5, 27.5, 5, 9, 1))
    for y in (22.5, 39.5):
        paste(a, (150, 150, 148), rounded(31, y, 2, 2, 1))

    # Two rows of breakers under the main one, with the list of rooms beside them.
    a = t["breaker_panel"] = t["enamel"].copy()
    paste(a, (52, 54, 58), rounded(15, 9, 34, 48, 1.5))
    for x in (18, 33):
        for y in range(23, 55, 4):
            paste(a, (24, 25, 27), rounded(x, y, 13, 3.4, .6))
            paste(a, (206, 206, 200), rounded(x + (9 if x < 30 else 1), y + .7, 3, 2, .4))
            a[y + 1, x + (2 if x < 30 else 6):x + (7 if x < 30 else 11)] = (128, 130, 132)
    paste(a, (24, 25, 27), rounded(23, 11, 18, 9, 1))
    a[13, 25:28] = a[17, 25:28] = (190, 190, 186)

    # Meter: a white dial with a ring of marks, a red hand and the counter.
    a = t["water_meter"] = t["bronze"].copy()
    paste(a, (70, 54, 30), rounded(24, 25, 16, 14, 6))
    paste(a, (240, 240, 234), rounded(25, 26, 14, 12, 5))
    for k in range(12):
        x, y = 32 + 5.6 * np.sin(k * np.pi / 6), 32 - 4.8 * np.cos(k * np.pi / 6)
        a[int(y), int(x)] = (90, 90, 92)
    a[29:31, 28:36] = (34, 34, 38)
    a[29:31, 29:35:2] = (232, 232, 226)
    for k in range(4):
        a[33 + k // 2, 32 + k] = (200, 40, 36)

    # Lamps, off and on. The recessed one shows its trim ring from below.
    disc = np.hypot(xx - 32, yy - 32)
    for state, middle, rim in (("", (206, 205, 198), (176, 175, 168)), ("_on", (255, 252, 236), (255, 226, 166))):
        t["lamp" + state] = ramp(np.clip(disc / 40, 0, 1) + .02 * field(rng("lamp"), 5), middle, rim)
        a = t["recessed_light" + state] = tint((240, 240, 237), 1 - .1 * (disc > 14.6))
        baffle = ramp(np.clip((disc - 5) / 7, 0, 1), (255, 253, 242), (255, 238, 196)) if state else ramp(np.clip((disc - 5) / 7, 0, 1), middle, (120, 119, 115))
        a[disc < 11.6] = baffle[disc < 11.6]
        a[(disc > 10.6) & (disc < 12)] = (255, 222, 160) if state else (92, 91, 88)
        a = t["lantern" + state] = ramp(np.clip(np.hypot(xx - 32, (yy - 32) * .8) / 14, 0, 1), middle, (246, 178, 84) if state else (140, 142, 138))
    a = t["shower_nozzles"] = t["chrome"] * .82
    for x in range(24, 41, 3):
        for y in range(24, 41, 3):
            a[y, x] = (44, 46, 50)

    # Cabinets, countertops and porcelain
    t["cabinet_inside"] = wood("cabinet inside", (206, 176, 132), (228, 203, 162), 0, .5, rings=3)
    t["butcher_block"] = boards("butcher", (168, 116, 66), (214, 164, 106), 8, joints=True, groove=.78, vary=.075, contrast=.7, knots=0, bevel=.02)
    r = rng("quartz")
    t["white_quartz"] = tint((241, 240, 236), 1 + .008 * fractal(r, 12, 2) - .1 * (field(r, .6) > 2.1) - .05 * (field(r, .8) > 1.7))
    r = rng("marble top")
    veins = np.exp(-(fractal(r, 15, 4) + .5 * np.sin((xx + yy) / N * 2 * np.pi)) ** 2 / .012) * np.clip(.55 + .4 * field(r, 9), 0, 1)
    # The edge of a countertop shows the first rows of the picture, so no strong vein starts there.
    t["marble"] = np.roll(ramp(np.clip(veins + .1 * np.clip(fractal(r, 13, 3), 0, 2), 0, 1), (243, 243, 243), (204, 206, 211), (150, 154, 162)), -40, 0)
    t["brown_granite"] = granite("brown granite", (134, 100, 76), (112, 82, 62), (164, 132, 106), (74, 58, 50))
    t["black_granite"] = granite("black granite", (38, 39, 43), (27, 28, 31), (62, 65, 72), (104, 109, 118))
    r = rng("porcelain")
    t["porcelain"] = tint((247, 247, 245), 1 + .004 * field(r, 9))
    r = rng("stainless")
    t["stainless"] = tint((190, 194, 198), 1 + .022 * field(r, 14, .5) + .012 * field(r, 5))
    # The stove from above: black glass with a gray ring for each burner, and the same burners glowing. See StoveBlock.BURNERS.
    r = rng("black glass")
    t["black_glass"] = tint((20, 21, 25), 1 + .1 * field(r, 9))
    a = t["cooktop"] = tint((26, 27, 31), 1 + .06 * field(r, 9) + .5 * (field(r, .6) > 2.9))
    glow = t["burner_glow"] = np.zeros((N, N, 4))
    for x, y, size in BURNERS:
        d = np.hypot(xx - 4 * x, yy - 4 * y)
        paste(a, (16, 17, 19), np.clip(4 * size - d, 0, 1)[..., None])
        paste(a, (150, 153, 158), np.clip(1.1 - np.abs(d - 4 * size + 1.3), 0, 1)[..., None])
        paste(a, (92, 94, 99), .7 * np.clip(1 - np.abs(d - 2 * size), 0, 1)[..., None])
        coil = .5 + .5 * np.cos((d - 4 * size + 2.6) * 2 * np.pi / 3.2)
        inside = d < 4 * size - 1
        glow[inside, :3] = ramp(np.clip(.2 + .75 * coil, 0, 1), (120, 14, 4), (232, 56, 14), (255, 158, 66))[inside]
        glow[inside, 3] = 255

    # Inside the oven: speckled enamel, dark and in the glow of the heating element, with wire racks.
    r = rng("oven")
    specks = field(r, .6) > 1.9
    t["oven_inside"] = tint((58, 60, 66), 1 + .05 * field(r, 8) + .6 * specks)
    t["oven_hot"] = tint((148, 74, 30), 1 + .1 * field(r, 9) + .25 * specks)
    a = t["oven_rack"] = np.zeros((N, N, 4))
    wires = (xx.astype(int) % 5 == 2) | (np.abs(yy - 9) < 1.1) | (np.abs(yy - 30) < 1.1) | (np.abs(yy - 50) < 1.1)
    a[..., :3] = t["chrome"] * .9
    a[..., 3] = 255 * wires
    a = t["oven_element"] = np.zeros((N, N, 4))
    a[..., :3] = ramp(.6 + .15 * field(r, 3), (226, 60, 14), (255, 128, 40), (255, 200, 110))
    snake = rounded(10, 10, 44, 40, 5) - rounded(12, 12, 40, 36, 3)
    for y in (21, 31, 41):
        snake = np.maximum(snake, rounded(12, y, 40, 2, .5))
    a[..., 3] = 255 * (snake[..., 0] > .5)
    a = t["oven_glass"] = np.zeros((N, N, 4))
    a[..., :3] = ramp(np.clip((xx + yy) / 128 + .03 * field(r, 9), 0, 1), (34, 35, 40), (16, 17, 20))
    a[..., 3] = 150

    # Inside the fridge: white plastic, and the frosted bins and drawers
    r = rng("fridge")
    t["fridge_inside"] = tint((240, 243, 245), 1 + .006 * field(r, 9))
    t["fridge_bin"] = tint((206, 219, 228), 1 + .008 * field(r, 9) + .012 * field(r, 9, .5))

    # Under the range hood: two filters of fine metal mesh, each in a frame with a handle.
    # The top of the buttons picture has a light bulb on the left and a fan on the right. See HoodMesher.
    mesh = .5 + .25 * np.cos((xx + yy) * np.pi / 2) + .25 * np.cos((xx - yy) * np.pi / 2)
    a = t["hood_filter"] = ramp(np.clip(mesh, 0, 1), (92, 95, 99), (150, 154, 158), (196, 200, 204))
    for x in (3.2, 32):
        paste(a, (176, 180, 184), rounded(x, 3.2, 28.8, 32.8, 1) - rounded(x + 1.6, 4.8, 25.6, 29.6, 1))
        paste(a, (120, 124, 128), rounded(x + 9.4, 27, 10, 3, 1.2))
    icons = {11: ("..####..", ".######.", "########", "########", ".######.", "..####..", "..####..", "...##..."),
             43: (".###..#.", ".##..###", "..#..###", "...##...", "...##...", "###..#..", "###..##.", ".#..###.")}
    for state, shine in (("", (112, 118, 126)), ("_on", (143, 230, 255))):
        a = t["hood_buttons" + state] = t["black_glass"].copy()
        for x, rows in icons.items():
            for y, line in enumerate(rows):
                for k, mark in enumerate(line):
                    if mark == "#":
                        a[3 + y, x + k] = shine
    t["display_glow"] = tint((143, 230, 255), np.ones((N, N)))

    # The racks of the dishwasher: gray coated wire, and the pegs that hold plates.
    column, line = xx.astype(int), yy.astype(int)
    for name, wires in (("dish_rack", (column % 5 == 2) | (line % 7 == 3)), ("dish_pegs", column % 5 == 2)):
        a = t[name] = np.zeros((N, N, 4))
        a[..., :3] = tint((168, 173, 181), 1 + .03 * field(rng(name), 3))
        a[..., 3] = 255 * wires

    still = np.zeros((N, N, 4))
    still[..., :3] = ramp(.5 + .16 * fractal(rng("still"), 10, 3), (72, 128, 196), (112, 168, 222), (170, 212, 242))
    still[..., 3] = 120
    t["still_water"] = still

    # Running water, as eight frames that move down by an eighth of the picture each.
    streaks = .5 + .22 * field(rng("stream"), .6, 6)
    water = np.concatenate([ramp(streaks, (104, 156, 214), (168, 206, 240), (236, 247, 255)), 130 + 90 * np.clip(streaks, 0, 1)[..., None]], 2)
    t["water_stream"] = np.concatenate([np.roll(water, 8 * k, 0) for k in range(8)])
    return t


def garage(paints):
    """Garage doors: steel pressed to look like wood, and the planks and boards of a carriage house door. Also what hangs behind them."""
    t = {}
    yy, xx = np.mgrid[0:N, 0:N] + .5
    colors = {"factory_white": (236, 237, 236), **{c + "_paint": rgb for c, rgb in paints.items()}}
    # The same grain for every color, pressed into the sheet.
    r = rng("garage grain")
    grain = .55 * field(r, 15, .7) + .45 * field(r, 9, .5)
    for name, rgb in colors.items():
        dark = np.mean(rgb) < 120
        t["garage_door_" + name] = lit(tint(rgb, 1 + (.02 if dark else .01) * field(r, 20, 1)), grain * .07, .3, .3)
        t["carriage_trim_" + name] = lit(tint(rgb, 1 + .008 * field(r, 20, 2)), grain * .05, .25, .2)
    t["garage_door_walnut_stain"] = lit(wood("garage walnut", (74, 47, 31), (118, 79, 53), 0, .8, rings=6), grain * .05, .2, .2)
    t["carriage_trim_walnut_stain"] = wood("carriage walnut", (70, 44, 29), (112, 75, 50), 0, .8, rings=4)
    seam = xx.astype(int) % 16
    height = np.where(seam == 0, 0, np.where((seam == 1) | (seam == 15), .7, 1.0))
    tone = 1 + rng("garage planks").normal(0, .02, 4)[xx.astype(int) // 16]
    for name in [*colors, "walnut_stain"]:
        a = t["carriage_trim_" + name].transpose(1, 0, 2) * (tone if name != "walnut_stain" else 1 + (tone - 1) * 3)[..., None]
        a = lit(a, height, .16, .1)
        a[seam == 0] *= .62
        t["carriage_planks_" + name] = a
    # The inside of the panels: thin painted steel with two shallow ribs.
    rib = .5 + .5 * np.cos((yy - 20) / 24 * 2 * np.pi)
    t["garage_door_back"] = lit(tint((214, 216, 215), 1 + .008 * field(rng("garage back"), 9, 2)), np.clip(rib * 3 - 1.6, 0, 1) * .5, .22, .2)
    # The steel wire of the springs, wound around the shaft.
    coil = .5 + .5 * np.cos((xx + yy / 8) * 2 * np.pi / 4)
    t["garage_spring"] = ramp(coil, (26, 27, 30), (62, 64, 69), (112, 115, 121))
    return t


def paving():
    """Driveways. The pictures of the surface cover four by four blocks, so that they do not repeat before that. See PavingModel."""
    global N
    t = {}
    r = rng("trowel")
    t["paving_smooth"] = tint((186, 184, 177), 1 + .02 * fractal(r, 12, 3) + .006 * r.standard_normal((N, N)))
    t["paving_joint"] = tint((104, 102, 97), 1 + .04 * field(r, 3))
    r = rng("paving side")
    a = t["paving_side"] = tint((160, 157, 149), 1 + .04 * fractal(r, 9, 4) + .03 * r.standard_normal((N, N)))
    stones = field(r, 1.5) > 1.5
    a[stones] *= .84
    small, N = N, 4 * N
    try:
        yy, xx = np.mgrid[0:N, 0:N] + .5
        # Brushed with a broom while it was wet: fine lines from side to side.
        r = rng("broom")
        lines = .6 * field(r, 40, .55) + .4 * field(r, 12, .5)
        stains = fractal(r, 60, 5)
        t["concrete_paving"] = lit(tint((180, 177, 169), 1 + .022 * stains + .01 * r.standard_normal((N, N))), lines * .1, .3, .3)
        # Rounded pebbles that were washed out of the surface, one in each square of a grid, but not in its middle.
        r = rng("aggregate")
        size, count = 5, N // 5 + 1
        place = r.uniform(.12, .88, (count, count, 2))
        radius = r.uniform(.42, .68, (count, count))
        px, py = xx * count / N, yy * count / N
        best, index = np.full((N, N), -9.0), np.zeros((N, N), int)
        for dy in (-1, 0, 1):
            for dx in (-1, 0, 1):
                i, j = (py.astype(int) + dy) % count, (px.astype(int) + dx) % count
                away = np.hypot(py - py.astype(int) - dy - place[i, j, 0], px - px.astype(int) - dx - place[i, j, 1])
                inside = 1 - away / radius[i, j]
                nearer = inside > best
                best[nearer], index[nearer] = inside[nearer], (i * count + j)[nearer]
        colors = np.array([(168, 148, 120), (142, 124, 104), (190, 178, 158), (120, 112, 106), (156, 128, 100), (206, 198, 184), (98, 92, 90), (150, 144, 138)], float)
        n = count * count
        pebble = colors[r.integers(0, len(colors), n)] * r.normal(1, .07, n)[:, None]
        mortar = tint((158, 152, 141), 1 + .05 * r.standard_normal((N, N)))
        a = np.where((best > .06)[..., None], pebble[index], mortar)
        t["aggregate_paving"] = lit(a, np.sqrt(np.clip(best, 0, 1)) * 1.1, .32, .5)
        # Pressed with mats to look like cut slabs of slate, with a darker powder left in the hollows.
        r = rng("stamped")
        layout = [(16 * x, 16 * y, 16 * w - 2, 16 * h - 2) for x, y, w, h in ashlar(16)]
        slab, height = cells(layout, 2, 3)
        rock = fractal(r, 26, 5)
        # The layers of the slate end somewhere else on every slab.
        ridges = np.abs(fractal(r, 34, 4) - r.uniform(-2.2, 2.2, len(layout))[slab])
        tone = r.normal(1, .045, len(layout))[slab]
        warm = r.uniform(0, 1, len(layout))[slab][..., None]
        a = (np.array((146, 134, 118.)) * warm + np.array((130, 128, 124.)) * (1 - warm)) * (tone * (1 + .05 * rock - .08 * np.exp(-(ridges / .08) ** 2)))[..., None]
        a = np.where((slab >= 0)[..., None], a, tint((92, 84, 75), 1 + .05 * r.standard_normal((N, N))))
        t["stamped_paving"] = lit(a, height + .3 * blur(rock, 2) * (slab >= 0) - .25 * np.exp(-(ridges / .06) ** 2), .24, .4)
    finally:
        N = small
    return t


def ashlar(size):
    """Fills a square that repeats with rectangles of a few sizes."""
    r = rng("ashlar")
    taken = np.zeros((size, size), bool)
    out = []
    for y in range(size):
        for x in range(size):
            if taken[y, x]:
                continue
            shapes = [(3, 3), (4, 3), (3, 2), (2, 3), (4, 2), (2, 2), (2, 4)]
            r.shuffle(shapes)
            for w, h in [*shapes, (2, 1), (1, 2), (1, 1)]:
                rows, columns = np.arange(y, y + h) % size, np.arange(x, x + w) % size
                if not taken[np.ix_(rows, columns)].any():
                    taken[np.ix_(rows, columns)] = True
                    out.append((x, y, int(w), int(h)))
                    break
    return out


def garage_controls(plastic):
    """The front of the wall button: a wide key with an arrow up and one down, and a small one for the lamp. See GarageButtonBlock."""
    a = plastic.copy()

    def mark(rows, x, y, color):
        for i, row in enumerate(rows):
            for k, dot in enumerate(row):
                if dot == "#":
                    a[y + i, x + k] = color

    mark(("...##...", "..####..", ".######.", "........", ".######.", "..####..", "...##..."), 28, 23, (88, 92, 98))
    mark((".##.", "####", "####", ".##."), 30, 36, (214, 170, 72))
    return {"garage_button": a}


def climate(plastic):
    """The furnace, the air conditioner and the thermostat. Fronts are painted where the part sits on the block, seen from the front."""
    t = {}
    yy, xx = np.mgrid[0:N, 0:N] + .5
    metal = lambda name, *colors: ramp(.5 + .06 * field(rng(name), .7, 9) + .04 * field(rng(name + " 2"), 6), *colors)

    # The doors of the furnace. FurnaceMesher has the same heights: burners at 6.2 to 11.2, blower at 1 to 5.8, coil case above 11.6.
    t["furnace_case"] = metal("furnace case", (150, 155, 159), (170, 175, 179), (186, 190, 194))
    a = t["furnace_front"] = metal("furnace front", (176, 181, 185), (196, 200, 204), (210, 214, 217))
    a[:, 5:7] = a[:, 5:7] * 1.07
    a[:, 57:59] = a[:, 57:59] * .9
    for top, bottom in ((0, 17), (19, 39), (41, 60)):
        a[top + 1] = np.minimum(a[top + 1] * 1.12, 255)
        a[bottom - 1:bottom + 1] = a[bottom - 1:bottom + 1] * .84
    # Pressed louvers with a dark gap below each.
    for x, w, rows in ((13, 38, (22, 25, 28)), (12, 40, (46, 49, 52, 55))):
        for y in rows:
            a[y, x:x + w] = np.minimum(a[y, x:x + w] * 1.1, 255)
            a[y + 1, x:x + w] = (62, 65, 69)
            a[y + 2, x:x + w] = a[y + 2, x:x + w] * .82
    for y in (20, 42):
        # A grip to lift the door out by.
        paste(a, (92, 96, 100), rounded(27, y, 10, 1.6, .8))
    # The badge, and the yellow label that tells how much it uses.
    paste(a, (32, 66, 122), rounded(10, 31, 11, 5, 1))
    a[33, 12:19] = a[34, 12:17] = (226, 232, 240)
    paste(a, (244, 206, 52), rounded(43, 30.4, 10, 8, .6))
    a[31, 44:52] = a[32, 44:49] = (40, 40, 38)
    for y, end in ((34, 51), (35, 48), (36, 50)):
        a[y, 44:end] = (96, 84, 40)
    # The coil case has only screws.
    screws(a, [(9, 4), (54, 4), (9, 13), (54, 13)], False)

    # Gas flames through a small window: blue at the burners and orange above. The window is at 6.6 to 9.4 and 7.3 to 8.5.
    a = t["furnace_flames"] = np.zeros((N, N, 3))
    tongue = np.abs(np.sin((xx - 26.4) / 2.8 * np.pi))
    height = np.clip((34.8 - yy) / 4.8, 0, 1)
    heat = np.clip(1.15 * tongue - height * .9 + .1, 0, 1)
    a[:] = ramp(heat, (44, 16, 8), (196, 74, 18), (255, 158, 48), (255, 224, 150))
    a[height < .22] = (92, 152, 255)
    t["lamp_green"] = tint((96, 226, 112), np.ones((N, N)))

    # Louvers with a dark gap under each, stamped in vertical fields.
    case = t["condenser_case"] = metal("condenser", (186, 186, 178), (204, 204, 196), (218, 218, 211))
    line = yy.astype(int) % 4
    a = t["condenser_louvers"] = case * np.array([1.06, .92, .3, .55])[line][..., None]
    for x in (0, 16, 32, 48):
        a[:, x:x + 2] = case[:, x:x + 2] * np.array([.86, 1.02])[None, :, None]

    # The top: a plate with a round hole, and a grille of wire rings over it. It is clear between the wires.
    a = t["condenser_grille"] = np.concatenate([case, np.full((N, N, 1), 255.0)], 2)
    d = np.hypot(xx - 32, yy - 32)
    a[d < 23.5, 3] = 0
    angle = np.arctan2(yy - 32, xx - 32)
    rings = (d < 23.5) & ((d - 6.5) % 4.2 < 1.15) & (d > 6)
    spokes = (d < 23.5) & (d > 6) & (np.abs((angle / (np.pi / 4) + .5) % 1 - .5) * d * np.pi / 4 < .62)
    a[rings | spokes] = (70, 72, 76, 255)
    cap = d < 6.4
    a[cap] = (*((86, 88, 92)), 255)
    a[(d > 5.2) & cap, :3] = (56, 58, 62)
    rim = (d >= 23.5) & (d < 25.4)
    a[rim, :3] = a[rim, :3] * np.where(xx + yy < 64, .78, 1.08)[rim][:, None]

    # The sticker on the panel, at 11.3 to 14.3 and 9 to 12.4. See ConditionerMesher.
    a = t["condenser_label"] = np.full((N, N, 3), 236.0)
    a[15:19, 46:57] = (32, 66, 122)
    a[16:18, 47:52] = (226, 232, 240)
    for y in range(20, 28, 2):
        a[y, 47:56 - (y * 7) % 4] = (120, 122, 126)

    # The thermostat: a dark screen on the left, and one key to make it warmer above one to make it cooler. See ThermostatBlock.
    a = t["thermostat_front"] = plastic.copy()
    paste(a, (178, 178, 172), rounded(15.4, 21.4, 22.8, 21.2, 2))
    for y, rows in ((22.6, ("..##..", ".####.", "######")), (33, ("######", ".####.", "..##.."))):
        paste(a, (196, 197, 194), rounded(39.4, y, 8.8, 8.8, 1.8))
        paste(a, (246, 246, 243), rounded(39.9, y + .4, 7.8, 7.6, 1.5))
        for i, row in enumerate(rows):
            for k, dot in enumerate(row):
                if dot == "#":
                    a[int(y) + 3 + i, 41 + k] = (222, 104, 44) if y < 30 else (52, 124, 200)
    # The screen of the one in the inventory, which has no renderer to write on it.
    a = t["thermostat_screen"] = tint((20, 21, 25), np.ones((N, N)))
    digits = {"7": ("###", "..#", ".#.", ".#.", ".#."), "0": ("###", "#.#", "#.#", "#.#", "###")}
    for left, digit in ((21, "7"), (27, "0")):
        for i, row in enumerate(digits[digit]):
            for k, dot in enumerate(row):
                if dot == "#":
                    a[26 + i, left + k + (k == 2)] = (242, 246, 250)
    a[36, 20:32] = (255, 154, 60)
    return t


def stove_window():
    """The window of the stove, with the parts that light up beside and below it. See StoveScreen for where they are."""
    a = np.zeros((256, 256, 4))

    def fill(x, y, w, h, color):
        a[y:y + h, x:x + w] = (*color, 255)

    def slot(x, y):
        fill(x - 1, y - 1, 18, 18, (255, 255, 255))
        fill(x - 1, y - 1, 17, 17, (55, 55, 55))
        a[y + 16, x - 1] = a[y - 1, x + 16] = (139, 139, 139, 255)
        fill(x, y, 16, 16, (139, 139, 139))

    def arrow(x, y, color):
        fill(x + 3, y, 4, 6, color)
        for k in range(5):
            fill(x + k, y + 6 + k, 10 - 2 * k, 1, color)

    # The gray sheet that every window of the game is made of.
    w, h = 176, 166
    fill(2, 0, w - 5, h, (0, 0, 0))
    fill(0, 2, w, h - 5, (0, 0, 0))
    fill(1, 1, w - 2, h - 2, (0, 0, 0))
    fill(3, 1, w - 6, h - 2, (198, 198, 198))
    fill(1, 3, w - 2, h - 6, (198, 198, 198))
    fill(2, 2, w - 4, h - 4, (198, 198, 198))
    fill(2, 1, w - 5, 2, (255, 255, 255))
    fill(1, 2, 2, h - 5, (255, 255, 255))
    fill(3, h - 3, w - 5, 2, (85, 85, 85))
    fill(w - 3, 3, 2, h - 5, (85, 85, 85))
    a[3, 3] = (255, 255, 255, 255)
    a[h - 4, w - 4] = (85, 85, 85, 255)
    a[[0, 0, 1, h - 1, h - 1, h - 2], [0, 1, 0, w - 1, w - 2, w - 1]] = 0
    a[[0, 0, 0, 1, 1, 2], [w - 1, w - 2, w - 3, w - 1, w - 2, w - 1]] = 0
    a[[h - 1, h - 1, h - 1, h - 2, h - 2, h - 3], [0, 1, 2, 0, 1, 0]] = 0
    a[1, w - 3] = a[2, w - 2] = a[h - 2, 2] = a[h - 3, 1] = (0, 0, 0, 255)

    # The oven, with a rack for each of the four things in it.
    fill(37, 14, 102, 58, (55, 55, 55))
    fill(38, 15, 101, 57, (255, 255, 255))
    fill(38, 15, 100, 56, (48, 49, 54))
    fill(38, 16, 100, 2, (92, 94, 100))
    for rack in range(4):
        x = 44 + 24 * rack
        slot(x, 20)
        slot(x, 52)
        arrow(x + 3, 39, (96, 98, 106))
    for x in range(9):
        for y in (84, 102, 120, 142):
            slot(8 + 18 * x, y)

    def plug(x, y, color):
        fill(x + 5, y + 1, 2, 4, color)
        fill(x + 9, y + 1, 2, 4, color)
        fill(x + 3, y + 5, 10, 4, color)
        fill(x + 4, y + 9, 8, 2, color)
        fill(x + 7, y + 11, 2, 4, color)

    plug(15, 36, (139, 139, 139))
    arrow(w, 0, (255, 148, 44))
    plug(w, 11, (54, 158, 62))
    fill(0, h, 100, 2, (255, 122, 36))
    return a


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
