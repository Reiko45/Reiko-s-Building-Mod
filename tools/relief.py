"""Shapes that stand out of a flat finish: laps, bricks, stones, boards, shingles.

Panels are built facing north on a sheet 16 units square, then turned to face up or down for floors and ceilings.
Positions on a panel are given as (left, top, right, bottom) in model units on its own picture, which is 4 texture
pixels per unit. Depth counts back from the face: 0 is the face of the block, 2 the back of the panel.
"""
from textures import BATTENS, BOARD, BRICK, CMU, LAP, SHAKE, STONE, SUBWAY, TILE, rng

SIDES = ["north", "south", "west", "east", "up", "down"]


def face(texture, u0, v0, u1, v1, **extra):
    return {"uv": [round(float(c), 3) for c in (u0, v0, u1, v1)], "texture": "#" + texture, **extra}


def raised(left, top, right, bottom, front, back, texture="front", edges="tblr", picture=None):
    """A box on the panel. Its edges are coloured by the outermost strip of the picture, which may be told to come
    from another place than right behind the box.

    Every face hides behind a neighbour that covers the panel, which is the only way to see any of them.
    """
    e = .4
    u0, u1 = picture or (left, right)
    faces = {"north": face(texture, u0, top, u1, bottom, cullface="north")}
    if "t" in edges:
        faces["up"] = face(texture, u0, top, u1, top + e, cullface="north")
    if "b" in edges:
        faces["down"] = face(texture, u0, bottom - e, u1, bottom, cullface="north")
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
    flat = [(0, 0, 16, 1.75, "tb", 0), (0, 1.75, 16, 3.25, "b", .45), (0, 12.5, 16, 14, "t", .45), (0, 14, 16, 16, "t", .15)]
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
DEEPEST = max(base for base, _ in FINISHES.values())
# Finishes laid in courses, of which only the joints between courses are real gaps.
COURSES = {"red_brick": BRICK, "subway_tile": SUBWAY}
# Finishes that butt against a painted board at outside corners instead of wrapping round.
CORNER_BOARDS = {"white_siding", "gray_siding", "blue_siding", "cedar_shingle", "board_batten", "stucco"}
# Finishes with hollows that run out at the top of a wall. A strip closes them there.
OPEN_TOPPED = CORNER_BOARDS | {"stone_veneer"}
# Those of an indoor wall are only covered, as no trim belongs there.
HOLLOW_TOPPED = {"wood_paneling"}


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
    return {"from": [x0, 14.75, -.25], "to": [x1, 16, base], "front": "north", "closes": "top", "faces": faces}


def lid(x0, x1, y, base, closes, sides=("up",)):
    """A level strip over the hollows of a finish, drawn only where the game finds them open."""
    v = 0 if y > 8 else 15.75
    return {"from": [x0, y, 0], "to": [x1, y, base], "front": "north", "closes": closes,
            "faces": {side: face("front", 16 - x1, v, 16 - x0, v + .25, cullface="north") for side in sides}}


def corner_strips(base, corner):
    """Close what is left open beside this side of a corner while a neighbour hides the other side: the back of the
    joints, and the neighbour itself, as the game leaves out what the corner covers of it. They lie a hair off the
    joints, the neighbour and the ground, or they could flicker."""
    x0, x1 = (16 - base, 16) if corner == "a" else (0, base)
    x, way = (15.998, "west") if corner == "a" else (.002, "east")
    strip = lambda from_x, to_x, z, side: {"from": [from_x, 0, z], "to": [to_x, 16, base + .02], "front": "north", "closes": "corner",
                                           "faces": {side: face("front", 16 - x1, 0, 16 - x0, 16, cullface="north")}}
    out = [strip(x0, x1, base + .02, "north"), strip(x, x, 0, way)]
    # The strip at the foot of the corner itself is part of "a".
    return out if corner == "a" else [*out, lid(x0, x1, .02, base, "corner")]


