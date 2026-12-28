package com.reiko.building.porch;

import com.reiko.building.block.PorchBeamBlock;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/** How the beams that are blocks of their own join each other and the posts below them. */
public final class Beams {
    /** A beam lies at the top of its block, where rafters rest on it. */
    public static final double BOTTOM = 7;
    public static final double HALF = 2.5;

    /**
     * One straight piece.
     *
     * @param across  the middle of it, to the side of its axis
     * @param lowEnd  whether its start can be seen
     * @param highEnd whether its end can be seen
     */
    public record Piece(Direction.Axis axis, double across, double from, double to, boolean lowEnd, boolean highEnd) {
    }

    private Beams() {
    }

    private static boolean isBeam(BlockState state, Direction.Axis axis) {
        return state.getBlock() instanceof PorchBeamBlock && state.getValue(PorchBeamBlock.AXIS) == axis;
    }

    public static List<Piece> of(BlockGetter level, BlockPos pos, BlockState state) {
        Direction.Axis axis = state.getValue(PorchBeamBlock.AXIS);
        Direction.Axis other = axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        double across = state.getValue(PorchBeamBlock.PLACE).at();
        List<Piece> pieces = new ArrayList<>(2);
        // Beams that come in from the side end against this one.
        double crossing = -1;
        for (Direction toward : ends(other)) {
            BlockState beside = level.getBlockState(pos.relative(toward));
            if (isBeam(beside, other)) {
                crossing = beside.getValue(PorchBeamBlock.PLACE).at();
                boolean high = toward.getAxisDirection() == Direction.AxisDirection.POSITIVE;
                pieces.add(new Piece(other, crossing, high ? across + HALF : 0, high ? 16 : across - HALF, false, false));
            }
        }
        double[] ends = {0, 16};
        boolean[] open = {false, false};
        Posts.Post post = Posts.at(level, pos.below());
        for (int i = 0; i < 2; i++) {
            Direction toward = ends(axis)[i];
            BlockPos next = pos.relative(toward);
            BlockState beyond = level.getBlockState(next);
            if (isBeam(beyond, axis) && beyond.getValue(PorchBeamBlock.PLACE) == state.getValue(PorchBeamBlock.PLACE) || isBeam(beyond, other)
                    || beyond.isFaceSturdy(level, next, toward.getOpposite())) {
                continue;
            }
            open[i] = true;
            double sign = i == 0 ? -1 : 1;
            if (crossing >= 0) {
                ends[i] = crossing + sign * HALF;
            } else if (post != null) {
                ends[i] = post.on(axis).at() + sign * (Posts.WIDE - 0.3);
            }
        }
        if (ends[1] - ends[0] < 4) {
            ends = new double[] {0, 16};
        }
        pieces.add(0, new Piece(axis, across, ends[0], ends[1], open[0], open[1]));
        return pieces;
    }

    private static Direction[] ends(Direction.Axis axis) {
        return new Direction[] {Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE), Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE)};
    }
}
