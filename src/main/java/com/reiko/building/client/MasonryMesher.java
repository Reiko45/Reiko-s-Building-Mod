package com.reiko.building.client;

import com.reiko.building.block.ChimneyBlock;
import com.reiko.building.block.ChimneyBlock.Part;
import com.reiko.building.block.FireplaceBlock;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.client.MasonryLook.Edge;
import com.reiko.building.layer.MasonryFinish;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/**
 * The outer faces of chimneys and fireplaces. Bricks and stones stand out from their joints and go round the corners, as they do on a
 * wall. A side is measured across from the left as seen from outside, up, and from its face inwards.
 */
final class MasonryMesher {
    /** A strip or panel that closes a hollow stays a hair off what it closes. */
    private static final double HAIR = 0.002;
    private static final double LINTEL = FireplaceBlock.OPENING;
    /** What looks up out of a joint gets less light than the open side. */
    private static final double JOINT = 0.8;
    /** How much light gets to the very end of a joint, between a stone and the wall beside it. */
    private static final double RECESS = 0.55;

    /**
     * One brick course or stone, as places on its picture.
     *
     * @param depth how far it lies behind the face of the block
     * @param end   where the last piece of a course ends on the picture. At a corner it carries on instead of ending in a joint
     */
    record Stone(double left, double top, double right, double bottom, double depth, double end) {
    }

    /**
     * What a finish looks like flat.
     *
     * @param base   how deep its joints are
     * @param bricks single bricks on its picture, as left, top, right and bottom
     */
    record Facing(double base, List<Stone> stones, List<double[]> bricks) {
    }

    private final MasonryLook look;
    private final Function<String, TextureAtlasSprite> sprites;
    private final Quads out;
    private final Facing facing;
    private final TextureAtlasSprite front;

    MasonryMesher(MasonryLook look, Facing facing, Function<String, TextureAtlasSprite> sprites, Quads out) {
        this.look = look;
        this.facing = facing;
        this.sprites = sprites;
        this.out = out;
        front = sprites.apply(picture(look.finish(), look.variant()));
    }

    /** Paint evens out the differences between bricks, so it needs only one painting. */
    static String picture(MasonryFinish finish, int variant) {
        String extra = variant == 0 || finish.isPaint() || finish == MasonryFinish.STUCCO ? "" : "_" + (variant + 1);
        return finish.getSerializedName() + extra;
    }

    void build() {
        if (look.capOnly()) {
            new FlueMesher(look, front, sprites, out).cap();
            return;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (look.isOpen(side) && !(look.isFireplace() && look.isJoined(side))) {
                new Side(side).build();
            }
        }
        Joinery level = new Joinery(Direction.EAST, Direction.SOUTH, out.side(Direction.UP));
        if (look.part() == Part.SHAFT && look.isOpen(Direction.UP)) {
            level.board(sprites.apply("flue"), Grain.ACROSS, 0, 16, 0, 16, 16, 16, Face.UP);
        }
        if (look.isOpen(Direction.DOWN)) {
            new Joinery(Direction.EAST, Direction.SOUTH, out.side(Direction.DOWN)).board(sprites.apply("concrete"), Grain.ACROSS, 0, 0, 0, 16, 0, 16, Face.DOWN);
        }
        if (look.isFireplace()) {
            new FireboxMesher(look, facing.base, sprites, out).build();
        } else if (look.part() == Part.TOP) {
            new FlueMesher(look, front, sprites, out).build();
        } else if (look.part() != Part.SHAFT) {
            new FlueMesher(look, front, sprites, out).shoulder(look.part().uphill());
        }
    }

    /** One side of the block. */
    private final class Side {
        private final Direction side;
        private final Joinery wall;
        private final Quads to;
        /** Where its own bricks start and end. Beyond that is a corner. */
        private final double from;
        private final double until;
        private final double height;
        /** A line that the masonry stays below: across and up have to come to at least this much. */
        @Nullable
        private final double[] cut;

        private Side(Direction side) {
            this.side = side;
            to = out.side(side);
            wall = new Joinery(side.getCounterClockWise(), side.getOpposite(), to);
            from = look.edge(side, MasonryLook.LEFT) == Edge.CORNER ? facing.base : 0;
            until = look.edge(side, MasonryLook.RIGHT) == Edge.CORNER ? 16 - facing.base : 16;
            Direction uphill = look.part().uphill();
            height = look.part() == Part.TOP ? ChimneyBlock.TOP : side.getOpposite() == uphill ? ChimneyBlock.SHOULDER : 16;
            double rise = (16 - ChimneyBlock.SHOULDER) / 16;
            cut = uphill == null || side.getAxis() == uphill.getAxis() ? null
                    : wall.across() == uphill ? new double[] {rise, -1, -ChimneyBlock.SHOULDER} : new double[] {-rise, -1, -16};
        }