def side_boxes(name, corner):
    """The boxes of a panel, which ends in a painted board at a corner where the finish calls for one."""
    boxes = FINISHES.get(name, (0, []))[1]
    if not corner or name not in CORNER_BOARDS:
        return list(boxes)
    boxes = [cut(b, right=13.5) if corner == "b" else cut(b, left=2.5) for b in boxes]
    return [b for b in boxes if b] + [(0, 0, 2.5, 16, "r", 0, "trim") if corner == "a" else (13.5, 0, 16, 16, "l", 0, "trim")]


def last_joint(name, top):
    """Where the last piece of a course ends on the picture, or 16 if it runs on over the edge."""
    return max(min(x + w, 64) / 4 for x, y, w, h in COURSES[name] if y == top * 4) if name in COURSES else 16


def meeting(name, base):
    """What the two sides of a corner have to show at the edge that they share, from the top down: top, bottom, and
    the foremost box of "a" and of "b", or None where that side has a joint."""
    ends = [[b for b in side_boxes(name, "a") if b[0] < base], [b for b in side_boxes(name, "b") if b[2] > 16 - base]]
    heights = sorted({y for boxes in ends for b in boxes for y in (b[1], b[3])})
    out = []
    for top, bottom in zip(heights, heights[1:]):
        found = [min((b for b in boxes if b[1] <= top and bottom <= b[3]), key=lambda b: b[5], default=None) for boxes in ends]
        if out and out[-1][2:] == found:
            out[-1][1] = bottom
        elif any(found):
            out.append([top, bottom, *found])
    return out


def corner_pieces(name, base, corner):
    """The outer edge of a corner, as deep both ways as the finish. Where both sides have a box, the two make one solid
    piece that is flush with either. Where only one has, its open end is closed. "a" draws all that faces its own way
    and the ledges, "b" what faces the other way, so that each side is lit from its own open air."""
    out = []
    for top, bottom, a, b in meeting(name, base):
        # A face that looks the way of the panel, between two places on it.
        flat = lambda left, right, depth, picture: {"from": [16 - right, 16 - bottom, depth], "to": [16 - left, 16 - top, depth],
                                                    "front": "north", "faces": {"north": picture}}
        picture = lambda box, u0, u1: face(box[6], u0, top, u1, bottom, cullface="north")
        if a and b:
            deep_a, deep_b = a[5], b[5]
            # A roof can hide the other side and still leave a bit of it in view, so this side draws its own end too.
            x, way, u, depth = (16 - deep_b, "east", a[0], deep_a) if corner == "a" else (deep_a, "west", b[2] - .4, deep_b)
            out.append({"from": [x, 16 - bottom, depth], "to": [x, 16 - top, base], "front": "north", "closes": "corner",
                        "faces": {way: picture(a if corner == "a" else b, u, u + .4)}})
            if corner == "a":
                ledges = "".join(e for e, y, end in (("t", top, a[1]), ("b", bottom, a[3])) if y != end or e in a[4])
                out.append(raised(deep_b, top, base, bottom, deep_a, base, a[6], ledges))
            else:
                # The end of "a", as the picture of "b" may have a joint right at the corner. Where that joint comes even
                # sooner the last brick carries on instead, mirrored at its end.
                end = last_joint(name, top)
                out.append(flat(16 - base, 16 - deep_a, deep_b, picture(b, 2 * end - 16 + base, 2 * end - 16 + deep_a)
                                if end < 16 - base else picture(a, a[0] + base - deep_a, a[0])))
        elif b and corner == "a":
            out.append(flat(b[5], base, base, picture(b, b[2] - .4, b[2])))
        elif a and corner == "b":
            out.append(flat(16 - base, 16 - a[5], base, picture(a, a[0], a[0] + .4)))
    return out


