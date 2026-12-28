package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.stairs.Railings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A railing on the edges of a floor, or over the edges of the stairs below it. See {@link Railings}. */
public class RailingBlock extends EdgeBlock {
    public static final MapCodec<RailingBlock> CODEC = simpleCodec(RailingBlock::new);
    private static final double THICKNESS = 3;
    /** As high as a fence, so nobody falls off by accident. */
    private static final double HEIGHT = 24;

    public RailingBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = Shapes.empty();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (has(state, side)) {
                shape = Shapes.or(shape, Railings.isMounted(level, pos, side) ? along(level, pos, side, 11, 15) : along(level, pos, side, 0, 15));
            }
        }
        return shape;
    }

    /** Nothing can lean on a railing. Asking for its shape here would also go back and forth between two railings side by side. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    /** A handrail on a wall is too narrow to be in the way. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = Shapes.empty();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (has(state, side) && !Railings.isMounted(level, pos, side)) {
                shape = Shapes.or(shape, along(level, pos, side, 0, HEIGHT));
            }
        }
        return shape;
    }

    /** Where a level railing stands. */
    static VoxelShape edge(Direction side, double low, double high) {
        return StairFrameBlock.slice(side, 16 - THICKNESS, 16, low, high);
    }

    /** One edge of the block between two heights over the floor, or over each step of the stairs. */
    private static VoxelShape along(BlockGetter level, BlockPos pos, Direction side, double low, double high) {
        VoxelShape edge = edge(side, low, high);
        Direction slope = Railings.slope(level, pos, side);
        if (slope == null) {
            return edge;
        }
        VoxelShape lower = Shapes.box(edge.min(Direction.Axis.X), (low - 8) / 16, edge.min(Direction.Axis.Z), edge.max(Direction.Axis.X), (high - 8) / 16, edge.max(Direction.Axis.Z));
        return Shapes.or(half(edge, slope), half(lower, slope.getOpposite()));
    }

    private static VoxelShape half(VoxelShape shape, Direction toward) {
        return Shapes.join(shape, StairFrameBlock.slice(toward, 8, 16, -16, 32), BooleanOp.AND);
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }
}
