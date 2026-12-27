package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.fixture.PlumbedBlockEntity;
import com.reiko.building.fixture.SeatEntity;
import com.reiko.building.plumbing.Taps;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A toilet. Its tank fills from the pipe and empties with a flush. Use the tank to flush, the lid to open it and the seat to sit down. */
public class ToiletBlock extends FloorFixtureBlock {
    public static final MapCodec<ToiletBlock> CODEC = simpleCodec(ToiletBlock::new);
    /** Whether the lid is up. */
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    public static final BooleanProperty FLUSHING = BooleanProperty.create("flushing");

    /** What one flush takes. */
    public static final int FLUSH = 500;
    private static final int FLUSH_TICKS = 50;
    /** How far the tank stands out from the wall, and how high the seat is. */
    private static final double TANK = 5.2;
    private static final double SEAT = 8.2;

    private static final double[] BOWL = {4, 0, 3, 12, 7.6, 15};
    private static final double[] TANK_BOX = {2.4, 7, 0, 13.6, 15.6, TANK};
    private static final Map<Boolean, Map<Direction, VoxelShape>> SHAPES = Map.of(
            false, shapes(BOWL, TANK_BOX, new double[] {3.6, 7.6, TANK, 12.4, 8.8, 15.4}),
            true, shapes(BOWL, TANK_BOX, new double[] {3.6, 7.6, TANK, 12.4, SEAT, 15.4}));

    public ToiletBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(OPEN, false).setValue(FLUSHING, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(OPEN, FLUSHING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(OPEN)).get(state.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        Vec3 place = onFixture(state, pos, hit.getLocation());
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (place.z < TANK + 0.1 && place.y > SEAT + 0.6) {
            flush(state, (ServerLevel) level, pos, player);
        } else if (state.getValue(OPEN) && !player.isSecondaryUseActive()) {
            SeatEntity.sit(level, pos, inWorld(state, pos, 8, SEAT, 9), state.getValue(FACING), player);
        } else {
            level.setBlockAndUpdate(pos, state.cycle(OPEN));
            level.playSound(null, pos, SoundEvents.CALCITE_HIT, SoundSource.BLOCKS, 0.6F, state.getValue(OPEN) ? 0.9F : 1.2F);
        }
        return InteractionResult.CONSUME;
    }

    private static void flush(BlockState state, ServerLevel level, BlockPos pos, Player player) {
        if (state.getValue(FLUSHING) || !(level.getBlockEntity(pos) instanceof PlumbedBlockEntity tank)) {
            return;
        }
        level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3F, 0.8F);
        if (!tank.line().use(FLUSH)) {
            Taps.tell(player, tank.line().isEmpty() ? "no_water" : "tank_filling");
            return;
        }
        level.setBlockAndUpdate(pos, state.setValue(FLUSHING, true));
        level.scheduleTick(pos, state.getBlock(), FLUSH_TICKS);
        level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, SoundSource.BLOCKS, 0.7F, 1.3F);
        level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.5F, 0.7F);
        if (state.getValue(OPEN)) {
            Vec3 bowl = inWorld(state, pos, 8, 6, 9.3);
            level.sendParticles(ParticleTypes.SPLASH, bowl.x, bowl.y, bowl.z, 14, 0.08, 0.02, 0.1, 0);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.setBlockAndUpdate(pos, state.setValue(FLUSHING, false));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PlumbedBlockEntity(pos, state);
    }
}