def profile(boxes, way):
    """What a panel shows at one of its ends, from the one side to the other: from, to, and the foremost box there."""
    # For each end: which side of a box touches it, where, and which sides of the box run along it.
    at, edge, lo, hi = {"east": (0, 0, 1, 3), "west": (2, 16, 1, 3), "up": (1, 0, 0, 2), "down": (3, 16, 0, 2)}[way]
    boxes = [b for b in boxes if abs(b[at] - edge) < .01]
    places = sorted({p for b in boxes for p in (b[lo], b[hi])} | {0, 16})
    out = []
    for start, end in zip(places, places[1:]):
        box = min((b for b in boxes if b[lo] <= start and end <= b[hi]), key=lambda b: b[5], default=None)
        if out and out[-1][2] == box:
            out[-1][1] = end
        else:
            out.append([start, end, box])
    return out


def ends(name, base, corner):
    """How a finish ends where it doesn't go on in the next block. The game picks what it needs of this at each end.

    "inner": the finish runs into something that stands out in front of it, like the other wall in the corner of a
    room. Whoever looks along a joint would look past that into the framing, so a strip closes the end.
    "outer": it stops in the open or beside another finish, so its pieces show their ends.
    "rim": what lies below the joints, beside another finish with deeper ones. The game leaves out the end of the
    panel itself there, as the other panel covers it.
    """
    boxes = side_boxes(name, corner)
    if corner and base:
        boxes = [b for b in (cut(b, left=base) if corner == "a" else cut(b, right=16 - base) for b in boxes) if b]
    out = []
    for way in {"a": ("west", "up", "down"), "b": ("east", "up", "down")}.get(corner, ("west", "east", "up", "down")):
        level = way in ("up", "down")
        x0, x1 = (base if corner == "b" else 0, 16 - base if corner == "a" else 16) if level else (0, 16)
        shown = profile(boxes, way)

        def end(start, stop, front, back, closes, side=way, texture="front"):
            """A face at this end, between two places along it and two depths."""
            deep = min(.4, back - front)
            if level:
                y, v = (16, 0) if way == "up" else (0, 16 - deep)
                low, high, uv = [16 - stop, y, front], [16 - start, y, back], (start, v, stop, v + deep)
            else:
                x, u = (0, 16 - deep) if way == "west" else (16, 0)
                low, high, uv = [x, 16 - stop, front], [x, 16 - start, back], (u, start, u + deep, stop)
            return {"from": low, "to": high, "front": "north", "closes": closes, "toward": way, "faces": {side: face(texture, *uv, cullface="north")}}

        letter = {"west": "r", "east": "l", "up": "t", "down": "b"}[way]
        for start, stop, box in shown:
            if box and letter not in box[4]:
                out.append(end(start, stop, box[5], base, "outer", texture=box[6]))
        if level and corner == "a" and base:
            # The piece at the very edge of the corner, see corner_pieces().
            top, bottom, a, b = meeting(name, base)[0 if way == "up" else -1] if meeting(name, base) else (None,) * 4
            if a and b and (top == 0 if way == "up" else bottom == 16) and letter not in a[4]:
                out.append(end(b[5], base, a[5], base, "outer", texture=a[6]))
        if base < DEEPEST:
            # Both sides of a corner have one at the top and at the bottom, which must not lie in the same place.
            out.append(end(16 - x1, 16 - (DEEPEST if level and corner == "b" else x0), base, DEEPEST, "rim"))
        if not level and any(not box or box[5] > 0 for *_, box in shown) and base:
            # Exactly at the end, or there would be a crack beside the face of the other wall. Nothing else lies there.
            out.append(end(0, 16, 0, base, "inner", side={"west": "east", "east": "west"}[way]))
    return out


