package com.reiko.building.fireplace;

import com.reiko.building.block.CavityFrameBlock;
import com.reiko.building.block.ChimneyBlock;
import com.reiko.building.block.DeckFrameBlock;
import com.reiko.building.block.FireplaceBlock;
import com.reiko.building.block.PorchRoofBlock;
import com.reiko.building.block.RoofFrameBlock;
import com.reiko.building.item.ChimneyItem;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.MasonryFinish;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Finds the way up through chimneys, for the smoke as well as for who builds one. */
public final class Flue {
    /** How far up a chimney is followed. */
    private static final int REACH = 64;
    /** How many blocks of chimney the smoke of one fire looks through. */
    private static final int SEARCHED = 512;

    private Flue() {
    }

    public static boolean isMasonry(BlockState state) {
        return state.getBlock() instanceof ChimneyBlock || state.getBlock() instanceof FireplaceBlock;
    }

    /** The first place above a chimney or fireplace that is not part of it. */
    public static BlockPos above(BlockGetter level, BlockPos pos) {
        BlockPos next = pos;
        for (int i = 0; i < REACH && isMasonry(level.getBlockState(next)); i++) {
            next = next.above();
        }
        return next;
    }

    /** Where a finish goes that is used on a chimney which already has it: on the next block up that does not. */
    public static BlockPos unfinished(BlockGetter level, BlockPos pos, BuildLayer layer) {
        BlockPos next = pos;
        for (int i = 0; i < REACH; i++) {
            BlockState state = level.getBlockState(next);
            if (!isMasonry(state)) {
                return pos;
            }
            MasonryFinish finish = state.getValue(ChimneyBlock.FINISH);
            if (finish != layer) {
                return layer.canCover(finish) ? next : pos;
            }
            next = next.above();
        }
        return pos;
    }

    /** The framing of a floor, wall or roof makes room for a chimney that comes up from below. */
    public static boolean makesRoom(BlockState state) {
        return state.getBlock() instanceof CavityFrameBlock || state.getBlock() instanceof RoofFrameBlock || state.getBlock() instanceof PorchRoofBlock
                || state.getBlock() instanceof DeckFrameBlock;
    }

    /** Whether framing gives way to what is about to be placed there. */
    public static boolean makesRoomFor(BlockPlaceContext context) {
        return context.getItemInHand().getItem() instanceof ChimneyItem && isMasonry(context.getLevel().getBlockState(context.getClickedPos().below()));
    }

    /**
     * Where the smoke of a fire comes out: at the highest open flue that chimney blocks lead to from above the fire, and of
     * several at the same height the nearest. Without a chimney that is right above, if there is nothing but sky.
     *
     * @param fires the fireplaces that share the fire
     * @return the block that smoke rises from, or null if it has nowhere to go
     */
    @Nullable
    public static BlockPos outlet(Level level, BlockPos pos, List<BlockPos> fires) {
        Set<BlockPos> seen = new HashSet<>();
        Deque<BlockPos> next = new ArrayDeque<>();
        for (BlockPos fire : fires) {
            // While the world around a player is unloaded, a fireplace can still be asked once after it is gone.
            BlockState state = level.getBlockState(fire);
            if (!(state.getBlock() instanceof FireplaceBlock)) {
                continue;
            }
            // One that is set into an outside wall can have its chimney behind it.
            for (BlockPos start : List.of(fire.above(), fire.relative(state.getValue(FireplaceBlock.FACING).getOpposite()))) {
                if (level.getBlockState(start).getBlock() instanceof ChimneyBlock && seen.add(start)) {
                    next.add(start);
                }
            }
        }
        BlockPos best = null;
        while (!next.isEmpty() && seen.size() < SEARCHED) {
            BlockPos at = next.poll();
            if (level.getBlockState(at).getValue(ChimneyBlock.PART) == ChimneyBlock.Part.TOP && isBetter(at, best, pos)) {
                best = at;
            }
            for (Direction side : Direction.values()) {
                BlockPos beside = at.relative(side);
                if (side != Direction.DOWN && level.getBlockState(beside).getBlock() instanceof ChimneyBlock && seen.add(beside)) {
                    next.add(beside);
                }
            }
        }
        return best == null && seen.isEmpty() && level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) <= pos.getY() + 1 ? pos : best;
    }

    private static boolean isBetter(BlockPos a, @Nullable BlockPos b, BlockPos from) {
        if (b == null || a.getY() != b.getY()) {
            return b == null || a.getY() > b.getY();
        }
        return a.distManhattan(from) < b.distManhattan(from);
    }
}
