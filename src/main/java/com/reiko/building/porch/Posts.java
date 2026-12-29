package com.reiko.building.porch;

import com.reiko.building.block.PostBlock;
import java.util.Locale;
import java.util.function.BiPredicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Where posts stand and what they carry. Beams are not saved anywhere: under a deck or a porch roof there is one wherever two
 * posts stand in line, see {@link #beam}. All measures are in sixteenths of a block.
 */
public final class Posts {
    /** Half the width of a post, and of its foot and head. */
    public static final double HALF = 3;
    public static final double WIDE = 3.5;
    /** How many blocks a beam reaches from one post to the next. */
    public static final int REACH = 8;

    /** A post stands in the middle of its block or along an edge, so that it lines up with the edge of a deck and with railings. */
    public enum Place implements StringRepresentable {
        LOW(WIDE),
        MIDDLE(8),
        HIGH(16 - WIDE);

        private final double at;

        Place(double at) {
            this.at = at;
        }

        public double at() {
            return at;
        }

        /** The place nearest to where a block was clicked, from 0 to 1. */
        public static Place nearest(double local) {
            return local < 0.34 ? LOW : local > 0.66 ? HIGH : MIDDLE;
        }

        public Place mirrored() {
            return this == LOW ? HIGH : this == HIGH ? LOW : MIDDLE;
        }

        /** How far this is along a direction. */
        public double along(Direction direction) {
            return direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ? at : 16 - at;
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /** What a post is made of, which its beams are as well. */
    public enum Wood { TREATED, CEDAR, WHITE }

    public record Post(Wood wood, Place x, Place z) {
        public Place on(Direction.Axis axis) {
            return axis == Direction.Axis.X ? x : z;
        }
    }

    /**
     * The part of a beam in one block.
     *
     * @param axis   the way it runs
     * @param across where it lies to the side of that
     * @param from   where it starts along the axis
     * @param to     where it ends
     */
    public record Beam(Wood wood, Direction.Axis axis, Place across, double from, double to) {
    }

    private Posts() {
    }

    @Nullable
    public static Post at(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof PostBlock block ? new Post(block.kind().wood(), state.getValue(PostBlock.X), state.getValue(PostBlock.Z)) : null;
    }

    private static Direction.Axis other(Direction.Axis axis) {
        return axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
    }

    /**
     * The beam under a block that rests on posts, or null if there is none.
     *
     * @param row whether a block belongs to the same row, so that the beam can go on below it
     */
    @Nullable
    public static Beam beam(BlockGetter level, BlockPos pos, Direction.Axis axis, BiPredicate<BlockPos, BlockState> row) {
        Direction.Axis across = other(axis);
        Post here = at(level, pos.below());
        Post before = next(level, pos, Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE), row);
        Post after = next(level, pos, Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE), row);
        if (here == null) {
            return before != null && after != null && before.on(across) == after.on(across) ? new Beam(before.wood(), axis, before.on(across), 0, 16) : null;
        }
        boolean left = before != null && before.on(across) == here.on(across);
        boolean right = after != null && after.on(across) == here.on(across);
        double middle = here.on(axis).at();
        return left || right ? new Beam(here.wood(), axis, here.on(across), left ? 0 : middle - WIDE + 0.3, right ? 16 : middle + WIDE - 0.3) : null;
    }

    @Nullable
    private static Post next(BlockGetter level, BlockPos pos, Direction toward, BiPredicate<BlockPos, BlockState> row) {
        for (int i = 1; i <= REACH; i++) {
            BlockPos next = pos.relative(toward, i);
            if (!row.test(next, level.getBlockState(next))) {
                return null;
            }
            Post post = at(level, next.below());
            if (post != null) {
                return post;
            }
        }
        return null;
    }

    /** Whether a railing or lattice along an edge of the block beside a post runs into it, and how far it has to go for that. Less than 0 if it does not. */
    public static double gapTo(BlockGetter level, BlockPos pos, Direction side, Direction toward) {
        Post post = at(level, pos);
        if (post == null || post.on(side.getAxis()).along(side) != Place.HIGH.at()) {
            return -1;
        }
        return post.on(toward.getAxis()).along(toward) - HALF;
    }
}
