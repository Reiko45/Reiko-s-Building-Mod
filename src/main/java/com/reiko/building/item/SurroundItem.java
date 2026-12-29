package com.reiko.building.item;

import com.reiko.building.block.Assembly;
import com.reiko.building.block.FireplaceSurroundBlock;
import com.reiko.building.layer.BuildLayer;
import javax.annotation.Nullable;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** A mantel or a hearth. The two go into the same block in front of a fireplace, whichever comes first. */
public class SurroundItem extends HintedBlockItem {
    private final EnumProperty<?> part;
    private final BuildLayer layer;
    private final SoundEvent sound;

    public SurroundItem(Block block, EnumProperty<?> part, BuildLayer layer, SoundEvent sound, Properties properties, String hint) {
        super(block, properties, hint);
        this.part = part;
        this.layer = layer;
        this.sound = sound;
        LayerItem.salvageAs(layer, this);
    }

    /** Several items place the same block, so each goes by its own name. */
    @Override
    public String getDescriptionId() {
        return getOrCreateDescriptionId();
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockPos clicked = context.getClickedPos();
        for (BlockPos pos : new BlockPos[] {clicked, clicked.relative(context.getClickedFace())}) {
            if (lacks(context.getLevel().getBlockState(pos))) {
                return add(context, pos);
            }
        }
        return super.useOn(context);
    }

    private boolean lacks(BlockState state) {
        return state.getBlock() instanceof FireplaceSurroundBlock && Assembly.get(state, part).stage() == 0;
    }

    private InteractionResult add(UseOnContext context, BlockPos pos) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            level.setBlockAndUpdate(pos, Block.updateFromNeighbourShapes(Assembly.with(level.getBlockState(pos), part, layer), level, pos));
            level.playSound(null, pos, sound, SoundSource.BLOCKS, 1, 1);
            if (context.getPlayer() instanceof ServerPlayer player) {
                CriteriaTriggers.PLACED_BLOCK.trigger(player, pos, context.getItemInHand());
            }
            context.getItemInHand().consume(1, context.getPlayer());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Nullable
    @Override
    protected BlockState getPlacementState(BlockPlaceContext context) {
        BlockState state = getBlock().getStateForPlacement(context);
        if (state == null) {
            return null;
        }
        state = Block.updateFromNeighbourShapes(Assembly.with(state, part, layer), context.getLevel(), context.getClickedPos());
        return canPlace(context, state) ? state : null;
    }
}
