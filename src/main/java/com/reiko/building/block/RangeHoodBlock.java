package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import com.reiko.building.plumbing.Taps;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A hood that hangs over a stove, with a lamp and a fan. It lines up with wall cabinets over a countertop. Another one
 * on top of it only carries its chimney on, up to the ceiling.
 */
public class RangeHoodBlock extends ApplianceBlock {
    public static final MapCodec<RangeHoodBlock> CODEC = simpleCodec(RangeHoodBlock::new);
    /** Whether the lamp and the fan are switched on. Without power they still are, but do nothing. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty FAN = BooleanProperty.create("fan");
    public static final BooleanProperty CHIMNEY = BooleanProperty.create("chimney");

    /** The canopy: its bottom, the top of its upright edge, where its slope meets the chimney, and how far it stands out. */
    public static final double BOTTOM = WallCabinetBlock.RAISED_BOTTOM;
    public static final double EDGE = 8.8;
    public static final double SLOPE = 12.4;
    public static final double DEPTH = 12.5;
    /** The chimney, from the left and from the wall. */
    public static final double CHIMNEY_LEFT = 5;
    public static final double CHIMNEY_DEPTH = 6.5;

    private static final Map<Direction, VoxelShape> CHIMNEYS = shapes(new double[] {CHIMNEY_LEFT, 0, 0, 16 - CHIMNEY_LEFT, 16, CHIMNEY_DEPTH});
    private static final Map<Direction, VoxelShape> HOODS = shapes(new double[] {0, BOTTOM, 0, 16, EDGE, DEPTH}, new double[] {1.6, EDGE, 0, 14.4, 10.6, 10.5},
            new double[] {3.4, 10.6, 0, 12.6, SLOPE, 8.5}, new double[] {CHIMNEY_LEFT, SLOPE, 0, 16 - CHIMNEY_LEFT, 16, CHIMNEY_DEPTH});

    public RangeHoodBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT, false).setValue(FAN, false).setValue(CHIMNEY, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT, FAN, CHIMNEY);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(CHIMNEY) ? CHIMNEYS : HOODS).get(state.getValue(FACING));
    }

    /** It has nothing to keep. */
    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return null;
    }

    // ---------------------------------------------------------------- chimney

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(CHIMNEY, context.getLevel().getBlockState(context.getClickedPos().below()).is(this));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return side == Direction.DOWN ? state.setValue(CHIMNEY, neighbor.is(this)) : super.updateShape(state, side, neighbor, level, pos, neighborPos);
    }

    // ---------------------------------------------------------------- lamp and fan

    /** It also runs on the power of the stove under it. */
    @Override
    public boolean isFed(Level level, BlockPos pos, BlockState state) {
        BlockState below = level.getBlockState(pos.below());
        return super.isFed(level, pos, state) || below.getBlock() instanceof StoveBlock && below.getValue(POWERED);
    }

    public static boolean shines(BlockState state) {
        return state.getValue(LIT) && state.getValue(POWERED) && !state.getValue(CHIMNEY);
    }

    /** Whether there is a hood with its fan on over a stove. */
    public static boolean clearsAir(BlockGetter level, BlockPos stove) {
        BlockState above = level.getBlockState(stove.above());
        return above.getBlock() instanceof RangeHoodBlock && above.getValue(FAN) && above.getValue(POWERED);
    }

    /** The left half switches the lamp, the right half the fan, like the buttons on its edge. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(CHIMNEY)) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide) {
            BooleanProperty button = onFixture(state, pos, hit.getLocation()).x < 8 ? LIT : FAN;
            if (!state.getValue(POWERED) && !state.getValue(button)) {
                Taps.tell(player, "no_power");
            } else {
                level.setBlockAndUpdate(pos, state.cycle(button));
            }
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.3F, 1.3F);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
