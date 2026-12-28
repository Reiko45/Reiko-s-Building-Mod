package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.porch.Gutters;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A gutter along the eave of the roof on one or more sides of its block. See {@link Gutters}. */
public class GutterBlock extends EdgeBlock {
    public static final MapCodec<GutterBlock> CODEC = simpleCodec(GutterBlock::new);

    public GutterBlock(BlockBehaviour.Properties properties) {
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
                Gutters.Hang hang = Gutters.hang(level, pos, side);
                double front = Math.max(3, hang.out() + Gutters.WIDTH);
                double low = Math.clamp(hang.top() - Gutters.DEPTH, 0, 12);
                shape = Shapes.or(shape, StairFrameBlock.slice(side, 16 - front, 16 - Math.max(0, hang.out()), low, Math.clamp(hang.top(), low + 3, 16)));
            }
        }
        return shape;
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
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
