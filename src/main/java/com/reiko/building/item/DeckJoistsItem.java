package com.reiko.building.item;

import com.reiko.building.block.DeckFrameBlock;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** Used on top of a deck it goes on at the edge the player looks at, where there may be nothing to place a block against. */
public class DeckJoistsItem extends HintedBlockItem {
    private static final int REACH = 5;

    public DeckJoistsItem(Block block, Properties properties) {
        super(block, properties, "deck_joists");
    }

    @Nullable
    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = StairStringersItem.clickedBlock(context);
        if (!(level.getBlockState(pos).getBlock() instanceof DeckFrameBlock) || context.isSecondaryUseActive() || context.getClickedFace().getAxis().isHorizontal()) {
            return context;
        }
        Direction ahead = context.getHorizontalDirection();
        for (int i = 0; i < REACH; i++) {
            pos = pos.relative(ahead);
            if (!(level.getBlockState(pos).getBlock() instanceof DeckFrameBlock)) {
                BlockPlaceContext next = BlockPlaceContext.at(context, pos, ahead);
                return next.replacingClickedOnBlock() ? next : null;
            }
        }
        return null;
    }
}
