package com.reiko.building.client;

import com.reiko.building.block.DeckFrameBlock;
import com.reiko.building.block.StairFrameBlock;
import com.reiko.building.layer.CeilingLayer;
import com.reiko.building.layer.FloorLayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Everything that decides how a block of stairs is drawn.
 *
 * @param left  what is on the left side, looking up the stairs
 * @param right what is on the right side
 * @param first no stairs go on below
 * @param last  no stairs go on above
 * @param ends  nor is there anything solid behind them, so the back can be seen
 */
record StairLook(Direction facing, FloorLayer steps, CeilingLayer underside, boolean resting, Beside left, Beside right, boolean first, boolean last, boolean ends) {
    /**
     * @param stairs      the same flight goes on here, so the two share a stringer
     * @param treads      so do its steps
     * @param wall        a solid block hides the side of the stairs
     * @param tallWall    the wall goes on in the block above it
     * @param ground      open, with solid ground one block further down than the stairs
     * @param clear       open, with room for treads that stick out
     */
    record Beside(boolean stairs, boolean treads, boolean wall, boolean tallWall, boolean ground, boolean clear) {
        private static final Beside OPEN = new Beside(false, false, false, false, false, true);

        boolean isOpen() {
            return !stairs && !wall;
        }
    }

    /** In the inventory: bare stringers. */
    static final StairLook ITEM = new StairLook(Direction.SOUTH, FloorLayer.NONE, CeilingLayer.NONE, true, Beside.OPEN, Beside.OPEN, true, true, true);

    boolean hasSteps() {
        return steps != FloorLayer.NONE;
    }

    boolean isClosedBelow() {
        return underside != CeilingLayer.NONE;
    }

    boolean isFinished() {
        return steps.stage() == 2;
    }

    static StairLook of(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(StairFrameBlock.FACING);
        BlockPos behind = pos.relative(facing);
        boolean first = !isFlight(level.getBlockState(pos.below().relative(facing.getOpposite())), facing);
        boolean last = !isFlight(level.getBlockState(behind.above()), facing);
        boolean ends = last && !RoofLook.hides(level, behind, level.getBlockState(behind), facing.getOpposite());
        return new StairLook(facing, state.getValue(StairFrameBlock.STEPS), state.getValue(StairFrameBlock.UNDERSIDE), state.getValue(StairFrameBlock.RESTING),
                beside(level, pos, facing, facing.getCounterClockWise()), beside(level, pos, facing, facing.getClockWise()), first, last, ends);
    }

    private static boolean isFlight(BlockState state, Direction facing) {
        return state.getBlock() instanceof StairFrameBlock && state.getValue(StairFrameBlock.FACING) == facing;
    }

    private static Beside beside(BlockAndTintGetter level, BlockPos pos, Direction facing, Direction side) {
        BlockPos next = pos.relative(side);
        BlockState state = level.getBlockState(next);
        if (isFlight(state, facing)) {
            return new Beside(true, state.getValue(StairFrameBlock.STEPS) != FloorLayer.NONE, false, false, false, false);
        }
        boolean wall = RoofLook.hides(level, next, state, side.getOpposite());
        if (wall) {
            return new Beside(false, false, true, RoofLook.hides(level, next.above(), level.getBlockState(next.above()), side.getOpposite()), false, false);
        }
        BlockPos ground = next.below(2);
        boolean overGround = level.getBlockState(ground).getShadeBrightness(level, ground) < 1 && level.getBlockState(ground.above()).getShadeBrightness(level, ground.above()) == 1;
        // Next to the edge of an upper floor the treads end flush with the stairs.
        return new Beside(false, false, false, false, overGround,
                !state.isFaceSturdy(level, next, side.getOpposite()) && !(state.getBlock() instanceof DeckFrameBlock));
    }
}
