package com.reiko.building.item;

import com.reiko.building.block.PostBlock;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Used on a post it makes that one taller, wherever it was clicked. */
public class PostItem extends HintedBlockItem {
    private static final int REACH = 8;

    public PostItem(Block block, Properties properties, String... hints) {
        super(block, properties, hints);
    }

    @Nullable
    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = StairStringersItem.clickedBlock(context);
        if (!(level.getBlockState(pos).getBlock() instanceof PostBlock) || context.isSecondaryUseActive()) {
            return context;
        }
        // From above it can only be the lower end that is missing, as under a deck.
        Direction toward = context.getClickedFace() == Direction.DOWN ? Direction.DOWN : Direction.UP;
        for (int i = 0; i < REACH; i++) {
            pos = pos.relative(toward);
            if (!(level.getBlockState(pos).getBlock() instanceof PostBlock)) {
                BlockPlaceContext next = BlockPlaceContext.at(context, pos, toward);
                return next.replacingClickedOnBlock() ? next : null;
            }
        }
        return null;
    }
}
