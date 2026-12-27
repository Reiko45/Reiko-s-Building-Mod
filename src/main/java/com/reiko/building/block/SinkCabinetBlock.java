package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.BuildingMod;
import com.reiko.building.fixture.CabinetBlockEntity;
import com.reiko.building.item.FrameTool;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.CounterLayer;
import com.reiko.building.layer.SinkLayer;
import com.reiko.building.plumbing.Taps;
import com.reiko.building.registry.ModBlockEntities;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** A base cabinet with doors. A sink can be let into its countertop, which makes it a kitchen sink or a vanity. */
public class SinkCabinetBlock extends BaseCabinetBlock {
    public static final MapCodec<SinkCabinetBlock> CODEC = simpleCodec(SinkCabinetBlock::new);
    public static final EnumProperty<SinkLayer> SINK = EnumProperty.create("sink", SinkLayer.class);
    public static final BooleanProperty RUNNING = Taps.RUNNING;

    private static final List<EnumProperty<?>> SURFACES = List.of(FINISH, COUNTER, SINK);

    public SinkCabinetBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(SINK, SinkLayer.NONE).setValue(RUNNING, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SINK, RUNNING);
    }

    public static boolean hasSink(BlockState state) {
        return state.hasProperty(SINK) && state.getValue(SINK) != SinkLayer.NONE;
    }

    @Override
    public List<EnumProperty<?>> surfaces() {
        return SURFACES;
    }

    @Nullable
    @Override
    public EnumProperty<?> surfaceFor(BuildLayer layer, BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return layer instanceof SinkLayer ? SINK : super.surfaceFor(layer, level, pos, state, face, local);
    }

    /** The sink has to come out before the countertop. */
    @Override
    public EnumProperty<?> surfaceAt(BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return hasSink(state) && isOnCounter(state, face, local) ? SINK : super.surfaceAt(level, pos, state, face, local);
    }

    @Nullable
    @Override
    public Component obstacleTo(BuildLayer layer, BlockState state) {
        return layer instanceof SinkLayer && state.getValue(COUNTER) == CounterLayer.NONE
                ? Component.translatable("message." + BuildingMod.MODID + ".needs_counter") : super.obstacleTo(layer, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return hasSink(state) && hit.getDirection() == Direction.UP && !(stack.getItem() instanceof FrameTool) && Taps.canFill(stack)
                && level.getBlockEntity(pos) instanceof CabinetBlockEntity cabinet
                ? Taps.fill(stack, level, pos, player, hand, cabinet.line().spout()) : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!hasSink(state) || hit.getDirection() != Direction.UP) {
            return super.useWithoutItem(state, level, pos, player, hit);
        }
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof CabinetBlockEntity cabinet) {
            Taps.turn(state, level, pos, player, cabinet.line());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** The pipe behind it only joins a cabinet with a sink. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (oldState.is(this) && hasSink(oldState) != hasSink(state)) {
            level.invalidateCapabilities(pos);
        }
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (!state.getValue(RUNNING)) {
            return null;
        }
        return level.isClientSide ? (world, pos, running, blockEntity) -> Taps.playRunning(world, pos)
                : ModBlockEntities.ticker(type, ModBlockEntities.CABINET.get(), CabinetBlockEntity::tick);
    }
}
