package com.reiko.building.item;

import com.reiko.building.block.Assembly;
import com.reiko.building.block.ConcreteFormBlock;
import com.reiko.building.block.DuctBlock;
import com.reiko.building.climate.DuctWork;
import com.reiko.building.climate.Ducting;
import com.reiko.building.climate.VentFinish;
import com.reiko.building.compat.BuildCraft;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.Insulation;
import com.reiko.building.registry.ModBlocks;
import com.reiko.building.registry.ModItems;
import com.reiko.building.roughin.Device;
import com.reiko.building.roughin.ElectricalWork;
import com.reiko.building.roughin.RoughIn;
import java.util.List;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;

/** Takes the outermost layer back off, then what is in the cavity, and strips cured formwork. */
public class PryBarItem extends Item implements FrameTool {
    public PryBarItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);

        if (state.getBlock() instanceof ConcreteFormBlock && state.getValue(ConcreteFormBlock.STAGE).isCured()) {
            return replace(context, ConcreteFormBlock.stripped(state), ModBlocks.CONCRETE_FORM.get().asItem());
        }
        if (state.getBlock() instanceof DuctBlock && state.getValue(DuctBlock.VENT) != VentFinish.NONE) {
            return replace(context, DuctBlock.withoutVent(state), ModItems.VENTS.get(state.getValue(DuctBlock.VENT)).get());
        }
        if (!(state.getBlock() instanceof Assembly assembly)) {
            return InteractionResult.PASS;
        }

        RoughIn roughIn = RoughIn.at(level, pos);
        int side = ElectricalWork.sideAt(state, context.getClickedFace());
        Device device = roughIn == null || side < 0 ? Device.NONE : roughIn.wiring().device(side);
        if (device.needsBox() && ElectricalWork.isOnPlate(pos, context.getClickedFace(), context.getClickLocation())) {
            return finish(context, () -> stackOf(ModItems.deviceItem(ElectricalWork.unmount(level, pos, side))));
        }
        int opening = Ducting.sideAt(state, context.getClickedFace());
        boolean hasVent = roughIn != null && roughIn.ducting().hasVent(opening);
        if (hasVent && DuctWork.isOnVent(state, level, pos, context.getClickedFace(), context.getClickLocation())) {
            return finish(context, () -> stackOf(ModItems.VENTS.get(DuctWork.unmount(level, pos, opening))));
        }
        Vec3 local = context.getClickLocation().subtract(Vec3.atLowerCornerOf(pos));
        EnumProperty<?> surface = assembly.surfaceAt(level, pos, state, context.getClickedFace(), local);
        if (surface != null) {
            BuildLayer layer = Assembly.get(state, surface);
            if (layer.stage() > 0) {
                return replace(context, Assembly.with(state, surface, layer.afterRemoval()), LayerItem.salvageFor(layer));
            }
        }
        // Nothing on this side, so reach into the cavity.
        if (device != Device.NONE) {
            return finish(context, () -> stackOf(ModItems.deviceItem(ElectricalWork.unmount(level, pos, side))));
        }
        if (hasVent) {
            return finish(context, () -> stackOf(ModItems.VENTS.get(DuctWork.unmount(level, pos, opening))));
        }
        if (assembly.hasCavity(state) && state.getValue(Assembly.INSULATION) != Insulation.NONE) {
            Item batt = LayerItem.salvageFor(state.getValue(Assembly.INSULATION));
            return replace(context, state.setValue(Assembly.INSULATION, Insulation.NONE), batt);
        }
        if (roughIn != null && roughIn.wiring().last() != null) {
            return finish(context, () -> stackOf(ModItems.CABLES.get(ElectricalWork.pullCable(level, pos))));
        }
        if (BuildCraft.hasPipe(roughIn)) {
            return finish(context, () -> BuildCraft.removePipe(roughIn));
        }
        if (roughIn != null && roughIn.ducting().hasDuct()) {
            return finish(context, () -> DuctWork.pullDuct(level, pos));
        }
        return InteractionResult.PASS;
    }

    private static List<ItemStack> stackOf(@Nullable ItemLike item) {
        return item == null ? List.of() : List.of(new ItemStack(item));
    }

    private static InteractionResult replace(UseOnContext context, BlockState result, @Nullable Item salvaged) {
        return finish(context, () -> {
            context.getLevel().setBlockAndUpdate(context.getClickedPos(), result);
            return stackOf(salvaged);
        });
    }

    /** @param work takes something off, on the server only, and returns what comes loose */
    private static InteractionResult finish(UseOnContext context, Supplier<List<ItemStack>> work) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            BlockPos pos = context.getClickedPos();
            Player player = context.getPlayer();
            List<ItemStack> salvaged = work.get();
            level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1, 0.8F);
            if (player == null || !player.hasInfiniteMaterials()) {
                salvaged.forEach(stack -> Block.popResourceFromFace(level, pos, context.getClickedFace(), stack));
            }
            if (player != null) {
                context.getItemInHand().hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