def panel(name, corner=None, wall=False):
    """The elements of a finished panel, 2 units thick.

    Two panels share the edge of a corner, "a" on its left side and "b" on its right side, both seen from outside.
    Both stop short of the edge itself, see corner_pieces(). A straight panel leaves out its back, see back().
    """
    base = FINISHES.get(name, (0, []))[0]
    boxes = side_boxes(name, corner)
    if corner and base:
        boxes = [b for b in (cut(b, left=base) if corner == "a" else cut(b, right=16 - base) for b in boxes) if b]
    out = []
    for b in boxes:
        end = last_joint(name, b[1]) if corner == "b" else 16
        if end < b[2]:
            out.append(raised(end, b[1], b[2], b[3], b[5], base, b[6], b[4], (end, 2 * end - b[2])))
            b = cut(b, right=end)
        out.append(raised(*b[:4], b[5], base, b[6], b[4]))
    if corner == "b":
        start = max(base, 2)
        out.append(core(start, 16, base, omit=("west",)))
        out.append({"from": [base, 0, base], "to": [2, 16, 2], "front": "north", "faces": {"north": face("front", 14, 0, 16 - base, 16, cullface="north")}})
    else:
        out.append(core(0, 16 - base if corner else 16, base, omit=("east",) if corner else ("south",)))
    if corner and base:
        out += corner_pieces(name, base, corner)
        out += corner_strips(base, corner)
    if wall and base:
        # The joints at the foot of a wall. The game leaves out the top of a wall that goes on in the ground, so without
        # this they would look down into nothing.
        across = (base if corner == "b" else 0, 16)
        out.append(lid(*across, 0, base, "bottom"))
        if name in HOLLOW_TOPPED:
            # Also seen from below, right under a ceiling, where it must not lie in the plane of the ceiling.
            out.append(lid(*across, 15.998, base, "top", ("up", "down")))
    if wall:
        out += ends(name, base, corner)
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
    if "toward" in element:
        out["toward"] = names[element["toward"]]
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


def cores():
    """The open top of a hollow block: thick outer walls, a web between them and two cores that go all the way down."""
    flat = lambda x0, z0, x1, z1: {"from": [x0, 16, z0], "to": [x1, 16, z1], "front": "up", "faces": {"up": {"texture": "#top", "cullface": "up"}}}
    inside = lambda a, b, *sides: {"from": a, "to": b, "front": "up", "faces": {s: {"texture": "#core", "cullface": "up"} for s in sides}}
    a, b = 1.75, 14.25
    out = [flat(0, 0, 16, a), flat(0, b, 16, 16)] + [flat(x0, a, x1, b) for x0, x1 in ((0, 1.5), (7.25, 8.75), (14.5, 16))]
    for x0, x1 in (1.5, 7.25), (8.75, 14.5):
        out += [inside([x0, 0, a], [x0, 16, b], "east"), inside([x1, 0, a], [x1, 16, b], "west"),
                inside([x0, 0, a], [x1, 16, a], "south"), inside([x0, 0, b], [x1, 16, b], "north"),
                {"from": [x0, .1, a], "to": [x1, .1, b], "front": "up", "faces": {"up": face("core", x0, 15, x1, 16, cullface="up")}}]
        # Rounded corners, in two steps.
        for ew in ("east", "west"):
            for ns in ("south", "north"):
                for w, d in ((1.25, .5), (.5, 1.25)):
                    x, z = x0 if ew == "east" else x1 - w, a if ns == "south" else b - d
                    top = z + .5 if d > w and ns == "south" else z
                    out += [flat(x, top, x + w, top + min(d, .75)), inside([x, 0, z], [x + w, 16, z + d], ew, ns)]
    return out


