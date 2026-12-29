package com.reiko.building.item;

import com.reiko.building.block.CavityFrameBlock;
import com.reiko.building.block.DuctBlock;
import com.reiko.building.climate.DuctWork;
import com.reiko.building.climate.Ducting;
import com.reiko.building.climate.VentFinish;
import com.reiko.building.registry.ModItems;
import com.reiko.building.roughin.Device;
import com.reiko.building.roughin.ElectricalWork;
import com.reiko.building.roughin.RoughIn;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** A grille that opens a duct to the room. On another one it takes its place. */
public class VentItem extends Item implements FrameTool {
    private final VentFinish finish;

    public VentItem(VentFinish finish, Properties properties) {
        super(properties);
        this.finish = finish;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        Player player = context.getPlayer();
        Direction face = context.getClickedFace();
        RoughIn frame = RoughIn.at(level, pos);
        int side = Ducting.sideAt(state, face);
        VentFinish current;
        if (state.getBlock() instanceof DuctBlock) {
            if (!DuctBlock.canOpen(level, pos, state, face)) {
                return LayerItem.refuse(level, player, LayerItem.message("no_vent_here"));
            }
            current = state.getValue(DuctBlock.VENT);
        } else if (state.getBlock() instanceof CavityFrameBlock) {
            if (side < 0) {
                return LayerItem.refuse(level, player, LayerItem.message("no_vent_here"));
            }
            if (frame == null || !frame.ducting().hasDuct()) {
                return LayerItem.refuse(level, player, LayerItem.message("needs_duct"));
            }
            if (ElectricalWork.deviceOn(state, level, pos, face) != Device.NONE) {
                return LayerItem.refuse(level, player, LayerItem.message("box_in_the_way"));
            }
            current = frame.ducting().vent(side);
        } else {
            return LayerItem.refuse(level, player, LayerItem.message("needs_duct"));
        }
        if (current == finish) {
            return LayerItem.refuse(level, player, LayerItem.message("vent_present"));
        }
        if (!level.isClientSide) {
            if (state.getBlock() instanceof DuctBlock) {
                level.setBlockAndUpdate(pos, state.setValue(DuctBlock.VENT, finish).setValue(DuctBlock.SIDE, face));
            } else {
                DuctWork.mount(level, pos, side, finish);
            }
            level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.6F, 1.3F);
            context.getItemInHand().consume(1, player);
            if (current != VentFinish.NONE && (player == null || !player.hasInfiniteMaterials())) {
                Block.popResourceFromFace(level, pos, face, new ItemStack(ModItems.VENTS.get(current).get()));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(HintedBlockItem.hint("vent.1").withStyle(ChatFormatting.GRAY));
        tooltip.add(HintedBlockItem.hint("vent.2").withStyle(ChatFormatting.GRAY));
    }
}
