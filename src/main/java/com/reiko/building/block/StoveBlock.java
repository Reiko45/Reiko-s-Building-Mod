package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.fixture.StoveBlockEntity;
import com.reiko.building.registry.ModBlockEntities;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * An electric stove with a glass top, as high as a countertop. Food used on a burner goes into a pan, the knobs on the
 * front turn the burners on and off, and everything below them opens the oven.
 */
public class StoveBlock extends StorageApplianceBlock {
    public static final MapCodec<StoveBlock> CODEC = simpleCodec(StoveBlock::new);
    /** Whether the oven is baking. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    /** How far the top stands out from the wall, like a countertop. */
    public static final double DEPTH = 15;
    /** The bottom of the panel with the knobs. */
    public static final double PANEL = 12.9;
    /** Where the burners are, from the left and from the wall. */
    public static final double[][] BURNERS = {{4.3, 4.4}, {4.3, 10.7}, {11.7, 4.4}, {11.7, 10.7}};
    /** Which burner each knob belongs to, from left to right, and where the knobs are. */
    public static final int[] KNOBS = {1, 0, 2, 3};
    public static final double[] KNOBS_AT = {2, 4.4, 11.6, 14};

    private static final Map<Direction, VoxelShape> SHAPES = shapes(new double[] {0, 0, 0, 16, 15.2, 14.4}, new double[] {0, 15.2, 0, 16, 16, DEPTH});
    private static final VoxelShape TOP = box(0, 15, 0, 16, 16, 16);

    public StoveBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    /** Pots, lamps and the like stand on it as they would on a full block. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.or(super.getBlockSupportShape(state, level, pos), TOP);
    }

    private static int burnerAt(Vec3 place) {
        return (place.x < 8 ? 0 : 2) + (place.z < DEPTH / 2 ? 0 : 1);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (hit.getDirection() != Direction.UP || !StoveBlockEntity.canFry(stack, level)) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        int burner = burnerAt(onFixture(state, pos, hit.getLocation()));
        if (!(level.getBlockEntity(pos) instanceof StoveBlockEntity stove)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        ItemStack food = stove.getItem(StoveBlockEntity.PANS + burner);
        if (!food.isEmpty()) {
            // What is done comes off first. What is still raw stays, and what the player holds is not eaten by accident.
            return StoveBlockEntity.canFry(food, level) ? ItemInteractionResult.CONSUME : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide) {
            stove.startFrying(burner, stack, player);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof StoveBlockEntity stove)) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        Vec3 place = onFixture(state, pos, hit.getLocation());
        if (hit.getDirection() == Direction.UP) {
            int burner = burnerAt(place);
            if (!stove.takeFood(burner, player)) {
                stove.turn(burner, player);
            }
            return InteractionResult.CONSUME;
        }
        if (hit.getDirection() == state.getValue(FACING) && place.y > PANEL) {
            for (int knob = 0; knob < KNOBS.length; knob++) {
                if (Math.abs(place.x - KNOBS_AT[knob]) < 1.2) {
                    stove.turn(KNOBS[knob], player);
                    return InteractionResult.CONSUME;
                }
            }
        }
        player.openMenu(stove);
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!newState.is(this) && level.getBlockEntity(pos) instanceof StoveBlockEntity stove) {
            stove.dropExperience(Vec3.atCenterOf(pos));
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** A burner that is on hurts whoever steps on it. */
    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (!level.isClientSide && state.getValue(POWERED) && entity instanceof LivingEntity && !entity.isSteppingCarefully()
                && level.getBlockEntity(pos) instanceof StoveBlockEntity stove && stove.isHot(burnerAt(onFixture(state, pos, entity.position())))) {
            entity.hurt(level.damageSources().hotFloor(), 1);
        }
        super.stepOn(level, pos, state, entity);
    }

    /** Steam and sizzling from the pans. The fan of a hood takes the steam away. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(POWERED) || !(level.getBlockEntity(pos) instanceof StoveBlockEntity stove)) {
            return;
        }
        boolean clear = RangeHoodBlock.clearsAir(level, pos);
        for (int burner = 0; burner < BURNERS.length; burner++) {
            if (stove.isHot(burner) && !stove.getItem(StoveBlockEntity.PANS + burner).isEmpty()) {
                Vec3 pan = inWorld(state, pos, BURNERS[burner][0], 17.6, BURNERS[burner][1]);
                if (!clear) {
                    level.addParticle(ParticleTypes.WHITE_SMOKE, pan.x + 0.1 * (random.nextDouble() - 0.5), pan.y, pan.z + 0.1 * (random.nextDouble() - 0.5), 0, 0.01, 0);
                }
                if (random.nextInt(4) == 0) {
                    level.playLocalSound(pan.x, pan.y, pan.z, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.4F, 1.6F + random.nextFloat() * 0.3F, false);
                }
            }
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new StoveBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : ModBlockEntities.ticker(type, ModBlockEntities.STOVE.get(), StoveBlockEntity::tick);
    }
}
