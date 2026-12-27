package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.layer.CounterLayer;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A cabinet that hangs on the wall, with doors of wood or glass. */
public class WallCabinetBlock extends CabinetBlock {
    public static final MapCodec<WallCabinetBlock> CODEC = simpleCodec(WallCabinetBlock::new);
    /** Right above a countertop or stove it is shorter, to leave room to work under it. */
    public static final BooleanProperty RAISED = BooleanProperty.create("raised");

    /** How far the doors stand out from the wall. */
    public static final double DEPTH = 7.6;
    /** The bottom of a raised one. */
    public static final double RAISED_BOTTOM = 7;

    private static final List<EnumProperty<?>> SURFACES = List.of(FINISH);
    private static final Map<Corner, Map<Direction, VoxelShape>> FULL = hanging(0);
    private static final Map<Corner, Map<Direction, VoxelShape>> SHORT = hanging(RAISED_BOTTOM);

    public WallCabinetBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(RAISED, false));
    }

    private static Map<Corner, Map<Direction, VoxelShape>> hanging(double bottom) {
        Map<Corner, Map<Direction, VoxelShape>> shapes = new EnumMap<>(Corner.class);
        for (Corner corner : Corner.values()) {
            shapes.put(corner, shapes(outline(corner, bottom, 16, DEPTH)));
        }
        return shapes;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(RAISED);
    }

    @Override
    public boolean joins(BlockState other) {
        return other.getBlock() instanceof WallCabinetBlock;
    }

    @Override
    public List<EnumProperty<?>> surfaces() {
        return SURFACES;
    }

    private static boolean isOverCounter(BlockState below) {
        return below.getBlock() instanceof StoveBlock || below.getBlock() instanceof BaseCabinetBlock && below.getValue(BaseCabinetBlock.COUNTER) != CounterLayer.NONE;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(RAISED, isOverCounter(context.getLevel().getBlockState(context.getClickedPos().below())));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return side == Direction.DOWN ? state.setValue(RAISED, isOverCounter(neighbor)) : state;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(RAISED) ? SHORT : FULL).get(corner(level, pos, state)).get(state.getValue(FACING));
    }
}
