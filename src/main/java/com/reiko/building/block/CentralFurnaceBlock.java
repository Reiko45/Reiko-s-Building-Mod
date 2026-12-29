package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.climate.Air;
import com.reiko.building.climate.AirDucts;
import com.reiko.building.climate.CentralFurnaceBlockEntity;
import com.reiko.building.registry.ModBlockEntities;
import com.reiko.building.roughin.Circuits;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The furnace that blows warm air into the ducts, or cool air while an air conditioner outdoors works along. It is two
 * blocks tall: burners and blower below, the cooling coil and the box that the ducts start from above.
 */
public class CentralFurnaceBlock extends FloorFixtureBlock implements Electric {
    public static final MapCodec<CentralFurnaceBlock> CODEC = simpleCodec(CentralFurnaceBlock::new);
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final EnumProperty<Air> AIR = DuctBlock.AIR;

    /** How far it reaches from the left and from the wall. */
    public static final double LEFT = 1;
    public static final double DEPTH = 15;

    private static final Map<Direction, VoxelShape> SHAPES = shapes(new double[] {LEFT, 0, 0, 16 - LEFT, 16, DEPTH});

    public CentralFurnaceBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HALF, DoubleBlockHalf.LOWER).setValue(POWERED, false).setValue(AIR, Air.STILL));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HALF, POWERED, AIR);
    }

    public static boolean isUpper(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER;
    }

    /** The place of its lower half, which is the one that does the work. */
    public static BlockPos lower(BlockPos pos, BlockState state) {
        return isUpper(state) ? pos.below() : pos;
    }

    /** Ducts start at the top and at the sides and back of the upper half, or go down into the floor below. */
    public static boolean takesDuct(BlockState state, Direction side) {
        return state.getBlock() instanceof CentralFurnaceBlock
                && (isUpper(state) ? side != Direction.DOWN && side != state.getValue(FACING) : side == Direction.DOWN);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    // ---------------------------------------------------------------- two halves

    private static Direction towardOther(BlockState state) {
        return isUpper(state) ? Direction.DOWN : Direction.UP;
    }

    private boolean isOther(BlockState state, BlockState neighbor) {
        return neighbor.is(this) && neighbor.getValue(HALF) != state.getValue(HALF);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos above = context.getClickedPos().above();
        boolean fits = above.getY() < context.getLevel().getMaxBuildHeight() && context.getLevel().getBlockState(above).canBeReplaced(context);
        return fits ? super.getStateForPlacement(context) : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        level.setBlockAndUpdate(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER));
    }

    /** Neither half can stay alone. */
    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (side == towardOther(state)) {
            return !isOther(state, neighbor) ? Blocks.AIR.defaultBlockState()
                    : state.setValue(FACING, neighbor.getValue(FACING)).setValue(POWERED, neighbor.getValue(POWERED)).setValue(AIR, neighbor.getValue(AIR));
        }
        return super.updateShape(state, side, neighbor, level, pos, neighborPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos next = pos.relative(towardOther(state));
        if (isOther(state, level.getBlockState(next))) {
            takeAlong(level, next, player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    // ---------------------------------------------------------------- power and air

    @Override
    public boolean isFed(Level level, BlockPos pos, BlockState state) {
        return Electric.super.isFed(level, pos, state) || Electric.super.isFed(level, pos.relative(towardOther(state)), state);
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
        if (!oldState.is(this) || oldState.getValue(FACING) != state.getValue(FACING) || oldState.getValue(AIR) != state.getValue(AIR)) {
            AirDucts.recheck(level, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this)) {
            AirDucts.recheck(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return isUpper(state) ? null : new CentralFurnaceBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return ModBlockEntities.ticker(type, ModBlockEntities.CENTRAL_FURNACE.get(), level.isClientSide ? CentralFurnaceBlockEntity::hum : CentralFurnaceBlockEntity::tick);
    }

    // ---------------------------------------------------------------- use

    /** Ducts go on it without sneaking. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return goesInRow(stack) ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** Says what it does, or what it is missing. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(lower(pos, state)) instanceof CentralFurnaceBlockEntity furnace) {
            player.displayClientMessage(furnace.report(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** A framing hammer turns both halves. */
    @Override
    public BlockState rotate(BlockState state, LevelAccessor level, BlockPos pos, Rotation rotation) {
        BlockState turned = rotate(state, rotation);
        BlockPos next = pos.relative(towardOther(state));
        BlockState other = level.getBlockState(next);
        if (isOther(state, other)) {
            level.setBlock(next, other.setValue(FACING, turned.getValue(FACING)), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        return turned;
    }
}
