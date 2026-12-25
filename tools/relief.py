"""Shapes that stand out of a flat finish: laps, bricks, stones, boards, shingles.

Panels are built facing north on a sheet 16 units square, then turned to face up or down for floors and ceilings.
Positions on a panel are given as (left, top, right, bottom) in model units on its own picture, which is 4 texture
pixels per unit. Depth counts back from the face: 0 is the face of the block, 2 the back of the panel.
"""
from textures import BATTENS, BOARD, BRICK, CMU, LAP, SHAKE, STONE, SUBWAY, TILE, rng

SIDES = ["north", "south", "west", "east", "up", "down"]
OPPOSITE = {"north": "south", "south": "north", "west": "east", "east": "west", "up": "down", "down": "up"}


def face(texture, u0, v0, u1, v1, **extra):
    return {"uv": [round(float(c), 3) for c in (u0, v0, u1, v1)], "texture": "#" + texture, **extra}


def raised(left, top, right, bottom, front, back, texture="front", edges="tblr"):
    """A box on the panel. Its edges are coloured by the outermost strip of the picture.

    Every face hides behind a neighbour that covers the panel, which is the only way to see any of them.
    """
    e = .4
    faces = {"north": face(texture, left, top, right, bottom, cullface="north")}
    if "t" in edges:
        faces["up"] = face(texture, left, top, right, top + e, cullface="north")
    if "b" in edges:
        faces["down"] = face(texture, left, bottom - e, right, bottom, cullface="north")
    if "l" in edges:
        faces["east"] = face(texture, left, top, left + e, bottom, cullface="north")
    if "r" in edges:
        faces["west"] = face(texture, right - e, top, right, bottom, cullface="north")
    return {"from": [16 - right, 16 - bottom, front], "to": [16 - left, 16 - top, back], "front": "north", "faces": faces}


def split(x, y, w, h):
    """A layout cell in model units, cut in two where it wraps round the edge."""
    for x0, x1 in [(x, 64), (0, x + w - 64)] if x + w > 64 else [(x, x + w)]:
        for y0, y1 in [(y, 64), (0, y + h - 64)] if y + h > 64 else [(y, y + h)]:
            yield x0 / 4, y0 / 4, x1 / 4, y1 / 4, "tblr"


def layout(name, cells, spread=0.0):
    r = rng(name + " depth")
    return [(*piece, front, "front") for cell in cells for front in [round(r.uniform(0, spread), 2)] for piece in split(*cell)]


def rows(cells):
    """Courses of equal pieces, each course one long strip. Only the joints between courses are real gaps: one box
    for every brick would cost three times as many faces and look the same from a few steps away."""
    return [(0, y / 4, 16, (y + h) / 4, "tb", 0, "front") for y, h in sorted({(y, h) for _, y, _, h in cells})]


def laps():
    out = []
    for y in range(0, 64, LAP):
        out += [(0, y / 4, 16, y / 4 + 1.9, "", .75, "front"), (0, y / 4 + 1.9, 16, (y + LAP) / 4, "b", .3, "front")]
    return out


def shakes():
    """Each course is a strip with every other shake standing a little prouder."""
    r = rng("shakes")
    out = []
    for y in range(0, 16, 4):
        out += [(0, y, 16, y + 1.6, "", .75, "front"), (0, y + 1.5, 16, y + 4, "b", .4, "front")]
    for k, (x, y, w, h) in enumerate(SHAKE):
        if k % 2:
            out += [(*piece[:4], "blr", round(r.uniform(.05, .25), 2), "front") for piece in split(x, y + 6, w, h - 6)]
    return out


def wainscot():
    flat = [(0, 0, 16, 1.75, "b", 0), (0, 1.75, 16, 3.25, "b", .45), (0, 12.5, 16, 14, "t", .45), (0, 14, 16, 16, "t", .15)]
    flat += [(x0, 3.25, x1, 12.5, e, .45) for x0, x1, e in ((0, 1.75, "r"), (6.25, 9.75, "lr"), (14.25, 16, "l"))]
    flat += [(x, 4.25, x + 2.5, 11.5, "tblr", .55) for x in (2.75, 10.75)]
    return [(*f, "front") for f in flat]


