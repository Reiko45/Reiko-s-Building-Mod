package com.reiko.building.item;

import com.reiko.building.BuildingMod;
import com.reiko.building.block.CavityFrameBlock;
import com.reiko.building.roughin.Cable;
import com.reiko.building.roughin.ElectricalWork;
import com.reiko.building.roughin.RoughIn;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Runs through open studs and joists. Used on a switch, it puts that switch in charge of this cable. */
public class CableItem extends Item implements FrameTool {
    private final Cable cable;

    public CableItem(Cable cable, Properties properties) {
        super(properties);
        this.cable = cable;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CavityFrameBlock frame)) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        RoughIn roughIn = RoughIn.at(level, pos);
        boolean isThere = roughIn != null && roughIn.wiring().has(cable);
        int side = cable.isSwitched() ? ElectricalWork.switchAt(state, level, pos, context.getClickedFace(), context.getClickLocation()) : -1;
        if (isThere && (side < 0 || roughIn.wiring().controlledBy(side) == cable)) {
            return LayerItem.refuse(level, player, LayerItem.message("cable_present"));
        }
        if (!isThere && !frame.isCavityOpen(state)) {
            return LayerItem.refuse(level, player, LayerItem.message("wall_closed"));
        }
        if (!level.isClientSide) {
            if (!isThere) {
                ElectricalWork.runCable(level, pos, state, cable);
                context.getItemInHand().consume(1, player);
            }
            if (side >= 0) {
                ElectricalWork.control(level, pos, side, cable);
            }
            level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1, 1.3F);
        } else if (side >= 0 && player != null) {
            player.displayClientMessage(LayerItem.message("switch_controls", getDescription()), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        String kind = cable.isSwitched() ? "switched_cable" : "power_cable";
        for (int line = 1; line <= 2; line++) {
            tooltip.add(Component.translatable("tooltip." + BuildingMod.MODID + "." + kind + "." + line).withStyle(ChatFormatting.GRAY));
        }
    }
}
