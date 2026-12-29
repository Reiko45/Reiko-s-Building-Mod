package com.reiko.building.item;

import com.reiko.building.block.AirConditionerBlock;
import com.reiko.building.block.Assembly;
import com.reiko.building.block.CentralFurnaceBlock;
import com.reiko.building.block.GarageDoorBlock;
import com.reiko.building.block.WindowBlock;
import com.reiko.building.porch.PitchChange;
import com.reiko.building.porch.PorchRoofs;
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

/** Turns a frame, a window or a furnace a quarter turn, keeping every layer on it. A porch roof gets the other one of its two slopes instead, all of it at once. */
public class FramingHammerItem extends Item implements FrameTool {
    public FramingHammerItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!canTurn(state.getBlock())) {
            return InteractionResult.PASS;
        }
        if (PorchRoofs.isRoof(state) && !context.isSecondaryUseActive()) {
            PitchChange change = PitchChange.of(level, pos);
            if (change == null) {
                return LayerItem.refuse(level, context.getPlayer(), LayerItem.message("no_room_for_slope"));
            }
            if (!level.isClientSide) {
                change.apply(level);
                finish(context);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!level.isClientSide) {
            BlockState turned = Block.updateFromNeighbourShapes(state.rotate(level, pos, Rotation.CLOCKWISE_90), level, pos);
            if (turned.isAir()) {
                // Half of a bathtub would come loose from the other half.
                return InteractionResult.FAIL;
            }
            level.setBlockAndUpdate(pos, turned);
            finish(context);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static boolean canTurn(Block block) {
        return block instanceof Assembly && !(block instanceof GarageDoorBlock)
                || block instanceof WindowBlock || block instanceof CentralFurnaceBlock || block instanceof AirConditionerBlock;
    }

    private static void finish(UseOnContext context) {
        context.getLevel().playSound(null, context.getClickedPos(), SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 1, 1);
        if (context.getPlayer() != null) {
            context.getItemInHand().hurtAndBreak(1, context.getPlayer(), LivingEntity.getSlotForHand(context.getHand()));
        }
    }
}
