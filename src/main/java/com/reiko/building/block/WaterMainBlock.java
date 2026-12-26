package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.plumbing.WaterMainBlockEntity;
import com.reiko.building.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/** Where the town's water enters the house: a meter with a shutoff valve. */
public class WaterMainBlock extends WallMountedBlock implements EntityBlock {
    public static final MapCodec<WaterMainBlock> CODEC = simpleCodec(WaterMainBlock::new);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    public WaterMainBlock(BlockBehaviour.Properties properties) {
        super(box(4, 0, 4, 12, 16, 16), properties);
        registerDefaultState(defaultBlockState().setValue(OPEN, true));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(OPEN);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        boolean open = !state.getValue(OPEN);
        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, state.setValue(OPEN, open));
            level.playSound(null, pos, SoundEvents.COPPER_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.5F, open ? 1.4F : 1.1F);
        } else {
            player.displayClientMessage(Component.translatable(getDescriptionId() + (open ? ".open" : ".closed")), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WaterMainBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : ModBlockEntities.ticker(type, ModBlockEntities.WATER_MAIN.get(), WaterMainBlockEntity::tick);
    }
}
