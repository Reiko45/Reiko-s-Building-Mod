package com.reiko.building.block;

import com.reiko.building.roughin.RoughIn;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/**
 * Something with its back to a wall that runs on electricity. It has power while there is a live cable in the wall
 * behind it or the floor below, or an outlet or anything else that gives it a redstone signal.
 */
public interface Electric {
    BooleanProperty POWERED = BlockStateProperties.POWERED;

    /** Whether a frame behind or below feeds it, or something beside it does. */
    default boolean isFed(Level level, BlockPos pos, BlockState state) {
        return level.hasNeighborSignal(pos) || hasLiveCable(level, pos.relative(state.getValue(FloorFixtureBlock.FACING).getOpposite())) || hasLiveCable(level, pos.below());
    }

    private static boolean hasLiveCable(Level level, BlockPos pos) {
        RoughIn frame = RoughIn.at(level, pos);
        return frame != null && frame.wiring().feedsOutlets();
    }

    /** To be called when something about the wiring next to it may have changed. */
    default void checkPower(Level level, BlockPos pos, BlockState state) {
        boolean powered = isFed(level, pos, state);
        if (state.getValue(POWERED) != powered) {
            level.setBlockAndUpdate(pos, state.setValue(POWERED, powered));
        }
    }
}
