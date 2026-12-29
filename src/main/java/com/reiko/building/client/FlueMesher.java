package com.reiko.building.client;

import static com.reiko.building.block.ChimneyBlock.CROWN;
import static com.reiko.building.block.ChimneyBlock.FLUE;
import static com.reiko.building.block.ChimneyBlock.SHOULDER;
import static com.reiko.building.block.ChimneyBlock.TOP;

import com.reiko.building.block.ChimneyBlock;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.client.Pottery.Half;
import com.reiko.building.client.Pottery.Ring;
import java.util.function.Function;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/** How a chimney ends: a course that stands out, a sloped concrete crown, and the flue with whatever covers it. Or the slope of a shoulder. */
final class FlueMesher {
    /** How far the topmost course, the crown and the slab on a shoulder stand out. */
    private static final double CORBEL = 0.6;
    private static final double OVERHANG = 1;
    private static final double DRIP = 0.7;
    private static final double SLAB = 1;
    /** The topmost course starts above the joint under it. */
    private static final double COURSE = 4.5;
    /** The top of the slope of the crown, and of the clay flue: on its own, and under a lid. */
    private static final double SLOPE = 10;
    private static final double BARE = 14;
    private static final double COVERED = 12;
    private static final double WALL = 1;
    /** The lid. */
    private static final double LID = 14.2;
    private static final double LID_EDGE = 14.8;
    private static final double LID_FROM = 2.4;

    private final MasonryLook look;
    private final TextureAtlasSprite front;
    private final Function<String, TextureAtlasSprite> sprites;
    private final Quads out;

    FlueMesher(MasonryLook look, TextureAtlasSprite front, Function<String, TextureAtlasSprite> sprites, Quads out) {
        this.look = look;
        this.front = front;
        this.sprites = sprites;
        this.out = out;
    }

