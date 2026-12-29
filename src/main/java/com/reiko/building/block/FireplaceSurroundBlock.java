package com.reiko.building.block;

import com.reiko.building.item.LayerItem;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.HearthLayer;
import com.reiko.building.layer.MantelLayer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What stands in front of a fireplace: a mantel, a hearth on the floor, or both in one block. FACING points into the room. A mantel goes
 * on over several blocks, with legs only at its ends.
 */
public class FireplaceSurroundBlock extends Block implements Assembly {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<MantelLayer> MANTEL = EnumProperty.create("mantel", MantelLayer.class);
    public static final EnumProperty<HearthLayer> HEARTH = EnumProperty.create("hearth", HearthLayer.class);
    /** Whether the mantel goes on to the left and right, seen from the room. */
    public static final BooleanProperty LEFT = FireplaceBlock.LEFT;
    public static final BooleanProperty RIGHT = FireplaceBlock.RIGHT;
    private static final List<EnumProperty<?>> SURFACES = List.of(MANTEL, HEARTH);

    /** The hearth is level with the floor of the fireplace. */
    public static final double THICKNESS = FireplaceBlock.FLOOR;
    /** The legs, the board across them, and the shelf, which is deep enough for a candle in the middle of the block above. */
    public static final double LEG_FROM = 0.4;
    public static final double LEG_TO = 2.6;
    public static final double LEG_DEPTH = 1.5;
    public static final double FRIEZE = 12.4;
    public static final double SHELF = 14.6;
    public static final double SHELF_DEPTH = 7.5;

    private static final Map<BlockState, VoxelShape> SHAPES = new ConcurrentHashMap<>();

    public FireplaceSurroundBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(MANTEL, MantelLayer.NONE).setValue(HEARTH, HearthLayer.NONE)
                .setValue(LEFT, false).setValue(RIGHT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MANTEL, HEARTH, LEFT, RIGHT);
    }

    public static boolean hasMantel(BlockState state) {
        return state.getBlock() instanceof FireplaceSurroundBlock && state.getValue(MANTEL) != MantelLayer.NONE;
    }

    public static boolean hasHearth(BlockState state) {
        return state.getBlock() instanceof FireplaceSurroundBlock && state.getValue(HEARTH) != HearthLayer.NONE;
    }

    // ---------------------------------------------------------------- placing

    /** It belongs to the fireplace behind it if there is one, or else to what stands beside it. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockGetter level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction face = context.getClickedFace();
        Direction facing = face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState beside = level.getBlockState(pos.relative(side));
            if (beside.is(this) && beside.getValue(FACING).getAxis() != side.getAxis()) {
                facing = beside.getValue(FACING);
            }
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState beside = level.getBlockState(pos.relative(side));
            if (beside.getBlock() instanceof FireplaceBlock && beside.getValue(FACING) == side.getOpposite()) {
                facing = side.getOpposite();
            }
        }
        return defaultBlockState().setValue(FACING, facing);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        Direction right = FloorFixtureBlock.across(state.getValue(FACING));
        if (side.getAxis() != right.getAxis()) {
            return state;
        }
        return state.setValue(side == right ? RIGHT : LEFT, hasMantel(state) && hasMantel(neighbor) && neighbor.getValue(FACING) == state.getValue(FACING));
    }

    // ---------------------------------------------------------------- shape

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.computeIfAbsent(state, FireplaceSurroundBlock::shape);
    }

    private static VoxelShape shape(BlockState state) {
        Direction facing = state.getValue(FACING);
        VoxelShape shape = Shapes.empty();
        if (hasMantel(state)) {
            shape = Shapes.or(FloorFixtureBlock.part(facing, 0, SHELF - 1, 0, 16, 16, SHELF_DEPTH), FloorFixtureBlock.part(facing, 0, FRIEZE, 0, 16, SHELF, LEG_DEPTH + 1));
            for (double from : new double[] {LEG_FROM, 16 - LEG_TO}) {
                if (!state.getValue(from < 8 ? LEFT : RIGHT)) {
                    shape = Shapes.or(shape, FloorFixtureBlock.part(facing, from, 0, 0, from + LEG_TO - LEG_FROM, FRIEZE, LEG_DEPTH));
                }
            }
        }
        if (hasHearth(state)) {
            shape = Shapes.or(shape, FloorFixtureBlock.part(facing, 0, 0, 0, 16, THICKNESS, 16));
        }
        return shape.isEmpty() ? Shapes.block() : shape;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(LEFT, state.getValue(RIGHT)).setValue(RIGHT, state.getValue(LEFT));
    }

    @Override
    public SoundType getSoundType(BlockState state, LevelReader level, BlockPos pos, @Nullable Entity entity) {
        return hasMantel(state) ? super.getSoundType(state, level, pos, entity) : SoundType.STONE;
    }

    // ---------------------------------------------------------------- layers

    @Override
    public List<EnumProperty<?>> surfaces() {
        return SURFACES;
    }

    @Override
    public EnumProperty<?> surfaceAt(BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return hasHearth(state) && (!hasMantel(state) || local.y * 16 < THICKNESS + 0.1) ? HEARTH : MANTEL;
    }

    @Nullable
    @Override
    public EnumProperty<?> surfaceFor(BuildLayer layer, BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return layer instanceof MantelLayer ? MANTEL : null;
    }

    /** Once both parts are pried off, nothing is left of it. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!hasMantel(state) && !hasHearth(state)) {
            level.removeBlock(pos, false);
        }
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(2);
        addLayerDrops(state, drops);
        return drops;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player) {
        BuildLayer part = Assembly.get(state, surfaceAt(level, pos, state, Direction.UP, target.getLocation().subtract(Vec3.atLowerCornerOf(pos))));
        while (part.stage() > 1) {
            part = part.afterRemoval();
        }
        Item item = part.stage() == 0 ? null : LayerItem.salvageFor(part);
        return item == null ? ItemStack.EMPTY : new ItemStack(item);
    }
}