        private void build() {
            if (look.isFireplace() && side == look.state().getValue(FireplaceBlock.FACING)) {
                double left = look.state().getValue(FireplaceBlock.LEFT) ? 0 : FireplaceBlock.JAMB;
                double right = 16 - (look.state().getValue(FireplaceBlock.RIGHT) ? 0 : FireplaceBlock.JAMB);
                around(left, right);
            } else {
                courses(0, 0, 16, height);
            }
            corners();
            ends();
        }

        /** The front of a fireplace, around its opening. */
        private void around(double left, double right) {
            MasonryFinish shape = look.finish().shape();
            boolean soldiers = shape == MasonryFinish.RED_BRICK;
            double over = shape == MasonryFinish.STONE_VENEER ? 1.4 : 0;
            double start = left > 0 ? left - over : 0;
            double end = right < 16 ? right + over : 16;
            boolean own = soldiers || over > 0;
            courses(0, 0, left, LINTEL);
            courses(right, 0, 16, LINTEL);
            courses(left, 0, right, FireplaceBlock.FLOOR);
            if (!own) {
                courses(0, LINTEL, 16, 16);
                return;
            }
            courses(0, LINTEL, start, 16);
            courses(end, LINTEL, 16, 16);
            joint(start, LINTEL, end, 16);
            if (soldiers) {
                // A row of bricks stands on end over the opening.
                int count = (int) Math.round((end - start) / 2.1);
                double pitch = (end - start) / count;
                for (int i = 0; i < count; i++) {
                    soldier(start + pitch * i + 0.15, start + pitch * (i + 1) - 0.15, facing.bricks.get(Math.floorMod(i * 3 + look.variant(), facing.bricks.size())));
                }
            } else {
                // One long stone lies across it.
                TextureAtlasSprite stone = sprites.apply("limestone");
                wall.block(to.flat(), stone, Grain.ACROSS, 1, start, LINTEL, 0.1, end, 15.6, facing.base, Face.FRONT, Face.UP, Face.DOWN);
                if (left > 0) {
                    wall.block(to.flat(), stone, Grain.ACROSS, 1, start, LINTEL, 0.1, start, 15.6, facing.base, Face.LEFT);
                }
                if (right < 16) {
                    wall.block(to.flat(), stone, Grain.ACROSS, 1, end, LINTEL, 0.1, end, 15.6, facing.base, Face.RIGHT);
                }
            }
        }

        private void soldier(double a0, double a1, double[] brick) {
            double y0 = LINTEL + 0.05;
            double y1 = 15.75;
            double u = brick[0] + 0.5;
            double v = brick[1] + 0.8;
            double du = y1 - y0;
            double dv = a1 - a0;
            wall.piece(to.flat(), front, 1, Face.FRONT, wall.at(a0, y0, 0, u, v), wall.at(a1, y0, 0, u, v + dv), wall.at(a1, y1, 0, u + du, v + dv), wall.at(a0, y1, 0, u + du, v));
            for (Face face : new Face[] {Face.LEFT, Face.RIGHT}) {
                double a = face == Face.LEFT ? a0 : a1;
                wall.piece(to.flat(), front, 1, face, wall.at(a, y0, 0, u, v), wall.at(a, y0, facing.base, u, v + facing.base), wall.at(a, y1, facing.base, u + du, v + facing.base),
                        wall.at(a, y1, 0, u + du, v));
            }
            for (Face face : new Face[] {Face.UP, Face.DOWN}) {
                double y = face == Face.DOWN ? y0 : y1;
                wall.piece(to.flat(), front, 1, face, wall.at(a0, y, 0, u, v), wall.at(a1, y, 0, u, v + dv), wall.at(a1, y, facing.base, u + facing.base, v + dv),
                        wall.at(a0, y, facing.base, u + facing.base, v));
            }
        }

        // ------------------------------------------------------------ bricks and stones

