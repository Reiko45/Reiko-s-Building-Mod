package com.reiko.building.block;

import com.reiko.building.fixture.CabinetBlockEntity;
import com.reiko.building.fixture.StorageBlockEntity;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.CabinetFinish;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** A cabinet that can be stained or painted, joins the ones beside it, and turns corners with them. */
public abstract class CabinetBlock extends FloorFixtureBlock implements Assembly {
    public static final EnumProperty<CabinetFinish> FINISH = EnumProperty.create("finish", CabinetFinish.class);
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;

    /**
     * How a row of cabinets turns. In the corner of a room, a cabinet runs on in front to meet the ones that turn away
     * from it, or a stove or fridge that does. Around the corner of a wall, its end is set back to line up with the fronts of the ones behind it.
     */
    public enum Corner {
        NONE, INSIDE_LEFT, INSIDE_RIGHT, OUTSIDE_LEFT, OUTSIDE_RIGHT;

        public boolean isInside() {
            return this == INSIDE_LEFT || this == INSIDE_RIGHT;
        }
    }

    protected CabinetBlock(BlockBehaviour.Properties properties) {
        super(properties);
        // It starts with the first of its finishes, which for a cabinet is oak.
        registerDefaultState(defaultBlockState().setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(finish(), OPEN);
    }

    /** What it is made of or painted with. This is asked before the constructor has run. */
    protected EnumProperty<?> finish() {
        return FINISH;
    }

    /** Whether it can be the finished end of a row around the corner of a wall. */
    protected boolean endsRow() {
        return true;
    }

    /** Wall cabinets only join wall cabinets, and base cabinets only each other. */
    public abstract boolean joins(BlockState other);

    public static Corner corner(BlockGetter level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        Direction right = across(facing);
        CabinetBlock block = (CabinetBlock) state.getBlock();
        BlockState front = level.getBlockState(pos.relative(facing));
        if ((block.joins(front) || front.getBlock() instanceof ApplianceBlock) && front.getValue(FACING).getAxis() == right.getAxis()) {
            return front.getValue(FACING) == right ? Corner.INSIDE_LEFT : Corner.INSIDE_RIGHT;
        }
        BlockState back = level.getBlockState(pos.relative(facing.getOpposite()));
        if (block.endsRow() && block.joins(back) && back.getValue(FACING).getAxis() == right.getAxis()) {
            Direction side = back.getValue(FACING);
            BlockPos beside = pos.relative(side);
            BlockState next = level.getBlockState(beside);
            // Never ask another cabinet for its shape. It may ask back.
            if (!block.joins(next) && !(next.getBlock() instanceof ApplianceBlock) && (next.getBlock() instanceof CabinetBlock || !next.isFaceSturdy(level, beside, side.getOpposite()))) {
                return side == right ? Corner.OUTSIDE_RIGHT : Corner.OUTSIDE_LEFT;
            }
        }
        return Corner.NONE;
    }

    /**
     * The game works out light on a thread of its own, also at the edge of what is loaded. It must not look at the shape
     * there, because that would wait for the chunk beside it, which in turn may be waiting for its light.
     */
    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    /** The two boxes that a cabinet with a corner fills between two heights. */
    protected static double[][] outline(Corner corner, double bottom, double top, double depth) {
        double from = corner == Corner.OUTSIDE_LEFT ? 16 - depth : 0;
        double to = corner == Corner.OUTSIDE_RIGHT ? depth : 16;
        return new double[][] {{from, bottom, 0, to, top, depth},
                {corner == Corner.INSIDE_RIGHT ? 16 - depth : from, bottom, 0, corner == Corner.INSIDE_LEFT ? depth : to, top, corner.isInside() ? 16 : depth}};
    }

    /** Wall cabinets hang in a row of their own, except beside a fridge. */
    @Override
    protected boolean linesUpWith(BlockState other) {
        return super.linesUpWith(other) && (joins(other) || other.getBlock() instanceof ApplianceBlock);
    }

    // ---------------------------------------------------------------- layers

    /** Paint and stain go on wherever a cabinet is clicked. */
    @Nullable
    @Override
    public EnumProperty<?> surfaceFor(BuildLayer layer, BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return layer instanceof CabinetFinish ? FINISH : null;
    }

    @Override
    public EnumProperty<?> surfaceAt(BlockGetter level, BlockPos pos, BlockState state, Direction face, Vec3 local) {
        return finish();
    }

    // ---------------------------------------------------------------- storage

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return goesInRow(stack) ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION : super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof StorageBlockEntity storage) {
            player.openMenu(storage);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CabinetBlockEntity(pos, state);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        Containers.dropContentsOnDestroy(state, newState, level, pos);
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    /** Closes the doors behind a player who left without closing the cabinet. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof StorageBlockEntity storage) {
            storage.recheckOpen();
        }
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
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
