package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;

/** A door whose jambs line the full depth of the wall, so studs and insulation stay hidden beside it. */
public class CasedDoorBlock extends DoorBlock {
    public static final MapCodec<CasedDoorBlock> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            BlockSetType.CODEC.fieldOf("block_set_type").forGetter(DoorBlock::type),
            propertiesCodec()
    ).apply(instance, CasedDoorBlock::new));
    /** One of a pair of double doors, which have no jamb between them. */
    public static final BooleanProperty PAIRED = BooleanProperty.create("paired");

    public CasedDoorBlock(BlockSetType type, BlockBehaviour.Properties properties) {
        super(type, properties);
        registerDefaultState(defaultBlockState().setValue(PAIRED, false));
    }

    @Override
    public MapCodec<? extends DoorBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(PAIRED);
    }

    private BlockState pair(BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        boolean hingeLeft = state.getValue(HINGE) == DoorHingeSide.LEFT;
        BlockState other = level.getBlockState(pos.relative(hingeLeft ? facing.getClockWise() : facing.getCounterClockWise()));
        return state.setValue(PAIRED, other.is(this) && other.getValue(FACING) == facing
                && other.getValue(HALF) == state.getValue(HALF) && other.getValue(HINGE) != state.getValue(HINGE));
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : pair(state, context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        BlockState updated = super.updateShape(state, direction, neighbor, level, pos, neighborPos);
        return updated.is(this) ? pair(updated, level, pos) : updated;
    }
}
