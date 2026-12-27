package com.reiko.building.item;

import com.reiko.building.block.Assembly;
import com.reiko.building.block.WindowBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

/** Turns a frame a quarter turn, keeping every layer on it. */
public class FramingHammerItem extends Item implements FrameTool {
    public FramingHammerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof Assembly) && !(state.getBlock() instanceof WindowBlock)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            BlockState turned = Block.updateFromNeighbourShapes(state.rotate(level, pos, Rotation.CLOCKWISE_90), level, pos);
            if (turned.isAir()) {
                // Half of a bathtub would come loose from the other half.
                return InteractionResult.FAIL;
            }
            level.setBlockAndUpdate(pos, turned);
            level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 1, 1);
            if (context.getPlayer() != null) {
                context.getItemInHand().hurtAndBreak(1, context.getPlayer(), LivingEntity.getSlotForHand(context.getHand()));
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