def boards_across():
    return [(0, y / 4, 16, (y + BOARD - 1) / 4, "tb", 0, "front") for y in range(0, 64, BOARD)]


def upright(cells, front):
    return [(x / 4, 0, (x + w) / 4, 16, "lr", front, "front") for x, w in cells]


# For each finish: how far back its joints lie, then the boxes on top as (left, top, right, bottom, edges, depth, texture).
FINISHES = {
    **{c + "_siding": (1.0, laps()) for c in ("white", "gray", "blue")},
    "cedar_shingle": (.9, shakes()),
    "board_batten": (.9, upright(BATTENS, .2)),
    "stucco": (.3, []),
    "red_brick": (.35, rows(BRICK)),
    "stone_veneer": (.95, layout("stone_veneer", STONE, .5)),
    "subway_tile": (.25, rows(SUBWAY)),
    "ceramic_tile": (.25, rows(TILE)),
    "marble_tile": (.25, rows(TILE)),
    "shiplap": (.45, boards_across()),
    "wood_paneling": (.45, upright([(x, BOARD - 1) for x in range(0, 64, BOARD)], 0)),
    "beadboard": (.35, upright([(x, 7) for x in range(0, 64, 8)], 0)),
    "wainscoting": (.95, wainscot()),
    "white_soffit": (.3, boards_across()),
    "wood_soffit": (.35, boards_across()),
}
# Finishes that butt against a painted board at outside corners instead of wrapping round.
CORNER_BOARDS = {"white_siding", "gray_siding", "blue_siding", "cedar_shingle", "board_batten", "stucco"}
# Finishes with hollows that run out at the top of a wall. A strip closes them there.
OPEN_TOPPED = CORNER_BOARDS | {"stone_veneer"}


def top_strip(name, base, corner):
    """A trim board along the top of a wall, just proud of the finish. The game leaves it out below another wall."""
    x0, x1 = 0, 16
    if corner == "a":
        x1 = 16 + .25
    elif corner == "b":
        x0 = base
    texture = "trim" if name in CORNER_BOARDS else "front"
    picture = lambda v0, v1, **extra: face(texture, 0, v0, 16, v1, cullface="north", **extra)
    faces = {"north": picture(0, 1.25), "down": picture(1, 1.25), "up": {**picture(0, .25), "cullface": "up"}}
    if corner == "a":
        faces["east"] = face(texture, 0, 0, .25, 1.25, cullface="north")
    return {"from": [x0, 14.75, -.25], "to": [x1, 16, base], "front": "north", "open_top": True, "faces": faces}


def panel(name, corner=None):
    """The elements of a finished panel, 2 units thick.

    Two panels share the edge of a corner. "a" ends at the corner on its left side and keeps the shared strip.
    "b" ends at it on its right side and stops short, so nothing is drawn twice.
    A straight panel leaves out its back, see back().
    """
    base, boxes = FINISHES.get(name, (0, []))
    boxes = list(boxes)
    if corner and name in CORNER_BOARDS:
        side = (0, 0, 2.5, 16, "r", 0, "trim") if corner == "a" else (13.5, 0, 16, 16, "l", 0, "trim")
        trim_at = 2.5 if corner == "a" else 13.5
        boxes = [cut(b, right=trim_at) if corner == "b" else cut(b, left=trim_at) for b in boxes]
        boxes = [b for b in boxes if b] + [side if corner == "b" else (*side[:4], "lr", *side[5:])]
    if corner == "b" and base:
        boxes = [b for b in (cut(b, right=16 - base) for b in boxes) if b]
    out = [raised(*b[:4], b[5], base, b[6], b[4]) for b in boxes]
    if corner == "b":
        start = max(base, 2)
        out.append(core(start, 16, base, omit=("west",)))
        out.append({"from": [base, 0, base], "to": [2, 16, 2], "front": "north", "faces": {"north": face("front", 14, 0, 16 - base, 16, cullface="north")}})
    else:
        out.append(core(0, 16 - base if corner else 16, base, omit=("east",) if corner else ("south",)))
    if name in OPEN_TOPPED:
        out.append(top_strip(name, base, corner))
    return out


def back():
    """The back of a straight panel, which only shows while the other side of the framing is open."""
    return [{"from": [0, 0, 2], "to": [16, 16, 2], "faces": {"south": {"texture": "#back"}}}]


