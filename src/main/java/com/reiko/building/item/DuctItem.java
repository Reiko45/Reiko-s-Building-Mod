package com.reiko.building.item;

import com.reiko.building.block.CavityFrameBlock;
import com.reiko.building.climate.DuctWork;
import com.reiko.building.compat.BuildCraft;
import com.reiko.building.roughin.RoughIn;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Runs through open studs and joists. Anywhere else, and while sneaking, it goes in the open like any other block. */
public class DuctItem extends HintedBlockItem implements FrameTool {
    public DuctItem(Block block, Properties properties) {
        super(block, properties, "duct.1", "duct.2");
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CavityFrameBlock frame) || context.isSecondaryUseActive()) {
            return super.useOn(context);
        }
        Player player = context.getPlayer();
        RoughIn roughIn = RoughIn.at(level, pos);
        if (roughIn != null && roughIn.ducting().hasDuct()) {
            return LayerItem.refuse(level, player, LayerItem.message("duct_present"));
        }
        if (!frame.isCavityOpen(state)) {
            return LayerItem.refuse(level, player, LayerItem.message("wall_closed_to_duct"));
        }
        if (BuildCraft.hasPipe(roughIn)) {
            return LayerItem.refuse(level, player, LayerItem.message("pipe_in_the_way"));
        }
        if (!level.isClientSide) {
            DuctWork.run(level, pos, state);
            level.playSound(null, pos, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1, 0.8F);
            context.getItemInHand().consume(1, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
