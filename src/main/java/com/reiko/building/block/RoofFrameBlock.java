package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.fireplace.Flue;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.RoofLayer;
import com.reiko.building.layer.SoffitLayer;
import com.reiko.building.roof.RoofShape;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Rafters, decked and roofed in place. To the game they are stairs, which gives them hips and valleys at corners, but
 * they look and feel like a slope. See {@link RoofShape}.
 */
public class RoofFrameBlock extends StairBlock implements Assembly {
    public static final MapCodec<RoofFrameBlock> CODEC = simpleCodec(RoofFrameBlock::new);
    public static final EnumProperty<RoofLayer> COVER = EnumProperty.create("cover", RoofLayer.class);
    public static final EnumProperty<SoffitLayer> SOFFIT = EnumProperty.create("soffit", SoffitLayer.class);

    private static final List<EnumProperty<?>> SURFACES = List.of(COVER, SOFFIT);
    private static final VoxelShape BOTTOM_PANEL = Block.box(0, 0, 0, 16, 2, 16);
    private static final VoxelShape TOP_PANEL = Block.box(0, 14, 0, 16, 16, 16);

    public RoofFrameBlock(BlockBehaviour.Properties properties) {
        super(Blocks.OAK_PLANKS.defaultBlockState(), properties);
        registerDefaultState(defaultBlockState().setValue(COVER, RoofLayer.RAFTERS).setValue(SOFFIT, SoffitLayer.NONE));
    }

    @Override
    public MapCodec<? extends StairBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(COVER, SOFFIT);
    }

    /** Against the side of another roof block it goes on the same way up, wherever on the slope that was clicked. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        Direction toward = context.getClickedFace().getOpposite();
        BlockPos beside = context.getClickedPos().relative(toward);
        BlockState neighbor = context.getLevel().getBlockState(beside);
        if (state == null || toward.getAxis() == Direction.Axis.Y || !(neighbor.getBlock() instanceof RoofFrameBlock)) {
            return state;
        }
        return state.setValue(HALF, neighbor.getValue(HALF)).updateShape(toward, neighbor, context.getLevel(), context.getClickedPos(), beside);
    }

    @Override
    public List<EnumProperty<?>> surfaces() {
        return SURFACES;
    }

    /** What the pry bar takes off: from below or behind, the soffit goes first. */
    @Override
    public EnumProperty<?> surfaceAt(BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return isUnderside(level, pos, state, face, local) && state.getValue(SOFFIT) != SoffitLayer.NONE ? SOFFIT : COVER;
    }

    /** Roofing goes on from any side, as rafters are hard to reach from above. A soffit only goes on from below or behind. */
    @Override
    public EnumProperty<?> surfaceFor(BuildLayer layer, BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return layer instanceof SoffitLayer && isUnderside(level, pos, state, face, local) ? SOFFIT : COVER;
    }

    private static boolean isUnderside(BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        if (face.getAxis() == Direction.Axis.Y) {
            return face == (state.getValue(HALF) == Half.BOTTOM ? Direction.DOWN : Direction.UP);
        }
        return face == RoofShape.slopeAt(RoofShape.slopes(level, pos, state), local.x * 16, local.z * 16);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return RoofShape.of(level, pos, state).steps(state.getValue(HALF) == Half.TOP);
    }

    /** Lanterns and the like hang from a roof whatever its underside looks like. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return RoofShape.cover(state);
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        if (state.getValue(COVER) != RoofLayer.RAFTERS) {
            return RoofShape.cover(state);
        }
        if (state.getValue(SOFFIT) == SoffitLayer.NONE) {
            return Shapes.empty();
        }
        return state.getValue(HALF) == Half.BOTTOM ? BOTTOM_PANEL : TOP_PANEL;
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(COVER) == RoofLayer.RAFTERS ? Shapes.empty() : super.getVisualShape(state, level, pos, context);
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
