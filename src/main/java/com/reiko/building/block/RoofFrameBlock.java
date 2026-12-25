package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.layer.RoofLayer;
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
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Rafters, decked and roofed in place. Being stairs, they form hips and valleys at corners by themselves. */
public class RoofFrameBlock extends StairBlock implements Assembly {
    public static final MapCodec<RoofFrameBlock> CODEC = simpleCodec(RoofFrameBlock::new);
    public static final EnumProperty<RoofLayer> COVER = EnumProperty.create("cover", RoofLayer.class);

    private static final List<EnumProperty<?>> SURFACES = List.of(COVER);

    public RoofFrameBlock(BlockBehaviour.Properties properties) {
        super(Blocks.OAK_PLANKS.defaultBlockState(), properties);
        registerDefaultState(defaultBlockState().setValue(COVER, RoofLayer.RAFTERS));
    }

    @Override
    public MapCodec<? extends StairBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(COVER);
    }

    @Override
    public List<EnumProperty<?>> surfaces() {
        return SURFACES;
    }

    @Override
    public EnumProperty<?> surfaceAt(BlockState state, Direction face, Vec3 local) {
        return COVER;
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return state.getValue(COVER) == RoofLayer.RAFTERS ? Shapes.empty() : super.getOcclusionShape(state, level, pos);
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