def closed():
    """Framing covered on both sides: all that can be seen of it is a stud or a plate at each open end."""
    return [{"from": [0, 0, 2], "to": [16, 16, 14], "faces": {s: {"texture": "#plate" if s in ("up", "down") else "#stud", "cullface": s}
                                                            for s in ("west", "east", "up", "down")}}]


def cut(b, left=0, right=16):
    l, t, r, bottom, edges, front, texture = b
    if l < left:
        l, edges = left, edges.replace("l", "")
    if r > right:
        r, edges = right, edges.replace("r", "")
    return (l, t, r, bottom, edges, front, texture) if r - l > .01 else None


def core(x0, x1, base, omit=()):
    faces = {"north": face("front", 16 - x1, 0, 16 - x0, 16, cullface="north"), "south": {"texture": "#back"}}
    for side in ("west", "east", "up", "down"):
        if side not in omit:
            faces[side] = {"texture": "#core", "cullface": side}
    return {"from": [x0, 0, base], "to": [x1, 16, 2], "front": "north", "faces": faces}


# ---------------------------------------------------------------- turning a panel to face another way

def turned(element, point, names):
    a, b = point(*element["from"]), point(*element["to"])
    out = {"from": [round(min(p), 3) for p in zip(a, b)], "to": [round(max(p), 3) for p in zip(a, b)]}
    if "front" in element:
        out["front"] = names[element["front"]]
    out["faces"] = {names[side]: {**f, **({"cullface": names[f["cullface"]]} if "cullface" in f else {})} for side, f in element["faces"].items()}
    return out


def facing_up(elements):
    names = {"north": "up", "south": "down", "up": "north", "down": "south", "east": "west", "west": "east"}
    return [turned(e, lambda x, y, z: (16 - x, 16 - z, 16 - y), names) for e in elements]


def facing_down(elements):
    names = {"north": "down", "south": "up", "up": "south", "down": "north", "east": "west", "west": "east"}
    return [turned(e, lambda x, y, z: (16 - x, z, y), names) for e in elements]


def quarter(elements):
    """A quarter turn clockwise from above."""
    names = {"north": "east", "east": "south", "south": "west", "west": "north", "up": "up", "down": "down"}
    return [turned(e, lambda x, y, z: (16 - z, y, x), names) for e in elements]


def masonry_block():
    """A concrete block raised on all four sides, with its cores showing on top."""
    base = .35
    # Joints on the edge of the block are only painted. The game hides the ground under a full block, so a real
    # gap there would show the sky.
    side = [raised(left, top, right, 16 if bottom > 15.4 else bottom, front, base, texture, edges)
            for left, top, right, bottom, edges, front, texture in rows(CMU)]
    side.append({"from": [0, 0, base], "to": [16, 16, 2], "front": "north", "faces": {"north": face("front", 0, 0, 16, 16, cullface="north")}})
    out = [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {s: {"texture": "#end", "cullface": s} for s in ("up", "down")}}]
    for _ in range(4):
        out += side
        side = quarter(side)
    return out


# ---------------------------------------------------------------- roofs

