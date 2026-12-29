package com.reiko.building.porch;

import com.reiko.building.block.PorchRoofBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * How high a row of a porch roof lies in the world.
 *
 * @param height counted in the rise of one row, so that the next row up the slope has the next number
 */
public record Row(Pitch pitch, int height) {
    public static Row of(BlockPos pos, BlockState state) {
        Pitch pitch = state.getValue(PorchRoofBlock.PITCH);
        return new Row(pitch, pos.getY() * pitch.rows() + step(state));
    }

    /** Which part of its block a roof is in, from the bottom. */
    public static int step(BlockState state) {
        return Math.min(state.getValue(PorchRoofBlock.STEP), state.getValue(PorchRoofBlock.PITCH).rows() - 1);
    }

    /** The bottom of a roof block over the bottom of its block, in sixteenths. */
    public static double foot(BlockState state) {
        return step(state) * state.getValue(PorchRoofBlock.PITCH).rise();
    }

    public Row up(int rows) {
        return new Row(pitch, height + rows);
    }

    public int step() {
        return Math.floorMod(height, pitch.rows());
    }

    /** The place of this row in a column of blocks. */
    public BlockPos in(BlockPos column) {
        return column.atY(Math.floorDiv(height, pitch.rows()));
    }

    public BlockState state(BlockState state) {
        return state.setValue(PorchRoofBlock.PITCH, pitch).setValue(PorchRoofBlock.STEP, step());
    }
}
