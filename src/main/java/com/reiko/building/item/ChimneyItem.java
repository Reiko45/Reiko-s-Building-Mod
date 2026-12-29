package com.reiko.building.item;

import com.reiko.building.block.ChimneyBlock;
import com.reiko.building.fireplace.Flue;
import com.reiko.building.layer.ChimneyCap;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Used on a chimney or fireplace it adds the next block at the top, up through floors and roofs, whose materials come back. Sneaking puts
 * it exactly where it was clicked.
 */
public class ChimneyItem extends HintedBlockItem {
    public ChimneyItem(Block block, Properties properties) {
        super(block, properties, "chimney.1", "chimney.2");
    }

    @Nullable
    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = StairStringersItem.clickedBlock(context);
        if (context.isSecondaryUseActive() || !Flue.isMasonry(level.getBlockState(pos))) {
            return context;
        }
        BlockPlaceContext next = BlockPlaceContext.at(context, Flue.above(level, pos), Direction.UP);
        if (next.replacingClickedOnBlock()) {
            return next;
        }
        LayerItem.refuse(level, context.getPlayer(), LayerItem.message("chimney_blocked", level.getBlockState(next.getClickedPos().below()).getBlock().getName()));
        return null;
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState old = level.getBlockState(pos);
        Player player = context.getPlayer();
        List<ItemStack> materials = level instanceof ServerLevel server && Flue.makesRoom(old) ? Block.getDrops(old, server, pos, level.getBlockEntity(pos)) : List.of();
        // The cap moves up with the end of the chimney.
        BlockState below = level.getBlockState(pos.below());
        boolean capped = below.getBlock() instanceof ChimneyBlock && ChimneyBlock.hasCap(below) && state.getValue(ChimneyBlock.PART) == ChimneyBlock.Part.TOP;
        if (!super.placeBlock(context, capped ? state.setValue(ChimneyBlock.CAP, below.getValue(ChimneyBlock.CAP)) : state)) {
            return false;
        }
        if (capped) {
            level.setBlock(pos.below(), level.getBlockState(pos.below()).setValue(ChimneyBlock.CAP, ChimneyCap.NONE), Block.UPDATE_ALL_IMMEDIATE);
        }
        if (player == null || !player.hasInfiniteMaterials()) {
            for (ItemStack material : materials) {
                if (player == null) {
                    Block.popResource(level, pos, material);
                } else {
                    player.getInventory().placeItemBackInInventory(material);
                }
            }
        }
        return true;
    }
}
