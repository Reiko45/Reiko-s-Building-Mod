package com.reiko.building.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/** A slab of concrete, level with the ground around it. The client finds out where its joints are, see Seams. */
public class DrivewayBlock extends Block implements Paving {
    public static final MapCodec<DrivewayBlock> CODEC = simpleCodec(DrivewayBlock::new);

    public DrivewayBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        redraw(level, pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        super.onRemove(state, level, pos, newState, movedByPiston);
        redraw(level, pos);
    }

    /** The joints of a whole row move when it gets longer or shorter, but the game draws only the sections around a change anew. */
    private void redraw(Level level, BlockPos pos) {
        for (Direction toward : Direction.Plane.HORIZONTAL) {
            SectionPos last = SectionPos.of(pos.relative(toward));
            for (int i = 2; i <= Seams.REACH && level.getBlockState(pos.relative(toward, i)).is(this); i++) {
                BlockPos next = pos.relative(toward, i);
                if (!SectionPos.of(next).equals(last)) {
                    last = SectionPos.of(next);
                    level.blockEvent(next, this, 0, 0);
                }
            }
        }
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int param) {
        return BeamHolder.drawAgain(state, level, pos);
    }

    @Override
    public boolean isLevel(BlockState state) {
        return true;
    }

    /** Where the joints of a slab are: about every three blocks, and evenly spread as long as it is not too large. */
    public static final class Seams {
        /** Rows up to this long are divided evenly. A chunk can only be drawn by what is less than a chunk away from it. */
        private static final int EVEN = 12;
        static final int REACH = EVEN + 1;
        private static final double PANEL = 3;

        private Seams() {
        }

        /** Whether there is a joint between a block and the one next to it, which both are a part of the slab. */
        public static boolean between(BlockGetter level, BlockPos pos, Direction side) {
            Block slab = level.getBlockState(pos).getBlock();
            boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            BlockPos first = positive ? pos : pos.relative(side);
            Direction up = positive ? side : side.getOpposite();
            int before = count(level, first, up.getOpposite(), slab);
            int after = count(level, first.relative(up), up, slab);
            int all = before + after;
            if (before <= EVEN && after <= EVEN && all <= EVEN) {
                int panels = Math.max(1, (int) Math.round(all / PANEL));
                for (int k = 1; k < panels; k++) {
                    if (Math.round(k * all / (double) panels) == before) {
                        return true;
                    }
                }
                return false;
            }
            return before >= 2 && after >= 2 && Math.floorMod(first.relative(up).get(up.getAxis()), (int) PANEL) == 0;
        }

        private static int count(BlockGetter level, BlockPos pos, Direction toward, Block slab) {
            int count = 1;
            while (count < REACH && level.getBlockState(pos.relative(toward, count)).is(slab)) {
                count++;
            }
            return count;
        }
    }
}
