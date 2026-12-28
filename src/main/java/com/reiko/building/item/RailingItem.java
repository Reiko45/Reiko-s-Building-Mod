package com.reiko.building.item;

import com.reiko.building.block.EdgeBlock;
import com.reiko.building.block.RailingBlock;
import com.reiko.building.stairs.Railings;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Railings go on the edge that was clicked: the nearest one of a floor, or the left or right of a flight of stairs.
 * Used on a railing they carry it on in the direction the player looks.
 */
public class RailingItem extends HintedBlockItem {
    private static final int REACH = 6;

    public RailingItem(Block block, Properties properties) {
        super(block, properties, "railing");
    }

    @Nullable
    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        Level level = context.getLevel();
        Direction face = context.getClickedFace();
        BlockPos clicked = StairStringersItem.clickedBlock(context);
        BlockState state = level.getBlockState(clicked);
        Vec3 local = context.getClickLocation().subtract(Vec3.atLowerCornerOf(clicked));
        Direction rise = Railings.rise(state);
        if (state.getBlock() instanceof RailingBlock) {
            Direction side = nearestEdge(local, edge -> EdgeBlock.has(state, edge));
            return at(context, end(level, clicked, side, ahead(context, side)), side);
        }
        if (rise != null) {
            return at(context, clicked.above(), nearestEdge(local, edge -> edge.getAxis() != rise.getAxis()));
        }
        if (face == Direction.UP) {
            return at(context, context.getClickedPos(), nearestEdge(local, edge -> true));
        }
        if (face == Direction.DOWN) {
            return null;
        }
        BlockPos beside = context.getClickedPos();
        if (Railings.rise(level.getBlockState(beside)) != null) {
            return at(context, beside.above(), face.getOpposite());
        }
        // The edge of an upper floor, clicked from the open side.
        boolean overEdge = level.getBlockState(beside.below()).getCollisionShape(level, beside.below()).isEmpty() && !isBlocked(level, clicked.above());
        return overEdge ? at(context, clicked.above(), face) : at(context, beside, face.getOpposite());
    }

    private static boolean isBlocked(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.canBeReplaced() && !(state.getBlock() instanceof RailingBlock);
    }

    @Nullable
    static Direction nearestEdge(Vec3 local, Predicate<Direction> allowed) {
        Direction nearest = null;
        double farthest = -1;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            double out = (local.x - 0.5) * side.getStepX() + (local.z - 0.5) * side.getStepZ();
            if (allowed.test(side) && out > farthest) {
                nearest = side;
                farthest = out;
            }
        }
        return nearest;
    }

    /** The way along a railing that the player looks. */
    private static Direction ahead(BlockPlaceContext context, Direction side) {
        double yaw = Math.toRadians(context.getRotation());
        Direction along = side.getClockWise();
        return -Math.sin(yaw) * along.getStepX() + Math.cos(yaw) * along.getStepZ() >= 0 ? along : along.getOpposite();
    }

    /** The first free block along a railing, or null if it cannot go on. */
    @Nullable
    private static BlockPos end(Level level, BlockPos pos, Direction side, Direction toward) {
        for (int i = 0; i < REACH; i++) {
            pos = Railings.next(level, pos, side, toward);
            if (!Railings.isOn(level, pos, side)) {
                return level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty() ? null : pos;
            }
        }
        return null;
    }

    /** Puts a panel on one edge of a block, as if the player had clicked what lies behind that edge. */
    @Nullable
    static BlockPlaceContext at(BlockPlaceContext context, @Nullable BlockPos pos, @Nullable Direction side) {
        if (pos == null || side == null) {
            return null;
        }
        BlockPlaceContext edge = BlockPlaceContext.at(context, pos, side.getOpposite());
        return edge.replacingClickedOnBlock() ? edge : null;
    }
}
