package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.fixture.FridgeBlockEntity;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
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
 * A fridge, two blocks tall, with double doors above a freezer drawer. The doors belong to the upper half, although they
 * reach down into the lower one, and the drawer to the lower half. Each half stores its own items.
 */
public class FridgeBlock extends StorageApplianceBlock {
    public static final MapCodec<FridgeBlock> CODEC = simpleCodec(FridgeBlock::new);
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    /** How far its doors stand out from the wall, and where they begin above the drawer. */
    public static final double DEPTH = 15.6;
    public static final double DOORS = 11.25;

    private static final Map<Direction, VoxelShape> LOWER = shapes(new double[] {0, 0, 0, 16, 16, DEPTH});
    private static final Map<Direction, VoxelShape> UPPER = shapes(new double[] {0, 0, 0, 16, 15.2, DEPTH});

    public FridgeBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(HALF);
    }

    public static boolean isUpper(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (isUpper(state) ? UPPER : LOWER).get(state.getValue(FACING));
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

    /** The halves share their paint and their power. Neither can stay alone. */
    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (side == towardOther(state)) {
            return !isOther(state, neighbor) ? Blocks.AIR.defaultBlockState()
                    : state.setValue(FACING, neighbor.getValue(FACING)).setValue(FINISH, neighbor.getValue(FINISH)).setValue(POWERED, neighbor.getValue(POWERED));
        }
        return super.updateShape(state, side, neighbor, level, pos, neighborPos);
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

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos next = pos.relative(towardOther(state));
        if (isOther(state, level.getBlockState(next))) {
            takeAlong(level, next, player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public boolean isFed(Level level, BlockPos pos, BlockState state) {
        return super.isFed(level, pos, state) || super.isFed(level, pos.relative(towardOther(state)), state);
    }

    // ---------------------------------------------------------------- doors

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            BlockPos lower = isUpper(state) ? pos.below() : pos;
            boolean doors = isUpper(state) || onFixture(state, pos, hit.getLocation()).y > DOORS;
            if (level.getBlockEntity(doors ? lower.above() : lower) instanceof FridgeBlockEntity fridge) {
                player.openMenu(fridge);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FridgeBlockEntity(pos, state);
    }
}
