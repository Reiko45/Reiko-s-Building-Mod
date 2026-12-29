package com.reiko.building.item;

import com.reiko.building.BuildingMod;
import com.reiko.building.block.Assembly;
import com.reiko.building.climate.AirDucts;
import com.reiko.building.climate.ThermostatBlockEntity;
import com.reiko.building.compat.BuildCraft;
import com.reiko.building.registry.ModItems;
import com.reiko.building.roughin.Cable;
import com.reiko.building.roughin.RoughIn;
import com.reiko.building.roughin.Wiring;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/**
 * Reads out every layer of a frame, including what is already hidden, its total R-value, and what the cables, pipes and
 * ducts in it carry. On a thermostat it tells about the space around it.
 */
public class InspectionMeterItem extends Item implements FrameTool {
    public InspectionMeterItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockState state = context.getLevel().getBlockState(context.getClickedPos());
        if (context.getLevel().getBlockEntity(context.getClickedPos()) instanceof ThermostatBlockEntity thermostat) {
            if (!context.getLevel().isClientSide && context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(thermostat.inspect(), true);
            }
            return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
        }
        if (!(state.getBlock() instanceof Assembly assembly)) {
            return InteractionResult.PASS;
        }
        // Only the server knows which cables are live.
        if (!context.getLevel().isClientSide && context.getPlayer() != null) {
            MutableComponent text = Component.translatable("message." + BuildingMod.MODID + ".r_value",
                    String.format("%.1f", assembly.rValue(state)));
            if (assembly.hasCavity(state)) {
                text.append(" | ").append(state.getValue(Assembly.INSULATION).displayName());
            }
            for (EnumProperty<?> surface : assembly.surfaces()) {
                text.append(" | ").append(Assembly.get(state, surface).displayName());
            }
            RoughIn roughIn = RoughIn.at(context.getLevel(), context.getClickedPos());
            if (roughIn != null) {
                Wiring wiring = roughIn.wiring();
                for (Cable cable : Cable.values()) {
                    if (wiring.has(cable)) {
                        text.append(" | ").append(Component.translatable("message." + BuildingMod.MODID + (wiring.isLive(cable) ? ".cable_live" : ".cable_dead"),
                                ModItems.CABLES.get(cable).get().getDescription()));
                    }
                }
                if (BuildCraft.hasPipe(roughIn)) {
                    text.append(" | ").append(BuildCraft.describePipe(roughIn));
                }
                if (roughIn.ducting().hasDuct()) {
                    text.append(" | ").append(LayerItem.message("duct_" + AirDucts.airIn((ServerLevel) context.getLevel(), context.getClickedPos()).getSerializedName()));
                }
            }
            context.getPlayer().displayClientMessage(text, true);
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }
}
