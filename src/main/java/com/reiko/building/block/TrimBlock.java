package com.reiko.building.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Baseboard, chair rail or crown molding. One block space can hold trim on all four walls. */
public class TrimBlock extends EdgeBlock {
    public static final MapCodec<TrimBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.INT.fieldOf("bottom").forGetter(block -> block.bottom),
            Codec.INT.fieldOf("top").forGetter(block -> block.top),
            propertiesCodec()
    ).apply(instance, TrimBlock::new));

    private final int bottom;
    private final int top;

    /** @param bottom lowest pixel of the trim
     *  @param top highest pixel of the trim */
    public TrimBlock(int bottom, int top, BlockBehaviour.Properties properties) {
        super(properties);
        this.bottom = bottom;
        this.top = top;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = Shapes.empty();
        if (has(state, Direction.NORTH)) {
            shape = Shapes.or(shape, box(0, bottom, 0, 16, top, 1));
        }
        if (has(state, Direction.SOUTH)) {
            shape = Shapes.or(shape, box(0, bottom, 15, 16, top, 16));
        }
        if (has(state, Direction.WEST)) {
            shape = Shapes.or(shape, box(0, bottom, 0, 1, top, 16));
        }
        if (has(state, Direction.EAST)) {
            shape = Shapes.or(shape, box(15, bottom, 0, 16, top, 16));
        }
        return shape;
    }
}