    void build() {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            crown(side);
        }
        cap();
    }

    private static Joinery at(Direction side, Quads out) {
        return new Joinery(side.getCounterClockWise(), side.getOpposite(), out);
    }

    /** How far something may stand out on a side. Not into a wall, and not where the chimney goes on. */
    private double overhang(Direction side, double by) {
        return look.isOpen(side) && !look.isJoined(side) ? by : 0;
    }

    private void crown(Direction side) {
        Joinery wall = at(side, out);
        TextureAtlasSprite concrete = sprites.apply("crown");
        double course = overhang(side, CORBEL);
        if (course > 0) {
            ledge(wall, front, side, COURSE, TOP, 0.6, CORBEL);
            ledge(wall, concrete, side, TOP, CROWN, -CORBEL, OVERHANG);
        }
        double a0 = -overhang(side.getClockWise(), OVERHANG);
        double a1 = 16 + overhang(side.getCounterClockWise(), OVERHANG);
        double f0 = -overhang(side, OVERHANG);
        wall.piece(out.flat(), concrete, 1, Face.UP, wall.at(a0, CROWN, f0, a0, f0), wall.at(a1, CROWN, f0, a1, f0), wall.at(16 - FLUE, SLOPE, FLUE, 16 - FLUE, FLUE),
                wall.at(FLUE, SLOPE, FLUE, FLUE, FLUE));
    }

    /** The face of something that stands out all around, and its underside back to the given depth. */
    private void ledge(Joinery wall, TextureAtlasSprite sprite, Direction side, double y0, double y1, double back, double by) {
        double left = overhang(side.getClockWise(), 1);
        double right = overhang(side.getCounterClockWise(), 1);
        wall.block(out.flat(), sprite, Grain.ACROSS, 1, -left * by, y0, -by, 16 + right * by, y1, -by, Face.FRONT);
        wall.piece(out.flat(), sprite, 1, Face.DOWN, wall.at(-left * by, y0, -by, -left * by, 16 - y0), wall.at(16 + right * by, y0, -by, 16 + right * by, 16 - y0),
                wall.at(16 - right * back, y0, back, 16 - right * back, 16 - y0 - by - back), wall.at(left * back, y0, back, left * back, 16 - y0 - by - back));
    }

    /** The flue and what is on top of it. */
    void cap() {
        TextureAtlasSprite clay = sprites.apply("flue_clay");
        switch (look.state().getValue(ChimneyBlock.CAP)) {
            case NONE -> flue(BARE);
            case CLAY_CHIMNEY_POT -> {
                Joinery place = new Joinery(Direction.EAST, Direction.SOUTH, out);
                Pottery pot = new Pottery(place, clay, out.flat(), 3, Half.WHOLE);
                Ring foot = Ring.of(CROWN, 4.4, 4.4, 11.6, 11.6, 3.6, 3.6);
                Ring neck = foot.at(15, -1.3);
                Ring rim = foot.at(16, -0.7);
                Ring hole = foot.at(16, -1.7);
                Ring deep = foot.at(11, -1.7);
                place.block(out.flat(), sprites.apply("crown"), Grain.ACROSS, 1, FLUE, SLOPE, FLUE, 16 - FLUE, SLOPE, 16 - FLUE, Face.UP);
                pot.skin(foot, foot.at(10.9, 0), foot.at(11.3, -0.5), neck, foot.at(15.2, -0.7), rim, hole);
                new Pottery(place, sprites.apply("soot"), out.flat(), 3, Half.WHOLE).skin(hole, deep.lit(0.4));
                new Pottery(place, sprites.apply("soot"), out.flat(), 3, Half.WHOLE).cap(deep.lit(0.4), true);
            }
            case STEEL_CHIMNEY_CAP -> lid(sprites.apply("black_metal"));
            case COPPER_CHIMNEY_CAP -> lid(sprites.apply("copper_gutter"));
        }
    }

    private void flue(double top) {
        TextureAtlasSprite clay = sprites.apply("flue_clay");
        TextureAtlasSprite soot = sprites.apply("soot");
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Joinery wall = at(side, out);
            wall.block(out.flat(), clay, Grain.ACROSS, 1, FLUE, CROWN, FLUE, 16 - FLUE, top, FLUE, Face.FRONT);
            wall.piece(out.flat(), clay, 1, Face.UP, wall.at(FLUE, top, FLUE, FLUE, 0), wall.at(16 - FLUE, top, FLUE, 16 - FLUE, 0),
                    wall.at(16 - FLUE - WALL, top, FLUE + WALL, 16 - FLUE - WALL, WALL), wall.at(FLUE + WALL, top, FLUE + WALL, FLUE + WALL, WALL));
            wall.block(out.flat(), soot, Grain.ACROSS, 1, FLUE + WALL, CROWN, 16 - FLUE - WALL, 16 - FLUE - WALL, top, 16 - FLUE - WALL, Face.FRONT);
        }
        new Joinery(Direction.EAST, Direction.SOUTH, out).block(out.flat(), soot, Grain.ACROSS, 0.3, FLUE + WALL, CROWN, FLUE + WALL, 16 - FLUE - WALL, CROWN, 16 - FLUE - WALL, Face.UP);
    }

    /** A lid on four legs, with a mesh that keeps sparks in and birds out. */
    private void lid(TextureAtlasSprite metal) {
        flue(COVERED);
        TextureAtlasSprite mesh = sprites.apply("spark_mesh");
        double leg = 0.7;
        double from = FLUE - 0.3;
        double to = 16 - from;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Joinery wall = at(side, out);
            wall.block(out.flat(), metal, Grain.UP, 1, from, SLOPE, from, from + leg, LID, from + leg, Face.FRONT, Face.BACK, Face.LEFT, Face.RIGHT);
            wall.block(out.flat(), metal, Grain.ACROSS, 1, from + leg, COVERED - 0.6, from + 0.1, to - leg, COVERED, from + 0.3, Face.FRONT, Face.UP, Face.DOWN);
            wall.block(out.flat(), mesh, Grain.ACROSS, 1, from + leg, COVERED, from + 0.35, to - leg, LID, from + 0.35, Face.FRONT, Face.BACK);
            double end = 16 - LID_FROM;
            wall.block(out.flat(), metal, Grain.ACROSS, 1, LID_FROM, LID, LID_FROM, end, LID_EDGE, LID_FROM, Face.FRONT);
            wall.piece(out.flat(), metal, 1, Face.UP, wall.at(LID_FROM, LID_EDGE, LID_FROM, LID_FROM, 0), wall.at(end, LID_EDGE, LID_FROM, end, 0),
                    wall.at(8.6, 16, 7.4, 8.6, 6), wall.at(7.4, 16, 7.4, 7.4, 6));
        }
        Joinery place = new Joinery(Direction.EAST, Direction.SOUTH, out);
        place.block(out.flat(), metal, Grain.ACROSS, 1, 7.4, 16, 7.4, 8.6, 16, 8.6, Face.UP);
        place.block(out.flat(), metal, Grain.ACROSS, 0.7, LID_FROM, LID, LID_FROM, 16 - LID_FROM, LID, 16 - LID_FROM, Face.DOWN);
    }

    /** A slab of concrete that leads the rain off, up to the part of the chimney that goes on higher. */
    void shoulder(Direction uphill) {
        Joinery place = new Joinery(uphill.getClockWise(), uphill, out);
        TextureAtlasSprite concrete = sprites.apply("crown");
        double a0 = -overhang(uphill.getCounterClockWise(), DRIP);
        double a1 = 16 + overhang(uphill.getClockWise(), DRIP);
        double f0 = -overhang(uphill.getOpposite(), DRIP);
        double rise = (16 - SHOULDER) / 16;
        double low = SHOULDER + rise * f0;
        double[][] line = {{f0, low}, {16, 16}};
        for (Face face : new Face[] {Face.UP, Face.DOWN}) {
            double up = face == Face.UP ? SLAB : 0;
            place.piece(out.flat(), concrete, 1, face, place.at(a0, line[0][1] + up, f0, a0, f0), place.at(a1, line[0][1] + up, f0, a1, f0), place.at(a1, line[1][1] + up, 16, a1, 16),
                    place.at(a0, line[1][1] + up, 16, a0, 16));
        }
        place.block(out.flat(), concrete, Grain.ACROSS, 1, a0, low, f0, a1, low + SLAB, f0, Face.FRONT);
        for (Face face : new Face[] {Face.LEFT, Face.RIGHT}) {
            double a = face == Face.LEFT ? a0 : a1;
            if (!look.isJoined(face == Face.LEFT ? uphill.getCounterClockWise() : uphill.getClockWise())) {
                place.piece(out.flat(), concrete, 1, face, place.strip(a, f0, 16, low, 16, low + SLAB, 16 + SLAB));
            }
        }
    }
}
