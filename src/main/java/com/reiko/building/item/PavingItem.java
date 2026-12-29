package com.reiko.building.item;

import com.reiko.building.block.DrivewaySlopeBlock;
import com.reiko.building.block.Paving;
import com.reiko.building.block.WalkwayBlock;
import com.reiko.building.block.WalkwayBlock.Ground;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Paving is dug into the ground that it is used on. Used on other paving, it carries that on the way the player looks. Sneaking puts it
 * where any other block would go.
 */
public class PavingItem extends HintedBlockItem {
    /** How far from the clicked block it carries on. */
    private static final int REACH = 8;

    public PavingItem(Block block, Properties properties, String... hints) {
        super(block, properties, hints);
    }

    /** A place for paving, which may still be full of earth. */
    private static final class Dug extends BlockPlaceContext {
        /** What goes there, or null to leave that to the block. */
        @Nullable
        private final BlockState state;

        private Dug(BlockPlaceContext from, BlockPos pos, @Nullable BlockState state) {
            super(from.getLevel(), from.getPlayer(), from.getHand(), from.getItemInHand(), new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
            this.state = state;
            replaceClicked = true;
        }

        @Override
        public boolean canPlace() {
            return true;
        }
    }

    @Nullable
    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        if (context.isSecondaryUseActive()) {
            return context;
        }
        Level level = context.getLevel();
        BlockPos clicked = StairStringersItem.clickedBlock(context);
        BlockState state = level.getBlockState(clicked);
        boolean slope = getBlock() instanceof DrivewaySlopeBlock;
        if (slope && state.is(getBlock())) {
            return alongSlope(context, clicked, state);
        }
        if (slope) {
            return new Dug(context, context.getClickedPos(), firstOfSlope(context));
        }
        if (Paving.isLevelPaving(state)) {
            return onward(context, clicked);
        }
        if (context.replacingClickedOnBlock() && level.getBlockState(clicked.below()).is(Paving.GROUND)) {
            // Through the grass that grows there.
            clicked = clicked.below();
        }
        return level.getBlockState(clicked).is(Paving.GROUND) ? new Dug(context, clicked, null) : context;
    }

    /** The end of a row of paving, seen from the player. */
    @Nullable
    private BlockPlaceContext onward(BlockPlaceContext context, BlockPos start) {
        Level level = context.getLevel();
        BlockPos pos = start;
        for (int i = 0; i < REACH; i++) {
            pos = pos.relative(context.getHorizontalDirection());
            BlockState state = level.getBlockState(pos);
            if (state.is(Paving.GROUND) || state.canBeReplaced()) {
                return new Dug(context, pos, null);
            }
            if (!Paving.isLevelPaving(state)) {
                LayerItem.refuse(level, context.getPlayer(), LayerItem.message("paving_blocked", state.getBlock().getName()));
                return null;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- slopes

    /** Up or down the way the player looks, or one more block beside it that is just as high. */
    @Nullable
    private BlockPlaceContext alongSlope(BlockPlaceContext context, BlockPos pos, BlockState state) {
        Level level = context.getLevel();
        Direction look = context.getHorizontalDirection();
        Direction facing = state.getValue(DrivewaySlopeBlock.FACING);
        for (int i = 0; i < REACH; i++) {
            if (look.getAxis() == facing.getAxis()) {
                pos = DrivewaySlopeBlock.next(pos, state, look == facing);
                state = DrivewaySlopeBlock.nextState(state, look == facing);
            } else {
                pos = pos.relative(look);
            }
            BlockState there = level.getBlockState(pos);
            if (there.canBeReplaced() || there.is(Paving.GROUND)) {
                return new Dug(context, pos, state);
            }
            if (there != state) {
                LayerItem.refuse(level, context.getPlayer(), LayerItem.message("paving_blocked", there.getBlock().getName()));
                return null;
            }
        }
        return null;
    }

    /** It rises away from the player. In front of something as high as a block it is the end of a slope, otherwise the beginning. Beside another slope it is just as high. */
    private BlockState firstOfSlope(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState beside = level.getBlockState(pos.relative(side));
            if (beside.is(getBlock()) && beside.getValue(DrivewaySlopeBlock.FACING).getAxis() != side.getAxis()) {
                return beside;
            }
        }
        Direction look = context.getHorizontalDirection();
        BlockPos ahead = pos.relative(look);
        boolean end = level.getBlockState(ahead).isFaceSturdy(level, ahead, Direction.UP);
        return getBlock().defaultBlockState().setValue(DrivewaySlopeBlock.FACING, look).setValue(DrivewaySlopeBlock.STEP, end ? DrivewaySlopeBlock.LENGTH - 1 : 0);
    }

    // ---------------------------------------------------------------- digging

    @Nullable
    @Override
    protected BlockState getPlacementState(BlockPlaceContext context) {
        BlockState state = context instanceof Dug dug && dug.state != null ? dug.state : getBlock().defaultBlockState();
        if (getBlock() instanceof WalkwayBlock) {
            state = state.setValue(WalkwayBlock.GROUND, groundAt(context.getLevel(), context.getClickedPos()));
        } else if (getBlock() instanceof DrivewaySlopeBlock && !(context instanceof Dug)) {
            state = firstOfSlope(context);
        }
        return canPlace(context, state) ? state : null;
    }

    /** What the path is dug into, or else what is around it. */
    private static Ground groundAt(Level level, BlockPos pos) {
        for (BlockPos near : new BlockPos[] {pos, pos.north(), pos.east(), pos.south(), pos.west(), pos.below()}) {
            BlockState state = level.getBlockState(near);
            Ground ground = state.getBlock() instanceof WalkwayBlock ? state.getValue(WalkwayBlock.GROUND) : Ground.of(state);
            if (ground != null) {
                return ground;
            }
        }
        return Ground.GRASS;
    }

    /** What was dug out goes to the player, unless it is still beside the path. */
    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState old = level.getBlockState(pos);
        Player player = context.getPlayer();
        List<ItemStack> earth = level instanceof ServerLevel server && old.is(Paving.GROUND) && !(getBlock() instanceof WalkwayBlock) && (player == null || !player.hasInfiniteMaterials())
                ? Block.getDrops(old, server, pos, null) : List.of();
        if (!super.placeBlock(context, state)) {
            return false;
        }
        for (ItemStack stack : earth) {
            if (player == null) {
                Block.popResource(level, pos.above(), stack);
            } else {
                player.getInventory().placeItemBackInInventory(stack);
            }
        }
        return true;
    }
}
