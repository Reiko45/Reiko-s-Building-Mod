package com.reiko.building.client;

import com.reiko.building.block.ChimneyBlock;
import com.reiko.building.block.ChimneyBlock.Part;
import com.reiko.building.block.FireplaceBlock;
import com.reiko.building.block.FloorFixtureBlock;
import com.reiko.building.fireplace.FireplaceBlockEntity;
import com.reiko.building.fireplace.Flue;
import com.reiko.building.layer.ChimneyCap;
import com.reiko.building.layer.MasonryFinish;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Everything that decides how a chimney or fireplace is drawn.
 *
 * @param variant which of the paintings of the finish it shows
 * @param edges   how each side ends to the left, right, top and bottom, see {@link Edge}
 * @param open    the sides that can be seen, one bit each
 * @param joined  the sides where the top or shoulder of a wider chimney goes on, or the opening of a wider fireplace
 * @param logs    the blocks that the logs of a fireplace come from
 * @param capOnly in the inventory, a chimney cap on its own
 */
record MasonryLook(BlockState state, int variant, int edges, int open, int joined, List<BlockState> logs, boolean capOnly) {
    static final int LEFT = 0;
    static final int RIGHT = 1;
    static final int UP = 2;
    static final int DOWN = 3;

    /** What comes after the end of a side: something solid, more of the same, or the corner to the next side. */
    enum Edge {
        CLOSED, RUNS_ON, CORNER
    }

    static MasonryLook ofItem(BlockState state, ChimneyCap cap) {
        int edges = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            edges |= bits(side, LEFT, Edge.CORNER) | bits(side, RIGHT, Edge.CORNER);
        }
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        boolean fireplace = state.getBlock() instanceof FireplaceBlock;
        BlockState shown = fireplace ? state.setValue(FireplaceBlock.LIT, true) : state.setValue(ChimneyBlock.CAP, cap);
        return new MasonryLook(shown, 0, edges, 63, 0, fireplace ? List.of(log, log, log) : List.of(), cap != ChimneyCap.NONE);
    }

    static MasonryLook of(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        int open = 0;
        for (Direction side : Direction.values()) {
            open |= isOpen(level, pos, side) ? bit(side) : 0;
        }
        int joined = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            joined |= isJoined(state, side, level.getBlockState(pos.relative(side))) ? bit(side) : 0;
        }
        int edges = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if ((open & bit(side)) != 0) {
                for (int edge = LEFT; edge <= DOWN; edge++) {
                    Direction toward = toward(side, edge);
                    Edge end = runsOn(level, pos, state, side, toward) ? Edge.RUNS_ON : edge <= RIGHT && (open & ~joined & bit(toward)) != 0 ? Edge.CORNER : Edge.CLOSED;
                    edges |= bits(side, edge, end);
                }
            }
        }
        List<BlockState> logs = level.getBlockEntity(pos) instanceof FireplaceBlockEntity fireplace ? fireplace.shownLogs() : List.of();
        return new MasonryLook(state, Math.floorMod((int) (state.getSeed(pos) >> 16), 3), edges, open, joined, logs, false);
    }

    /** The way to an edge of a side, as seen from outside. */
    private static Direction toward(Direction side, int edge) {
        return switch (edge) {
            case LEFT -> side.getClockWise();
            case RIGHT -> side.getCounterClockWise();
            case UP -> Direction.UP;
            default -> Direction.DOWN;
        };
    }

    private static int bit(Direction side) {
        return 1 << side.get3DDataValue();
    }

    private static int bits(Direction side, int edge, Edge end) {
        return end.ordinal() << 2 * (4 * side.get2DDataValue() + edge);
    }

    private static boolean isOpen(BlockAndTintGetter level, BlockPos pos, Direction side) {
        BlockPos beside = pos.relative(side);
        return !RoofLook.hides(level, beside, level.getBlockState(beside), side.getOpposite());
    }

    /** Whether the same masonry goes on past an edge of a side, flush with it and as high. */
    private static boolean runsOn(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction side, Direction toward) {
        BlockPos beside = pos.relative(toward);
        BlockState next = level.getBlockState(beside);
        if (!Flue.isMasonry(next) || next.getValue(ChimneyBlock.FINISH) != state.getValue(ChimneyBlock.FINISH) || !isOpen(level, beside, side)) {
            return false;
        }
        Part own = part(state);
        Part other = part(next);
        return toward.getAxis().isVertical() || other == own || other == Part.SHAFT || other.uphill() == toward.getOpposite();
    }

    private static boolean isJoined(BlockState state, Direction side, BlockState next) {
        if (state.getBlock() instanceof FireplaceBlock) {
            Direction right = FloorFixtureBlock.across(state.getValue(FireplaceBlock.FACING));
            return side.getAxis() == right.getAxis() && state.getValue(side == right ? FireplaceBlock.RIGHT : FireplaceBlock.LEFT);
        }
        return part(state) != Part.SHAFT && next.is(state.getBlock()) && part(next) == part(state);
    }

    private static Part part(BlockState state) {
        return state.getBlock() instanceof ChimneyBlock ? state.getValue(ChimneyBlock.PART) : Part.SHAFT;
    }

    Part part() {
        return part(state);
    }

    MasonryFinish finish() {
        return state.getValue(ChimneyBlock.FINISH);
    }

    boolean isFireplace() {
        return state.getBlock() instanceof FireplaceBlock;
    }

    boolean isOpen(Direction side) {
        return (open & bit(side)) != 0;
    }

    boolean isJoined(Direction side) {
        return (joined & bit(side)) != 0;
    }

    Edge edge(Direction side, int edge) {
        return Edge.values()[edges >> 2 * (4 * side.get2DDataValue() + edge) & 3];
    }
}
