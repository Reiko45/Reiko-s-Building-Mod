package com.reiko.building.item;

import com.reiko.building.block.PorchRoofBlock;
import com.reiko.building.porch.Gutters;
import com.reiko.building.porch.PorchRoofs;
import com.reiko.building.porch.Row;
import com.reiko.building.roof.RoofShape;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Used on a porch roof it adds the next row at the end that was clicked, up or down the slope. Used on the eave of the main roof, or on
 * the soffit or the wall behind that, it starts a porch roof right in front of the eave. Sneaking puts it exactly where it was clicked.
 */
public class PorchRaftersItem extends HintedBlockItem {
    private static final int REACH = 6;
    private static final int OVERHANG = 3;

    public PorchRaftersItem(Block block, Properties properties) {
        super(block, properties, "porch_rafters.1", "porch_rafters.2");
    }

    @Nullable
    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        Level level = context.getLevel();
        Direction face = context.getClickedFace();
        BlockPos pos = StairStringersItem.clickedBlock(context);
        BlockState state = level.getBlockState(pos);
        if (context.isSecondaryUseActive()) {
            return context;
        }
        if (!PorchRoofs.isRoof(state)) {
            Direction look = context.getHorizontalDirection();
            BlockPos roof = RoofShape.isRoof(state) ? pos : context.getClickedPos().above();
            for (Direction out : face == Direction.UP ? List.<Direction>of() : face == Direction.DOWN ? List.of(look.getOpposite(), look) : List.of(face)) {
                BlockPos front = inFrontOfEave(level, roof, out);
                if (front != null) {
                    return PorchRoofs.isRoof(level.getBlockState(front)) ? nextRow(context, front, out.getOpposite(), false) : at(context, front, out);
                }
            }
            return context;
        }
        Direction facing = state.getValue(PorchRoofBlock.FACING);
        if (face.getAxis() == facing.getClockWise().getAxis()) {
            return context;
        }
        Vec3 local = context.getClickLocation().subtract(Vec3.atCenterOf(pos));
        boolean up = face == facing || face.getAxis().isVertical() && local.x * facing.getStepX() + local.z * facing.getStepZ() > 0;
        return nextRow(context, pos, facing, up);
    }

    /** The place under the front edge of a roof that hangs over a wall, or null if it has no eave there. */
    @Nullable
    private static BlockPos inFrontOfEave(Level level, BlockPos roof, Direction out) {
        for (int i = 0; i < OVERHANG && RoofShape.isRoof(level.getBlockState(roof)); i++) {
            if (Gutters.eave(level, roof, out) != null) {
                return roof.relative(out).below();
            }
            roof = roof.relative(out).below();
        }
        return null;
    }

    /** The first free place up or down the slope from a block of a porch roof. */
    @Nullable
    private static BlockPlaceContext nextRow(BlockPlaceContext context, BlockPos pos, Direction facing, boolean up) {
        Level level = context.getLevel();
        Direction toward = up ? facing : facing.getOpposite();
        Row row = Row.of(pos, level.getBlockState(pos));
        for (int i = 0; i < REACH; i++) {
            row = row.up(up ? 1 : -1);
            pos = row.in(pos.relative(toward));
            if (PorchRoofs.roof(level, pos, row) == null) {
                return at(context, pos, facing.getOpposite());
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
