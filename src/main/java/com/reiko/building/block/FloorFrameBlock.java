package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.layer.CeilingLayer;
import com.reiko.building.layer.FloorLayer;
import com.reiko.building.layer.Insulation;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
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

/** Floor joists: flooring on top, a ceiling underneath, insulation between. */
public class FloorFrameBlock extends Block implements Assembly {
    public static final MapCodec<FloorFrameBlock> CODEC = simpleCodec(FloorFrameBlock::new);
    /** The direction the joists run. */
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final EnumProperty<FloorLayer> FLOOR = EnumProperty.create("floor", FloorLayer.class);
    public static final EnumProperty<CeilingLayer> CEILING = EnumProperty.create("ceiling", CeilingLayer.class);

    private static final List<EnumProperty<?>> SURFACES = List.of(FLOOR, CEILING);
    private static final VoxelShape TOP = Block.box(0, 14, 0, 16, 16, 16);
    private static final VoxelShape BOTTOM = Block.box(0, 0, 0, 16, 2, 16);

    public FloorFrameBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(AXIS, Direction.Axis.Z)
                .setValue(INSULATION, Insulation.NONE)
                .setValue(FLOOR, FloorLayer.NONE)
                .setValue(CEILING, CeilingLayer.NONE));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, INSULATION, FLOOR, CEILING);
    }

    @Override
    public List<EnumProperty<?>> surfaces() {
        return SURFACES;
    }

    @Override
    public EnumProperty<?> surfaceAt(BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        boolean top = face == Direction.UP || (face != Direction.DOWN && local.y > 0.5);
        return top ? FLOOR : CEILING;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getAxis());
    }

    /** Only installed coverings block light and hide neighbours, so bare joists can be seen through. */
    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.or(
                state.getValue(FLOOR) == FloorLayer.NONE ? Shapes.empty() : TOP,
                state.getValue(CEILING) == CeilingLayer.NONE ? Shapes.empty() : BOTTOM);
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
        boolean quarterTurn = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        return quarterTurn ? state.cycle(AXIS) : state;
    }
}
