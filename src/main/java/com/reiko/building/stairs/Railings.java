package com.reiko.building.stairs;

import com.reiko.building.block.EdgeBlock;
import com.reiko.building.block.RailingBlock;
import com.reiko.building.block.RoofFrameBlock;
import com.reiko.building.block.StairFrameBlock;
import com.reiko.building.porch.Posts;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;

/**
 * How railings fit together. A railing only saves which edges of its block it stands on. Whether it slopes, where the
 * posts go and where it hangs on a wall instead all follow from the blocks around it.
 */
public final class Railings {
    public enum Kind {
        LEVEL,
        /** Along a flight of stairs. */
        SLOPED,
        /** Over the last steps: it slopes to the upper one and goes on level, at the height of the floor above. */
        TOP
    }

    public enum End {
        /** Goes on in the next block. */
        JOINED,
        /** A post inside this block. */
        POST,
        /** The same, but the railing on the next side of the block draws it. */
        SHARED_POST,
        /** A post just past this block, on the corner between two railings around an opening. */
        CORNER,
        /** Goes on to a post just past this block that the next railing draws. */
        NEXT_POST,
        /** Stops against a wall. */
        STOPPED,
        /** Runs into a porch post in the next block, which stands right at this one, in the middle, or at the far side. */
        NEAR_COLUMN,
        MIDDLE_COLUMN,
        FAR_COLUMN,
        /** The bare end of a handrail on a wall. */
        FREE
    }

    /**
     * One railing on one edge of a block.
     *
     * @param along   the way it is measured: up the stairs, or clockwise of the side where it is level
     * @param mounted a handrail on the wall beside it
     * @param low     its end at the start of the block, looking along
     * @param high    its end where the block stops
     */
    public record Rail(Direction side, Direction along, Kind kind, boolean mounted, End low, End high) {
    }

    private Railings() {
    }

    /** The way that stairs rise, or null for anything that is not a straight flight. */
    @Nullable
    public static Direction rise(BlockState state) {
        if (state.getBlock() instanceof StairFrameBlock) {
            return state.getValue(StairFrameBlock.FACING);
        }
        boolean upright = state.getBlock() instanceof StairBlock && !(state.getBlock() instanceof RoofFrameBlock)
                && state.getValue(StairBlock.HALF) == Half.BOTTOM && state.getValue(StairBlock.SHAPE) == StairsShape.STRAIGHT;
        return upright ? state.getValue(StairBlock.FACING) : null;
    }

    /** The way that a railing on this side slopes, or null if it is level. */
    @Nullable
    public static Direction slope(BlockGetter level, BlockPos pos, Direction side) {
        Direction rise = rise(level.getBlockState(pos.below()));
        return rise == null || rise.getAxis() == side.getAxis() ? null : rise;
    }

    /** Whether the stairs under a sloping railing end with this block. */
    private static boolean isTop(BlockGetter level, BlockPos pos, Direction slope) {
        return rise(level.getBlockState(pos.relative(slope))) != slope;
    }

    public static boolean isOn(BlockGetter level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof RailingBlock && EdgeBlock.has(state, side);
    }

    private static boolean isWall(BlockGetter level, BlockPos pos, Direction face) {
        return level.getBlockState(pos).isFaceSturdy(level, pos, face);
    }

    /** Next to a wall there is only a handrail. On stairs the wall has to be there for the whole height of the slope. */
    public static boolean isMounted(BlockGetter level, BlockPos pos, Direction side) {
        BlockPos beside = pos.relative(side);
        return isWall(level, beside, side.getOpposite())
                && (slope(level, pos, side) == null || isWall(level, beside.above(), side.getOpposite()));
    }

    public static List<Rail> of(BlockGetter level, BlockPos pos, BlockState state) {
        List<Rail> rails = new ArrayList<>(2);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (EdgeBlock.has(state, side)) {
                rails.add(rail(level, pos, state, side));
            }
        }
        return rails;
    }

    private static Rail rail(BlockGetter level, BlockPos pos, BlockState state, Direction side) {
        boolean mounted = isMounted(level, pos, side);
        Direction slope = slope(level, pos, side);
        if (slope == null) {
            Direction along = side.getClockWise();
            return new Rail(side, along, Kind.LEVEL, mounted, levelEnd(level, pos, state, side, along.getOpposite(), mounted),
                    levelEnd(level, pos, state, side, along, mounted));
        }
        End low = slopedEnd(level, pos.relative(slope.getOpposite()).below(), side, slope, mounted);
        if (isTop(level, pos, slope)) {
            return new Rail(side, slope, Kind.TOP, mounted, low, levelEnd(level, pos, state, side, slope, mounted));
        }
        return new Rail(side, slope, Kind.SLOPED, mounted, low, slopedEnd(level, pos.relative(slope).above(), side, slope, mounted));
    }

    private static End slopedEnd(BlockGetter level, BlockPos next, Direction side, Direction slope, boolean mounted) {
        if (isOn(level, next, side) && slope(level, next, side) == slope) {
            return meeting(level, next, side, mounted);
        }
        return mounted ? End.FREE : End.POST;
    }

    /** Where a handrail on a wall turns into a railing, the railing gets a post. */
    private static End meeting(BlockGetter level, BlockPos next, Direction side, boolean mounted) {
        return mounted == isMounted(level, next, side) ? End.JOINED : mounted ? End.NEXT_POST : End.POST;
    }

    private static End levelEnd(BlockGetter level, BlockPos pos, BlockState state, Direction side, Direction toward, boolean mounted) {
        if (EdgeBlock.has(state, toward)) {
            // Two railings of one block share the post in its corner.
            return toward == side.getClockWise() ? End.POST : End.SHARED_POST;
        }
        BlockPos next = pos.relative(toward);
        if (isLevelAt(level, next, side, toward)) {
            return meeting(level, next, side, mounted);
        }
        if (isOn(level, next.above(), side) && slope(level, next.above(), side) == toward) {
            return End.NEXT_POST;
        }
        double gap = mounted ? -1 : Posts.gapTo(level, next, side, toward);
        if (gap >= 0) {
            return gap < 3 ? End.NEAR_COLUMN : gap < 8 ? End.MIDDLE_COLUMN : End.FAR_COLUMN;
        }
        if (isWall(level, next, toward.getOpposite())) {
            return End.STOPPED;
        }
        BlockPos around = next.relative(side);
        if (!mounted && isOn(level, around, toward.getOpposite()) && slope(level, around, toward.getOpposite()) == null) {
            return toward == side.getClockWise() ? End.CORNER : End.NEXT_POST;
        }
        return mounted ? End.FREE : End.POST;
    }

    /** Whether a railing starts out level in this block, seen from the block before it. */
    private static boolean isLevelAt(BlockGetter level, BlockPos pos, Direction side, Direction toward) {
        if (!isOn(level, pos, side)) {
            return false;
        }
        Direction slope = slope(level, pos, side);
        return slope == null || slope == toward.getOpposite() && isTop(level, pos, slope);
    }

    /** The next block for a railing that goes on in a direction, up or down the stairs if need be. */
    public static BlockPos next(BlockGetter level, BlockPos pos, Direction side, Direction toward) {
        Direction slope = slope(level, pos, side);
        BlockPos ahead = pos.relative(toward);
        if (slope != null) {
            return slope == toward ? isTop(level, pos, slope) ? ahead : ahead.above() : ahead.below();
        }
        return rise(level.getBlockState(ahead)) == toward ? ahead.above() : ahead;
    }
}
