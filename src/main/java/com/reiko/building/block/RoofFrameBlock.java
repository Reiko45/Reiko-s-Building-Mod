package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.RoofLayer;
import com.reiko.building.layer.SoffitLayer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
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

/** Rafters, decked and roofed in place. Being stairs, they form hips and valleys at corners by themselves. */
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

    @Override
    public List<EnumProperty<?>> surfaces() {
        return SURFACES;
    }

    /** What the pry bar takes off: from below or behind, the soffit goes first. */
    @Override
    public EnumProperty<?> surfaceAt(BlockState state, Direction face, Vec3 local) {
        return isUnderside(state, face) && state.getValue(SOFFIT) != SoffitLayer.NONE ? SOFFIT : COVER;
    }

    /** Roofing goes on from any side, as rafters are hard to reach from above. A soffit only goes on from below or behind. */
    @Override
    public EnumProperty<?> surfaceFor(BuildLayer layer, BlockState state, Direction face, Vec3 local) {
        return layer instanceof SoffitLayer && isUnderside(state, face) ? SOFFIT : COVER;
    }

    private static boolean isUnderside(BlockState state, Direction face) {
        return face == (state.getValue(HALF) == Half.BOTTOM ? Direction.DOWN : Direction.UP) || face == state.getValue(FACING);
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        if (state.getValue(COVER) != RoofLayer.RAFTERS) {
            return super.getOcclusionShape(state, level, pos);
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

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = new ArrayList<>(super.getDrops(state, params));
        if (!drops.isEmpty()) {
            addLayerDrops(state, drops);
        }
        return drops;
    }
}
