package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.climate.AirConditionerBlockEntity;
import com.reiko.building.plumbing.Taps;
import com.reiko.building.registry.ModBlockEntities;
import com.reiko.building.roughin.Circuits;
import com.reiko.building.roughin.RoughIn;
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

/** The part of an air conditioner that stands outdoors. It takes the heat out of a furnace nearby and blows it out at the top. */
public class AirConditionerBlock extends FloorFixtureBlock implements Electric {
    public static final MapCodec<AirConditionerBlock> CODEC = simpleCodec(AirConditionerBlock::new);
    public static final BooleanProperty RUNNING = Taps.RUNNING;

    /** How far it stands in from the sides of its block, how high its pad is, and how high all of it. */
    public static final double INSET = 1;
    public static final double PAD = 1;
    public static final double TOP = 15;

    private static final Map<Direction, VoxelShape> SHAPES = shapes(new double[] {0.25, 0, 0.25, 15.75, PAD, 15.75}, new double[] {INSET, PAD, INSET, 16 - INSET, TOP, 16 - INSET});

    public AirConditionerBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(POWERED, false).setValue(RUNNING, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(POWERED, RUNNING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    /** It stands lower than the walls of a house on a foundation, so the cable in the wall above that will do as well. */
    @Override
    public boolean isFed(Level level, BlockPos pos, BlockState state) {
        return Electric.super.isFed(level, pos, state) || isOverFoundation(level, pos, state) && RoughIn.at(level, aboveFoundation(pos, state)).wiring().feedsOutlets();
    }

    /** Whether there are cables in the wall over the block behind it, and that block is not a wall with cables itself. */
    public static boolean isOverFoundation(BlockGetter level, BlockPos pos, BlockState state) {
        RoughIn above = RoughIn.at(level, aboveFoundation(pos, state));
        return above != null && !above.wiring().isEmpty() && RoughIn.at(level, pos.relative(state.getValue(FACING).getOpposite())) == null;
    }

    private static BlockPos aboveFoundation(BlockPos pos, BlockState state) {
        return pos.relative(state.getValue(FACING).getOpposite()).above();
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, from, movedByPiston);
        if (!level.isClientSide) {
            checkPower(level, pos, state);
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this) || oldState.getValue(FACING) != state.getValue(FACING)) {
            Circuits.recheck(level, pos);
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AirConditionerBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return ModBlockEntities.ticker(type, ModBlockEntities.AIR_CONDITIONER.get(), level.isClientSide ? AirConditionerBlockEntity::spin : AirConditionerBlockEntity::tick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return goesInRow(stack) ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** Says what it does, or what it is missing. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof AirConditionerBlockEntity conditioner) {
            player.displayClientMessage(conditioner.report(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
