package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.porch.Gutters;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A downspout on a wall or post. In the rain water runs out of its foot, and fills a cauldron below it. */
public class DownspoutBlock extends Block {
    public static final MapCodec<DownspoutBlock> CODEC = simpleCodec(DownspoutBlock::new);
    /** Away from the wall. */
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public DownspoutBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        return defaultBlockState().setValue(FACING, face.getAxis().isHorizontal() ? face : context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction facing = state.getValue(FACING);
        VoxelShape around = StairFrameBlock.slice(facing.getOpposite(), 13, 16, 0, 16);
        return Shapes.join(around, StairFrameBlock.slice(facing.getClockWise(), 6, 10, 0, 16), BooleanOp.AND);
    }

    /** Whether rain runs into this downspout from a gutter. */
    private static boolean isRunning(Level level, BlockPos pos, Direction facing) {
        if (!level.isRaining()) {
            return false;
        }
        BlockPos top = Gutters.top(level, pos, facing);
        return Gutters.outlet(level, top, facing) != null && level.isRainingAt(top.above(2).relative(facing));
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos below = pos.below();
        BlockState barrel = level.getBlockState(below);
        boolean empty = barrel.is(Blocks.CAULDRON);
        boolean room = empty || barrel.is(Blocks.WATER_CAULDRON) && barrel.getValue(LayeredCauldronBlock.LEVEL) < LayeredCauldronBlock.MAX_FILL_LEVEL;
        if (room && isRunning(level, pos, state.getValue(FACING))) {
            BlockState filled = empty ? Blocks.WATER_CAULDRON.defaultBlockState() : barrel.cycle(LayeredCauldronBlock.LEVEL);
            level.setBlockAndUpdate(below, filled);
            level.gameEvent(null, GameEvent.BLOCK_CHANGE, below);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        Direction facing = state.getValue(FACING);
        if (Gutters.isPipe(level, pos.below(), facing) || !isRunning(level, pos, facing)) {
            return;
        }
        boolean barrel = Gutters.isBarrel(level.getBlockState(pos.below()));
        for (int i = 0; i < 3; i++) {
            double out = (barrel ? -0.2 : 0) + random.nextDouble() * 0.25;
            double across = (random.nextDouble() - 0.5) * 0.2;
            Direction right = facing.getClockWise();
            level.addParticle(barrel ? ParticleTypes.SPLASH : ParticleTypes.FALLING_WATER, pos.getX() + 0.5 + facing.getStepX() * out + right.getStepX() * across,
                    pos.getY() + (barrel ? -0.05 : 0.12), pos.getZ() + 0.5 + facing.getStepZ() * out + right.getStepZ() * across, 0, 0, 0);
        }
    }

    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }
}
