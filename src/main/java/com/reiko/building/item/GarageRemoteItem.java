package com.reiko.building.item;

import com.reiko.building.block.GarageDoorBlock;
import com.reiko.building.garage.GarageDoor;
import com.reiko.building.garage.GarageOpenerBlockEntity;
import com.reiko.building.registry.ModComponents;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Opens a garage door from afar. It has to be paired with its opener first. */
public class GarageRemoteItem extends Item {
    private static final int RANGE = 64;
    private static final int COOLDOWN_TICKS = 10;

    public GarageRemoteItem(Properties properties) {
        super(properties);
    }

    /** Used on an opener, or a door that has one, it is paired with that. After that it works there like everywhere else. */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Player player = context.getPlayer();
        GarageOpenerBlockEntity opener = level.getBlockEntity(pos) instanceof GarageOpenerBlockEntity clicked ? clicked : null;
        if (state.getBlock() instanceof GarageDoorBlock) {
            opener = GarageOpenerBlockEntity.of(level, GarageDoor.of(level, pos, state));
            if (opener == null) {
                return LayerItem.refuse(level, player, LayerItem.message("door_without_opener"));
            }
        }
        if (opener == null || player == null) {
            return InteractionResult.PASS;
        }
        ItemStack stack = context.getItemInHand();
        GlobalPos there = GlobalPos.of(level.dimension(), opener.getBlockPos());
        if (there.equals(stack.get(ModComponents.GARAGE_OPENER))) {
            return use(level, player, context.getHand()).getResult();
        }
        if (!level.isClientSide) {
            stack.set(ModComponents.GARAGE_OPENER, there);
            level.playSound(null, player.blockPosition(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.PLAYERS, 0.4F, 1.6F);
            player.displayClientMessage(LayerItem.message("remote_paired"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            level.playSound(null, player.blockPosition(), SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.PLAYERS, 0.4F, 1.4F);
            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
            Component problem = press(level, player, stack.get(ModComponents.GARAGE_OPENER));
            if (problem != null) {
                player.displayClientMessage(problem, true);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** @return why nothing happens, or null. The opener has its own words for some of that */
    @Nullable
    private static Component press(Level level, Player player, @Nullable GlobalPos there) {
        if (there == null) {
            return LayerItem.message("remote_unpaired");
        }
        BlockPos pos = there.pos();
        if (there.dimension() != level.dimension() || !pos.closerToCenterThan(player.position(), RANGE) || !level.isLoaded(pos)) {
            return LayerItem.message("remote_out_of_range");
        }
        if (!(level.getBlockEntity(pos) instanceof GarageOpenerBlockEntity opener)) {
            return LayerItem.message("remote_opener_gone");
        }
        opener.press(player);
        return null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        GlobalPos there = stack.get(ModComponents.GARAGE_OPENER);
        tooltip.add((there == null ? HintedBlockItem.hint("garage_remote.1")
                : HintedBlockItem.hint("garage_remote.paired", there.pos().getX(), there.pos().getY(), there.pos().getZ())).withStyle(ChatFormatting.GRAY));
        tooltip.add(HintedBlockItem.hint("garage_remote.2", RANGE).withStyle(ChatFormatting.GRAY));
    }
}
