package com.reiko.building.item;

import com.reiko.building.block.Assembly;
import com.reiko.building.block.ConcreteFormBlock;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.Insulation;
import com.reiko.building.registry.ModBlocks;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;

/** Takes the outermost layer back off, and strips cured formwork. */
public class PryBarItem extends Item {
    public PryBarItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);

        if (state.getBlock() instanceof ConcreteFormBlock && state.getValue(ConcreteFormBlock.STAGE).isCured()) {
            return finish(context, ConcreteFormBlock.stripped(state), ModBlocks.CONCRETE_FORM.get().asItem());
        }
        if (!(state.getBlock() instanceof Assembly assembly)) {
            return InteractionResult.PASS;
        }

        Vec3 local = context.getClickLocation().subtract(Vec3.atLowerCornerOf(pos));
        EnumProperty<?> surface = assembly.surfaceAt(level, pos, state, context.getClickedFace(), local);
        if (surface != null) {
            BuildLayer layer = Assembly.get(state, surface);
            if (layer.stage() > 0) {
                return finish(context, Assembly.with(state, surface, layer.afterRemoval()), LayerItem.salvageFor(layer));
            }
        }
        // Nothing on this side, so reach into the cavity.
        if (assembly.hasCavity(state) && state.getValue(Assembly.INSULATION) != Insulation.NONE) {
            Item batt = LayerItem.salvageFor(state.getValue(Assembly.INSULATION));
            return finish(context, state.setValue(Assembly.INSULATION, Insulation.NONE), batt);
        }
        return InteractionResult.PASS;
    }

    private static InteractionResult finish(UseOnContext context, BlockState result, @Nullable Item salvaged) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            BlockPos pos = context.getClickedPos();
            Player player = context.getPlayer();
            level.setBlockAndUpdate(pos, result);
            level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 1, 0.8F);
            if (salvaged != null && (player == null || !player.hasInfiniteMaterials())) {
                Block.popResourceFromFace(level, pos, context.getClickedFace(), new ItemStack(salvaged));
            }
            if (player != null) {
                context.getItemInHand().hurtAndBreak(1, player, LivingEntity.getSlotForHand(context.getHand()));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