def masonry_block():
    """Two courses of hollow concrete blocks, laid from west to east."""
    base = .35
    # Joints on the edge of the block are only painted. The game hides the ground under a full block, so a real
    # gap there would show the sky.
    joint, below = (CMU[0][1] + CMU[0][3]) / 4, CMU[1][1] / 4
    out = [{"from": [0, 0, 0], "to": [16, 16, 16], "faces": {"down": {"texture": "#top", "cullface": "down"}}}, *cores()]
    for turns in range(4):
        # The joint in the middle is a real groove. On two sides it is a hair narrower, or the grooves would flicker
        # where they meet at a corner. The ends are closed, as the sky would show through in the inside corners of a wall.
        top, bottom = joint + .02 * (turns % 2), below - .02 * (turns % 2)
        side = [raised(0, 0, 16, top, 0, base, edges="b"), raised(0, bottom, 16, 16, 0, base, edges="t"),
                {"from": [0, 0, base], "to": [16, 16, 2], "front": "north", "faces": {"north": face("front", 0, 0, 16, 16, cullface="north")}}]
        side += [{"from": [x, 16 - bottom, 0], "to": [x, 16 - top, base], "front": "north",
                  "faces": {way: face("front", 0, top, base, bottom, cullface="north")}} for x, way in ((0, "east"), (16, "west"))]
        for _ in range(turns):
            side = quarter(side)
        out += side
    return out


def facing(name):
    """A finish for chimneys and fireplaces, which are drawn from code: how deep its joints are, its courses or stones as
    left, top, right, bottom, depth and where the last piece of the course ends, and its single bricks. See MasonryMesher."""
    if name == "bare":
        base, layout, boxes = .35, CMU, rows([(0, 0, 64, 30), (0, 32, 64, 30)])
    else:
        (base, boxes), layout = FINISHES[name], COURSES.get(name, [])
    if name == "stucco":
        base = 0
    end = lambda top: max([min(x + w, 64) / 4 for x, y, w, h in layout if y == top * 4], default=16)
    return {"base": base, "stones": [[*b[:4], b[5], end(b[1])] for b in boxes],
            "bricks": [[x / 4, y / 4, (x + w) / 4, (y + h) / 4] for x, y, w, h in layout if x + w <= 64]}


# ---------------------------------------------------------------- roofs

# Roof panels are flat sheets that the game lays on a slope of any outline, see RoofMesher. Each face is a list of
# corners, counter-clockwise from outside: right, down the slope, out from the roof, and the place on the picture.

def sheet(u0, v0, u1, v1, top, bottom):
    """A strip lying on the roof that tilts from one height at its upper edge to another at its lower edge."""
    return [[u0, v0, top, u0, v0], [u0, v1, bottom, u0, v1], [u1, v1, bottom, u1, v1], [u1, v0, top, u1, v0]]


def butt(u0, u1, v, top, bottom):
    """The lower end of such a strip, coloured by the last bit of its picture."""
    return [[u0, v, top, u0, v - .4], [u0, v, bottom, u0, v], [u1, v, bottom, u1, v], [u1, v, top, u1, v - .4]]


