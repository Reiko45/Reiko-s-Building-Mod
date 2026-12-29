package com.reiko.building.client;

import com.reiko.building.client.Polygons.Facet;
import com.reiko.building.layer.RoofLayer;
import com.reiko.building.layer.SoffitLayer;
import com.reiko.building.roof.RoofShape;
import com.reiko.building.roof.RoofShape.Base;
import com.reiko.building.roof.RoofShape.Edge;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/**
 * Builds the quads of one roof block: covering, decking, rafters, soffit, trim boards and ridge caps. Measures are in
 * sixteenths of a block, heights along the slope are measured straight up.
 *
 * <p>Quads kept under a side of the block are lit from the block beyond it, which is how the underside gets the light
 * of the attic. The game leaves them out when that side is covered.
 */
final class RoofMesher {
    /**
     * A repeating piece of covering or soffit, 16 units square and drawn flat. Corners are given as right, down the
     * slope, out from the surface, and the place on the texture.
     */
    record Panel(double[][][] faces) {
        static final Panel PLAIN = new Panel(new double[][][] {{{0, 0, 0, 0, 0}, {0, 16, 0, 0, 16}, {16, 16, 0, 16, 16}, {16, 0, 0, 16, 0}}});
    }

    /** How a covering ends: the thickness of its edge, and the caps over its ridges. */
    record Cap(double edge, double low, double high, double width, double left) {
    }

    /** What the roof is made of, from the model file. */
    record Materials(Map<String, Panel> panels, Map<String, Cap> caps, Map<String, TextureAtlasSprite> sprites) {
    }

    private static final double HAIR = 0.02;
    /** Thickness of the decking. */
    static final double DECK = 0.75;
    static final double RAFTER = 3.5;
    private static final double SLAB = RoofShape.THICKNESS;
    /** Thickness of the trim boards. */
    private static final double BOARD = 0.8;
    /** How far the covering hangs over past the decking, just clear of the trim boards. */
    private static final double DRIP = 1.3;
    /** Where the upright back of a block lies: just outside it, in front of window trim and studs that end there. */
    private static final double PROUD = 16.02;
    /** How far the caps hang over past the covering at the ends of a ridge or hip. */
    private static final double CAP_PAST = 0.15;
    /** A little more than the depth of the grooves in a soffit. */
    private static final double GROOVE = 0.4;
    /** How far a low roof runs on under the eave of the main roof above it, up to the fascia there. */
    private static final double TUCK = RoofShape.EAVE_CUT - 0.7;

    private final RoofLook look;
    private final Materials materials;
    private final RoofShape shape;
    private final int slopes;
    private final Map<Direction, List<BakedQuad>> out = new HashMap<>();
    /** The height at which the decking stops at an eave. */
    private final double eave;
    private final boolean bare;
    private final boolean finished;
    private final String trim;
    /** Everything is made for a slope of 45 degrees. How much of its rise a low roof is lowered by. */
    private final double lowered;
    /** How far a point that is raised off the surface moves towards the eave, and how far up, before it is lowered. */
    private final double liftOut;
    private final double liftUp;
    /** Height of something lying on the roof, measured straight up, for each unit of its thickness. */
    private final double thick;
    /** Pictures per block down the slope. */
    private final double courses;
    /** Where to keep what lies in the open air. A covered low roof is dark in its own block, and takes the light from the one above. */
    @Nullable
    private final Direction outside;

    private RoofMesher(RoofLook look, Materials materials) {
        this.look = look;
        this.materials = materials;
        shape = look.shape();
        slopes = shape.slopes();
        eave = shape.reach() ? -RoofShape.EAVE_REACH : RoofShape.EAVE_CUT;
        bare = look.cover() == RoofLayer.RAFTERS;
        finished = look.isFinished();
        trim = finished ? "vinyl" : "lumber";
        boolean low = look.low() != null;
        lowered = low ? 1 - look.low().pitch().slope() : 0;
        double run = 1 - lowered;
        double length = Math.hypot(1, run);
        liftOut = run / length;
        liftUp = 1 / length - lowered * liftOut;
        thick = low ? length : 1.4;
        courses = low ? 1 : 1.5;
        outside = low && !bare && look.low().closed() == 0 ? Direction.UP : null;
    }

    static Map<Direction, List<BakedQuad>> build(RoofLook look, Materials materials) {
        RoofMesher mesher = new RoofMesher(look, materials);
        if (look.upsideDown()) {
            mesher.upsideDown();
        } else {
            mesher.covering();
            mesher.eaves();
            mesher.sides();
            mesher.underside();
            mesher.creases();
            if (look.low() != null) {
                mesher.beams(look.low());
                mesher.closeBelowEave(look.low());
            }
        }
        return mesher.out;
    }

    // ---------------------------------------------------------------- places on the roof

    static double[] at(Direction uphill, double across, double height, double up, double u, double v) {
        double[] point = switch (uphill) {
            case SOUTH -> new double[] {16 - across, 0, height, u, v};
            case WEST -> new double[] {16 - height, 0, 16 - across, u, v};
            case NORTH -> new double[] {across, 0, 16 - height, u, v};
            default -> new double[] {height, 0, across, u, v};
        };
        point[1] = up;
        return point;
    }

    /** Brings a low roof down to its own slope. Slopes meet at the same heights whatever they are, so it is enough to go by the place. */
    private double[][] lowered(double[][] corners) {
        if (look.low() == null) {
            return corners;
        }
        double[][] moved = new double[corners.length][];
        for (int k = 0; k < corners.length; k++) {
            moved[k] = corners[k].clone();
            moved[k][1] += look.low().foot() - lowered * RoofShape.height(slopes, corners[k][0], corners[k][2]);
        }
        return moved;
    }

    /** The height that comes out level with another place on the slope. */
    private double level(double up, double height, double like) {
        return up + lowered * (height - like);
    }

    private void add(List<BakedQuad> quads, double[][] corners, TextureAtlasSprite sprite, double light) {
        Polygons.add(quads, lowered(corners), sprite, light);
    }

    private void addFacing(List<BakedQuad> quads, double[][] corners, TextureAtlasSprite sprite, double light, double x, double y, double z) {
        Polygons.addFacing(quads, lowered(corners), sprite, light, x, y, z);
    }

    private List<BakedQuad> list(@Nullable Direction side) {
        return out.computeIfAbsent(side, key -> new ArrayList<>());
    }

    private TextureAtlasSprite sprite(String name) {
        return materials.sprites.get(name);
    }

    private boolean isEave(Direction uphill) {
        return (shape.eaves() >> uphill.get2DDataValue() & 1) != 0;
    }

    /** Whether the slope ends in an eave on this side of the block. */
    private boolean isEaveSide(Direction side) {
        return isEave(side.getOpposite()) && RoofShape.edge(slopes, side) == Edge.LOW;
    }

    /** The flat pieces of the roof, made larger or smaller at its free edges. */
    private List<Facet> facets(double pastEdges, double pastEave) {
        return facets(pastEdges, pastEave, 0);
    }

