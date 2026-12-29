package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.fireplace.Flue;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.FloorLayer;
import com.reiko.building.layer.SkirtLayer;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Deck joists with decking right on them. The boards around the outside, the beam over the posts and the piers of a deck that lies
 * low over the ground follow from the blocks around it.
 */
public class DeckFrameBlock extends Block implements Assembly, BeamHolder {
    public static final MapCodec<DeckFrameBlock> CODEC = simpleCodec(DeckFrameBlock::new);
    /** The direction the joists run. The boards lie across them. */
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final EnumProperty<FloorLayer> DECKING = EnumProperty.create("decking", FloorLayer.class, layer -> layer == FloorLayer.NONE || layer.isDecking());
    public static final EnumProperty<SkirtLayer> SKIRT = EnumProperty.create("skirt", SkirtLayer.class);

    /** How far the framing is above the bottom of the block. Posts and beams have that much room. */
    public static final double CLEAR = 5;

    private static final List<EnumProperty<?>> SURFACES = List.of(DECKING, SKIRT);
    private static final VoxelShape SHAPE = Block.box(0, CLEAR, 0, 16, 16, 16);
    private static final VoxelShape TOP = Block.box(0, 15, 0, 16, 16, 16);

    public DeckFrameBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z).setValue(DECKING, FloorLayer.NONE).setValue(SKIRT, SkirtLayer.NONE));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, DECKING, SKIRT);
    }

    /** Whether it lies right over the ground, with only its piers in between. */
    public static boolean isOverGround(BlockGetter level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    public List<EnumProperty<?>> surfaces() {
        return SURFACES;
    }

    /** The lattice is at the foot of the sides, and everything above it belongs to the decking. */
    @Override
    public EnumProperty<?> surfaceAt(BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return face.getAxis().isHorizontal() && state.getValue(SKIRT) != SkirtLayer.NONE ? SKIRT : DECKING;
    }

    @Override
    public EnumProperty<?> surfaceFor(BuildLayer layer, BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return layer instanceof SkirtLayer ? SKIRT : DECKING;
    }

    /** Goes on with the deck beside it. A new one runs its joists away from the wall. */
    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockState against = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
        if (against.is(this)) {
            return defaultBlockState().setValue(AXIS, against.getValue(AXIS));
        }
        return defaultBlockState().setValue(AXIS, face.getAxis().isHorizontal() ? face.getAxis() : context.getHorizontalDirection().getAxis());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Only the decking blocks light and hides what lies on it. */
    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(DECKING) == FloorLayer.NONE ? Shapes.empty() : TOP;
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
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1;
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int data) {
        return BeamHolder.drawAgain(state, level, pos);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90 ? state.cycle(AXIS) : state;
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
