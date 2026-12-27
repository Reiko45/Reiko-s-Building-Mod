package com.reiko.building.client;

import com.reiko.building.block.ApplianceBlock;
import com.reiko.building.block.BaseCabinetBlock;
import com.reiko.building.block.FloorFixtureBlock;
import com.reiko.building.block.FridgeBlock;
import com.reiko.building.layer.ApplianceFinish;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Everything that decides how an appliance is drawn.
 *
 * @param otherOpen whether the other half of a fridge is open
 * @param left      whether its left side can be seen, from the front
 * @param right     the same for its right side
 * @param back      the same for its back
 * @param top       the same for its top
 * @param row       for one that stands under a countertop like a cabinet
 * @param item      in the inventory a fridge is whole
 */
record ApplianceLook(BlockState state, boolean otherOpen, boolean left, boolean right, boolean back, boolean top, @Nullable CabinetLook row, boolean item) {
    static ApplianceLook ofItem(BlockState state) {
        return new ApplianceLook(state, false, true, true, true, true, state.getBlock() instanceof BaseCabinetBlock ? CabinetLook.ITEM : null, true);
    }

    static ApplianceLook of(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FloorFixtureBlock.FACING);
        Direction right = FloorFixtureBlock.across(facing);
        boolean otherOpen = false;
        if (state.getBlock() instanceof FridgeBlock) {
            BlockState other = level.getBlockState(FridgeBlock.isUpper(state) ? pos.below() : pos.above());
            otherOpen = other.is(state.getBlock()) && other.getValue(FridgeBlock.OPEN);
        }
        return new ApplianceLook(state, otherOpen, isSeen(level, pos, right.getOpposite()), isSeen(level, pos, right), isSeen(level, pos, facing.getOpposite()),
                isSeen(level, pos, Direction.UP), state.getBlock() instanceof BaseCabinetBlock ? CabinetLook.of(level, pos, state) : null, false);
    }

    private static boolean isSeen(BlockAndTintGetter level, BlockPos pos, Direction side) {
        BlockPos next = pos.relative(side);
        return !RoofLook.hides(level, next, level.getBlockState(next), side.getOpposite());
    }

    /** The other half of a fridge that is shut. */
    ApplianceLook otherHalf() {
        BlockState other = state.setValue(FridgeBlock.HALF, FridgeBlock.isUpper(state) ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER);
        return new ApplianceLook(other, otherOpen, left, right, back, top, row, item);
    }

    Direction facing() {
        return state.getValue(FloorFixtureBlock.FACING);
    }

    ApplianceFinish finish() {
        return state.getValue(ApplianceBlock.FINISH);
    }
}