    private List<Facet> facets(double pastEdges, double pastEave, double tuck) {
        double[] past = new double[4];
        for (Direction side : Direction.Plane.HORIZONTAL) {
            past[side.get2DDataValue()] = isEaveSide(side) ? Math.max(0, pastEave - eave) : look.has(side, RoofLook.RAKE | RoofLook.TOP) ? pastEdges
                    : look.has(side, RoofLook.TUCKED) ? tuck : 0;
        }
        List<Facet> facets = new ArrayList<>();
        for (Facet facet : Facet.of(slopes, -past[1], -past[2], 16 + past[3], 16 + past[0])) {
            Facet cut = isEave(facet.uphill()) ? facet.between(eave - pastEave, 99) : facet;
            if (!cut.isEmpty()) {
                facets.add(cut);
            }
        }
        return facets;
    }

    // ---------------------------------------------------------------- laying panels

    private interface Placement {
        /** Where a point of a panel goes. Panels are laid side by side, so its first two numbers can be of any size. */
        double[] place(double u, double v, double lift, double tu, double tv);
    }

    /** Repeats a panel over an outline given in its own measures. */
    private void lay(List<BakedQuad> quads, Panel panel, String texture, double[][] outline, double light, Placement placement) {
        if (outline.length < 3 || Math.abs(Polygons.area(outline)) < 1e-3) {
            return;
        }
        double[] min = outline[0].clone();
        double[] max = outline[0].clone();
        for (double[] corner : outline) {
            for (int i = 0; i < 2; i++) {
                min[i] = Math.min(min[i], corner[i]);
                max[i] = Math.max(max[i], corner[i]);
            }
        }
        TextureAtlasSprite sprite = sprite(texture);
        for (int i = (int) Math.floor((min[0] + 1e-6) / 16); i * 16 < max[0] - 1e-6; i++) {
            for (int j = (int) Math.floor((min[1] + 1e-6) / 16); j * 16 < max[1] - 1e-6; j++) {
                for (double[][] face : panel.faces) {
                    double[][] corners = new double[face.length][];
                    for (int k = 0; k < face.length; k++) {
                        corners[k] = face[k].clone();
                        corners[k][0] += 16 * i;
                        corners[k][1] += 16 * j;
                    }
                    corners = Polygons.clipTo(corners, 0, 1, outline);
                    if (face[0][1] > 1e-6 && isAcross(corners, min[1])) {
                        // The edge of a course that ends right here is drawn by the block above.
                        continue;
                    }
                    double[][] placed = new double[corners.length][];
                    for (int k = 0; k < corners.length; k++) {
                        placed[k] = placement.place(corners[k][0], corners[k][1], corners[k][2], corners[k][3], corners[k][4]);
                    }
                    add(quads, placed, sprite, light);
                }
            }
        }
    }

    private static boolean isAcross(double[][] corners, double line) {
        for (double[] corner : corners) {
            if (Math.abs(corner[1] - line) > 1e-6) {
                return false;
            }
        }
        return true;
    }

    private double down(double height) {
        return (16 - height) * courses + look.phase();
    }

    private double height(double down) {
        return 16 - (down - look.phase()) / courses;
    }

    /** Covers a facet from above. */
    private void layOnTop(List<BakedQuad> quads, Panel panel, String texture, Facet facet) {
        double[][] outline = facet.outline().clone();
        for (int k = 0; k < outline.length; k++) {
            outline[k] = new double[] {outline[k][0], down(outline[k][1])};
        }
        lay(quads, panel, texture, outline, 1, (u, v, lift, tu, tv) -> {
            double height = height(v);
            return at(facet.uphill(), u, height - lift * liftOut, height + lift * liftUp, tu, tv);
        });
    }

    /** Covers a facet from below, a given distance under the surface. */
    private void layUnder(List<BakedQuad> quads, Panel panel, String texture, Facet facet, double drop, double light) {
        double[][] outline = facet.outline().clone();
        for (int k = 0; k < outline.length; k++) {
            outline[k] = new double[] {16 - outline[k][0], down(outline[k][1])};
        }
        lay(quads, panel, texture, outline, light, (u, v, lift, tu, tv) -> {
            double height = height(v);
            return at(facet.uphill(), 16 - u, height + lift * liftOut, height - drop - lift * liftUp, tu, tv);
        });
    }

    /** Covers the ground plan of a facet from below at a level height. Boards run from the wall out to the eave. */
    private void layLevel(List<BakedQuad> quads, Panel panel, String texture, Facet facet, double level) {
        double[][] outline = facet.outline().clone();
        for (int k = 0; k < outline.length; k++) {
            outline[k] = new double[] {16 - outline[k][1], outline[k][0]};
        }
        lay(quads, panel, texture, outline, 1, (u, v, lift, tu, tv) -> at(facet.uphill(), v, 16 - u, level - lift, tu, tv));
    }

    /** An upright strip along a slope, facing down it (or up it), from one height above the ground to another. */
    private void upright(List<BakedQuad> quads, String texture, Direction uphill, double height, double left, double right, double bottom, double top,
                         boolean facingDown, double light) {
        double tall = Math.min(16, top - bottom);
        for (double from = left; from < right - 1e-6; from = Math.min(right, from + 16)) {
            double to = Math.min(right, from + 16);
            double[][] corners = {at(uphill, from, height, bottom, 0, tall), at(uphill, from, height, top, 0, 0),
                    at(uphill, to, height, top, to - from, 0), at(uphill, to, height, bottom, to - from, tall)};
            double sign = facingDown ? -1 : 1;
            addFacing(quads, corners, sprite(texture), light, sign * uphill.getStepX(), 0, sign * uphill.getStepZ());
        }
    }

    // ---------------------------------------------------------------- the parts

    private String covering(RoofLayer cover) {
        String name = cover == RoofLayer.DECKING ? "sheathing" : cover.getSerializedName();
        String varied = look.variant() == 0 ? name : name + "_" + (look.variant() + 1);
        return materials.sprites.containsKey(varied) ? varied : name;
    }

