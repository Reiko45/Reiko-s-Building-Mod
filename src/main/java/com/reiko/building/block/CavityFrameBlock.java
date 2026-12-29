package com.reiko.building.block;

import com.reiko.building.climate.AirDucts;
import com.reiko.building.climate.DuctWork;
import com.reiko.building.compat.BuildCraft;
import com.reiko.building.fireplace.Flue;
import com.reiko.building.item.FrameTool;
import com.reiko.building.roughin.Circuits;
import com.reiko.building.roughin.Device;
import com.reiko.building.roughin.ElectricalWork;
import com.reiko.building.roughin.RoughIn;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;

/** Studs or joists, with room between them for cables, electrical boxes, ducts and pipes. */
public abstract class CavityFrameBlock extends Block implements Assembly, EntityBlock {
    protected CavityFrameBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /** Frames start out without one, see RoughIn. */
    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return null;
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return BuildCraft.pipeTicker();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof FrameTool) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return switch (BuildCraft.usePipeOrWrench(stack, state, level, pos, player, hit)) {
            case PASS -> ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            // Not FAIL, which would go on to put the pipe in front of the wall.
            case FAIL -> ItemInteractionResult.CONSUME;
            default -> ItemInteractionResult.sidedSuccess(level.isClientSide);
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return ElectricalWork.flipSwitch(state, level, pos, hit) || DuctWork.toggleVent(state, level, pos, hit.getDirection(), hit.getLocation())
                ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighbor, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighbor, neighborPos, movedByPiston);
        BuildCraft.neighborChanged(level, pos, neighbor, neighborPos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && RoughIn.at(level, pos) != null) {
            Circuits.recheck(level, pos);
            AirDucts.recheck(level, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        DuctWork.showDraft(state, level, pos, random);
    }

    /** What is plugged in at an outlet gets a redstone signal. */
    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    public boolean canConnectRedstone(BlockState state, BlockGetter level, BlockPos pos, @Nullable Direction direction) {
        return direction != null && ElectricalWork.deviceOn(state, level, pos, direction.getOpposite()) == Device.OUTLET;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return ElectricalWork.isLiveOutlet(state, level, pos, direction.getOpposite()) ? 15 : 0;
    }

    /** It makes room for a chimney. */
    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return Flue.makesRoomFor(context) || super.canBeReplaced(state, context);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        if (!drops.isEmpty()) {
            addLayerDrops(state, drops);
            if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof RoughIn roughIn) {
                roughIn.addDrops(drops);
            }
        }
        return drops;
    }
}
