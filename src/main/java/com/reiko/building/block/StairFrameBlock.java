package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.layer.CeilingLayer;
import com.reiko.building.layer.FloorLayer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Cut stringers, two steps to a block, that rise towards FACING. The steps take the same plywood and finishes as a
 * floor, and the sloped underside the same as a ceiling.
 */
public class StairFrameBlock extends Block implements Assembly {
    public static final MapCodec<StairFrameBlock> CODEC = simpleCodec(StairFrameBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<FloorLayer> STEPS = EnumProperty.create("steps", FloorLayer.class);
    public static final EnumProperty<CeilingLayer> UNDERSIDE = EnumProperty.create("underside", CeilingLayer.class);
    /** On top of something solid, where the stringers are cut level instead of running on below. */
    public static final BooleanProperty RESTING = BooleanProperty.create("resting");
    /** Something solid is right behind the upper step. */
    public static final BooleanProperty BACKED = BooleanProperty.create("backed");

    /** The underside runs this far below the line that rises from the bottom front edge of the block. */
    public static final double DEPTH = 8;

    private static final List<EnumProperty<?>> SURFACES = List.of(STEPS, UNDERSIDE);
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);
    private static final Map<Direction, VoxelShape> BACKS = new EnumMap<>(Direction.class);
    private static final VoxelShape BOTTOM = Block.box(0, 0, 0, 16, 1, 16);

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            SHAPES.put(facing, Shapes.or(slice(facing, 0, 8, 0, 8), slice(facing, 8, 12, 0, 16), slice(facing, 12, 16, 4, 16)));
            BACKS.put(facing, slice(facing, 15, 16, 0, 16));
        }
    }

    public StairFrameBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(STEPS, FloorLayer.NONE)
                .setValue(UNDERSIDE, CeilingLayer.NONE)
                .setValue(RESTING, false)
                .setValue(BACKED, false));
    }

    /** A part of the block between two distances up the stairs, over its whole width. */
    public static VoxelShape slice(Direction facing, double from, double to, double low, double high) {
        return switch (facing) {
            case SOUTH -> Block.box(0, low, from, 16, high, to);
            case WEST -> Block.box(16 - to, low, 0, 16 - from, high, 16);
            case NORTH -> Block.box(0, low, 16 - to, 16, high, 16 - from);
            default -> Block.box(from, low, 0, to, high, 16);
        };
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STEPS, UNDERSIDE, RESTING, BACKED);
    }

    @Override
    public List<EnumProperty<?>> surfaces() {
        return SURFACES;
    }

    @Override
    public EnumProperty<?> surfaceAt(BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return isUnderside(state, face, local) ? UNDERSIDE : STEPS;
    }

    private static boolean isUnderside(BlockState state, Direction face, Vec3 local) {
        Direction facing = state.getValue(FACING);
        if (face == Direction.DOWN || face == facing) {
            return true;
        }
        if (face == Direction.UP || face == facing.getOpposite()) {
            return false;
        }
        double along = facing.getAxis() == Direction.Axis.X ? local.x : local.z;
        double forward = facing.getAxisDirection() == Direction.AxisDirection.POSITIVE ? along : 1 - along;
        return local.y < forward - 0.25;
    }

    /** Carries on the flight below it or beside it. A new flight rises away from the player. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockGetter level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction ahead = context.getHorizontalDirection();
        Direction facing = ahead;
        BlockState against = level.getBlockState(pos.relative(context.getClickedFace().getOpposite()));
        if (against.is(this) && context.getClickedFace().getAxis() == against.getValue(FACING).getClockWise().getAxis()) {
            facing = against.getValue(FACING);
        } else if (!continues(level, pos, ahead)) {
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                facing = continues(level, pos, direction) ? direction : facing;
            }
        }
        return withSurroundings(defaultBlockState().setValue(FACING, facing), level, pos);
    }

    private boolean continues(BlockGetter level, BlockPos pos, Direction facing) {
        BlockState before = level.getBlockState(pos.below().relative(facing.getOpposite()));
        return before.is(this) && before.getValue(FACING) == facing;
    }

    private static BlockState withSurroundings(BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        BlockPos below = pos.below();
        BlockPos behind = pos.relative(facing);
        return state.setValue(RESTING, level.getBlockState(below).isFaceSturdy(level, below, Direction.UP))
                .setValue(BACKED, level.getBlockState(behind).isFaceSturdy(level, behind, facing.getOpposite()));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return direction == Direction.DOWN || direction == state.getValue(FACING) ? withSurroundings(state, level, pos) : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    /**
     * Closed stairs keep the light of the stairwell out of the space under them. Solid blocks do that by themselves,
     * and still have to show where they meet the underside.
     */
    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        if (state.getValue(STEPS) == FloorLayer.NONE && state.getValue(UNDERSIDE) == CeilingLayer.NONE) {
            return Shapes.empty();
        }
        return Shapes.or(state.getValue(RESTING) ? Shapes.empty() : BOTTOM, state.getValue(BACKED) ? Shapes.empty() : BACKS.get(state.getValue(FACING)));
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(STEPS) == FloorLayer.NONE ? Shapes.empty() : super.getVisualShape(state, level, pos, context);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        if (!drops.isEmpty()) {
            addLayerDrops(state, drops);
        }
        return drops;
    }
}
