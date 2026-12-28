package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.porch.Beams;
import com.reiko.building.porch.Posts;
import com.reiko.building.porch.Posts.Place;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A beam from post to post, for porches with a steep roof or with more room below. See {@link Beams}. */
public class PorchBeamBlock extends Block {
    public static final MapCodec<PorchBeamBlock> CODEC = simpleCodec(PorchBeamBlock::new);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    /** Where it lies to the side of its axis, in line with the posts. */
    public static final EnumProperty<Place> PLACE = EnumProperty.create("place", Place.class);

    public PorchBeamBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(PLACE, Place.MIDDLE));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, PLACE);
    }

    /** Goes on from the beam it is put against. On a post it lies over it, and runs the way the player looks. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockGetter level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction face = context.getClickedFace();
        BlockState against = level.getBlockState(pos.relative(face.getOpposite()));
        if (against.getBlock() instanceof PorchBeamBlock && face.getAxis() == against.getValue(AXIS)) {
            return defaultBlockState().setValue(AXIS, against.getValue(AXIS)).setValue(PLACE, against.getValue(PLACE));
        }
        Direction.Axis axis = face.getAxis().isHorizontal() ? face.getAxis() : context.getHorizontalDirection().getAxis();
        Direction.Axis other = axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        Posts.Post post = Posts.at(level, pos.below());
        Vec3 local = context.getClickLocation().subtract(Vec3.atLowerCornerOf(pos));
        return defaultBlockState().setValue(AXIS, axis).setValue(PLACE, post != null ? post.on(other) : Place.nearest(local.get(other)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        double at = state.getValue(PLACE).at();
        return state.getValue(AXIS) == Direction.Axis.X ? Block.box(0, Beams.BOTTOM, at - Beams.HALF, 16, 16, at + Beams.HALF)
                : Block.box(at - Beams.HALF, Beams.BOTTOM, 0, at + Beams.HALF, 16, 16);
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

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        boolean x = state.getValue(AXIS) == Direction.Axis.X;
        Place place = state.getValue(PLACE);
        return switch (rotation) {
            case CLOCKWISE_90 -> state.cycle(AXIS).setValue(PLACE, x ? place.mirrored() : place);
            case CLOCKWISE_180 -> state.setValue(PLACE, place.mirrored());
            case COUNTERCLOCKWISE_90 -> state.cycle(AXIS).setValue(PLACE, x ? place : place.mirrored());
            default -> state;
        };
    }
}
