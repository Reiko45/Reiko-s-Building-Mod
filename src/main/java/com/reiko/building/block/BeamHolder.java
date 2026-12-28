package com.reiko.building.block;

import com.reiko.building.porch.Posts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block that lays a beam over the posts under its row. The game draws only the sixteen-block sections around a change anew, and a
 * beam may go on past them, so the server tells the blocks beyond.
 */
public interface BeamHolder {
    /** Tells the rows through a place that a post below it came or went. */
    static void redraw(Level level, BlockPos pos) {
        if (level.isClientSide || !(level.getBlockState(pos).getBlock() instanceof BeamHolder)) {
            return;
        }
        for (Direction toward : Direction.Plane.HORIZONTAL) {
            SectionPos last = SectionPos.of(pos.relative(toward));
            for (int i = 2; i <= Posts.REACH; i++) {
                BlockPos next = pos.relative(toward, i);
                Block block = level.getBlockState(next).getBlock();
                if (!(block instanceof BeamHolder)) {
                    break;
                }
                if (!SectionPos.of(next).equals(last)) {
                    last = SectionPos.of(next);
                    level.blockEvent(next, block, 0, 0);
                }
            }
        }
    }

    /** What the block has to do when it is told. */
    static boolean drawAgain(BlockState state, Level level, BlockPos pos) {
        if (level.isClientSide) {
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_IMMEDIATE);
        }
        return true;
    }
}