        /** Part of the finish, as a rectangle on the side. */
        private void courses(double left, double low, double right, double high) {
            double a0 = Math.max(left, from);
            double a1 = Math.min(right, until);
            if (a1 - a0 < 1e-3) {
                return;
            }
            joint(a0, low, a1, high);
            for (Stone stone : facing.stones) {
                double s0 = Math.max(a0, stone.left);
                double s1 = Math.min(a1, stone.right);
                double y0 = Math.max(low, 16 - stone.bottom);
                double y1 = Math.min(high, 16 - stone.top);
                if (s1 - s0 < 1e-3 || y1 - y0 < 1e-3) {
                    continue;
                }
                double end = until < 16 ? Math.clamp(stone.end, s0, s1) : s1;
                flat(s0, y0, end, y1, stone.depth, s0, end);
                if (end < s1) {
                    flat(end, y0, s1, y1, stone.depth, end, 2 * end - s1);
                }
                ledges(s0, y0, s1, y1, stone.depth);
                for (Face face : new Face[] {Face.LEFT, Face.RIGHT}) {
                    double a = face == Face.LEFT ? s0 : s1;
                    if (a > from + 1e-3 && a < until - 1e-3) {
                        double u = face == Face.LEFT ? s0 : s1 - 0.4;
                        add(face, wall.at(a, y0, stone.depth, u, 16 - y0), wall.at(a, y0, facing.base, u + 0.4, 16 - y0), wall.at(a, y1, facing.base, u + 0.4, 16 - y1),
                                wall.at(a, y1, stone.depth, u, 16 - y1), a, a, y0, y0, y1, y1);
                    }
                }
            }
        }

        private void joint(double a0, double y0, double a1, double y1) {
            if (a1 - a0 > 1e-3) {
                flat(a0, y0, a1, y1, facing.base, a0, a1);
            }
        }

        /**
         * The top and bottom of a piece. At the very top of the block it only shows over a joint, which every finish has at its foot, so
         * only where the same masonry goes on above.
         */
        private void ledges(double a0, double y0, double a1, double y1, double depth) {
            if (facing.base - depth < 1e-3) {
                return;
            }
            for (Face face : new Face[] {Face.UP, Face.DOWN}) {
                double y = face == Face.UP ? y1 : y0;
                if (y > 1e-3 && (y < height - 1e-3 || height == 16 && look.edge(side, MasonryLook.UP) == Edge.RUNS_ON)) {
                    double v = 16 - y - (face == Face.UP ? 0 : 0.4);
                    add(face, wall.at(a0, y, depth, a0, v), wall.at(a1, y, depth, a1, v), wall.at(a1, y, facing.base, a1, v + 0.4), wall.at(a0, y, facing.base, a0, v + 0.4), a0, a1, y, y, y, y);
                }
            }
        }

        /** A rectangle that looks out of the side, with the stretch of the picture that is on it. */
        private void flat(double a0, double y0, double a1, double y1, double depth, double u0, double u1) {
            double[][] corners = {wall.at(a0, y0, depth, u0, 16 - y0), wall.at(a1, y0, depth, u1, 16 - y0), wall.at(a1, y1, depth, u1, 16 - y1), wall.at(a0, y1, depth, u0, 16 - y1)};
            // The game's smooth lighting takes what lies deeper to be inside the block, unless that is a full cube.
            if (cut == null && (look.part() == Part.SHAFT && !look.isFireplace() || depth < 1e-3)) {
                wall.smooth(front, Face.FRONT, corners);
            } else {
                add(Face.FRONT, corners[0], corners[1], corners[2], corners[3], a0, a1, y0, y0, y1, y1);
            }
        }

        /** Adds a face, cut off along the slope of a shoulder. The places are those of its corners on the side. */
        private void add(Face face, double[] c0, double[] c1, double[] c2, double[] c3, double a0, double a1, double y0, double y1, double y2, double y3) {
            double[][] corners = {c0, c1, c2, c3};
            if (cut == null) {
                wall.piece(to.flat(), front, face == Face.UP ? JOINT : 1, face, corners);
                return;
            }
            double[] across = face == Face.LEFT || face == Face.RIGHT ? new double[] {a0, a0, a0, a0} : new double[] {a0, a1, a1, a0};
            double[] up = {y0, y1, y2, y3};
            double[][] placed = new double[4][];
            for (int k = 0; k < 4; k++) {
                placed[k] = new double[] {corners[k][0], corners[k][1], corners[k][2], corners[k][3], corners[k][4], across[k], up[k]};
            }
            double[][] kept = Polygons.clip(placed, 5, 6, cut[0], cut[1], cut[2]);
            if (kept.length > 0) {
                double[][] trimmed = new double[kept.length][];
                for (int k = 0; k < kept.length; k++) {
                    trimmed[k] = Arrays.copyOf(kept[k], 5);
                }
                wall.piece(to.flat(), front, face == Face.UP ? JOINT : 1, face, trimmed);
            }
        }

        // ------------------------------------------------------------ where it ends

        /**
         * The edge that two sides share. Where both have a stone there, the two make one solid piece that is flush with either. Where
         * only one has, its end lies in the joint of the other. Each side draws what faces its own way, and the one on the right of the
         * edge the ledges as well.
         */
        private void corners() {
            if (facing.base == 0) {
                return;
            }
            if (from > 0) {
                corner(true);
            }
            if (until < 16) {
                corner(false);
            }
        }

