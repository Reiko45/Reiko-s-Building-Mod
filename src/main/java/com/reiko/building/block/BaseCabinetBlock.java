package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.CounterLayer;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A cabinet that stands on the floor and takes a countertop. This one has drawers, SinkCabinetBlock has doors. */
public class BaseCabinetBlock extends CabinetBlock {
    public static final MapCodec<BaseCabinetBlock> CODEC = simpleCodec(BaseCabinetBlock::new);
    public static final EnumProperty<CounterLayer> COUNTER = EnumProperty.create("counter", CounterLayer.class);

    /** How far the doors stand out from the wall, and the countertop. */
    public static final double DEPTH = 14;
    public static final double COUNTER_DEPTH = 15;
    /** The bottom of the countertop. */
    public static final double COUNTER_BOTTOM = 14.6;

    private static final List<EnumProperty<?>> SURFACES = List.of(FINISH, COUNTER);
    private static final VoxelShape TOP = box(0, 15, 0, 16, 16, 16);
    private static final Map<Corner, Map<Direction, VoxelShape>> BODIES = new EnumMap<>(Corner.class);
    private static final Map<Corner, Map<Direction, VoxelShape>> COVERED = new EnumMap<>(Corner.class);

    static {
        for (Corner corner : Corner.values()) {
            double[][] body = outline(corner, 0, COUNTER_BOTTOM, DEPTH);
            double[][] top = outline(corner, COUNTER_BOTTOM, 16, COUNTER_DEPTH);
            BODIES.put(corner, shapes(body));
            COVERED.put(corner, shapes(body[0], body[1], top[0], top[1]));
        }
    }

    public BaseCabinetBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(COUNTER, CounterLayer.NONE));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(COUNTER);
    }

    @Override
    public boolean joins(BlockState other) {
        return other.getBlock() instanceof BaseCabinetBlock;
    }

    @Override
    public List<EnumProperty<?>> surfaces() {
        return SURFACES;
    }

    @Nullable
    @Override
    public EnumProperty<?> surfaceFor(BuildLayer layer, BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return layer instanceof CounterLayer ? COUNTER : super.surfaceFor(layer, level, pos, state, face, local);
    }

    @Override
    public EnumProperty<?> surfaceAt(BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return isOnCounter(state, face, local) ? COUNTER : super.surfaceAt(level, pos, state, face, local);
    }

    protected static boolean isOnCounter(BlockState state, Direction face, Vec3 local) {
        return state.getValue(COUNTER) != CounterLayer.NONE && (face == Direction.UP || local.y * 16 > COUNTER_BOTTOM);
    }

    /** A countertop is there to put things on. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return hit.getDirection() == Direction.UP && state.getValue(COUNTER) != CounterLayer.NONE ? InteractionResult.PASS
                : super.useWithoutItem(state, level, pos, player, hit);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(COUNTER) == CounterLayer.NONE ? BODIES : COVERED).get(corner(level, pos, state)).get(state.getValue(FACING));
    }

    /** Lamps, plates and the like stand on a countertop as they would on a full block. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        VoxelShape shape = super.getBlockSupportShape(state, level, pos);
        return state.getValue(COUNTER) == CounterLayer.NONE ? shape : Shapes.or(shape, TOP);
    }
}
