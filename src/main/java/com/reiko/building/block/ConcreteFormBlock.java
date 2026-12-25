package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.registry.ModBlocks;
import com.reiko.building.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Wooden formwork: set rebar (optional), pour ready-mix, wait for it to cure, then strip it with a pry bar. */
public class ConcreteFormBlock extends Block {
    public static final MapCodec<ConcreteFormBlock> CODEC = simpleCodec(ConcreteFormBlock::new);
    public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
    /** One minute. */
    public static final int CURE_TICKS = 1200;

    public enum Stage implements StringRepresentable {
        EMPTY, REBAR, WET, WET_REBAR, CURED, CURED_REBAR;

        public boolean isOpen() {
            return this == EMPTY || this == REBAR;
        }

        public boolean isCured() {
            return this == CURED || this == CURED_REBAR;
        }

        public boolean hasRebar() {
            return this == REBAR || this == WET_REBAR || this == CURED_REBAR;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public ConcreteFormBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, Stage.EMPTY));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        Stage stage = state.getValue(STAGE);
        if (stage == Stage.EMPTY && stack.is(ModItems.REBAR.get())) {
            if (!level.isClientSide) {
                level.setBlockAndUpdate(pos, state.setValue(STAGE, Stage.REBAR));
                level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1, 1);
                stack.consume(1, player);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stage.isOpen() && stack.is(ModItems.READY_MIX.get())) {
            if (!level.isClientSide) {
                level.setBlockAndUpdate(pos, state.setValue(STAGE, stage.hasRebar() ? Stage.WET_REBAR : Stage.WET));
                level.scheduleTick(pos, this, CURE_TICKS);
                level.playSound(null, pos, SoundEvents.MUD_PLACE, SoundSource.BLOCKS, 1, 0.8F);
                stack.consume(1, player);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Stage stage = state.getValue(STAGE);
        if (stage == Stage.WET || stage == Stage.WET_REBAR) {
            level.setBlockAndUpdate(pos, state.setValue(STAGE, stage.hasRebar() ? Stage.CURED_REBAR : Stage.CURED));
        }
    }

    /** The finished concrete left standing once cured formwork is stripped. */
    public static BlockState stripped(BlockState state) {
        return (state.getValue(STAGE).hasRebar() ? ModBlocks.REINFORCED_CONCRETE : ModBlocks.POURED_CONCRETE).get().defaultBlockState();
    }

    /** The open top of an unpoured form shows the ground beneath it. */
    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(STAGE).isOpen() ? Shapes.empty() : super.getOcclusionShape(state, level, pos);
    }

    /** The form itself comes from the loot table; rebar and concrete that has cured come back too. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        Stage stage = state.getValue(STAGE);
        if (stage.isCured()) {
            drops.add(new ItemStack(stripped(state).getBlock()));
        } else if (stage.hasRebar()) {
            drops.add(new ItemStack(ModItems.REBAR.get()));
        }
        return drops;
    }
}
