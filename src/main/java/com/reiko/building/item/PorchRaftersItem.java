package com.reiko.building.item;

import com.reiko.building.block.PorchRoofBlock;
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

/**
 * Used on a porch roof it adds the next row at the end that was clicked, up or down the slope. Used on the eave of the main roof it
 * starts a porch roof right below it.
 */
public class PorchRaftersItem extends HintedBlockItem {
    private static final int REACH = 6;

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
        if (RoofShape.isRoof(state)) {
            return face.getAxis().isHorizontal() && Gutters.eave(level, pos, face) != null ? at(context, pos.relative(face).below(), face) : context;
        }
        if (!PorchRoofs.isRoof(state)) {
            return context;
        }
        Direction facing = state.getValue(PorchRoofBlock.FACING);
        if (face.getAxis() == facing.getClockWise().getAxis()) {
            return context;
        }
        Vec3 local = context.getClickLocation().subtract(Vec3.atCenterOf(pos));
        boolean up = face == facing || face.getAxis().isVertical() && local.x * facing.getStepX() + local.z * facing.getStepZ() > 0;
        Direction toward = up ? facing : facing.getOpposite();
        int height = PorchRoofs.height(pos, state);
        for (int i = 0; i < REACH; i++) {
            height += up ? 1 : -1;
            pos = PorchRoofs.place(pos.relative(toward), height);
            if (PorchRoofs.roof(level, pos, height) == null) {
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
