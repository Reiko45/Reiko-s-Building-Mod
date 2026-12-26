package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.reiko.building.BuildingMod;
import com.reiko.building.plumbing.WaterFixtureBlockEntity;
import com.reiko.building.registry.ModBlockEntities;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** A faucet or shower head. It runs on the water that a pipe in the wall behind it brings. */
public class WaterFixtureBlock extends WallMountedBlock implements EntityBlock {
    public static final BooleanProperty RUNNING = BooleanProperty.create("running");
    private static final int BOTTLE = 250;
    /** Per tick. */
    private static final int SHOWER_DROPS = 6;
    /** How far from the middle of a shower head its water comes out. */
    private static final double NOZZLES = 0.14;

    public enum Kind implements StringRepresentable {
        FAUCET(box(3.5, 5, 7, 12.5, 9, 16)),
        SHOWER_HEAD(Shapes.or(box(5, 9.5, 5, 11, 15, 16), box(6, 1.5, 13.5, 10, 6, 16)));

        private static final StringRepresentable.EnumCodec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        private final VoxelShape shape;

        Kind(VoxelShape shape) {
            this.shape = shape;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final MapCodec<WaterFixtureBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Kind.CODEC.fieldOf("kind").forGetter(block -> block.kind),
            propertiesCodec()
    ).apply(instance, WaterFixtureBlock::new));

    private final Kind kind;

    public WaterFixtureBlock(Kind kind, BlockBehaviour.Properties properties) {
        super(kind.shape, properties);
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(RUNNING, false));
    }

    public Kind kind() {
        return kind;
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(RUNNING);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof WaterFixtureBlockEntity fixture && !level.isClientSide) {
            boolean run = !state.getValue(RUNNING);
            if (run && !fixture.hasWater()) {
                player.displayClientMessage(Component.translatable("message." + BuildingMod.MODID + ".no_water"), true);
            } else {
                level.setBlockAndUpdate(pos, state.setValue(RUNNING, run));
            }
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3F, 0.8F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Fills bottles and anything that takes a bucket of water. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        boolean isBottle = stack.is(Items.GLASS_BOTTLE);
        if (kind != Kind.FAUCET || !(level.getBlockEntity(pos) instanceof WaterFixtureBlockEntity fixture)
                || !isBottle && FluidUtil.getFluidHandler(stack.copyWithCount(1)).isEmpty()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            boolean filled = isBottle ? fillBottle(stack, level, pos, player, hand, fixture)
                    : FluidUtil.interactWithFluidHandler(player, hand, fixture.spout());
            if (!filled) {
                player.displayClientMessage(Component.translatable("message." + BuildingMod.MODID + ".not_enough_water"), true);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static boolean fillBottle(ItemStack stack, Level level, BlockPos pos, Player player, InteractionHand hand, WaterFixtureBlockEntity fixture) {
        if (fixture.spout().drain(BOTTLE, IFluidHandler.FluidAction.SIMULATE).getAmount() < BOTTLE) {
            return false;
        }
        fixture.spout().drain(BOTTLE, IFluidHandler.FluidAction.EXECUTE);
        player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, PotionContents.createItemStack(Items.POTION, Potions.WATER)));
        level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1, 1);
        return true;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new WaterFixtureBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) {
            return state.getValue(RUNNING) ? (world, pos, running, blockEntity) -> showWater(world, pos, running) : null;
        }
        return ModBlockEntities.ticker(type, ModBlockEntities.WATER_FIXTURE.get(), WaterFixtureBlockEntity::tick);
    }

    private void showWater(Level level, BlockPos pos, BlockState state) {
        RandomSource random = level.random;
        boolean isShower = kind == Kind.SHOWER_HEAD;
        // The spout hangs in front of the wall.
        Vec3 spout = Vec3.atLowerCornerWithOffset(pos, 0.5, isShower ? 0.5 : 0.1, 0.5);
        if (isShower) {
            for (int drop = 0; drop < SHOWER_DROPS; drop++) {
                // Drops that all start at one height would fall in layers, with gaps in between. The spray widens a little on its way down.
                double fallen = random.nextDouble() * 0.45;
                double reach = NOZZLES + fallen * 0.2;
                level.addParticle(ParticleTypes.FALLING_WATER, spout.x + Mth.nextDouble(random, -reach, reach), spout.y - fallen,
                        spout.z + Mth.nextDouble(random, -reach, reach), 0, 0, 0);
            }
        } else if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.SPLASH, spout.x, spout.y - 0.1, spout.z, 0, 0, 0);
        }
        if (level.getGameTime() % 24 == 0) {
            level.playLocalSound(pos, isShower ? SoundEvents.WEATHER_RAIN : SoundEvents.WATER_AMBIENT, SoundSource.BLOCKS,
                    isShower ? 0.12F : 0.2F, isShower ? 1.4F : 1.6F, false);
        }
    }
}
