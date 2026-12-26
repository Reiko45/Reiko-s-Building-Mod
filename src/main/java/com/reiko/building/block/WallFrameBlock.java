package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.reiko.building.layer.ExteriorLayer;
import com.reiko.building.layer.Insulation;
import com.reiko.building.layer.InteriorLayer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A stud wall. FACING points outdoors. Four kinds share this class because each needs different
 * coverings: one property per covered side would multiply into far too many block states.
 */
public class WallFrameBlock extends Block implements Assembly {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<InteriorLayer> INTERIOR = EnumProperty.create("interior", InteriorLayer.class);
    public static final EnumProperty<ExteriorLayer> EXTERIOR = EnumProperty.create("exterior", ExteriorLayer.class);
    /** The second room side of a partition, on the FACING side. */
    public static final EnumProperty<InteriorLayer> OPPOSITE = EnumProperty.create("opposite", InteriorLayer.class);

    public enum Kind implements StringRepresentable {
        /** Weather side at FACING, room side behind it. */
        EXTERIOR_WALL,
        /** Room on both sides. */
        PARTITION,
        /** Weather sides at FACING and clockwise of it; the other two sides meet walls. */
        OUTSIDE_CORNER,
        /** Room sides at FACING and clockwise of it; the other two sides meet walls. */
        INSIDE_CORNER;

        public static final StringRepresentable.EnumCodec<Kind> CODEC = StringRepresentable.fromEnum(Kind::values);

        /** Looked up on demand: reading the outer class's properties while the enum loads would be circular. */
        private List<EnumProperty<?>> surfaces() {
            return switch (this) {
                case EXTERIOR_WALL -> List.of(EXTERIOR, INTERIOR);
                case PARTITION -> List.of(OPPOSITE, INTERIOR);
                case OUTSIDE_CORNER -> List.of(EXTERIOR);
                case INSIDE_CORNER -> List.of(INTERIOR);
            };
        }

        public boolean isCorner() {
            return this == OUTSIDE_CORNER || this == INSIDE_CORNER;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final MapCodec<WallFrameBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Kind.CODEC.fieldOf("kind").forGetter(block -> block.kind),
            propertiesCodec()
    ).apply(instance, WallFrameBlock::create));

    /** Block's constructor builds the state definition before the kind field can be assigned. */
    private static final ThreadLocal<Kind> CONSTRUCTING = new ThreadLocal<>();

    private static final VoxelShape[] SIDES = {
            Block.box(0, 0, 14, 16, 16, 16), // south
            Block.box(0, 0, 0, 2, 16, 16),   // west
            Block.box(0, 0, 0, 16, 16, 2),   // north
            Block.box(14, 0, 0, 16, 16, 16)  // east
    };

    private final Kind kind;
    private final List<EnumProperty<?>> surfaces;

    public static WallFrameBlock create(Kind kind, BlockBehaviour.Properties properties) {
        CONSTRUCTING.set(kind);
        try {
            return new WallFrameBlock(kind, properties);
        } finally {
            CONSTRUCTING.remove();
        }
    }

    private WallFrameBlock(Kind kind, BlockBehaviour.Properties properties) {
        super(properties);
        this.kind = kind;
        this.surfaces = kind.surfaces();
        BlockState state = stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(INSULATION, Insulation.NONE);
        for (EnumProperty<?> surface : surfaces) {
            state = Assembly.with(state, surface, Assembly.get(state, surface).atStage(0));
        }
        registerDefaultState(state);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, INSULATION);
        for (EnumProperty<?> surface : CONSTRUCTING.get().surfaces()) {
            builder.add(surface);
        }
    }

    public Kind kind() {
        return kind;
    }

    @Override
    public List<EnumProperty<?>> surfaces() {
        return surfaces;
    }

    @Override
    public EnumProperty<?> surfaceAt(BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        Direction facing = state.getValue(FACING);
        if (kind.isCorner()) {
            return face == facing || face == facing.getClockWise() ? surfaces.get(0) : null;
        }
        boolean front;
        if (face.getAxis() == facing.getAxis()) {
            front = face == facing;
        } else {
            // Top, bottom or end of the wall: use whichever half was clicked.
            double along = facing.getAxis() == Direction.Axis.X ? local.x : local.z;
            front = (along > 0.5) == (facing.getAxisDirection() == Direction.AxisDirection.POSITIVE);
        }
        return surfaces.get(front ? 0 : 1);
    }

    /** The two uncovered sides of a corner always leave a way in. */
    @Override
    public boolean isCavityOpen(BlockState state) {
        return kind.isCorner() || Assembly.super.isCavityOpen(state);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction towardPlayer = context.getHorizontalDirection().getOpposite();
        if (!kind.isCorner()) {
            return defaultBlockState().setValue(FACING, towardPlayer);
        }
        // Both covered sides of a corner should face the player, so look at the diagonal.
        float yaw = context.getRotation() * ((float) Math.PI / 180F);
        Direction eastWest = -Math.sin(yaw) > 0 ? Direction.WEST : Direction.EAST;
        Direction northSouth = Math.cos(yaw) > 0 ? Direction.NORTH : Direction.SOUTH;
        return defaultBlockState().setValue(FACING, eastWest.getClockWise() == northSouth ? eastWest : northSouth);
    }

    /** Whether anything is mounted on a side of the frame. */
    public boolean covers(BlockState state, Direction side) {
        EnumProperty<?> surface;
        Direction facing = state.getValue(FACING);
        if (kind.isCorner()) {
            surface = side == facing || side == facing.getClockWise() ? surfaces.get(0) : null;
        } else {
            surface = side == facing ? surfaces.get(0) : side == facing.getOpposite() ? surfaces.get(1) : null;
        }
        return surface != null && Assembly.get(state, surface).stage() > 0;
    }

    /** Only installed coverings block light and hide neighbours, so a bare frame can be seen through. */
    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        VoxelShape shape = Shapes.empty();
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (covers(state, side)) {
                shape = Shapes.or(shape, SIDES[side.get2DDataValue()]);
            }
        }
        return shape;
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        if (!drops.isEmpty()) {
            addLayerDrops(state, drops);
        }
        return drops;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        Direction mirrored = mirror.mirror(state.getValue(FACING));
        // Mirroring a corner swaps its two sides, so the clockwise one becomes the reference.
        return state.setValue(FACING, kind.isCorner() && mirror != Mirror.NONE ? mirrored.getCounterClockWise() : mirrored);
    }
}
