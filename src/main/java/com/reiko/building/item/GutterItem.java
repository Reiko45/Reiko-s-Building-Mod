package com.reiko.building.item;

import com.reiko.building.block.EdgeBlock;
import com.reiko.building.block.GutterBlock;
import com.reiko.building.porch.Gutters;
import com.reiko.building.porch.PorchRoofs;
import com.reiko.building.roof.RoofShape;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Used on a roof it hangs a gutter on the nearest eave. Used on a gutter it carries that on the way the player looks. */
public class GutterItem extends HintedBlockItem {
    private static final int REACH = 8;

    public GutterItem(Block block, Properties properties) {
        super(block, properties, "gutter");
    }

    @Nullable
    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = StairStringersItem.clickedBlock(context);
        BlockState state = level.getBlockState(pos);
        Vec3 local = context.getClickLocation().subtract(Vec3.atCenterOf(pos));
        if (state.getBlock() instanceof GutterBlock) {
            return onGutter(context, level, pos, state, local);
        }
        if (!RoofShape.isRoof(state) && !PorchRoofs.isRoof(state)) {
            return context;
        }
        Direction nearest = null;
        double farthest = -1;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            double out = local.x * side.getStepX() + local.z * side.getStepZ();
            BlockPos place = Gutters.place(level, pos, side);
            if (place != null && out > farthest && !Gutters.isOn(level, place, side.getOpposite())) {
                nearest = side;
                farthest = out;
            }
        }
        if (nearest == null) {
            LayerItem.refuse(level, context.getPlayer(), LayerItem.message("no_eave"));
            return null;
        }
        return at(context, Gutters.place(level, pos, nearest), nearest);
    }

    @Nullable
    private static BlockPlaceContext onGutter(BlockPlaceContext context, Level level, BlockPos pos, BlockState state, Vec3 local) {
        Direction side = null;
        double farthest = -9;
        for (Direction edge : Direction.Plane.HORIZONTAL) {
            double out = local.x * edge.getStepX() + local.z * edge.getStepZ();
            if (EdgeBlock.has(state, edge) && out > farthest) {
                side = edge;
                farthest = out;
            }
        }
        if (side == null) {
            return null;
        }
        double yaw = Math.toRadians(context.getRotation());
        Direction along = side.getClockWise();
        Direction toward = -Math.sin(yaw) * along.getStepX() + Math.cos(yaw) * along.getStepZ() >= 0 ? along : along.getOpposite();
        Gutters.Hang start = Gutters.hang(level, pos, side);
        for (int i = 0; i < REACH; i++) {
            pos = pos.relative(toward);
            Gutters.Hang hang = Gutters.hang(level, pos, side);
            if (hang.roof() == null != (start.roof() == null) || hang.top() != start.top()) {
                return null;
            }
            if (!Gutters.isOn(level, pos, side)) {
                return at(context, pos, side.getOpposite());
            }
        }
        return null;
    }

    @Nullable
    private static BlockPlaceContext at(BlockPlaceContext context, BlockPos pos, Direction face) {
        BlockPlaceContext next = BlockPlaceContext.at(context, pos, face);
        return next.replacingClickedOnBlock() ? next : null;
    }
}
