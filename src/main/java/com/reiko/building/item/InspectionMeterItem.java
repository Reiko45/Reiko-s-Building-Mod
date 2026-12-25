package com.reiko.building.item;

import com.reiko.building.BuildingMod;
import com.reiko.building.block.Assembly;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Reads out every layer of a frame, including what is already hidden, and its total R-value. */
public class InspectionMeterItem extends Item {
    public InspectionMeterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockState state = context.getLevel().getBlockState(context.getClickedPos());
        if (!(state.getBlock() instanceof Assembly assembly)) {
            return InteractionResult.PASS;
        }
        if (context.getLevel().isClientSide && context.getPlayer() != null) {
            MutableComponent text = Component.translatable("message." + BuildingMod.MODID + ".r_value",
                    String.format("%.1f", assembly.rValue(state)));
            if (assembly.hasCavity(state)) {
                text.append(" | ").append(state.getValue(Assembly.INSULATION).displayName());
            }
            for (EnumProperty<?> surface : assembly.surfaces()) {
                text.append(" | ").append(Assembly.get(state, surface).displayName());
            }
            context.getPlayer().displayClientMessage(text, true);
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }
}
