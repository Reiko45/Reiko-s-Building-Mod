package com.reiko.building.block;

import com.reiko.building.fireplace.Flue;
import com.reiko.building.item.LayerItem;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.ChimneyCap;
import com.reiko.building.layer.MasonryFinish;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A chimney, laid around a clay flue. It ends in a crown with the flue sticking out, or slopes up to the part of it that goes on
 * higher. Which of these it is goes by the blocks around it, but is kept in the state, so that its shape never has to ask them.
 */
public class ChimneyBlock extends Block implements Assembly {
    public static final EnumProperty<MasonryFinish> FINISH = EnumProperty.create("finish", MasonryFinish.class);
    public static final EnumProperty<ChimneyCap> CAP = EnumProperty.create("cap", ChimneyCap.class);
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    private static final List<EnumProperty<?>> SURFACES = List.of(FINISH, CAP);

    /** The top of the masonry and of the crown, and how far the flue is from the sides. */
    public static final double TOP = 8;
    public static final double CROWN = 9;
    public static final double FLUE = 4.5;
    /** A shoulder rises from this height to that of the block, in as many steps to walk on. */
    public static final double SHOULDER = 4;
    private static final int STEPS = 4;

    /** Where a chimney ends, or which way its shoulder rises. */
    public enum Part implements StringRepresentable {
        SHAFT, TOP, NORTH, EAST, SOUTH, WEST;

        static Part toward(Direction side) {
            return switch (side) {
                case NORTH -> NORTH;
                case EAST -> EAST;
                case SOUTH -> SOUTH;
                default -> WEST;
            };
        }

        /** The way a shoulder rises, or null for anything else. */
        @Nullable
        public Direction uphill() {
            return switch (this) {
                case NORTH -> Direction.NORTH;
                case EAST -> Direction.EAST;
                case SOUTH -> Direction.SOUTH;
                case WEST -> Direction.WEST;
                default -> null;
            };
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final Map<Part, VoxelShape> SHAPES = new EnumMap<>(Part.class);

    static {
        SHAPES.put(Part.SHAFT, Shapes.block());
        SHAPES.put(Part.TOP, Shapes.or(box(0, 0, 0, 16, CROWN, 16), box(FLUE, CROWN, FLUE, 16 - FLUE, 16, 16 - FLUE)));
        for (Direction side : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = Shapes.empty();
            for (int i = 0; i < STEPS; i++) {
                double from = 16.0 * i / STEPS;
                double top = SHOULDER + (16 - SHOULDER) * (i + 1) / STEPS;
                shape = Shapes.or(shape, switch (side) {
                    case SOUTH -> box(0, 0, from, 16, top, 16);
                    case NORTH -> box(0, 0, 0, 16, top, 16 - from);
                    case EAST -> box(from, 0, 0, 16, top, 16);
                    default -> box(0, 0, 0, 16 - from, top, 16);
                });
            }
            SHAPES.put(Part.toward(side), shape);
        }
    }

    public ChimneyBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FINISH, MasonryFinish.BARE).setValue(CAP, ChimneyCap.NONE).setValue(PART, Part.TOP));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FINISH, CAP, PART);
    }

    // ---------------------------------------------------------------- where it ends

    private static Part part(BlockGetter level, BlockPos pos) {
        BlockPos over = pos.above();
        BlockState above = level.getBlockState(over);
        if (Flue.isMasonry(above) || above.isFaceSturdy(level, over, Direction.DOWN)) {
            return Part.SHAFT;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(side)).getBlock() instanceof ChimneyBlock && level.getBlockState(over.relative(side)).getBlock() instanceof ChimneyBlock) {
                return Part.toward(side);
            }
        }
        return Part.TOP;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(PART, part(context.getLevel(), context.getClickedPos()));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return state.setValue(PART, part(level, pos));
    }

    /** A shoulder also goes by the block above the one beside it, which it would not hear about otherwise. */
    @Override
    protected void updateIndirectNeighbourShapes(BlockState state, LevelAccessor level, BlockPos pos, int flags, int recursion) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos lower = pos.below().relative(side);
            if (level.getBlockState(lower).getBlock() instanceof ChimneyBlock) {
                level.neighborShapeChanged(side.getOpposite(), level.getBlockState(pos.below()), lower, pos.below(), flags, recursion);
            }
        }
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(PART));
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return state.getValue(PART) != Part.SHAFT;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        Direction uphill = state.getValue(PART).uphill();
        return uphill == null ? state : state.setValue(PART, Part.toward(rotation.rotate(uphill)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        Direction uphill = state.getValue(PART).uphill();
        return uphill == null ? state : state.setValue(PART, Part.toward(mirror.mirror(uphill)));
    }

    // ---------------------------------------------------------------- layers

    @Override
    public List<EnumProperty<?>> surfaces() {
        return SURFACES;
    }

    @Override
    public EnumProperty<?> surfaceAt(BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return hasCap(state) && local.y * 16 > CROWN - 0.1 ? CAP : FINISH;
    }

    @Nullable
    @Override
    public EnumProperty<?> surfaceFor(BuildLayer layer, BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return layer instanceof MasonryFinish ? FINISH : layer instanceof ChimneyCap ? CAP : null;
    }

    /** The cap stays where it is if something is built on top of it, but it can't be seen there. */
    public static boolean hasCap(BlockState state) {
        return state.getValue(CAP) != ChimneyCap.NONE && state.getValue(PART) == Part.TOP;
    }

    @Nullable
    @Override
    public Component obstacleTo(BuildLayer layer, BlockState state) {
        return layer instanceof ChimneyCap && state.getValue(PART) != Part.TOP ? LayerItem.message("not_chimney_top") : paintObstacle(layer, state);
    }

    @Nullable
    static Component paintObstacle(BuildLayer layer, BlockState state) {
        MasonryFinish finish = state.getValue(FINISH);
        return layer instanceof MasonryFinish && layer.isPaint() && (finish == MasonryFinish.STONE_VENEER || finish == MasonryFinish.STUCCO)
                ? LayerItem.message("paint_needs_brick") : null;
    }

    /** A finish goes on up the chimney, so that nobody has to climb the roof for it, and a cap goes straight to the top. */
    @Override
    public BlockPos targetOf(BuildLayer layer, BlockGetter level, BlockPos pos, BlockState state) {
        return chimneyTarget(layer, level, pos, state);
    }

    static BlockPos chimneyTarget(BuildLayer layer, BlockGetter level, BlockPos pos, BlockState state) {
        if (layer instanceof ChimneyCap) {
            BlockPos top = Flue.above(level, pos).below();
            return level.getBlockState(top).getBlock() instanceof ChimneyBlock ? top : pos;
        }
        return layer == state.getValue(FINISH) ? Flue.unfinished(level, pos, layer) : pos;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        if (!drops.isEmpty()) {
            addLayerDrops(state, drops);
        }
        return drops;
    }
}
