package com.reiko.building.item;

import com.reiko.building.BuildingMod;
import com.reiko.building.block.Assembly;
import com.reiko.building.block.CavityFrameBlock;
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
import net.minecraft.world.level.block.state.BlockState;

/** An electrical box, which goes on bare studs, or an outlet or switch, which goes on a box. */
public class DeviceItem extends Item implements FrameTool {
    private final Device device;

    public DeviceItem(Device device, Properties properties) {
        super(properties);
        this.device = device;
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
        Direction face = context.getClickedFace();
        int side = ElectricalWork.sideAt(state, face);
        if (side < 0) {
            return LayerItem.refuse(level, player, LayerItem.message("no_box_here"));
        }
        RoughIn roughIn = RoughIn.at(level, pos);
        if (roughIn != null && roughIn.ducting().hasVent(side)) {
            return LayerItem.refuse(level, player, LayerItem.message("vent_in_the_way"));
        }
        Device current = ElectricalWork.deviceOn(state, level, pos, face);
        if (current != Device.NONE && (current.needsBox() || device == Device.BOX)) {
            return LayerItem.refuse(level, player, LayerItem.message("box_taken"));
        }
        if (device.needsBox() && current == Device.NONE) {
            return LayerItem.refuse(level, player, LayerItem.message("needs_box"));
        }
        if (device == Device.BOX && Assembly.get(state, frame.surfaces().get(side)).stage() > 0) {
            return LayerItem.refuse(level, player, LayerItem.message("box_too_late"));
        }
        if (!level.isClientSide) {
            ElectricalWork.mount(level, pos, state, side, device);
            level.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_ON, SoundSource.BLOCKS, 0.6F, 0.8F);
            context.getItemInHand().consume(1, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip." + BuildingMod.MODID + "." + device.getSerializedName()).withStyle(ChatFormatting.GRAY));
    }
}
