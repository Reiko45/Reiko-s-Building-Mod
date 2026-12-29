package com.reiko.building.item;

import com.reiko.building.block.GarageDoorBlock;
import com.reiko.building.garage.GarageDoor;
import com.reiko.building.layer.GarageWindows;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;

/** One door for a whole opening. It fills the one that was clicked in, whatever its size. */
public class GarageDoorItem extends HintedBlockItem {
    public GarageDoorItem(Block block, Properties properties) {
        super(block, properties, "garage_door.1", "garage_door.2", "garage_door.3");
        LayerItem.salvageAs(GarageWindows.GLASS, Items.GLASS_PANE);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (!getBlock().isEnabled(level.enabledFeatures())) {
            return InteractionResult.FAIL;
        }
        GarageDoor door = find(context);
        if (door == null) {
            return LayerItem.refuse(level, player, LayerItem.message("no_garage_opening", GarageDoor.SMALLEST, GarageDoor.WIDEST, GarageDoor.HIGHEST));
        }
        for (BlockPos pos : door.blocks()) {
            if (!level.isInWorldBounds(pos) || player != null && !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())) {
                return InteractionResult.FAIL;
            }
        }
        AABB gap = new AABB(door.point(0.05, 0.05, 0), door.point(door.width() - 0.05, door.height(), 0.14));
        if (!level.getEntitiesOfClass(Entity.class, gap, entity -> !entity.isSpectator() && entity.blocksBuilding).isEmpty()) {
            return LayerItem.refuse(level, player, LayerItem.message("garage_door_in_the_way"));
        }
        if (!level.isClientSide) {
            for (int row = 0; row < door.height(); row++) {
                for (int column = 0; column < door.width(); column++) {
                    BlockState state = getBlock().defaultBlockState().setValue(GarageDoorBlock.FACING, door.facing()).setValue(GarageDoorBlock.LEFT, column == 0)
                            .setValue(GarageDoorBlock.RIGHT, column == door.width() - 1).setValue(GarageDoorBlock.TOP, row == door.height() - 1);
                    level.setBlock(door.at(column, row), state, Block.UPDATE_ALL);
                }
            }
            SoundType sound = getBlock().defaultBlockState().getSoundType(level, door.corner(), player);
            level.playSound(null, context.getClickedPos(), sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
            level.gameEvent(GameEvent.BLOCK_PLACE, door.corner(), GameEvent.Context.of(player, getBlock().defaultBlockState()));
            if (player instanceof ServerPlayer serverPlayer) {
                CriteriaTriggers.PLACED_BLOCK.trigger(serverPlayer, door.corner(), context.getItemInHand());
            }
            context.getItemInHand().consume(1, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** The opening that was clicked in, or one right in front of the clicked place or behind it. */
    private static GarageDoor find(BlockPlaceContext context) {
        Direction look = context.getHorizontalDirection();
        BlockPos pos = context.getClickedPos();
        for (BlockPos start : new BlockPos[] {pos, pos.relative(look), pos.relative(look.getOpposite())}) {
            GarageDoor door = GarageDoor.opening(context.getLevel(), start, look);
            if (door != null) {
                return door;
            }
        }
        return null;
    }
}
