package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.fixture.BathtubBlockEntity;
import com.reiko.building.fixture.SeatEntity;
import com.reiko.building.plumbing.Taps;
import com.reiko.building.registry.ModBlockEntities;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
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
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * A tub, two blocks long with its side to the room. The half with the taps keeps the water for both. It is the one that
 * was placed first, so whoever builds it decides which end gets the pipe.
 */
public class BathtubBlock extends FloorFixtureBlock {
    public static final MapCodec<BathtubBlock> CODEC = simpleCodec(BathtubBlock::new);
    /** The half to the right for someone who looks at the front. */
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");
    public static final BooleanProperty TAPS = BooleanProperty.create("taps");
    /** How high the water stands. */
    public static final IntegerProperty WATER = IntegerProperty.create("water", 0, 4);
    public static final BooleanProperty RUNNING = Taps.RUNNING;

    private static final double FLOOR = 2.6;
    /** How much of the end with the taps turns the water on and off. */
    private static final double TAP_END = 6;

    private final Map<Direction, VoxelShape> left;
    private final Map<Direction, VoxelShape> right;

    /** A tub on feet. */
    public BathtubBlock(BlockBehaviour.Properties properties) {
        this(1, 2, 10.4, properties);
    }

    /**
     * @param inset  how far it stays off the edges of its blocks
     * @param bottom how high it is off the floor
     * @param rim    the height of the rim
     */
    protected BathtubBlock(double inset, double bottom, double rim, BlockBehaviour.Properties properties) {
        super(properties);
        double wall = inset + 2;
        double front = 16 - inset;
        left = shapes(new double[] {inset, bottom, inset, 16, FLOOR, front}, new double[] {inset, FLOOR, inset, 16, rim, wall},
                new double[] {inset, FLOOR, front - 2, 16, rim, front}, new double[] {inset, FLOOR, inset, wall, rim, front});
        right = shapes(new double[] {0, bottom, inset, front, FLOOR, front}, new double[] {0, FLOOR, inset, front, rim, wall},
                new double[] {0, FLOOR, front - 2, front, rim, front}, new double[] {front - 2, FLOOR, inset, front, rim, front});
        registerDefaultState(defaultBlockState().setValue(RIGHT, false).setValue(TAPS, true).setValue(WATER, 0).setValue(RUNNING, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(RIGHT, TAPS, WATER, RUNNING);
    }

    // ---------------------------------------------------------------- two halves

    private static Direction towardOther(BlockState state) {
        Direction across = across(state.getValue(FACING));
        return state.getValue(RIGHT) ? across.getOpposite() : across;
    }

    /** The place of the half with the taps. */
    public static BlockPos tapsOf(BlockState state, BlockPos pos) {
        return state.getValue(TAPS) ? pos : pos.relative(towardOther(state));
    }

    /** What the other half looks like. */
    private static BlockState other(BlockState state) {
        return state.cycle(RIGHT).cycle(TAPS);
    }

    /** The far half goes to the right of the taps if there is room, otherwise to the left. */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        for (boolean right : new boolean[] {false, true}) {
            BlockState half = state.setValue(RIGHT, right);
            BlockPos next = context.getClickedPos().relative(towardOther(half));
            if (context.getLevel().getBlockState(next).canBeReplaced(context) && context.getLevel().getWorldBorder().isWithinBounds(next)) {
                return half;
            }
        }
        return null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos.relative(towardOther(state)), other(state));
            level.blockUpdated(pos, Blocks.AIR);
            state.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (side == towardOther(state) && !(neighbor.is(this) && neighbor.getValue(FACING) == state.getValue(FACING) && neighbor.getValue(RIGHT) != state.getValue(RIGHT))) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, side, neighbor, level, pos, neighborPos);
    }

    /** Nothing drops in creative mode, so there the other half goes first, without a drop. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos next = pos.relative(towardOther(state));
        BlockState half = level.getBlockState(next);
        if (!level.isClientSide && player.isCreative() && half.is(this) && half.getValue(FACING) == state.getValue(FACING) && half.getValue(RIGHT) != state.getValue(RIGHT)) {
            // The half that was hit must not notice, or it would break and drop by itself.
            level.setBlock(next, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
            level.levelEvent(player, LevelEvent.PARTICLES_DESTROY_BLOCK, next, Block.getId(half));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state : super.mirror(state, mirror).cycle(RIGHT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(RIGHT) ? right : left).get(state.getValue(FACING));
    }

    // ---------------------------------------------------------------- water

    @Nullable
    private static BathtubBlockEntity tubAt(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockEntity(tapsOf(state, pos)) instanceof BathtubBlockEntity tub ? tub : null;
    }

    /** Pipes come out of the wall behind it or at its ends, or up through the floor. Water from a faucet above falls into the tub. */
    @Nullable
    public static IFluidHandler inletAt(Level level, BlockPos pos, BlockState state, @Nullable BlockEntity blockEntity, @Nullable Direction side) {
        BathtubBlockEntity tub = tubAt(level, pos, state);
        if (tub == null || side == null || side == state.getValue(FACING) || side == towardOther(state)) {
            return null;
        }
        return side == Direction.UP ? tub.basin().inlet() : tub.line().inlet();
    }

    /** Buckets fill and empty the tub. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        BathtubBlockEntity tub = tubAt(level, pos, state);
        if (tub == null || !Taps.canFill(stack)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        return FluidUtil.getFluidContained(stack).isEmpty() ? Taps.fill(stack, level, pos, player, hand, tub.basin().spout())
                : FluidUtil.interactWithFluidHandler(player, hand, tub.basin().inlet()) ? ItemInteractionResult.sidedSuccess(level.isClientSide)
                : ItemInteractionResult.CONSUME;
    }

    /** The end with the taps turns the water on and off. Anywhere else someone gets in, or pulls the plug if they sneak. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BathtubBlockEntity tub = tubAt(level, pos, state);
        if (!level.isClientSide && tub != null) {
            Vec3 place = onFixture(state, pos, hit.getLocation());
            if (player.isSecondaryUseActive()) {
                tub.pullPlug(player);
            } else if (state.getValue(TAPS) && (state.getValue(RIGHT) ? 16 - place.x : place.x) < TAP_END) {
                tub.turnTaps(player);
            } else {
                // They lean back at the far end and look at the taps.
                BlockPos far = state.getValue(TAPS) ? pos.relative(towardOther(state)) : pos;
                BlockState half = state.getValue(TAPS) ? other(state) : state;
                SeatEntity.sit(level, far, inWorld(half, far, half.getValue(RIGHT) ? 9 : 7, FLOOR, 8), towardOther(half), player);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide && state.getValue(WATER) > 0 && entity.isOnFire()) {
            entity.clearFire();
            level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 1.5F);
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BathtubBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!state.getValue(TAPS)) {
            return null;
        }
        if (level.isClientSide) {
            return state.getValue(RUNNING) ? (world, pos, running, blockEntity) -> Taps.playRunning(world, pos) : null;
        }
        return ModBlockEntities.ticker(type, ModBlockEntities.BATHTUB.get(), BathtubBlockEntity::tick);
    }
}
