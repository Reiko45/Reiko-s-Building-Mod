package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.roughin.Circuits;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Feeds the yellow cable in every frame it touches. Using it throws the main breaker. */
public class BreakerPanelBlock extends WallMountedBlock {
    public static final MapCodec<BreakerPanelBlock> CODEC = simpleCodec(BreakerPanelBlock::new);
    public static final BooleanProperty ON = BooleanProperty.create("on");

    public BreakerPanelBlock(BlockBehaviour.Properties properties) {
        super(box(2.5, 1, 13, 13.5, 15, 16), properties);
        registerDefaultState(defaultBlockState().setValue(ON, true));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ON);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        boolean on = !state.getValue(ON);
        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, state.setValue(ON, on));
            level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.4F, on ? 1.8F : 1.5F);
        } else {
            player.displayClientMessage(Component.translatable(getDescriptionId() + (on ? ".on" : ".off")), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        Circuits.recheck(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        Circuits.recheck(level, pos);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
