package com.reiko.building.item;

import com.reiko.building.block.DeckFrameBlock;
import com.reiko.building.block.EdgeBlock;
import com.reiko.building.block.LatticeBlock;
import com.reiko.building.layer.SkirtLayer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Closes the gap under a deck that lies low over the ground. Anywhere else it is a panel on the edge of a block that was clicked. Used
 * on a panel it carries that one on, upwards from its top and otherwise to the side that was clicked.
 */
public class LatticeItem extends HintedBlockItem {
    private static final int REACH = 6;
    private static final double TOP = 0.75;

    private final SkirtLayer layer;

    public LatticeItem(Block block, SkirtLayer layer, Properties properties) {
        super(block, properties, "lattice");
        this.layer = layer;
        LayerItem.salvageAs(layer, this);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof DeckFrameBlock) || !DeckFrameBlock.isOverGround(level, pos) || !context.getClickedFace().getAxis().isHorizontal()) {
            return super.useOn(context);
        }
        SkirtLayer present = state.getValue(DeckFrameBlock.SKIRT);
        if (present != SkirtLayer.NONE) {
            return LayerItem.refuse(level, context.getPlayer(), LayerItem.message("already_covered", present.displayName()));
        }
        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, state.setValue(DeckFrameBlock.SKIRT, layer));
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1, 1);
            context.getItemInHand().consume(1, context.getPlayer());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos clicked = StairStringersItem.clickedBlock(context);
        BlockState state = level.getBlockState(clicked);
        Vec3 local = context.getClickLocation().subtract(Vec3.atLowerCornerOf(clicked));
        if (!(state.getBlock() instanceof LatticeBlock)) {
            return context.getClickedFace() == Direction.UP
                    ? RailingItem.at(context, context.getClickedPos(), RailingItem.nearestEdge(local, edge -> true)) : context;
        }
        Direction side = RailingItem.nearestEdge(local, edge -> EdgeBlock.has(state, edge));
        if (side == null) {
            return context;
        }
        Direction along = side.getClockWise();
        boolean far = (local.x - 0.5) * along.getStepX() + (local.z - 0.5) * along.getStepZ() > 0;
        Direction toward = local.y > TOP ? Direction.UP : far ? along : along.getOpposite();
        BlockPos pos = clicked;
        for (int i = 0; i < REACH; i++) {
            pos = pos.relative(toward);
            BlockState next = level.getBlockState(pos);
            if (!(next.getBlock() instanceof LatticeBlock) || !EdgeBlock.has(next, side)) {
                return RailingItem.at(context, pos, side);
            }
        }
        return null;
    }
}
