package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.mojang.serialization.Codec;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Baseboard, chair rail or crown molding. One block space can hold trim on all four walls. */
public class TrimBlock extends Block {
    public static final MapCodec<TrimBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.INT.fieldOf("bottom").forGetter(block -> block.bottom),
            Codec.INT.fieldOf("top").forGetter(block -> block.top),
            propertiesCodec()
    ).apply(instance, TrimBlock::new));
    private static final Map<Direction, BooleanProperty> SIDES = PipeBlock.PROPERTY_BY_DIRECTION;

    private final int bottom;
    private final int top;

    /** @param bottom lowest pixel of the trim
     *  @param top highest pixel of the trim */
    public TrimBlock(int bottom, int top, BlockBehaviour.Properties properties) {
        super(properties);
        this.bottom = bottom;
        this.top = top;
        BlockState state = stateDefinition.any();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            state = state.setValue(SIDES.get(side), false);
        }
        registerDefaultState(state);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            builder.add(SIDES.get(side));
        }
    }

    private static BooleanProperty sideFor(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return SIDES.get(face.getAxis().isHorizontal() ? face.getOpposite() : context.getHorizontalDirection());
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState existing = context.getLevel().getBlockState(context.getClickedPos());
        BlockState base = existing.is(this) ? existing : defaultBlockState();
        return base.setValue(sideFor(context), true);
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return context.getItemInHand().is(asItem()) && !state.getValue(sideFor(context));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = Shapes.empty();
        if (state.getValue(PipeBlock.NORTH)) {
            shape = Shapes.or(shape, box(0, bottom, 0, 16, top, 1));
        }
        if (state.getValue(PipeBlock.SOUTH)) {
            shape = Shapes.or(shape, box(0, bottom, 15, 16, top, 16));
        }
        if (state.getValue(PipeBlock.WEST)) {
            shape = Shapes.or(shape, box(0, bottom, 0, 1, top, 16));
        }
        if (state.getValue(PipeBlock.EAST)) {
            shape = Shapes.or(shape, box(15, bottom, 0, 16, top, 16));
        }
        return shape;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState rotated = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            rotated = rotated.setValue(SIDES.get(rotation.rotate(side)), state.getValue(SIDES.get(side)));
        }
        return rotated;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState mirrored = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            mirrored = mirrored.setValue(SIDES.get(mirror.mirror(side)), state.getValue(SIDES.get(side)));
        }
        return mirrored;
    }
}