def lapped(length, pieces, lift):
    """Courses that each lie over the top of the next one, with some pieces standing proud of the rest."""
    out = []
    for row in range(16 // length):
        v0, v1 = row * length, (row + 1) * length
        out += [sheet(0, v0, 16, v1, .05, lift), butt(0, 16, v1, lift, .05)]
        for left, right, proud in pieces(row):
            top = round(.05 + proud * .4, 2)
            out += [sheet(left, v0 + .1, right, v1, top, lift + proud), butt(left, right, v1, lift + proud, lift)]
    return out


def proud_tab(name, width, offset, lift):
    r = rng(name + " tabs")
    def pieces(row):
        left = offset * (row % 2) + width * int(r.integers(16 // width - row % 2))
        return [(left, left + width - .25, round(r.uniform(*lift), 2))]
    return pieces


def proud_shakes(row):
    r = rng(f"roof shakes {row}")
    shakes = [split(x, 0, w, 16) for x, y, w, h in SHAKE if y == row * 16]
    return [(u0, u1, proud) for piece in shakes[::2] for proud in [round(r.uniform(.15, .4), 2)] for u0, _, u1, _, _ in piece]


def barrels():
    """Clay tiles: a row of half round barrels over flat pans."""
    out = []
    arc = [(.2, 0), (.75, .8), (1.9, 1.2), (3.05, .8), (3.6, 0)]
    for v0 in (0, 8):
        v1 = v0 + 8
        out += [sheet(0, v0, 16, v1, .05, .45), butt(0, 16, v1, .45, .05)]
        for u in range(0, 16, 4):
            top = [(u + a, h * .8) for a, h in arc]
            low = [(u + a, h + .4) for a, h in arc]
            out += [[[a, v0, h, a, v0], [c, v1, k, c, v1], [d, v1, m, d, v1], [b, v0, j, b, v0]]
                    for (a, h), (b, j), (c, k), (d, m) in zip(top, top[1:], low, low[1:])]
            out.append([[a, v1, h, a, v1 - .4 * (h > .5)] for a, h in reversed(low)])
    return out


def seams():
    """Metal pans with a folded rib where two of them meet."""
    out = [sheet(0, 0, 16, 16, 0, 0)]
    for u in (0, 8):
        out += [sheet(u, 0, u + .75, 16, .9, .9),
                [[u, 0, .9, u, 0], [u, 0, 0, u + .3, 0], [u, 16, 0, u + .3, 16], [u, 16, .9, u, 16]],
                [[u + .75, 16, .9, u + 1, 16], [u + .75, 16, 0, u + 1.25, 16], [u + .75, 0, 0, u + 1.25, 0], [u + .75, 0, .9, u + 1, 0]]]
    return out


def soffit(name):
    """Boards under a roof. The first number runs along them."""
    joint = -FINISHES[name][0]
    bead = name == "beadboard"
    width, gap = (2, .25) if bead else (4, .25)
    # Beadboard is painted with its boards running the other way.
    place = lambda u, v, lift, tv=None: [u, v, lift, v if tv is None else tv, u] if bead else [u, v, lift, u, v if tv is None else tv]
    out = [[place(0, 0, joint), place(0, 16, joint), place(16, 16, joint), place(16, 0, joint)]]
    for v0 in range(0, 16, width):
        v1 = v0 + width - gap
        out += [[place(0, v0, 0), place(0, v1, 0), place(16, v1, 0), place(16, v0, 0)],
                # Their edges are coloured by the outermost strip of the picture.
                [place(0, v1, 0, v1 - .25), place(0, v1, joint), place(16, v1, joint), place(16, v1, 0, v1 - .25)],
                [place(16, v0, 0), place(16, v0, joint, v0 + .25), place(0, v0, joint, v0 + .25), place(0, v0, 0)]]
    return out


ROOF_PANELS = {
    "charcoal_shingle": lapped(4, proud_tab("charcoal_shingle", 4, 2, (.15, .3)), .4),
    "brown_shingle": lapped(4, proud_tab("brown_shingle", 4, 2, (.15, .3)), .4),
    "slate": lapped(4, proud_tab("slate", 8, 4, (.15, .3)), .45),
    "cedar_shake": lapped(4, proud_shakes, .5),
    "clay_tile": barrels(),
    "standing_seam": seams(),
    **{name: soffit(name) for name in ("white_soffit", "wood_soffit", "beadboard")},
}
# How a covering ends: the thickness of its edge, then the caps on its ridges, which rise from low to high under the
# next cap, reach this far down each side, and take their picture from this far right on the covering's.
ROOF_CAPS = {
    "charcoal_shingle": dict(edge=.5, low=.6, high=.95, width=2.4, left=0),
    "brown_shingle": dict(edge=.5, low=.6, high=.95, width=2.4, left=0),
    "slate": dict(edge=.5, low=.7, high=1.05, width=2.4, left=0),
    "cedar_shake": dict(edge=.6, low=.8, high=1.2, width=2.4, left=0),
    "standing_seam": dict(edge=.3, low=.95, high=.95, width=1.8, left=2),
    "clay_tile": dict(edge=.6, low=1.4, high=1.8, width=2.2, left=0),
}
