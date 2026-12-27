package com.reiko.building.client;

import com.reiko.building.block.ApplianceBlock;
import com.reiko.building.block.BaseCabinetBlock;
import com.reiko.building.block.CabinetBlock;
import com.reiko.building.block.CabinetBlock.Corner;
import com.reiko.building.block.FloorFixtureBlock;
import com.reiko.building.block.SinkCabinetBlock;
import com.reiko.building.block.WallCabinetBlock;
import com.reiko.building.layer.CabinetFinish;
import com.reiko.building.layer.CounterLayer;
import com.reiko.building.layer.SinkLayer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Everything that decides how a cabinet is drawn.
 *
 * @param finish  null for something else in a row of cabinets, which has finishes of its own
 * @param left    what is on its left, seen from the front
 * @param right   what is on its right
 * @param ahead   in the corner of a room: whether the countertop goes on in front of it
 * @param back    whether its back can be seen
 * @param top     whether its top can be seen, if it hangs on a wall
 * @param bottom  the same for its bottom
 */
record CabinetLook(Direction facing, @Nullable CabinetFinish finish, CounterLayer counter, SinkLayer sink, boolean running, boolean open, boolean raised, Corner corner,
                   Side left, Side right, boolean ahead, boolean back, boolean top, boolean bottom) {
    enum Side {
        /** The cabinets and the countertop go on. */
        JOINED,
        /** The cabinets go on, but the countertop ends here. */
        COUNTER_ENDS,
        /** Behind a solid block. */
        HIDDEN,
        /** Against something that leaves a part of the side open. */
        AGAINST,
        FREE;

        boolean isSeen() {
            return this == AGAINST || this == FREE;
        }

        boolean endsCounter() {
            return this != JOINED && this != HIDDEN;
        }
    }

    /** In the inventory: a single one of bare oak. */
    static final CabinetLook ITEM = new CabinetLook(Direction.NORTH, CabinetFinish.OAK, CounterLayer.NONE, SinkLayer.NONE, false, false, false, Corner.NONE,
            Side.FREE, Side.FREE, false, true, true, true);

    static CabinetLook of(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(CabinetBlock.FACING);
        Direction right = FloorFixtureBlock.across(facing);
        CabinetBlock block = (CabinetBlock) state.getBlock();
        CounterLayer counter = counter(state);
        BlockPos behind = pos.relative(facing.getOpposite());
        BlockState back = level.getBlockState(behind);
        boolean backToBack = block.joins(back) && back.getValue(CabinetBlock.FACING) == facing.getOpposite() && isRaised(back) == isRaised(state)
                && (counter == CounterLayer.NONE || counter(back) != CounterLayer.NONE);
        BlockState ahead = level.getBlockState(pos.relative(facing));
        return new CabinetLook(facing, state.hasProperty(CabinetBlock.FINISH) ? state.getValue(CabinetBlock.FINISH) : null, counter,
                SinkCabinetBlock.hasSink(state) ? state.getValue(SinkCabinetBlock.SINK) : SinkLayer.NONE,
                state.hasProperty(SinkCabinetBlock.RUNNING) && state.getValue(SinkCabinetBlock.RUNNING), state.getValue(CabinetBlock.OPEN), isRaised(state),
                CabinetBlock.corner(level, pos, state), side(level, pos, state, right.getOpposite()), side(level, pos, state, right), counter(ahead) != CounterLayer.NONE,
                !backToBack && !RoofLook.hides(level, behind, back, facing), !isCovered(level, pos, state, Direction.UP), isRaised(state) || !isCovered(level, pos, state, Direction.DOWN));
    }

    private static CounterLayer counter(BlockState state) {
        return state.getBlock() instanceof BaseCabinetBlock ? state.getValue(BaseCabinetBlock.COUNTER) : CounterLayer.NONE;
    }

    private static boolean isRaised(BlockState state) {
        return state.getBlock() instanceof WallCabinetBlock && state.getValue(WallCabinetBlock.RAISED);
    }

    private static Side side(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction side) {
        BlockPos next = pos.relative(side);
        BlockState neighbor = level.getBlockState(next);
        if (((CabinetBlock) state.getBlock()).joins(neighbor)) {
            Direction facing = state.getValue(CabinetBlock.FACING);
            Direction other = neighbor.getValue(CabinetBlock.FACING);
            // One that faces this way stands in the corner of the room, and one that faces the other way turns its back.
            boolean joined = other != facing.getOpposite() && isRaised(neighbor) == isRaised(state);
            return !joined ? Side.AGAINST : counter(state) != CounterLayer.NONE && counter(neighbor) == CounterLayer.NONE ? Side.COUNTER_ENDS : Side.JOINED;
        }
        return RoofLook.hides(level, next, neighbor, side.getOpposite()) ? Side.HIDDEN
                : neighbor.getBlock() instanceof ApplianceBlock || !(neighbor.getBlock() instanceof CabinetBlock) && neighbor.isFaceSturdy(level, next, side.getOpposite())
                ? Side.AGAINST : Side.FREE;
    }

    private static boolean isCovered(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction side) {
        BlockPos next = pos.relative(side);
        BlockState neighbor = level.getBlockState(next);
        return ((CabinetBlock) state.getBlock()).joins(neighbor) ? neighbor.getValue(CabinetBlock.FACING) == state.getValue(CabinetBlock.FACING)
                && !(side == Direction.UP && isRaised(neighbor)) : RoofLook.hides(level, next, neighbor, side.getOpposite());
    }
}
