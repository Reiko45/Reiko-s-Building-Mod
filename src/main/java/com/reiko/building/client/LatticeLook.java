package com.reiko.building.client;

import com.reiko.building.block.DeckFrameBlock;
import com.reiko.building.block.EdgeBlock;
import com.reiko.building.block.LatticeBlock;
import com.reiko.building.block.PorchBeamBlock;
import com.reiko.building.block.PorchRoofBlock;
import com.reiko.building.block.PostBlock;
import com.reiko.building.layer.SoffitLayer;
import com.reiko.building.porch.Beams;
import com.reiko.building.porch.PorchRoofs;
import com.reiko.building.porch.Posts;
import com.reiko.building.porch.Posts.Place;
import com.reiko.building.porch.Row;
import com.reiko.building.roof.RoofShape;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Works out how far a panel of lattice goes. It closes the opening it stands in: past the side of its block to a post beside it, and
 * past the top to a beam or a porch roof above it. All measures are in sixteenths of a block, from left to right as seen from outside.
 */
final class LatticeLook {
    static final double FRAME = 1.8;
    private static final double MIDDLE = (LatticeBlock.FRONT + LatticeBlock.BACK) / 2;
    /** How far it goes into what is above it, which hides the ends of the grooves in a soffit. */
    private static final double INTO_SOFFIT = 0.45;
    private static final double INTO_WOOD = 0.2;
    private static final double INTO_POST = 0.3;

    /** A place on the upper edge. */
    record Point(double across, double height) {
    }

    /**
     * The part of a panel in one block.
     *
     * @param head   its upper edge from left to right
     * @param top    whether it ends there
     * @param bottom whether it ends at the bottom
     */
    record Part(List<Point> head, boolean top, boolean bottom) {
        double left() {
            return head.getFirst().across;
        }

        double right() {
            return head.getLast().across;
        }

        double height(double across) {
            return heightAt(head, across);
        }
    }

    /**
     * @param parts from left to right: in the block of a post, in its own block and in that of another post
     * @param left  the width of the frame there, or 0 if the panel goes on in the next block
     */
    record Panel(Direction side, List<Part> parts, double left, double right) {
    }

    static final List<Panel> ITEM = List.of(new Panel(Direction.SOUTH, List.of(new Part(level(0, 16, 16), true, true)), FRAME, FRAME));

    private final BlockAndTintGetter level;
    private final Direction side;

    private LatticeLook(BlockAndTintGetter level, Direction side) {
        this.level = level;
        this.side = side;
    }

