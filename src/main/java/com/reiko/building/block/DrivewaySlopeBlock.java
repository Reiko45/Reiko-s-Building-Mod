package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A quarter of the way up a driveway that rises by one block over four. FACING points uphill. */
public class DrivewaySlopeBlock extends Block implements Paving {
    public static final MapCodec<DrivewaySlopeBlock> CODEC = simpleCodec(DrivewaySlopeBlock::new);
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** How many quarters of a block its lower edge is above the ground. */
    public static final IntegerProperty STEP = IntegerProperty.create("step", 0, 3);
    public static final int LENGTH = 4;

    private static final Map<Direction, VoxelShape[]> SHAPES = new EnumMap<>(Direction.class);

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape[] shapes = new VoxelShape[LENGTH];
            for (int step = 0; step < LENGTH; step++) {
                // Steps of a sixteenth of a block, which nobody notices while walking.
                VoxelShape shape = Shapes.empty();
                for (int i = 0; i < 4; i++) {
                    shape = Shapes.or(shape, FloorFixtureBlock.part(facing, 0, 0, 4 * i, 16, 4 * step + i + 1, 16));
                }
                shapes[step] = shape;
            }
            SHAPES.put(facing, shapes);
        }
    }

    public DrivewaySlopeBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STEP, 0));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STEP);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING))[state.getValue(STEP)];
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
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
    public boolean isLevel(BlockState state) {
        return false;
    }

    /** The place of the next block of the same slope, one row further up or down. */
    public static BlockPos next(BlockPos pos, BlockState state, boolean uphill) {
        Direction facing = state.getValue(FACING);
        BlockPos beside = pos.relative(uphill ? facing : facing.getOpposite());
        return uphill && state.getValue(STEP) == LENGTH - 1 ? beside.above() : !uphill && state.getValue(STEP) == 0 ? beside.below() : beside;
    }

    /** The block that belongs there. */
    public static BlockState nextState(BlockState state, boolean uphill) {
        return state.setValue(STEP, Math.floorMod(state.getValue(STEP) + (uphill ? 1 : -1), LENGTH));
    }
}