    private void covering() {
        if (bare) {
            return;
        }
        String texture = covering(look.cover());
        Panel panel = materials.panels.getOrDefault(look.cover().getSerializedName(), Panel.PLAIN);
        double drip = finished ? DRIP : 0;
        // At an eave it also has to clear the fascia.
        double past = finished ? BOARD + 0.7 : 0;
        List<BakedQuad> quads = list(outside);
        for (Facet facet : facets(drip, past, TUCK)) {
            layOnTop(quads, panel, texture, facet);
            if (finished) {
                double edge = materials.caps.get(look.cover().getSerializedName()).edge();
                if (isEave(facet.uphill())) {
                    layUnder(list(null), Panel.PLAIN, texture, facet.between(-99, eave - BOARD), 0, 1);
                    double[] width = facet.widthAt(eave - past);
                    if (width != null) {
                        upright(quads, texture, facet.uphill(), eave - past, width[0], width[1], eave - past, eave - past + edge * thick, true, 1);
                    }
                }
                if (RoofShape.edge(slopes, facet.uphill()) == Edge.HIGH && look.has(facet.uphill(), RoofLook.TOP)) {
                    layUnder(list(null), Panel.PLAIN, texture, facet.between(16 + BOARD, 99), 0, 1);
                    double[] width = facet.widthAt(16 + drip);
                    if (width != null) {
                        upright(quads, texture, facet.uphill(), 16 + drip, width[0], width[1], 16 + drip, 16 + drip + edge * thick, false, 1);
                    }
                }
            }
        }
        if (finished) {
            double edge = materials.caps.get(look.cover().getSerializedName()).edge();
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (look.has(side, RoofLook.RAKE)) {
                    alongSide(side, eave - past, look.has(side.getClockWise(), RoofLook.TUCKED) || look.has(side.getCounterClockWise(), RoofLook.TUCKED) ? 16 + TUCK : 16 + drip, (from, to) -> {
                        slanted(quads, texture, side, drip, from, to, 0, edge * thick, true);
                    });
                    alongSide(side, eave - BOARD, 16 + BOARD, (from, to) -> beneath(list(null), texture, side, BOARD, drip, from, to, 0));
                }
            }
        } else {
            for (Facet facet : facets(0, 0)) {
                double[] width = isEave(facet.uphill()) ? facet.widthAt(eave) : null;
                if (width != null) {
                    upright(quads, "sheathing", facet.uphill(), eave, width[0], width[1], eave - DECK, eave, true, 1);
                }
            }
        }
    }

    /** The boards across the lower ends of the rafters. */
    private void eaves() {
        double front = eave - BOARD;
        double bottom = eave - SLAB;
        for (Facet facet : facets(BOARD, BOARD)) {
            double[] width = isEave(facet.uphill()) ? facet.widthAt(front) : null;
            if (width == null) {
                continue;
            }
            Direction uphill = facet.uphill();
            double top = finished ? front - 0.05 : eave - DECK;
            double foot = level(bottom, front, eave);
            upright(list(outside), trim, uphill, front, width[0], width[1], foot, top, true, 1);
            // It is mitred at the corners of the roof.
            double[] inner = facet.widthAt(eave);
            inner = inner == null ? width : inner;
            // Without a soffit it can be seen from behind. A flat soffit closes its own ends.
            double behind = bare || shape.base() == Base.OPEN && look.soffit() == SoffitLayer.NONE ? eave - DECK
                    : shape.base() == Base.BOXED && look.soffit() != SoffitLayer.NONE ? 0 : bottom + 0.6;
            upright(list(null), trim, uphill, eave, inner[0], inner[1], bottom, behind, false, 1);
            if (!finished) {
                addFacing(list(outside), new double[][] {at(uphill, width[0], front, top, 0, 0), at(uphill, inner[0], eave, top, 0, 1),
                        at(uphill, inner[1], eave, top, 16, 1), at(uphill, width[1], front, top, 16, 0)}, sprite(trim), 1, 0, 1, 0);
            }
            double[][] under = {at(uphill, width[0], front, foot, 0, 0), at(uphill, inner[0], eave, bottom, 0, 1),
                    at(uphill, inner[1], eave, bottom, 16, 1), at(uphill, width[1], front, foot, 16, 0)};
            addFacing(list(null), under, sprite(trim), 1, 0, -1, 0);
        }
    }

    private interface Run {
        void draw(double[] from, double[] to);
    }

    /** Goes along a side of the block in up to two straight runs. Ends are given as the place along the side and the height there. */
    private void alongSide(Direction side, double lowest, double highest, Run run) {
        Direction first = RoofShape.slopeOnSide(slopes, side, 0);
        Direction second = RoofShape.slopeOnSide(slopes, side, 1);
        boolean alongX = side.getAxis() == Direction.Axis.Z;
        for (int half = 0; half < 2; half++) {
            Direction uphill = half == 0 ? first : second;
            if (half == 1 && first == second) {
                return;
            }
            double from = half == 0 ? 0 : 8;
            double to = first == second ? 16 : from + 8;
            double heightFrom = RoofShape.plane(uphill, alongX ? from : 0, alongX ? 0 : from);
            double rising = uphill.getAxisDirection().getStep();
            // Run on past the block at a free end.
            double low = isEave(uphill) ? lowest : 0;
            double high = look.has(uphill, RoofLook.TOP | RoofLook.TUCKED) && RoofShape.edge(slopes, uphill) == Edge.HIGH ? highest : 16;
            double[] a = {from, heightFrom};
            double[] b = {to, heightFrom + rising * (to - from)};
            for (double[] end : new double[][] {a, b}) {
                boolean onRim = end[0] == 0 || end[0] == 16;
                double height = onRim && end[1] == 0 || end[1] < low ? low : onRim && end[1] == 16 ? high : end[1];
                end[0] += (height - end[1]) * rising;
                end[1] = height;
            }
            if (b[0] - a[0] > 1e-3) {
                run.draw(a, b);
            }
        }
    }

    private static double[] beside(Direction side, double along, double out, double up, double u, double v) {
        double edge = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16 + out : -out;
        return side.getAxis() == Direction.Axis.X ? new double[] {edge, up, along, u, v} : new double[] {along, up, edge, u, v};
    }

    /** A strip along a side of the block that follows the slope, between two distances above the surface. */
    private void slanted(List<BakedQuad> quads, String texture, Direction side, double out, double[] from, double[] to, double bottom, double top, boolean outward) {
        double sign = outward ? 1 : -1;
        double tall = Math.min(16, top - bottom);
        double length = Math.min(16, to[0] - from[0]);
        addFacing(quads, new double[][] {beside(side, from[0], out, from[1] + bottom, 0, tall), beside(side, from[0], out, from[1] + top, 0, 0),
                beside(side, to[0], out, to[1] + top, length, 0), beside(side, to[0], out, to[1] + bottom, length, tall)},
                sprite(texture), 1, sign * side.getStepX(), 0, sign * side.getStepZ());
    }

    /** The underside of something that sticks out past a side of the block. */
    private void beneath(List<BakedQuad> quads, String texture, Direction side, double inner, double outer, double[] from, double[] to, double drop) {
        double length = Math.min(16, to[0] - from[0]);
        addFacing(quads, new double[][] {beside(side, from[0], inner, from[1] - drop, 0, 0), beside(side, from[0], outer, from[1] - drop, 0, outer - inner),
                beside(side, to[0], outer, to[1] - drop, length, outer - inner), beside(side, to[0], inner, to[1] - drop, length, 0)},
                sprite(texture), 1, 0, -1, 0);
    }

    /** Trim along gable ends and at the top of a roof, and whatever closes the space under the slope. */
    private void sides() {
        List<BakedQuad> quads = list(outside);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (look.has(side, RoofLook.FLASHING)) {
                flashing(side);
            }
            if (look.has(side, RoofLook.RAKE)) {
                double top = finished ? 0.15 : bare ? -DECK : 0.05;
                double bottom = -SLAB - (finished ? 0.5 : 0);
                boolean tucked = look.has(side.getClockWise(), RoofLook.TUCKED) || look.has(side.getCounterClockWise(), RoofLook.TUCKED);
                alongSide(side, eave - BOARD, bare || tucked ? 16 : 16 + BOARD, (from, to) -> {
                    slanted(quads, trim, side, BOARD, from, to, bottom, top, true);
                    beneath(list(null), trim, side, 0, BOARD, from, to, -bottom);
                    if (!finished) {
                        addFacing(quads, new double[][] {beside(side, from[0], 0, from[1] + top, 0, 0), beside(side, from[0], BOARD, from[1] + top, 0, 1),
                                beside(side, to[0], BOARD, to[1] + top, 16, 1), beside(side, to[0], 0, to[1] + top, 16, 0)}, sprite(trim), 1, 0, 1, 0);
                    }
                    slanted(list(null), trim, side, 0, from, to, bottom, finished ? -DECK : top, false);
                });
            }
            if (look.has(side, RoofLook.FILL)) {
                alongSide(side, eave, 16, (from, to) -> fill(quads, side, from, to, DECK));
                for (Direction wall : List.of(side.getClockWise(), side.getCounterClockWise())) {
                    if (look.has(wall, RoofLook.LEDGER | RoofLook.BACK)) {
                        seal(quads, side, wall);
                    }
                }
            }
            if (RoofShape.edge(slopes, side) != Edge.HIGH) {
                continue;
            }
            boolean top = look.has(side, RoofLook.TOP);
            if (look.has(side, RoofLook.LEDGER) || top && bare) {
                ledger(side);
            }
            if (top) {
                double left = look.has(side.getCounterClockWise(), RoofLook.RAKE) ? -BOARD : 0;
                double right = look.has(side.getClockWise(), RoofLook.RAKE) ? 16 + BOARD : 16;
                if (bare) {
                    // The same board as on a wall, so that a row of rafters can run on past the end of one.
                    upright(quads, "lumber", side, 16, left, right, 16 - RAFTER - 0.6, 16 - DECK, false, 1);
                } else {
                    double bottom = 16 - SLAB - 0.5;
                    double foot = level(bottom, 16 + BOARD, 16);
                    double head = level(16.6, 16 + BOARD, 16);
                    upright(quads, trim, side, 16 + BOARD, left, right, foot, head, false, 1);
                    upright(list(null), trim, side, 16, left, right, bottom, 16, true, 1);
                    addFacing(list(null), new double[][] {at(side, left, 16, bottom, 0, 0), at(side, left, 16 + BOARD, foot, 0, 1),
                            at(side, right, 16 + BOARD, foot, 16, 1), at(side, right, 16, bottom, 16, 0)}, sprite(trim), 1, 0, -1, 0);
                    if (!finished) {
                        addFacing(quads, new double[][] {at(side, left, 16, 16.6, 0, 0), at(side, left, 16 + BOARD, head, 0, 1),
                                at(side, right, 16 + BOARD, head, 16, 1), at(side, right, 16, 16.6, 16, 0)}, sprite(trim), 1, 0, 1, 0);
                    }
                }
            }
            if (look.has(side, RoofLook.STEP)) {
                upright(list(side), look.soffit() == SoffitLayer.NONE ? "lumber" : look.soffit().getSerializedName(), side, PROUD, 0, 16, 16 - SLAB, 16, false, 1);
            }
            if (look.has(side, RoofLook.BACK)) {
                back(side, 0, look.has(side, RoofLook.STEP) ? 16 - SLAB : 16);
            }
        }
    }

    /** Bent metal where a roof meets a chimney or a wall, which keeps the water out of the joint. */
    private void flashing(Direction side) {
        double tall = look.low() == null ? 3.5 : 2;
        double deep = 0.25;
        TextureAtlasSprite sprite = sprite("flashing");
        List<BakedQuad> quads = list(outside);
        if (RoofShape.edge(slopes, side) == Edge.HIGH) {
            double top = level(16 + tall, 16 - deep, 16);
            upright(quads, "flashing", side, 16 - deep, 0, 16, 16 - deep, top, true, 1);
            addFacing(quads, new double[][] {at(side, 0, 16 - deep, top, 0, 0), at(side, 0, 16, 16 + tall, 0, 1), at(side, 16, 16, 16 + tall, 16, 1), at(side, 16, 16 - deep, top, 16, 0)},
                    sprite, 1, 0, 1, 0);
            flashingEnds(quads, side, 16 - deep, 16, top, 16 + tall);
            return;
        }
        if (RoofShape.edge(slopes, side) == Edge.LOW) {
            // Behind a chimney the water runs up against it.
            Direction uphill = side.getOpposite();
            double top = level(tall, deep, 0);
            upright(quads, "flashing", uphill, deep, 0, 16, deep, top, false, 1);
            addFacing(quads, new double[][] {at(uphill, 0, 0, tall, 0, 0), at(uphill, 0, deep, top, 0, 1), at(uphill, 16, deep, top, 16, 1), at(uphill, 16, 0, tall, 16, 0)},
                    sprite, 1, 0, 1, 0);
            flashingEnds(quads, uphill, 0, deep, tall, top);
            return;
        }
        alongSide(side, eave - BOARD - 0.7, 16, (from, to) -> {
            slanted(quads, "flashing", side, -deep, from, to, 0, tall, false);
            addFacing(quads, new double[][] {beside(side, from[0], -deep, from[1] + tall, 0, 0), beside(side, from[0], 0, from[1] + tall, 0, 1),
                    beside(side, to[0], 0, to[1] + tall, 16, 1), beside(side, to[0], -deep, to[1] + tall, 16, 0)}, sprite, 1, 0, 1, 0);
            boolean alongX = side.getAxis() == Direction.Axis.Z;
            for (double[] end : List.of(from, to)) {
                double sign = end == from ? -1 : 1;
                // A hair further in than the ends of the roofing.
                end = new double[] {end[0] - sign * HAIR, end[1]};
                addFacing(quads, new double[][] {beside(side, end[0], 0, end[1], 0, 4), beside(side, end[0], -deep, end[1], 0.5, 4), beside(side, end[0], -deep, end[1] + tall, 0.5, 0),
                        beside(side, end[0], 0, end[1] + tall, 0, 0)}, sprite, 1, alongX ? sign : 0, 0, alongX ? 0 : sign);
            }
        });
    }

    /** The narrow ends of the metal across a slope, between two heights along that. */
    private void flashingEnds(List<BakedQuad> quads, Direction uphill, double low, double high, double topLow, double topHigh) {
        Direction across = uphill.getClockWise();
        for (double end : new double[] {HAIR, 16 - HAIR}) {
            double sign = end < 8 ? -1 : 1;
            addFacing(quads, new double[][] {at(uphill, end, low, low, 0, 4), at(uphill, end, high, high, 0.5, 4), at(uphill, end, high, topHigh, 0.5, 0), at(uphill, end, low, topLow, 0, 0)},
                    sprite("flashing"), 1, sign * across.getStepX(), 0, sign * across.getStepZ());
        }
    }

    /** What the posts of a porch carry. */
    private void beams(RoofLook.Low low) {
        for (RoofLook.Beam beam : low.beams()) {
            Timber.beam(new Joinery(Timber.across(beam.axis()), Timber.along(beam.axis()), new Joinery.Quads()), list(null), sprite(Timber.picture(beam.wood())),
                    beam.across(), beam.from(), beam.to(), beam.bottom(), beam.top(), beam.lowEnd(), beam.highEnd());
        }
    }

    /** Boards that fill the gap between a low roof and the eave of the steep roof above it, in line with the fascia there. */
    private void closeBelowEave(RoofLook.Low low) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            int bits = low.closed() >> side.get2DDataValue();
            if ((bits & 0x11) == 0) {
                continue;
            }
            double front = (bits & 0x10) != 0 ? RoofShape.EAVE_CUT - BOARD : 0;
            // The fascia reaches a little below its block.
            double top = (bits & 0x10) != 0 ? 16 + RoofShape.EAVE_CUT - SLAB : 16;
            // From left to right, seen from outside.
            double from = closedInset(low, side.getClockWise());
            double to = 16 - closedInset(low, side.getCounterClockWise());
            double[] breaks = {from, front, 8, 16 - front, to};
            double last = from;
            for (double next : breaks) {
                if (next > last + 1e-6 && next <= to) {
                    closingBoard(low, side, front, last, next, top);
                    last = next;
                }
            }
        }
    }

    private static double closedInset(RoofLook.Low low, Direction side) {
        return (low.closed() >> side.get2DDataValue() & 0x10) != 0 ? RoofShape.EAVE_CUT - BOARD : 0;
    }

    private void closingBoard(RoofLook.Low low, Direction side, double front, double from, double to, double top) {
        double[][] outer = new double[2][];
        double[][] inner = new double[2][];
        for (int k = 0; k < 2; k++) {
            outer[k] = onRoof(low, side, k == 0 ? from : to, front);
            inner[k] = onRoof(low, side, k == 0 ? from : to, front + BOARD);
        }
        board(outer, side, 1, top);
        if (bare) {
            // Seen between the rafters from below.
            board(inner, side, -1, top);
            Polygons.addFacing(list(null), new double[][] {outer[0], outer[1], inner[1], inner[0]}, sprite(trim), 1, 0, -1, 0);
        }
    }

    private void board(double[][] foot, Direction side, int sign, double top) {
        if (Math.min(foot[0][1], foot[1][1]) >= top - 1e-3) {
            return;
        }
        double[][] corners = new double[4][];
        for (int k = 0; k < 4; k++) {
            double[] like = foot[k == 0 || k == 3 ? 0 : 1];
            double up = k < 2 ? Math.min(top, like[1]) : top;
            corners[k] = new double[] {like[0], up, like[2], like[3], 16 - up};
        }
        Polygons.addFacing(list(null), corners, sprite(trim), 1, sign * side.getStepX(), 0, sign * side.getStepZ());
    }

    /** A point on top of the framing or the decking, seen from outside: from the left, and in from a side of the block. */
    private double[] onRoof(RoofLook.Low low, Direction side, double left, double in) {
        Direction right = side.getCounterClockWise();
        double x = 8 + right.getStepX() * (left - 8) + side.getStepX() * (8 - in);
        double z = 8 + right.getStepZ() * (left - 8) + side.getStepZ() * (8 - in);
        double height = RoofShape.height(slopes, x, z);
        return new double[] {x, low.foot() + (1 - lowered) * height - (bare ? DECK : 0), z, left, in};
    }

    /** Closes the side of a boxed roof from the bottom of the block up to a distance under the slope. */
    private void fill(List<BakedQuad> quads, Direction side, double[] from, double[] to, double gap) {
        // At an eave it also covers the ends of the soffit.
        double floor = shape.base() == Base.BOXED && !look.upsideDown() ? -0.3 : 0;
        double[][] outline = Polygons.clip(new double[][] {{from[0], -99}, {from[0], from[1] - gap}, {to[0], to[1] - gap}, {to[0], -99}}, 1, 1, 1, 0, floor);
        double[][] corners = new double[outline.length][];
        for (int k = 0; k < outline.length; k++) {
            // Just outside the block, where the outermost board of the soffit has its own edge.
            corners[k] = beside(side, outline[k][0], 0.02, outline[k][1], Math.clamp(outline[k][0], 0, 16), Math.clamp(16 - outline[k][1], 0, 16));
        }
        addFacing(quads, corners, sprite(finished ? "vinyl" : "sheathing"), look.lightBehind(side), side.getStepX(), 0, side.getStepZ());
    }

    /** Closes the joint between a filled side and the wall behind it, down to the bottom of the grooves in the wall's finish. */
    private void seal(List<BakedQuad> quads, Direction side, Direction wall) {
        double end = wall.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16 : 0;
        double past = end + 0.1 * wall.getAxisDirection().getStep();
        double top = 16 - DECK;
        TextureAtlasSprite sprite = sprite(finished ? "vinyl" : "sheathing");
        double light = look.lightBehind(side);
        addFacing(quads, new double[][] {beside(side, end, 0.02, 0, 0, 16), beside(side, end, 0.02, top, 0, DECK),
                beside(side, past, 0.02, top, 1, DECK), beside(side, past, 0.02, 0, 1, 16)}, sprite, light, side.getStepX(), 0, side.getStepZ());
        if (look.has(wall, RoofLook.LEDGER)) {
            addFacing(quads, new double[][] {beside(side, end, 0.02, 0, 0, 16), beside(side, end, 0.02, top, 0, DECK),
                    beside(side, end, -16, top, 16, DECK), beside(side, end, -16, 0, 16, 16)}, sprite, light, wall.getStepX(), 0, wall.getStepZ());
        }
    }

    /** The upright back of a boxed roof, seen from inside. */
    private void back(Direction side, double bottom, double top) {
        SoffitLayer soffit = look.soffit();
        boolean turned = soffit != SoffitLayer.NONE && soffit != SoffitLayer.BEADBOARD;
        double[][] corners = new double[4][];
        for (int k = 0; k < 4; k++) {
            double across = k < 2 ? 0 : 16;
            double up = k == 0 || k == 3 ? bottom : top;
            corners[k] = at(side, across, PROUD, up, turned ? 16 - up : across, turned ? across : 16 - up);
        }
        addFacing(list(side), corners, sprite(soffit == SoffitLayer.NONE ? "roof_underside" : soffit.getSerializedName()), 1, side.getStepX(), 0, side.getStepZ());
    }

    /** Where to keep faces that look down into the attic, so that they get its light. */
    @Nullable
    private Direction atticSide(Direction uphill) {
        return bare || look.low() != null ? null : shape.base() == Base.OPEN ? Direction.DOWN : RoofShape.edge(slopes, uphill) == Edge.HIGH && !look.has(uphill, RoofLook.BLIND) ? uphill : null;
    }

    private void underside() {
        SoffitLayer soffit = look.soffit();
        String boards = soffit.getSerializedName();
        Panel panel = materials.panels.getOrDefault(boards, Panel.PLAIN);
        if (shape.base() == Base.BOXED) {
            for (Facet facet : facets(0, 0)) {
                if (soffit != SoffitLayer.NONE) {
                    layLevel(list(bare ? null : Direction.DOWN), panel, boards, facet, 0);
                    // The ends of its grooves, at the wall and at the fascia.
                    double[] width = look.has(facet.uphill(), RoofLook.RIDGE) ? null : facet.widthAt(16);
                    if (width != null) {
                        upright(list(bare ? null : Direction.DOWN), boards, facet.uphill(), PROUD, width[0], width[1], 0, GROOVE, true, 1);
                    }
                    width = isEave(facet.uphill()) ? facet.widthAt(eave) : null;
                    if (width != null) {
                        upright(list(bare ? null : Direction.DOWN), boards, facet.uphill(), eave, width[0], width[1], 0, GROOVE, false, 1);
                    }
                    if (bare) {
                        double[][] top = facet.outline().clone();
                        for (int k = 0; k < top.length; k++) {
                            top[k] = at(facet.uphill(), top[k][0], top[k][1], 0.5, Math.clamp(top[k][0], 0, 16), Math.clamp(top[k][1], 0, 16));
                        }
                        addFacing(list(null), top, sprite("sheathing"), 1, 0, 1, 0);
                    }
                } else {
                    // The picture has its rafters running down, so it is turned to run them out to the eave.
                    double[][] flat = facet.outline().clone();
                    for (int k = 0; k < flat.length; k++) {
                        flat[k] = at(facet.uphill(), flat[k][0], flat[k][1], 0, Math.clamp(flat[k][0], 0, 16), Math.clamp(16 - flat[k][1], 0, 16));
                    }
                    addFacing(list(Direction.DOWN), flat, sprite("roof_underside"), 1, 0, -1, 0);
                }
                double[] width = look.has(facet.uphill(), RoofLook.LEDGER) ? facet.widthAt(16) : null;
                if (width != null) {
                    // Runs on into the hollows of the finish on the wall.
                    String under = soffit == SoffitLayer.NONE ? "sheathing" : boards;
                    addFacing(list(bare ? null : Direction.DOWN), new double[][] {at(facet.uphill(), width[0], 16, 0, 0, width[0]), at(facet.uphill(), width[0], 17, 0, 1, width[0]),
                            at(facet.uphill(), width[1], 17, 0, 1, width[1]), at(facet.uphill(), width[1], 16, 0, 0, width[1])}, sprite(under), 1, 0, -1, 0);
                }
                if (bare) {
                    framing(facet, null, 1, 0);
                }
            }
            return;
        }
        for (Facet facet : facets(0, 0)) {
            Direction uphill = facet.uphill();
            if (shape.base() == Base.OPEN || bare) {
                under(facet, atticSide(uphill), 1, shape.base() == Base.OPEN ? -99 : 0, panel, boards);
            } else if (shape.base() == Base.SEATED) {
                Direction side = atticSide(uphill);
                double light = side == null ? 0.4 : 1;
                under(facet, side, light, 0, panel, boards);
                double[][] sill = facet.between(SLAB, 99).outline().clone();
                for (int k = 0; k < sill.length; k++) {
                    sill[k] = at(uphill, sill[k][0], sill[k][1], 0.05, Math.clamp(sill[k][0], 0, 16), Math.clamp(16 - sill[k][1], 0, 16));
                }
                addFacing(list(side), sill, sprite("lumber"), light, 0, 1, 0);
            }
            if (shape.base() != Base.OPEN && isEave(uphill) && shape.reach()) {
                // The short piece in front of the wall.
                Facet front = facet.between(-99, 0);
                if (bare) {
                    framing(front, null, 1, -99);
                } else {
                    layUnder(list(null), panel, soffit == SoffitLayer.NONE ? trim : boards, front, SLAB, 1);
                }
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (look.has(side, RoofLook.WALL)) {
                // Closes the way up between the finish of the wall and the roof beside it. Without a soffit most of it is there already.
                double highest = shape.base() == Base.SEATED && soffit == SoffitLayer.NONE ? DECK : 99;
                double deep = 2.2;
                double[] edge = {side == Direction.EAST ? 16 - deep : 0, side == Direction.SOUTH ? 16 - deep : 0,
                        side == Direction.WEST ? deep : 16, side == Direction.NORTH ? deep : 16};
                for (Facet facet : Facet.of(slopes, edge[0], edge[1], edge[2], edge[3])) {
                    layUnder(list(null), Panel.PLAIN, "sheathing", facet.between(isEave(facet.uphill()) ? eave : -99, highest), DECK, look.lightBehind(side));
                }
            }
        }
        if (shape.base() != Base.OPEN && shape.eaves() != 0 && !shape.reach() && !bare) {
            // A post under the eave, which stands out in front of the fascia.
            addFacing(list(null), new double[][] {{0, 0.02, 0, 0, 0}, {0, 0.02, 16, 0, 16}, {16, 0.02, 16, 16, 16}, {16, 0.02, 0, 16, 0}}, sprite(trim), 1, 0, 1, 0);
        }
    }

    /** Everything under one facet, down to a level. */
    private void under(Facet facet, @Nullable Direction side, double light, double level, Panel panel, String boards) {
        boolean hasSoffit = look.soffit() != SoffitLayer.NONE;
        if (hasSoffit) {
            layUnder(list(side), panel, boards, facet.between(level + SLAB, 99), SLAB, light);
            if (bare) {
                Facet part = facet.between(level + RAFTER, 99);
                double[][] top = part.outline().clone();
                for (int k = 0; k < top.length; k++) {
                    top[k] = at(facet.uphill(), top[k][0], top[k][1], top[k][1] - RAFTER, Math.clamp(top[k][0], 0, 16), Math.clamp(top[k][1], 0, 16));
                }
                addFacing(list(null), top, sprite("sheathing"), 1, 0, 1, 0);
            }
        }
        if (!bare && !hasSoffit) {
            layUnder(list(side), Panel.PLAIN, "sheathing", facet.between(level + DECK, 99), DECK, light);
        }
        if (bare || !hasSoffit) {
            framing(facet, side, light, level);
        }
    }

    /** Two rafters per block, running up the slope. */
    private void framing(Facet facet, @Nullable Direction side, double light, double level) {
        Direction uphill = facet.uphill();
        List<BakedQuad> quads = list(side);
        // The ends in front of a wall lie below the block, where the picture has to be taken from higher up.
        double shift = level < 0 && shape.base() != Base.OPEN ? 4 : 0;
        for (double left : new double[] {3, 11}) {
            // A hair wider than the studs of an open wall, which run up right beside them.
            double right = left + 2 + 0.03;
            Facet strip = facet.strip(left - 0.03, right);
            if (strip.isEmpty()) {
                continue;
            }
            Facet low = strip.between(level + RAFTER, 99);
            layUnder(quads, Panel.PLAIN, "lumber_vertical", low, RAFTER, light);
            if (bare) {
                double[][] top = strip.between(level + DECK, 99).outline().clone();
                for (int k = 0; k < top.length; k++) {
                    top[k] = at(uphill, top[k][0], top[k][1], top[k][1] - DECK, Math.clamp(top[k][0], 0, 16), Math.clamp(16 - top[k][1] - shift, 0, 16));
                }
                addFacing(quads, top, sprite("lumber_vertical"), light, 0, 1, 0);
            }
            for (double across : new double[] {left - 0.03, right}) {
                double lowest = Double.MAX_VALUE;
                double highest = -Double.MAX_VALUE;
                for (double[] corner : strip.outline()) {
                    if (Math.abs(corner[0] - across) < 1e-3) {
                        lowest = Math.min(lowest, corner[1]);
                        highest = Math.max(highest, corner[1]);
                    }
                }
                if (highest - lowest < 1e-3) {
                    continue;
                }
                double[][] cheek = {{lowest, lowest - RAFTER}, {lowest, lowest - DECK}, {highest, highest - DECK}, {highest, highest - RAFTER}};
                cheek = level > -99 ? Polygons.clip(cheek, 1, 1, 1, 0, level) : cheek;
                double[][] corners = new double[cheek.length][];
                for (int k = 0; k < cheek.length; k++) {
                    corners[k] = at(uphill, across, cheek[k][0], cheek[k][1], Math.clamp(cheek[k][0] + shift, 0, 16), Math.clamp(4 + cheek[k][0] - cheek[k][1], 0, 16));
                }
                Direction along = uphill.getClockWise();
                double sign = across < left ? -1 : 1;
                addFacing(quads, corners, sprite("lumber"), light, sign * along.getStepX(), 0, sign * along.getStepZ());
            }
        }
    }

    // ---------------------------------------------------------------- ridges, hips and valleys

    private void creases() {
        for (int sector = 0; sector < 8; sector++) {
            Direction before = RoofShape.slope(slopes, sector + 7 & 7);
            Direction after = RoofShape.slope(slopes, sector);
            if (before == after) {
                continue;
            }
            double angle = Math.toRadians(45 * sector);
            double dx = Math.rint(Math.cos(angle) * 1.4);
            double dz = Math.rint(Math.sin(angle) * 1.4);
            // The lower of the two slopes shows on a ridge or hip, the higher one in a valley.
            boolean convex = RoofShape.plane(after, 8 + 4 * dx - dz, 8 + 4 * dz + dx) < RoofShape.plane(before, 8 + 4 * dx - dz, 8 + 4 * dz + dx);
            Direction side = dx == 0 || dz == 0 ? Direction.fromDelta((int) dx, 0, (int) dz) : null;
            boolean atRake = side != null && look.has(side, RoofLook.RAKE);
            boolean atEave = (isEave(before) || isEave(after)) && RoofShape.plane(after, 8 + dx, 8 + dz) < 8;
            double size = Math.hypot(dx, dz);
            double[] from = {8, 8};
            if (finished && convex) {
                double length = atRake ? 8 + DRIP + CAP_PAST : atEave ? 8 - eave + BOARD + 0.7 + CAP_PAST : 8;
                double[] to = {8 + dx * length, 8 + dz * length};
                double least = atEave && !atRake ? eave - BOARD - 0.7 - CAP_PAST : -99;
                cap(before, from, to, dz / size, -dx / size, atRake || atEave, least);
                cap(after, from, to, -dz / size, dx / size, atRake || atEave, least);
            }
            if ((bare || look.soffit() == SoffitLayer.NONE) && !shape.base().isClosed()) {
                double length = atEave ? 8 - eave : 8;
                beam(after, from, new double[] {8 + dx * length, 8 + dz * length}, dx / size, dz / size);
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (!look.has(side, RoofLook.RIDGE)) {
                continue;
            }
            Direction right = side.getClockWise();
            double left = look.has(right.getOpposite(), RoofLook.RAKE) ? -DRIP - CAP_PAST : 0;
            double end = look.has(right, RoofLook.RAKE) ? 16 + DRIP + CAP_PAST : 16;
            if (finished) {
                double[] a = at(side, left, 16, 0, 0, 0);
                double[] b = at(side, end, 16, 0, 0, 0);
                cap(side, new double[] {a[0], a[2]}, new double[] {b[0], b[2]}, -side.getStepX(), -side.getStepZ(), left < 0 || end > 16, -99);
            }
            ledger(side);
        }
    }

    /** The board that the tops of the rafters rest against: half of a ridge beam, or fixed to a wall. */
    private void ledger(Direction side) {
        if (!bare && look.soffit() != SoffitLayer.NONE || shape.base().isClosed()) {
            return;
        }
        List<BakedQuad> quads = list(bare || look.low() != null ? null : Direction.DOWN);
        double low = 16 - RAFTER - 0.6;
        double front = level(low, 15.25, 16);
        upright(quads, "lumber", side, 15.25, 0, 16, front, level(16 - DECK, 15.25, 16), true, 1);
        addFacing(quads, new double[][] {at(side, 0, 15.25, front, 0, 0), at(side, 0, 16, low, 0, 1), at(side, 16, 16, low, 16, 1), at(side, 16, 15.25, front, 16, 0)},
                sprite("lumber"), 1, 0, -1, 0);
        if (bare) {
            double head = level(16 - DECK, 15.25, 16);
            addFacing(quads, new double[][] {at(side, 0, 15.25, head, 0, 0), at(side, 0, 16, 16 - DECK, 0, 1),
                    at(side, 16, 16, 16 - DECK, 16, 1), at(side, 16, 15.25, head, 16, 0)}, sprite("lumber"), 1, 0, 1, 0);
        }
    }

    /**
     * One side of a row of caps over a ridge or hip. Each cap lies over the end of the next one, so that the row sheds
     * water: downhill, or along the ridge.
     *
     * @param sx    direction from the crease onto the slope
     * @param least how far down the slope the caps may reach, where they are cut off in line with an eave
     */
    private void cap(Direction uphill, double[] from, double[] to, double sx, double sz, boolean open, double least) {
        Cap cap = materials.caps.get(look.cover().getSerializedName());
        double h0 = RoofShape.plane(uphill, from[0], from[1]);
        double h1 = RoofShape.plane(uphill, to[0], to[1]);
        boolean flat = Math.abs(h0 - h1) < 1e-3;
        // Caps are laid towards their showing end: the lower one, or east or south along a ridge.
        if (flat ? to[0] + to[1] < from[0] + from[1] : h1 > h0) {
            double[] swap = from;
            from = to;
            to = swap;
        }
        double length = Math.hypot(to[0] - from[0], to[1] - from[1]);
        int count = Math.max(1, (int) Math.round(length / 4));
        TextureAtlasSprite sprite = sprite(covering(look.cover()));
        List<BakedQuad> quads = list(outside);
        for (int i = 0; i < count; i++) {
            double[][] top = new double[4][];
            double[][] foot = new double[4][];
            for (int k = 0; k < 4; k++) {
                double t = (i + (k < 2 ? 0 : 1)) / (double) count;
                boolean outer = k == 1 || k == 2;
                if (outer) {
                    double low = h0 + (h1 - h0) * t + RoofShape.plane(uphill, sx * cap.width(), sz * cap.width()) - RoofShape.plane(uphill, 0, 0);
                    t -= Math.max(0, least - low) / Math.abs(h1 - h0 + (flat ? 1 : 0));
                }
                double x = from[0] + (to[0] - from[0]) * t + (outer ? sx * cap.width() : 0);
                double z = from[1] + (to[1] - from[1]) * t + (outer ? sz * cap.width() : 0);
                double y = RoofShape.plane(uphill, x, z);
                double u = cap.left() + (outer ? 0.2 + cap.width() : 0.2);
                double v = k < 2 ? 0.3 : 3.9;
                top[k] = new double[] {x, y + thick * (k < 2 ? cap.low() : cap.high()), z, u, v};
                foot[k] = new double[] {x, y, z, u, v + 0.8};
            }
            addFacing(quads, top, sprite, 1, 0, 1, 0);
            addFacing(quads, new double[][] {top[1], foot[1], foot[2], top[2]}, sprite, 1, sx, 0, sz);
            double ex = to[0] - from[0];
            double ez = to[1] - from[1];
            boolean last = i == count - 1;
            double[][] end = {top[3], top[2], foot[2].clone(), foot[3].clone()};
            if (!(open && last)) {
                end[2][1] = top[2][1] - thick * (cap.high() - cap.low());
                end[3][1] = top[3][1] - thick * (cap.high() - cap.low());
            }
            if (end[0][1] - end[3][1] > 1e-3) {
                addFacing(quads, end, sprite, 1, ex, 0, ez);
            }
            if (i == 0 && open) {
                addFacing(quads, new double[][] {top[0], top[1], foot[1], foot[0]}, sprite, 1, -ex, 0, -ez);
            }
        }
    }

    /** The framing under a crease. */
    private void beam(Direction uphill, double[] from, double[] to, double dx, double dz) {
        double half = 0.75;
        double deep = RAFTER + 0.6;
        List<BakedQuad> quads = list(atticSideOfCrease());
        double light = !bare && shape.base() != Base.OPEN ? 0.4 : 1;
        double h0 = RoofShape.plane(uphill, from[0], from[1]);
        double h1 = RoofShape.plane(uphill, to[0], to[1]);
        double floor = shape.base() == Base.OPEN ? -99 : 0;
        double length = Math.min(16, Math.hypot(to[0] - from[0], to[1] - from[1]));
        double[][] cheek = {{0, h0 - deep}, {0, h0 - DECK}, {1, h1 - DECK}, {1, h1 - deep}};
        cheek = Polygons.clip(cheek, 1, 1, 1, 0, floor);
        for (int sign = -1; sign <= 1; sign += 2) {
            double[][] corners = new double[cheek.length][];
            for (int k = 0; k < cheek.length; k++) {
                double t = cheek[k][0];
                corners[k] = new double[] {from[0] + (to[0] - from[0]) * t - sign * dz * half, cheek[k][1], from[1] + (to[1] - from[1]) * t + sign * dx * half,
                        t * length, Math.clamp(4 + h0 + (h1 - h0) * t - cheek[k][1], 0, 16)};
            }
            addFacing(quads, corners, sprite("lumber"), light, -sign * dz, 0, sign * dx);
        }
        double drop = deep;
        for (int pass = 0; pass < (bare ? 2 : 1); pass++) {
            double t0 = h0 - drop < floor && h1 != h0 ? Math.clamp((floor + drop - h0) / (h1 - h0), 0, 1) : 0;
            double t1 = h1 - drop < floor && h1 != h0 ? Math.clamp((floor + drop - h0) / (h1 - h0), 0, 1) : 1;
            if (t1 - t0 > 1e-3 && Math.max(h0, h1) - drop > floor) {
                double[][] corners = new double[4][];
                for (int k = 0; k < 4; k++) {
                    double t = k < 2 ? t0 : t1;
                    double sign = k == 0 || k == 3 ? -1 : 1;
                    corners[k] = new double[] {from[0] + (to[0] - from[0]) * t - sign * dz * half, h0 + (h1 - h0) * t - drop, from[1] + (to[1] - from[1]) * t + sign * dx * half,
                            t * length, 1 + sign};
                }
                addFacing(quads, corners, sprite("lumber"), light, 0, pass == 0 ? -1 : 1, 0);
            }
            drop = DECK;
        }
    }

    @Nullable
    private Direction atticSideOfCrease() {
        return !bare && look.low() == null && shape.base() == Base.OPEN ? Direction.DOWN : null;
    }

    // ---------------------------------------------------------------- upside down

    /** A roof hung upside down, as a cove or bracket: closed on top, its slope facing down. */
    private void upsideDown() {
        for (Facet facet : Facet.of(slopes, 0, 0, 16, 16)) {
            if (bare) {
                framing(facet, null, 1, 0);
            } else {
                layOnTop(list(null), materials.panels.getOrDefault(look.cover().getSerializedName(), Panel.PLAIN), covering(look.cover()), facet);
            }
            if (look.soffit() != SoffitLayer.NONE) {
                layLevel(list(Direction.DOWN), materials.panels.getOrDefault(look.soffit().getSerializedName(), Panel.PLAIN), look.soffit().getSerializedName(), facet, 0);
            } else if (!bare) {
                double[][] flat = facet.outline().clone();
                for (int k = 0; k < flat.length; k++) {
                    flat[k] = at(facet.uphill(), flat[k][0], flat[k][1], 0, flat[k][0], 16 - flat[k][1]);
                }
                addFacing(list(Direction.DOWN), flat, sprite("roof_underside"), 1, 0, -1, 0);
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (bare) {
                continue;
            }
            if (look.has(side, RoofLook.FILL)) {
                alongSide(side, 0, 16, (from, to) -> fill(list(null), side, from, to, 0));
            }
            if (look.has(side, RoofLook.BACK)) {
                back(side, 0, look.has(side, RoofLook.STEP) ? 16 - SLAB : 16);
            }
        }
        Map<Direction, List<BakedQuad>> upright = new HashMap<>(out);
        out.clear();
        upright.forEach((side, quads) -> Polygons.flip(quads, list(side != null && side.getAxis() == Direction.Axis.Y ? side.getOpposite() : side)));
    }
}