    static List<Panel> of(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        List<Panel> panels = new ArrayList<>(4);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (EdgeBlock.has(state, side)) {
                panels.add(new LatticeLook(level, side).panel(pos, state));
            }
        }
        return panels;
    }

    private Panel panel(BlockPos pos, BlockState state) {
        Direction left = side.getClockWise();
        Direction right = left.getOpposite();
        boolean top = !isOn(pos.above());
        boolean bottom = !isOn(pos.below());
        List<Point> head = top ? head(pos.above(), null) : null;
        head = head == null ? level(0, 16, 16) : head;
        // Of two panels at a corner, the left one of the corner covers the end of the other.
        Part own = new Part(cut(head, EdgeBlock.has(state, left) ? LatticeBlock.BACK : 0, EdgeBlock.has(state, right) ? 16 - LatticeBlock.FRONT : 16, 0), top, bottom);
        List<Part> parts = new ArrayList<>(3);
        double before = past(pos, left);
        double after = past(pos, right);
        if (before > 0) {
            parts.add(besidePost(pos, left, before, own));
        }
        parts.add(own);
        if (after > 0) {
            parts.add(besidePost(pos, right, after, own));
        }
        return new Panel(side, List.copyOf(parts), frame(pos, left, own), frame(pos, right, own));
    }

    private boolean isOn(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof LatticeBlock && EdgeBlock.has(state, side);
    }

    // ---------------------------------------------------------------- to the sides

    /** How far a post stands back from the full width of one where a panel meets it. */
    private static double back(PostBlock.Kind kind) {
        return switch (kind) {
            case SQUARE -> 0.2;
            // The panel does not meet it in the middle.
            case ROUND -> 1.9;
            default -> 0;
        };
    }

    /** How far a panel goes on past its block on one side to meet a post, or 0. */
    private double past(BlockPos pos, Direction toward) {
        BlockState state = level.getBlockState(pos);
        BlockPos beside = pos.relative(toward);
        if (!(state.getBlock() instanceof LatticeBlock) || !EdgeBlock.has(state, side) || EdgeBlock.has(state, toward)
                || !(level.getBlockState(beside).getBlock() instanceof PostBlock post)) {
            return 0;
        }
        double gap = Posts.gapTo(level, beside, side, toward);
        return gap < 0 ? 0 : gap + back(post.kind()) + INTO_POST;
    }

    /** Whether there is a frame on one side, and how wide. */
    private double frame(BlockPos pos, Direction toward, Part own) {
        BlockPos beside = pos.relative(toward);
        return isOn(beside) || goesOnBelow(beside, toward, own) ? 0 : past(pos, toward) > 0 ? FRAME + INTO_POST : FRAME;
    }

    /** Whether the panel goes on beside this block under a roof that is too low there for a panel of its own. */
    private boolean goesOnBelow(BlockPos beside, Direction toward, Part own) {
        List<Point> head = own.top && isOn(beside.below()) ? head(beside, null) : null;
        boolean first = toward == side.getClockWise();
        return head != null && Math.abs(heightAt(head, first ? 16 : 0) - 16 - own.height(first ? 0 : 16)) < 0.1;
    }

    /** The part that a panel has in the block of the post beside it. */
    private Part besidePost(BlockPos pos, Direction toward, double past, Part own) {
        boolean first = toward == side.getClockWise();
        double from = first ? -past : 16;
        double to = first ? 0 : 16 + past;
        List<Point> head = own.top ? head(pos.relative(toward).above(), toward.getOpposite()) : null;
        boolean top = own.top || past(pos.above(), toward) < past;
        // A hair lower than the top of a post that ends at the same height.
        head = head == null ? level(from, to, own.height(first ? 0 : 16) - (top ? 0.05 : 0)) : cut(head, first ? 16 - past : 0, first ? 16 : past, first ? -16 : 16);
        return new Part(head, top, own.bottom || past(pos.below(), toward) < past);
    }

    // ---------------------------------------------------------------- up to what is above

    /**
     * The lower edge of what is in the block above, or null if there is nothing to reach.
     *
     * @param near the side of the block from which it is reached, or null for all of it
     */
    @Nullable
    private List<Point> head(BlockPos over, @Nullable Direction near) {
        BlockState above = level.getBlockState(over);
        if (above.getBlock() instanceof DeckFrameBlock) {
            return level(0, 16, 16 + DeckFrameBlock.CLEAR);
        }
        Direction.Axis axis = side.getClockWise().getAxis();
        if (above.getBlock() instanceof PorchBeamBlock) {
            for (Beams.Piece piece : Beams.of(level, over, above)) {
                double across = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? piece.across() : 16 - piece.across();
                if (piece.axis() == axis && across == Place.HIGH.at() && covers(piece.from(), piece.to(), near)) {
                    return level(0, 16, 16 + Beams.BOTTOM + INTO_WOOD);
                }
            }
            return null;
        }
        if (!(above.getBlock() instanceof PorchRoofBlock)) {
            return null;
        }
        int slopes = PorchRoofs.slopes(level, over, above);
        for (Posts.Beam beam : PorchRoofs.beams(level, over, above)) {
            if (beam.axis() == axis && beam.across().along(side) == Place.HIGH.at() && covers(beam.from(), beam.to(), near)) {
                return level(0, 16, 16 + PorchRoofs.beamBottom(above, PorchRoofs.alongSlope(slopes, side.getAxis(), beam.across())) + INTO_WOOD);
            }
        }
        double under = above.getValue(PorchRoofBlock.SOFFIT) == SoffitLayer.NONE ? RoofMesher.RAFTER - INTO_WOOD : RoofShape.THICKNESS - INTO_SOFFIT;
        double slope = above.getValue(PorchRoofBlock.PITCH).slope();
        List<Point> points = new ArrayList<>(5);
        // Where the line of the panel crosses from one slope to another.
        for (double across : new double[] {0, MIDDLE, 8, 16 - MIDDLE, 16}) {
            double height = RoofShape.height(slopes, onAxis(Direction.Axis.X, across), onAxis(Direction.Axis.Z, across));
            points.add(new Point(across, 16 + Row.foot(above) + height * slope - under));
        }
        return simple(points);
    }

    private static boolean covers(double from, double to, @Nullable Direction near) {
        boolean low = near == null || near.getAxisDirection() == Direction.AxisDirection.NEGATIVE;
        boolean high = near == null || near.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        return (!low || from <= 0) && (!high || to >= 16);
    }

    /** Where a place on the panel is in the block. */
    private double onAxis(Direction.Axis axis, double across) {
        Direction right = side.getCounterClockWise();
        Direction along = axis == right.getAxis() ? right : side.getOpposite();
        double value = axis == right.getAxis() ? across : MIDDLE;
        return along.getAxisDirection() == Direction.AxisDirection.POSITIVE ? value : 16 - value;
    }

    // ---------------------------------------------------------------- lines

    private static List<Point> level(double from, double to, double height) {
        return List.of(new Point(from, height), new Point(to, height));
    }

    private static double heightAt(List<Point> line, double across) {
        for (int i = 1; i < line.size(); i++) {
            Point from = line.get(i - 1);
            Point to = line.get(i);
            if (across <= to.across || i == line.size() - 1) {
                return from.height + (to.height - from.height) * (across - from.across) / (to.across - from.across);
            }
        }
        return line.getFirst().height;
    }

    /** Leaves out points in the middle of a straight line. */
    private static List<Point> simple(List<Point> points) {
        List<Point> kept = new ArrayList<>(points);
        for (int i = kept.size() - 2; i > 0; i--) {
            Point point = kept.get(i);
            if (Math.abs(heightAt(List.of(kept.get(i - 1), kept.get(i + 1)), point.across) - point.height) < 1e-6) {
                kept.remove(i);
            }
        }
        return List.copyOf(kept);
    }

    /** The part of a line between two places, moved to the side. */
    private static List<Point> cut(List<Point> line, double from, double to, double moved) {
        List<Point> kept = new ArrayList<>();
        kept.add(new Point(from + moved, heightAt(line, from)));
        for (Point point : line) {
            if (point.across > from + 1e-6 && point.across < to - 1e-6) {
                kept.add(new Point(point.across + moved, point.height));
            }
        }
        kept.add(new Point(to + moved, heightAt(line, to)));
        return List.copyOf(kept);
    }
}
