package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.fixture.DishwasherBlockEntity;
import com.reiko.building.item.FrameTool;
import com.reiko.building.layer.ApplianceFinish;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.CounterLayer;
import com.reiko.building.plumbing.Taps;
import com.reiko.building.registry.ModBlockEntities;
import com.reiko.building.roughin.Circuits;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidUtil;

/**
 * A dishwasher under the countertop. It stands in a row of base cabinets like one of them, but it is finished like the
 * other appliances, and runs on electricity and water. The strip along its top starts it, and the rest is its door.
 */
public class DishwasherBlock extends BaseCabinetBlock implements Electric {
    public static final MapCodec<DishwasherBlock> CODEC = simpleCodec(DishwasherBlock::new);
    public static final EnumProperty<ApplianceFinish> FINISH = ApplianceBlock.FINISH;
    /** Whether a wash has begun and is not over. Without power or with its door open it waits. */
    public static final BooleanProperty RUNNING = Taps.RUNNING;

    /** The bottom of the strip with the button. */
    public static final double CONTROLS = 12.7;

    private static final List<EnumProperty<?>> SURFACES = List.of(FINISH, COUNTER);

    public DishwasherBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(POWERED, false).setValue(RUNNING, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(POWERED, RUNNING);
    }

    @Override
    protected EnumProperty<?> finish() {
        return ApplianceBlock.FINISH;
    }

    @Override
    protected boolean endsRow() {
        return false;
    }

    /** Whether it washes right now. */
    public static boolean isWashing(BlockState state) {
        return state.getValue(RUNNING) && state.getValue(POWERED) && !state.getValue(OPEN);
    }

    // ---------------------------------------------------------------- finish and countertop

    @Override
    public List<EnumProperty<?>> surfaces() {
        return SURFACES;
    }

    @Nullable
    @Override
    public EnumProperty<?> surfaceFor(BuildLayer layer, BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return layer instanceof ApplianceFinish ? FINISH : layer instanceof CounterLayer ? COUNTER : null;
    }

    // ---------------------------------------------------------------- power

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

    // ---------------------------------------------------------------- washing

    /** A bucket of water does for one without a pipe. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hit.getDirection() == state.getValue(FACING) && !(stack.getItem() instanceof FrameTool) && level.getBlockEntity(pos) instanceof DishwasherBlockEntity dishwasher
                && FluidUtil.getFluidContained(stack).filter(fluid -> fluid.is(Fluids.WATER)).isPresent()) {
            if (!level.isClientSide && !FluidUtil.interactWithFluidHandler(player, hand, dishwasher.line().inlet())) {
                Taps.tell(player, "tank_full");
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        boolean button = hit.getDirection() == state.getValue(FACING) && onFixture(state, pos, hit.getLocation()).y > CONTROLS;
        if (!button) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof DishwasherBlockEntity dishwasher) {
            dishwasher.pressButton(player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DishwasherBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return isWashing(state) ? ModBlockEntities.ticker(type, ModBlockEntities.DISHWASHER.get(), DishwasherBlockEntity::tick) : null;
    }
}
