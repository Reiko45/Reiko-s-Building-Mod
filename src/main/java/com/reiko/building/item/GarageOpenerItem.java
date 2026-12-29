package com.reiko.building.item;

import com.reiko.building.block.GarageDoorBlock;
import com.reiko.building.block.GarageOpenerBlock;
import com.reiko.building.garage.GarageDoor;
import com.reiko.building.garage.GarageOpenerBlockEntity;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Used on a garage door or anywhere near one, it hangs itself under the ceiling behind the middle of that door. */
public class GarageOpenerItem extends HintedBlockItem {
    /** How far from the door it can be used. */
    private static final int REACH = 9;

    public GarageOpenerItem(Block block, Properties properties) {
        super(block, properties, "garage_opener.1", "garage_opener.2", "garage_opener.3");
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        BlockPos clicked = StairStringersItem.clickedBlock(context);
        GarageDoor door = nearest(level, level.getBlockState(clicked).getBlock() instanceof GarageDoorBlock ? clicked : context.getClickedPos());
        if (door == null) {
            return LayerItem.refuse(level, player, LayerItem.message("no_garage_door"));
        }
        if (GarageOpenerBlockEntity.of(level, door) != null) {
            return LayerItem.refuse(level, player, LayerItem.message("has_opener"));
        }
        BlockPos spot = door.openerSpot(door.hasHeadroom(level));
        for (int back = 1; back <= GarageDoor.openerDistance(door.height()); back++) {
            BlockPos pos = spot.relative(door.facing(), back - 1);
            if (!level.getBlockState(pos).canBeReplaced() && !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                return LayerItem.refuse(level, player, LayerItem.message("no_room_for_opener", GarageDoor.openerDistance(door.height())));
            }
        }
        BlockPlaceContext there = new Spot(context, spot, door);
        if (!there.replacingClickedOnBlock()) {
            return LayerItem.refuse(level, player, LayerItem.message("no_room_for_opener", GarageDoor.openerDistance(door.height())));
        }
        return super.place(there);
    }

    @Nullable
    @Override
    protected BlockState getPlacementState(BlockPlaceContext context) {
        return !(context instanceof Spot spot) ? null
                : getBlock().defaultBlockState().setValue(GarageOpenerBlock.FACING, spot.door.facing()).setValue(GarageOpenerBlock.SHIFTED, spot.door.isEven());
    }

    /** The place that belongs to a door. */
    private static final class Spot extends BlockPlaceContext {
        private final GarageDoor door;

        private Spot(BlockPlaceContext context, BlockPos pos, GarageDoor door) {
            super(context.getLevel(), context.getPlayer(), context.getHand(), context.getItemInHand(), new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
            this.door = door;
        }
    }

    @Nullable
    private static GarageDoor nearest(Level level, BlockPos from) {
        GarageDoor best = null;
        double distance = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(from.offset(-REACH, -REACH, -REACH), from.offset(REACH, REACH, REACH))) {
            double away = pos.distSqr(from);
            if (away < distance) {
                BlockState state = level.getBlockState(pos);
                if (state.getBlock() instanceof GarageDoorBlock) {
                    best = GarageDoor.of(level, pos.immutable(), state);
                    distance = away;
                }
            }
        }
        return best;
    }
}
