package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.fixture.PlumbedBlockEntity;
import com.reiko.building.plumbing.Taps;
import com.reiko.building.registry.ModBlockEntities;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A sink on a foot of its own, for a bathroom without a vanity. */
public class PedestalSinkBlock extends FloorFixtureBlock {
    public static final MapCodec<PedestalSinkBlock> CODEC = simpleCodec(PedestalSinkBlock::new);
    public static final BooleanProperty RUNNING = Taps.RUNNING;

    private static final Map<Direction, VoxelShape> SHAPES = shapes(new double[] {5.5, 0, 2.5, 10.5, 11, 7.5}, new double[] {2, 11, 0, 14, 14.6, 11});

    public PedestalSinkBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(RUNNING, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(RUNNING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return Taps.canFill(stack) && level.getBlockEntity(pos) instanceof PlumbedBlockEntity sink ? Taps.fill(stack, level, pos, player, hand, sink.line().spout())
                : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof PlumbedBlockEntity sink) {
            Taps.turn(state, level, pos, player, sink.line());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PlumbedBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!state.getValue(RUNNING)) {
            return null;
        }
        return level.isClientSide ? (world, pos, running, blockEntity) -> Taps.playRunning(world, pos)
                : ModBlockEntities.ticker(type, ModBlockEntities.PLUMBED.get(), PlumbedBlockEntity::runTap);
    }
}