        private void corner(boolean left) {
            List<Stone> starts = facing.stones.stream().filter(stone -> stone.left < facing.base).toList();
            List<Stone> stops = facing.stones.stream().filter(stone -> stone.right > 16 - facing.base).toList();
            TreeSet<Double> heights = new TreeSet<>();
            for (List<Stone> stones : List.of(starts, stops)) {
                stones.forEach(stone -> heights.addAll(List.of(stone.top, stone.bottom)));
            }
            List<Object[]> spans = new ArrayList<>();
            Double top = null;
            for (Double bottom : heights) {
                if (top != null) {
                    Stone a = foremost(starts, top, bottom);
                    Stone b = foremost(stops, top, bottom);
                    Object[] last = spans.isEmpty() ? null : spans.getLast();
                    if (last != null && Objects.equals(last[1], top) && last[2] == a && last[3] == b) {
                        last[1] = bottom;
                    } else if (a != null || b != null) {
                        spans.add(new Object[] {top, bottom, a, b});
                    }
                }
                top = bottom;
            }
            for (Object[] span : spans) {
                double y1 = Math.min(height, 16 - (double) span[0]);
                double y0 = 16 - (double) span[1];
                if (y1 - y0 > 1e-3) {
                    piece(left, y0, y1, (Stone) span[2], (Stone) span[3]);
                }
            }
        }

        /** @param a what starts at a corner on the side to the right of it, and b what ends there on the other side */
        private void piece(boolean left, double y0, double y1, @Nullable Stone a, @Nullable Stone b) {
            double base = facing.base;
            if (left) {
                if (a != null && b != null) {
                    flat(b.depth, y0, base, y1, a.depth, b.depth, base);
                    ledges(b.depth, y0, base, y1, a.depth);
                } else if (b != null) {
                    flat(b.depth, y0, base, y1, base, b.right - 0.4, b.right);
                }
            } else if (a != null) {
                if (b == null) {
                    flat(16 - base, y0, 16 - a.depth, y1, base, a.left, a.left + 0.4);
                } else if (b.end < 16) {
                    flat(16 - base, y0, 16 - a.depth, y1, b.depth, 2 * b.end - 16 + base, 2 * b.end - 16 + a.depth);
                } else {
                    flat(16 - base, y0, 16 - a.depth, y1, b.depth, 16 - base, 16 - a.depth);
                }
            }
        }

        @Nullable
        private static Stone foremost(List<Stone> stones, double top, double bottom) {
            Stone best = null;
            for (Stone stone : stones) {
                if (stone.top <= top && bottom <= stone.bottom && (best == null || stone.depth < best.depth)) {
                    best = stone;
                }
            }
            return best;
        }

        private double heightAt(double a) {
            return cut == null ? height : cut[0] * a - cut[2];
        }

        /**
         * Closes the joints where something else begins, or the sky would show through them. The strips start right on the edge, so that
         * no crack is left, and lean a hair away from it, as the other block may have a face of its own there.
         */
        private void ends() {
            double base = facing.base;
            if (base == 0) {
                return;
            }
            if (look.isStopped(side, MasonryLook.LEFT)) {
                upright(Face.RIGHT, 0, HAIR);
                backing(0, from);
            }
            if (look.isStopped(side, MasonryLook.RIGHT)) {
                upright(Face.LEFT, 16, 16 - HAIR);
                backing(until, 16);
            }
            if (look.isStopped(side, MasonryLook.UP) && height == 16 && cut == null) {
                level(Face.DOWN, 1, 16, 16 - HAIR);
            }
            if (look.isStopped(side, MasonryLook.DOWN)) {
                level(Face.UP, JOINT, 0, HAIR);
            }
        }

        private void upright(Face face, double a, double behind) {
            double base = facing.base;
            double top = heightAt(a);
            wall.piece(to.flat(), front, RECESS, face, wall.at(a, 0, 0, 0, 16), wall.at(behind, 0, base, base, 16), wall.at(behind, top, base, base, 16 - top), wall.at(a, top, 0, 0, 16 - top));
        }

        /** At a corner, the ground of the joints ends where that of the other side begins. This takes it on to the edge, just behind the stones there. */
        private void backing(double left, double right) {
            if (right - left > 1e-3) {
                flat(left, 0, right, height, facing.base + HAIR, left, right);
            }
        }

        private void level(Face face, double light, double y, double behind) {
            double base = facing.base;
            wall.piece(to.flat(), front, light, face, wall.at(0, y, 0, 0, 0), wall.at(16, y, 0, 16, 0), wall.at(16, behind, base, 16, base), wall.at(0, behind, base, 0, base));
        }
    }
}
