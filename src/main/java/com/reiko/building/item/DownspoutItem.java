package com.reiko.building.item;

import com.reiko.building.block.DownspoutBlock;
import com.reiko.building.block.EdgeBlock;
import com.reiko.building.block.GutterBlock;
import com.reiko.building.porch.Gutters;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Used on a gutter it starts on the wall below it. Used on a downspout it carries that on, down to the ground. */
public class DownspoutItem extends HintedBlockItem {
    private static final int REACH = 16;

    public DownspoutItem(Block block, Properties properties) {
        super(block, properties, "downspout");
    }

    @Nullable
    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = StairStringersItem.clickedBlock(context);
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof GutterBlock) {
            for (Direction wall : Direction.Plane.HORIZONTAL) {
                BlockPos below = EdgeBlock.has(state, wall) ? Gutters.below(level, pos, wall) : null;
                if (below != null) {
                    return BlockPlaceContext.at(context, below, wall.getOpposite());
                }
            }
            LayerItem.refuse(level, context.getPlayer(), LayerItem.message("no_wall_below"));
            return null;
        }
        if (!(state.getBlock() instanceof DownspoutBlock)) {
            return context;
        }
        Direction facing = state.getValue(DownspoutBlock.FACING);
        for (int i = 0; i < REACH; i++) {
            pos = pos.below();
            if (!Gutters.isPipe(level, pos, facing)) {
                BlockPlaceContext next = BlockPlaceContext.at(context, pos, facing);
                return next.replacingClickedOnBlock() ? next : null;
            }
        }
        return null;
    }
}
