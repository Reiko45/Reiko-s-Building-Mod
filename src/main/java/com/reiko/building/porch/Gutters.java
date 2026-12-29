package com.reiko.building.porch;

import com.reiko.building.block.DownspoutBlock;
import com.reiko.building.block.EdgeBlock;
import com.reiko.building.block.GutterBlock;
import com.reiko.building.block.PorchRoofBlock;
import com.reiko.building.roof.RoofShape;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * How gutters hang on eaves and how downspouts lead away from them. A gutter saves only on which sides of its block it hangs, and a
 * downspout only its wall. The rest follows from the roofs around them. All measures are in sixteenths of a block.
 */
public final class Gutters {
    /** How far a gutter stands out from the board it hangs on, and how deep it is. */
    public static final double WIDTH = 4.2;
    public static final double DEPTH = 3.4;
    /** The middle of its bottom, where a downspout starts. */
    public static final double OUTLET = 1.4;
    /** How far the middle of a downspout is from the wall. */
    public static final double PIPE = 1.7;

    /**
     * Where a gutter hangs.
     *
     * @param out how far the board behind it stands out over the side of the block towards the roof. Less than 0 if it lies back
     * @param top the top of the gutter over the bottom of its block
     */
    public record Hang(@Nullable BlockPos roof, double out, double top) {
    }

    /** How a gutter ends: what it is measured to, and which way it is cut there, -1 for an inside corner and 1 for an outside one. */
    public record End(double at, int cut, boolean closed) {
    }

    public record Run(Direction side, double out, double top, End low, End high) {
        /** The way it is measured. */
        public Direction along() {
            return side.getClockWise();
        }
    }

    private Gutters() {
    }

    /** Where a gutter would hang on one side of a roof block, seen from the block beside that, or null if there is no eave. */
    @Nullable
    public static Hang eave(BlockGetter level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        boolean low = PorchRoofs.isRoof(state);
        if (!low && !RoofShape.isRoof(state)) {
            return null;
        }
        RoofShape shape = low ? PorchRoofs.shape(level, pos, state) : RoofShape.of(level, pos, state);
        if ((shape.eaves() >> side.getOpposite().get2DDataValue() & 1) == 0 || RoofShape.edge(shape.slopes(), side) != RoofShape.Edge.LOW) {
            return null;
        }
        double end = shape.reach() ? -RoofShape.EAVE_REACH : RoofShape.EAVE_CUT;
        double drip = end - 1.6;
        return new Hang(pos, 0.8 - end, low ? Row.foot(state) + drip * state.getValue(PorchRoofBlock.PITCH).slope() : drip);
    }

    /** The block beside an eave that its gutter goes in, or null if there is no eave on that side. */
    @Nullable
    public static BlockPos place(BlockGetter level, BlockPos roof, Direction side) {
        Hang hang = eave(level, roof, side);
        return hang == null ? null : roof.relative(side).above(row(hang));
    }

    private static int row(Hang hang) {
        return (int) Math.floor((hang.top - DEPTH / 2) / 16);
    }

    /** Where the gutter on one side of a block hangs. Without a roof it hangs on the side of the next block. */
    public static Hang hang(BlockGetter level, BlockPos pos, Direction side) {
        for (int up = 0; up < 2; up++) {
            Hang hang = eave(level, pos.relative(side).above(up), side.getOpposite());
            if (hang != null && row(hang) == -up) {
                return new Hang(hang.roof, hang.out, hang.top + 16 * up);
            }
        }
        return new Hang(null, 0, 15);
    }

    public static boolean isOn(BlockGetter level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof GutterBlock && EdgeBlock.has(state, side);
    }

    public static List<Run> runs(BlockGetter level, BlockPos pos, BlockState state) {
        List<Run> runs = new ArrayList<>(2);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (EdgeBlock.has(state, side)) {
                Hang hang = hang(level, pos, side);
                runs.add(new Run(side, hang.out, hang.top, end(level, pos, state, side, hang, side.getCounterClockWise()), end(level, pos, state, side, hang, side.getClockWise())));
            }
        }
        return runs;
    }

    private static End end(BlockGetter level, BlockPos pos, BlockState state, Direction side, Hang hang, Direction toward) {
        Hang around = hang.roof == null ? null : eave(level, hang.roof, toward);
        if (around != null) {
            // The roof turns a corner, and so does the gutter if it goes on there.
            BlockPos next = place(level, hang.roof, toward);
            boolean turns = isOn(level, next, toward.getOpposite());
            return new End(16 + around.out, turns ? 1 : 0, !turns);
        }
        if (EdgeBlock.has(state, toward)) {
            return new End(16 - hang(level, pos, toward).out, -1, false);
        }
        BlockPos beside = pos.relative(toward);
        if (isOn(level, beside, side)) {
            Hang other = hang(level, beside, side);
            return new End(16, 0, other.out != hang.out || other.top != hang.top);
        }
        return new End(16, 0, true);
    }

    // ---------------------------------------------------------------- downspouts

    /** Where the water comes from, as distance from the wall and height over the bottom of the block, or null if there is no gutter above. */
    @Nullable
    public static double[] outlet(BlockGetter level, BlockPos pos, Direction facing) {
        Direction wall = facing.getOpposite();
        for (int out = 0; out < 2; out++) {
            for (int up = out == 0 ? 1 : 0; up < 2; up++) {
                BlockPos gutter = pos.above(up).relative(facing, out);
                if (isOn(level, gutter, wall)) {
                    Hang hang = hang(level, gutter, wall);
                    return new double[] {16 * out + hang.out + OUTLET, 16 * up + hang.top - DEPTH};
                }
            }
        }
        return null;
    }

    public static boolean isPipe(BlockGetter level, BlockPos pos, Direction facing) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof DownspoutBlock && state.getValue(DownspoutBlock.FACING) == facing;
    }

    /** The highest block of a downspout. */
    public static BlockPos top(BlockGetter level, BlockPos pos, Direction facing) {
        while (isPipe(level, pos.above(), facing)) {
            pos = pos.above();
        }
        return pos;
    }

    /** The place for a downspout that leads down from a gutter, or null if there is no wall for it. */
    @Nullable
    public static BlockPos below(BlockGetter level, BlockPos gutter, Direction wall) {
        for (BlockPos pos : new BlockPos[] {gutter.relative(wall).below(), gutter.relative(wall), gutter.below()}) {
            BlockPos behind = pos.relative(wall);
            if (level.getBlockState(pos).canBeReplaced() && (level.getBlockState(behind).isFaceSturdy(level, behind, wall.getOpposite()) || Posts.at(level, behind) != null)) {
                return pos;
            }
        }
        return null;
    }

    public static boolean isBarrel(BlockState state) {
        return state.is(BlockTags.CAULDRONS);
    }
}
