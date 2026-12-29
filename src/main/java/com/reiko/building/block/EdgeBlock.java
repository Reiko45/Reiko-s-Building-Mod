package com.reiko.building.block;

import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Something thin along the edges of a block space, which can hold one on each of its four sides. */
public abstract class EdgeBlock extends Block {
    private static final Map<Direction, BooleanProperty> SIDES = PipeBlock.PROPERTY_BY_DIRECTION;

    protected EdgeBlock(BlockBehaviour.Properties properties) {
        super(properties);
        BlockState state = stateDefinition.any();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            state = state.setValue(SIDES.get(side), false);
        }
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            builder.add(SIDES.get(side));
        }
    }

    public static boolean has(BlockState state, Direction side) {
        return state.getValue(SIDES.get(side));
    }

    public static BlockState with(BlockState state, Direction side, boolean present) {
        return state.setValue(SIDES.get(side), present);
    }

    public static boolean hasNone(BlockState state) {
        return Direction.Plane.HORIZONTAL.stream().noneMatch(side -> has(state, side));
    }

    /** Against a wall it goes on the side of that wall, otherwise on the side the player looks towards. */
    private static Direction sideFor(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return face.getAxis().isHorizontal() ? face.getOpposite() : context.getHorizontalDirection();
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState existing = context.getLevel().getBlockState(context.getClickedPos());
        BlockState base = existing.is(this) ? existing : defaultBlockState();
        return base.setValue(SIDES.get(sideFor(context)), true);
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return context.getItemInHand().is(asItem()) && !has(state, sideFor(context));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState rotated = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            rotated = rotated.setValue(SIDES.get(rotation.rotate(side)), has(state, side));
        }
        return rotated;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState mirrored = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            mirrored = mirrored.setValue(SIDES.get(mirror.mirror(side)), has(state, side));
        }
        return mirrored;
    }
}
