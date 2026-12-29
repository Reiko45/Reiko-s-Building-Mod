package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.garage.GarageDoor;
import com.reiko.building.garage.GarageDoorBlockEntity;
import com.reiko.building.item.FrameTool;
import com.reiko.building.item.GarageOpenerItem;
import com.reiko.building.item.GarageRemoteItem;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.GarageFinish;
import com.reiko.building.layer.GarageWindows;
import com.reiko.building.registry.ModBlockEntities;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One block of a roll-up garage door that fills an opening from side to side. FACING points outdoors, and the door hangs
 * at the inside of the wall. The block itself is only the frame around the opening: GarageDoorBlockEntity moves the door,
 * and the client draws all of it at once.
 */
public class GarageDoorBlock extends BaseEntityBlock implements Assembly {
    public static final MapCodec<GarageDoorBlock> CODEC = simpleCodec(GarageDoorBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** Whether the door is so far up that there is room to walk through this block. */
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final EnumProperty<GarageFinish> FINISH = EnumProperty.create("finish", GarageFinish.class);
    public static final EnumProperty<GarageWindows> WINDOWS = EnumProperty.create("windows", GarageWindows.class);
    /** Whether the door ends here, seen from outside. */
    public static final BooleanProperty LEFT = BooleanProperty.create("left");
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");
    public static final BooleanProperty TOP = BooleanProperty.create("top");

    private static final List<EnumProperty<?>> SURFACES = List.of(WINDOWS, FINISH);
    /** How thick the door is, and how far the frame around it stands out of the wall. */
    private static final double THICKNESS = 2.2;
    private static final double JAMB = 1.6;

    private static final Map<Direction, VoxelShape> DOOR = FloorFixtureBlock.shapes(new double[] {0, 0, 0, 16, 16, THICKNESS});
    private static final Map<Direction, VoxelShape> AT_LEFT = FloorFixtureBlock.shapes(new double[] {0, 0, 0, JAMB, 16, 16});
    private static final Map<Direction, VoxelShape> AT_RIGHT = FloorFixtureBlock.shapes(new double[] {16 - JAMB, 0, 0, 16, 16, 16});
    private static final VoxelShape AT_TOP = box(0, 16 - JAMB, 0, 16, 16, 16);

    /** Set while a whole door is taken away, which happens on the server's own thread only. */
    private static boolean removing;

    public GarageDoorBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OPEN, false).setValue(FINISH, GarageFinish.FACTORY_WHITE)
                .setValue(WINDOWS, GarageWindows.NONE).setValue(LEFT, true).setValue(RIGHT, true).setValue(TOP, true));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OPEN, FINISH, WINDOWS, LEFT, RIGHT, TOP);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    // ---------------------------------------------------------------- shape

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(FACING);
        return state.getValue(OPEN) ? frame(state) : DOOR.get(facing);
    }

    /** What is left to click on while the door is up. */
    private static VoxelShape frame(BlockState state) {
        Direction facing = state.getValue(FACING);
        VoxelShape shape = Shapes.empty();
        if (state.getValue(LEFT)) {
            shape = Shapes.or(shape, AT_LEFT.get(facing));
        }
        if (state.getValue(RIGHT)) {
            shape = Shapes.or(shape, AT_RIGHT.get(facing));
        }
        return state.getValue(TOP) ? Shapes.or(shape, AT_TOP) : shape;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(OPEN) ? Shapes.empty() : DOOR.get(state.getValue(FACING));
    }

    /** A closed door keeps the daylight out, except for its windows. */
    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(OPEN) || state.getValue(TOP) && state.getValue(WINDOWS) == GarageWindows.GLASS ? Shapes.empty() : DOOR.get(state.getValue(FACING));
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return state.getValue(OPEN);
    }

    // ---------------------------------------------------------------- one door

    /** All blocks of a door wear the same paint and have the same windows. */
    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return belongsTogether(state, side, neighbor) ? state.setValue(FINISH, neighbor.getValue(FINISH)).setValue(WINDOWS, neighbor.getValue(WINDOWS)) : state;
    }

    private static boolean belongsTogether(BlockState state, Direction side, BlockState neighbor) {
        if (!neighbor.is(state.getBlock()) || neighbor.getValue(FACING) != state.getValue(FACING)) {
            return false;
        }
        if (side.getAxis().isVertical()) {
            return !(side == Direction.UP ? state : neighbor).getValue(TOP);
        }
        Direction right = FloorFixtureBlock.across(state.getValue(FACING));
        return side == right ? !state.getValue(RIGHT) : side == right.getOpposite() && !state.getValue(LEFT);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this) && !removing) {
            removing = true;
            try {
                for (BlockPos other : GarageDoor.of(level, pos, state).blocks()) {
                    if (!other.equals(pos) && level.getBlockState(other).is(this)) {
                        level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                    }
                }
            } finally {
                removing = false;
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        if (!drops.isEmpty()) {
            addLayerDrops(state, drops);
        }
        return drops;
    }

    @Nullable
    public static GarageDoorBlockEntity entity(BlockGetter level, BlockPos pos, BlockState state) {
        return GarageDoor.of(level, pos, state).entity(level);
    }

    // ---------------------------------------------------------------- use

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(Items.GLASS_PANE) && state.getValue(WINDOWS) == GarageWindows.NONE) {
            if (!level.isClientSide) {
                level.setBlockAndUpdate(pos, state.setValue(WINDOWS, GarageWindows.GLASS));
                level.playSound(null, pos, SoundEvents.GLASS_PLACE, SoundSource.BLOCKS, 1, 1);
                stack.consume(1, player);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        boolean works = stack.getItem() instanceof FrameTool || stack.getItem() instanceof GarageOpenerItem || stack.getItem() instanceof GarageRemoteItem;
        return works ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide) {
            GarageDoorBlockEntity door = entity(level, pos, state);
            if (door != null) {
                door.toggle();
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, from, movedByPiston);
        if (!level.isClientSide && !block.equals(this)) {
            GarageDoorBlockEntity door = entity(level, pos, state);
            if (door != null) {
                door.checkSignal();
            }
        }
    }

    // ---------------------------------------------------------------- paint and windows

    @Override
    public List<EnumProperty<?>> surfaces() {
        return SURFACES;
    }

    /** The windows are in the top row. */
    @Override
    public EnumProperty<?> surfaceAt(BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return state.getValue(TOP) && state.getValue(WINDOWS) == GarageWindows.GLASS ? WINDOWS : FINISH;
    }

    @Nullable
    @Override
    public EnumProperty<?> surfaceFor(BuildLayer layer, BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return layer instanceof GarageFinish ? FINISH : null;
    }

    // ---------------------------------------------------------------- turning

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state : state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(LEFT, state.getValue(RIGHT)).setValue(RIGHT, state.getValue(LEFT));
    }

    // ---------------------------------------------------------------- the block that moves it

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(LEFT) && state.getValue(TOP) ? new GarageDoorBlockEntity(pos, state) : null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return ModBlockEntities.ticker(type, ModBlockEntities.GARAGE_DOOR.get(), GarageDoorBlockEntity::tick);
    }
}
