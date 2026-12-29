package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.fireplace.Flue;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.RoofLayer;
import com.reiko.building.layer.SoffitLayer;
import com.reiko.building.porch.Pitch;
import com.reiko.building.porch.PorchRoofs;
import com.reiko.building.porch.Posts;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Rafters of a low roof, which rises only a little from block to block. It takes the same materials as a steep one. See {@link PorchRoofs}. */
public class PorchRoofBlock extends Block implements Assembly, BeamHolder {
    public static final MapCodec<PorchRoofBlock> CODEC = simpleCodec(PorchRoofBlock::new);
    /** The way the roof rises. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Pitch> PITCH = EnumProperty.create("pitch", Pitch.class);
    /** Which part of the block the roof is in, from the bottom. A steep one has only the first four. */
    public static final IntegerProperty STEP = IntegerProperty.create("step", 0, Pitch.GENTLE.rows() - 1);
    public static final EnumProperty<RoofLayer> COVER = RoofFrameBlock.COVER;
    public static final EnumProperty<SoffitLayer> SOFFIT = RoofFrameBlock.SOFFIT;

    private static final List<EnumProperty<?>> SURFACES = List.of(COVER, SOFFIT);
    private static final VoxelShape TOP = Block.box(0, 15, 0, 16, 16, 16);
    private static final VoxelShape SUPPORT = Block.box(0, 0, 0, 16, 1, 16);

    public PorchRoofBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PITCH, Pitch.STEEP).setValue(STEP, 1).setValue(COVER, RoofLayer.RAFTERS).setValue(SOFFIT, SoffitLayer.NONE));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PITCH, STEP, COVER, SOFFIT);
    }

    @Override
    public List<EnumProperty<?>> surfaces() {
        return SURFACES;
    }

    @Override
    public EnumProperty<?> surfaceAt(BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return face == Direction.DOWN && state.getValue(SOFFIT) != SoffitLayer.NONE ? SOFFIT : COVER;
    }

    /** Roofing goes on from any side, as rafters are hard to reach from above. */
    @Override
    public EnumProperty<?> surfaceFor(BuildLayer layer, BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return layer instanceof SoffitLayer ? SOFFIT : COVER;
    }

    /** Rises like the roof beside it, towards the wall it was put on, or away from the outer edge of the post below it. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockGetter level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Direction face = context.getClickedFace();
        BlockState against = level.getBlockState(pos.relative(face.getOpposite()));
        Direction facing = context.getHorizontalDirection();
        if (against.is(this)) {
            facing = against.getValue(FACING);
        } else if (face.getAxis().isHorizontal()) {
            facing = face.getOpposite();
        } else {
            Posts.Post post = Posts.at(level, pos.below());
            for (Direction uphill : Direction.Plane.HORIZONTAL) {
                boolean outside = post != null && post.on(uphill.getAxis()).along(uphill) == Posts.Place.LOW.at();
                facing = outside && !(post.on(facing.getAxis()).along(facing) == Posts.Place.LOW.at()) ? uphill : facing;
            }
        }
        return PorchRoofs.fitted(level, pos, defaultBlockState(), facing);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return PorchRoofs.steps(PorchRoofs.slopes(level, pos, state), state);
    }

    /** Lanterns and the like hang from it whatever its underside looks like. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return SUPPORT;
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(COVER) == RoofLayer.RAFTERS && state.getValue(SOFFIT) == SoffitLayer.NONE ? Shapes.empty() : TOP;
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    /** The roofing stops the light, through the shape above. Light is worked out on another thread, which must not look at the neighbors. */
    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1;
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int data) {
        return BeamHolder.drawAgain(state, level, pos);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    /** It makes room for a chimney. */
    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return Flue.makesRoomFor(context) || super.canBeReplaced(state, context);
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
