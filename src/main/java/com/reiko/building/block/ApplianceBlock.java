package com.reiko.building.block;

import com.reiko.building.fixture.StorageBlockEntity;
import com.reiko.building.layer.ApplianceFinish;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.roughin.Circuits;
import com.reiko.building.roughin.RoughIn;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Something large in a kitchen that runs on electricity. It has power while there is a live cable in the wall behind it
 * or the floor below, or an outlet or anything else that gives it a redstone signal.
 */
public abstract class ApplianceBlock extends FloorFixtureBlock implements Assembly {
    public static final EnumProperty<ApplianceFinish> FINISH = EnumProperty.create("finish", ApplianceFinish.class);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    private static final List<EnumProperty<?>> SURFACES = List.of(FINISH);

    protected ApplianceBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FINISH, ApplianceFinish.STAINLESS).setValue(OPEN, false).setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FINISH, OPEN, POWERED);
    }

    // ---------------------------------------------------------------- power

    /** Whether a frame behind or below feeds it, or something beside it does. */
    protected boolean isFed(Level level, BlockPos pos, BlockState state) {
        return level.hasNeighborSignal(pos) || hasLiveCable(level, pos.relative(state.getValue(FACING).getOpposite())) || hasLiveCable(level, pos.below());
    }

    private static boolean hasLiveCable(Level level, BlockPos pos) {
        RoughIn frame = RoughIn.at(level, pos);
        return frame != null && frame.wiring().feedsOutlets();
    }

    /** To be called when something about the wiring next to it may have changed. */
    public void checkPower(Level level, BlockPos pos, BlockState state) {
        boolean powered = isFed(level, pos, state);
        if (state.getValue(POWERED) != powered) {
            level.setBlockAndUpdate(pos, state.setValue(POWERED, powered));
        }
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, block, from, movedByPiston);
        if (!level.isClientSide) {
            checkPower(level, pos, state);
        }
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this) || oldState.getValue(FACING) != state.getValue(FACING)) {
            Circuits.recheck(level, pos);
        }
    }

    // ---------------------------------------------------------------- paint

    @Override
    public List<EnumProperty<?>> surfaces() {
        return SURFACES;
    }

    @Override
    public EnumProperty<?> surfaceAt(BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return FINISH;
    }

    @Nullable
    @Override
    public EnumProperty<?> surfaceFor(BuildLayer layer, BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return layer instanceof ApplianceFinish ? FINISH : null;
    }

    // ---------------------------------------------------------------- storage

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return goesInRow(stack) ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        Containers.dropContentsOnDestroy(state, newState, level, pos);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** Closes the doors behind a player who left without closing them. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof StorageBlockEntity storage) {
            storage.recheckOpen();
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
    }
}
