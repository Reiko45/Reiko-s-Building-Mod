package com.reiko.building.item;

import com.reiko.building.block.StairFrameBlock;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Used on a flight of stairs it goes on at the top, where there is nothing to place a block against. */
public class StairStringersItem extends HintedBlockItem {
    /** How many steps up from the one that was clicked. */
    private static final int REACH = 6;

    public StairStringersItem(Block block, Properties properties) {
        super(block, "stair_stringers", properties);
    }

    @Nullable
    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        Level level = context.getLevel();
        Direction face = context.getClickedFace();
        BlockPos pos = clickedBlock(context);
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof StairFrameBlock) || context.isSecondaryUseActive() || face == Direction.DOWN) {
            return context;
        }
        Direction facing = state.getValue(StairFrameBlock.FACING);
        if (face.getAxis() == facing.getClockWise().getAxis()) {
            return context;
        }
        for (int i = 0; i < REACH; i++) {
            pos = pos.relative(facing).above();
            BlockState next = level.getBlockState(pos);
            if (!next.is(getBlock()) || next.getValue(StairFrameBlock.FACING) != facing) {
                BlockPlaceContext above = BlockPlaceContext.at(context, pos, Direction.UP);
                return above.replacingClickedOnBlock() ? above : null;
            }
        }
        return null;
    }

    /** The block that was clicked, which is not where a block would go. */
    static BlockPos clickedBlock(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        return context.replacingClickedOnBlock() ? pos : pos.relative(context.getClickedFace().getOpposite());
    }
}
