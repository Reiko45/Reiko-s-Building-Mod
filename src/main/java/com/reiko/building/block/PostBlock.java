package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.reiko.building.porch.Posts;
import com.reiko.building.porch.Posts.Place;
import com.reiko.building.porch.Posts.Wood;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A post for decks and porches, which stands wherever in the block it was put. Its foot and head follow from what is below and above it. */
public class PostBlock extends Block implements SimpleWaterloggedBlock {
    public enum Kind implements StringRepresentable {
        /** Rough lumber on a concrete footing, for under a deck. */
        DECK(Wood.TREATED),
        /** A timber with braces up to its beam. */
        CEDAR(Wood.CEDAR),
        /** Boxed in, with a wide foot and head. */
        SQUARE(Wood.WHITE),
        /** Turned, and a little thinner towards the top. */
        ROUND(Wood.WHITE);

        private final Wood wood;

        Kind(Wood wood) {
            this.wood = wood;
        }

        public Wood wood() {
            return wood;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final MapCodec<PostBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            StringRepresentable.fromEnum(Kind::values).fieldOf("kind").forGetter(PostBlock::kind), propertiesCodec()).apply(instance, PostBlock::new));
    public static final EnumProperty<Place> X = EnumProperty.create("x", Place.class);
    public static final EnumProperty<Place> Z = EnumProperty.create("z", Place.class);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    /** As high as a railing, see RailingBlock. */
    private static final double RAILING = 24;

    private final Kind kind;

    public PostBlock(Kind kind, BlockBehaviour.Properties properties) {
        super(properties);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(X, Place.MIDDLE).setValue(Z, Place.MIDDLE).setValue(WATERLOGGED, false));
    }

    public Kind kind() {
        return kind;
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(X, Z, WATERLOGGED);
    }

    /** In line with a post above or below it, otherwise where the block was clicked. */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = defaultBlockState().setValue(WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER);
        Posts.Post line = Posts.at(level, pos.below());
        line = line == null ? Posts.at(level, pos.above()) : line;
        if (line != null) {
            return state.setValue(X, line.x()).setValue(Z, line.z());
        }
        Vec3 local = context.getClickLocation().subtract(Vec3.atLowerCornerOf(pos));
        return state.setValue(X, Place.nearest(local.x)).setValue(Z, Place.nearest(local.z));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    private static VoxelShape around(BlockState state, double half) {
        double x = state.getValue(X).at();
        double z = state.getValue(Z).at();
        return Block.box(x - half, 0, z - half, x + half, 16, z + half);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return around(state, Posts.HALF);
    }

    /** A railing or a panel of lattice beside the post reaches over into its block. */
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = around(state, Posts.HALF);
        for (Direction toward : Direction.Plane.HORIZONTAL) {
            BlockState beside = level.getBlockState(pos.relative(toward));
            boolean railing = beside.getBlock() instanceof RailingBlock;
            if (!railing && !(beside.getBlock() instanceof LatticeBlock)) {
                continue;
            }
            for (Direction side : new Direction[] {toward.getClockWise(), toward.getCounterClockWise()}) {
                double gap = EdgeBlock.has(beside, side) ? Posts.gapTo(level, pos, side, toward.getOpposite()) : -1;
                if (gap > 0) {
                    VoxelShape edge = railing ? RailingBlock.edge(side, 0, RAILING) : LatticeBlock.edge(side);
                    VoxelShape near = StairFrameBlock.slice(toward, 16 - gap, 16, 0, RAILING);
                    shape = Shapes.or(shape, Shapes.join(edge, near, BooleanOp.AND));
                }
            }
        }
        return shape;
    }

    /** Asking a railing for more than its state from here would go back and forth between the two. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return around(state, Posts.HALF);
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getFluidState().isEmpty();
    }

    // ---------------------------------------------------------------- beams that reach far

    /** A beam can be longer than what the game draws anew after a change, so the blocks along it are told. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!old.is(this)) {
            BeamHolder.redraw(level, pos.above());
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        super.onRemove(state, level, pos, now, moved);
        if (!now.is(this)) {
            BeamHolder.redraw(level, pos.above());
        }
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        Place x = state.getValue(X);
        Place z = state.getValue(Z);
        return switch (rotation) {
            case CLOCKWISE_90 -> state.setValue(X, z.mirrored()).setValue(Z, x);
            case CLOCKWISE_180 -> state.setValue(X, x.mirrored()).setValue(Z, z.mirrored());
            case COUNTERCLOCKWISE_90 -> state.setValue(X, z).setValue(Z, x.mirrored());
            default -> state;
        };
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return switch (mirror) {
            case FRONT_BACK -> state.setValue(X, state.getValue(X).mirrored());
            case LEFT_RIGHT -> state.setValue(Z, state.getValue(Z).mirrored());
            default -> state;
        };
    }
}