def tabs(width, offset=0, lift=(.25, .5)):
    """A course of equal tabs, one of them standing proud of the rest."""
    def course(row, r):
        low = round(r.uniform(*lift), 2)
        left = offset * (row % 2) + width * int(r.integers(16 // width - row % 2))
        return [(0, 16, low), (left, left + width - .25, round(low + r.uniform(.15, .3), 2))]
    return course


def shake_course(row, r):
    shakes = [split(x, 0, w, 16) for x, y, w, h in SHAKE if y == row % 4 * 16]
    return [(0, 16, .3)] + [(u0, u1, front) for piece in shakes[::2] for front in [round(r.uniform(.45, .75), 2)] for u0, _, u1, _, _ in piece]


# For each covering: the length of one course down the slope, how much of it stands proud, and its pieces.
COURSES = {"charcoal_shingle": (4, 2.4, tabs(4, 2)), "brown_shingle": (4, 2.4, tabs(4, 2)), "slate": (4, 2.6, tabs(8, 4)), "cedar_shake": (4, 2.6, shake_course)}


def roof(cover, shape):
    """Rafters rise to the east. Down the slope the picture runs over a tread, down the riser, and starts again."""
    r = rng(cover + shape)
    treads, risers = {
        "": ([("w", 0, 0, 16), ("w", 1, 0, 16)], [("w", 0, 0, 16), ("w", 1, 0, 16)]),
        "_outer": ([("w", 0, 0, 16), ("n", 0, 0, 8), ("w", 1, 8, 16)], [("w", 0, 0, 16), ("n", 0, 0, 16), ("w", 1, 8, 16), ("n", 1, 0, 8)]),
        "_inner": ([("w", 0, 0, 8), ("w", 1, 0, 16), ("n", 1, 8, 16)], [("w", 0, 0, 16), ("n", 0, 0, 16), ("w", 1, 0, 8), ("n", 1, 8, 16)]),
    }[shape]
    out = []
    for a, b in solids(shape):
        faces = {side: {"texture": "#side", "cullface": side} for side, back in flush_sides(a, b, shape) if not back}
        if faces:
            out.append({"from": list(a), "to": list(b), "faces": faces})
    for direction, level, u0, u1 in treads:
        out.append(slope(direction, level, "tread", u0, 0, u1, 8, 0, "f"))
    for direction, level, u0, u1 in risers:
        out.append(slope(direction, level, "riser", u0, 8, u1, 16, 0, "f"))
    for kind, surfaces in (("tread", treads), ("riser", risers)):
        for direction, level, u0, u1 in surfaces:
            out += covering(cover, direction, level, kind, u0, u1, r)
    return out


def solids(shape):
    """The stepped body of a roof block."""
    return [((0, 0, 0), (16, 8, 16))] + {"": [((8, 8, 0), (16, 16, 16))], "_outer": [((8, 8, 8), (16, 16, 16))],
                                         "_inner": [((8, 8, 0), (16, 16, 16)), ((0, 8, 8), (8, 16, 16))]}[shape]


def flush_sides(a, b, shape):
    """The upright sides of one solid that lie on the edge of the block, and whether each is at the back, under the roof."""
    for side, flush in (("west", a[0] == 0), ("north", a[2] == 0), ("east", b[0] == 16), ("south", b[2] == 16)):
        sloping = a[1] == 0 and (side == "west" or side == "north" and shape)
        if flush and not sloping:
            yield side, not (side in ("west", "north") or side == "south" and not shape)


def underside():
    """The bare bottom of a decked roof. This and the back are models of their own because a soffit takes their place."""
    return [{"from": [0, 0, 0], "to": [16, 1, 16], "faces": {"down": {"texture": "#bottom", "rotation": 90, "cullface": "down"}}}]


def soffit(name):
    """The visible face of a soffit. A decked roof has sides of its own, so a soffit brings none."""
    def on_the_rim(e, side):
        return {"west": e["from"][0] <= 0, "east": e["to"][0] >= 16, "down": e["from"][1] <= 0, "up": e["to"][1] >= 16}.get(side, side == "south")
    return facing_down([{**e, "faces": {s: f for s, f in e["faces"].items() if not on_the_rim(e, s)}} for e in panel(name)])


def soffit_rim(name):
    """The sides and top of a soffit, seen while the rafters above it are bare."""
    base = FINISHES[name][0]
    return facing_down(back() + [{"from": [0, 0, base], "to": [16, 16, 2], "faces": {
        s: {"texture": "#rim", "cullface": s} for s in ("west", "east", "up", "down")}}])


def roof_back(shape, **extra):
    return [{"from": list(a), "to": list(b), "faces": faces} for a, b in solids(shape)
            for faces in [{side: {"texture": "#back", "cullface": side, **extra} for side, back in flush_sides(a, b, shape) if back}] if faces]


def covering(cover, direction, level, kind, u0, u1, r):
    v0 = 0 if kind == "tread" else 8
    # The last course on a tread hangs over the riser below it.
    lip = lambda v1: .5 if kind == "tread" and v1 >= 8 else 0
    # The lower ends on a riser face the ground and are only painted, which saves a third of the faces.
    butt = "fb" if kind == "tread" else "f"
    under = "u" if lip(v0 + 8) else ""
    out = []
    if cover in COURSES:
        length, proud, pieces = COURSES[cover]
        for row in range(v0 // length, v0 // length + 8 // length):
            v1 = (row + 1) * length
            course = pieces(row, r)
            low = course[0][2]
            for left, right, lift in course:
                left, right = max(left, u0), min(right, u1)
                if right > left:
                    # Only the strip under the tabs needs an underside, where it hangs over.
                    under = "u" if lip(v1) and lift == low else ""
                    out.append(slope(direction, level, kind, left, v1 - proud, right, v1, lift, butt + under, lip(v1)))
    elif cover == "clay_tile":
        for u in range(u0, u1, 4):
            for left, right, lift, edges in ((u + .3, u + 3.6, .45, butt + "lr" + under), (u + 1, u + 2.9, .95, butt + "lr")):
                out.append(slope(direction, level, kind, left, v0, right, v0 + 8, lift, edges, lip(v0 + 8) * 1.4))
    elif cover == "standing_seam":
        for u in range(u0, u1, 8):
            out.append(slope(direction, level, kind, u, v0, u + .75, v0 + 8, .9, butt + "lr" + under, lip(v0 + 8) * 1.8))
        out.append(slope(direction, level, kind, u0, v0 + 7.4, u1, v0 + 8, .15, butt, lip(v0 + 8) * .8))
    return out


def slope(direction, level, kind, u0, v0, u1, v1, lift, edges, lip=0):
    """A box on one step of the roof: u runs along the eave, v down the slope. Edges: f face, b butt end, l and r sides, u underside."""
    e = .4
    high = 8 * (level + 1)
    if kind == "tread":
        a, b = [high - v1 - lip, high, u0], [high - v0, high + lift, u1]
        faces = {"up": face("top", u0, v0, u1, v1, rotation=90), "west": face("top", u0, v1 - e, u1, v1)}
    else:
        a, b = [8 * level - lift, high - (v1 - 8), u0], [8 * level, high - (v0 - 8), u1]
        faces = {"west": face("top", u0, v0, u1, v1), "down": face("top", u0, v1 - e, u1, v1, rotation=90)}
    front, butt = list(faces)
    keep = {front} | ({butt} if "b" in edges else set())
    lie = {"rotation": 90} if kind == "tread" else {}
    faces["north"], faces["south"] = face("top", u0, v0, u0 + e, v1, **lie), face("top", u1 - e, v0, u1, v1, **lie)
    keep |= {"north", "south"} if "l" in edges else set()
    if "u" in edges:
        faces["down"] = face("top", u0, v1 - e, u1, v1, rotation=90)
        keep.add("down")
    element = {"from": a, "to": b, "faces": {s: f for s, f in faces.items() if s in keep}}
    if direction == "n":
        element = quarter([element])[0]
        if "up" in element["faces"]:
            element["faces"]["up"]["rotation"] = 180
        if "down" in element["faces"]:
            element["faces"]["down"].pop("rotation", None)
    return element


def rafter(offset, along="x"):
    """One sloping rafter, cut square where the next one up the roof takes over."""
    out = []
    for lower in (True, False):
        s0, s1 = (-3.314, 8) if lower else (8, 19.314)
        u0, u1 = (0, 11.3) if lower else (4.7, 16)
        across = (offset, offset + 2)
        if along == "x":
            a, b = [s0, 6.4, across[0]], [s1, 9.6, across[1]]
            sides, ends, axis, angle = ("north", "south"), ("west", "east"), "z", 45
        else:
            a, b = [across[0], 6.4, s0], [across[1], 9.6, s1]
            sides, ends, axis, angle = ("west", "east"), ("north", "south"), "x", -45
        faces = {s: face("board", u0, 2, u1, 5.2) for s in sides}
        for s, v in (("up", 7), ("down", 11)):
            faces[s] = face("board", u0, v, u1, v + 2, **({} if along == "x" else {"rotation": 90}))
        faces[ends[0] if lower else ends[1]] = face("end", 3, 3, 5, 6.2)
        out.append({"from": a, "to": b, "rotation": {"origin": [8, 8, 8], "axis": axis, "angle": angle}, "faces": faces})
    return out


def rafters(shape):
    return {"": lambda: rafter(3) + rafter(11), "_outer": lambda: rafter(11) + rafter(11, "z"), "_inner": lambda: rafter(3) + rafter(3, "z")}[shape]()
