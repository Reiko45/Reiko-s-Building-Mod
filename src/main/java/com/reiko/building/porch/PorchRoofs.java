package com.reiko.building.porch;

import com.reiko.building.block.PorchRoofBlock;
import com.reiko.building.roof.RoofShape;
import com.reiko.building.roof.RoofShape.Edge;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Low roofs, which rise a quarter of a block per block, so that four rows of them fit under the eaves of a house. A block saves
 * the way it rises and which quarter it is on. Hips, valleys, ridges and eaves follow from the blocks around it, in the same
 * terms as those of a steep roof, see {@link RoofShape}.
 */
public final class PorchRoofs {
    /** Rows of blocks for each block of height. */
    public static final int ROWS = 4;
    /** How deep the beam under a porch roof is, and how far its top lies in the rafters. */
    private static final double BEAM = 5;
    private static final double SUNK = 0.9;
    /** How far the roof looks for the house when it is started from the outside. */
    private static final int DEPTH = 12;

    private PorchRoofs() {
    }

    public static boolean isRoof(BlockState state) {
        return state.getBlock() instanceof PorchRoofBlock;
    }

    /** The height of a block in quarters. */
    public static int height(BlockPos pos, BlockState state) {
        return pos.getY() * ROWS + state.getValue(PorchRoofBlock.STEP);
    }

    /** The place in a column of blocks for a height in quarters. */
    public static BlockPos place(BlockPos column, int height) {
        return column.atY(Math.floorDiv(height, ROWS));
    }

    /** The roof block at an exact height in a column of blocks, or null if there is none. */
    @Nullable
    public static BlockState roof(BlockGetter level, BlockPos column, int height) {
        BlockState state = level.getBlockState(place(column, height));
        return isRoof(state) && state.getValue(PorchRoofBlock.STEP) == Math.floorMod(height, ROWS) ? state : null;
    }

    private static int bit(Direction direction) {
        return 1 << direction.get2DDataValue();
    }

    /** The slopes of a block, as in {@link RoofShape#slopes()}. */
    public static int slopes(BlockGetter level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(PorchRoofBlock.FACING);
        int height = height(pos, state);
        Direction ahead = turn(level, pos, facing, height, facing, true);
        if (ahead != null) {
            return RoofShape.pack(bit(facing) | bit(ahead));
        }
        Direction behind = turn(level, pos, facing, height, facing.getOpposite(), false);
        if (behind != null) {
            return RoofShape.pack(bit(facing), bit(behind));
        }
        int hip = closedHip(level, pos, height);
        if (hip != 0) {
            return RoofShape.pack(hip);
        }
        if (rises(level, pos.relative(facing), height - 1, facing.getOpposite()) && rises(level, pos.relative(facing.getOpposite()), height - 1, facing)) {
            return RoofShape.pack(bit(facing) | bit(facing.getOpposite()));
        }
        return RoofShape.uniform(facing);
    }

    /** The other slope of a corner, found the way the game does it for stairs, or null if the row goes on. */
    @Nullable
    private static Direction turn(BlockGetter level, BlockPos pos, Direction facing, int height, Direction toward, boolean outer) {
        BlockState beside = roof(level, pos.relative(toward), height);
        if (beside == null) {
            return null;
        }
        Direction other = beside.getValue(PorchRoofBlock.FACING);
        if (other.getAxis() == facing.getAxis()) {
            return null;
        }
        BlockState row = roof(level, pos.relative(outer ? other.getOpposite() : other), height);
        return row == null || row.getValue(PorchRoofBlock.FACING) != facing ? other : null;
    }

    /**
     * The two slopes of a block that ends a hip roof with only two rows left, or 0. No row fits between those to turn the corner,
     * so the corners below lead the hips on to the ridge.
     */
    private static int closedHip(BlockGetter level, BlockPos pos, int height) {
        for (Direction first : Direction.Plane.HORIZONTAL) {
            Direction second = first.getClockWise();
            if (!followsHip(level, pos, height, first, second)) {
                continue;
            }
            // The block across the ridge has to end the same way. In a wider roof there is a gable or another row here.
            if (closesAcross(level, pos.relative(first), height, first.getOpposite(), second) || closesAcross(level, pos.relative(second), height, first, second.getOpposite())) {
                return bit(first) | bit(second);
            }
        }
        return 0;
    }

    private static boolean closesAcross(BlockGetter level, BlockPos column, int height, Direction first, Direction second) {
        return roof(level, column, height) != null && followsHip(level, column, height, first, second);
    }

    /** Whether the block diagonally below is the outside corner of a hip roof with these two slopes. */
    private static boolean followsHip(BlockGetter level, BlockPos column, int height, Direction first, Direction second) {
        BlockPos corner = column.relative(first.getOpposite()).relative(second.getOpposite());
        BlockState state = roof(level, corner, height - 1);
        if (state == null) {
            return false;
        }
        Direction facing = state.getValue(PorchRoofBlock.FACING);
        Direction other = facing == first ? second : facing == second ? first : null;
        return other != null && turn(level, corner, facing, height - 1, facing, true) == other;
    }

    private static boolean rises(BlockGetter level, BlockPos column, int height, Direction uphill) {
        BlockState state = roof(level, column, height);
        return state != null && state.getValue(PorchRoofBlock.FACING) == uphill;
    }

    /** Whether the roof block at a height ends in its full height along one side, so that the next row can carry on from it. */
    private static boolean carries(BlockGetter level, BlockPos column, int height, Direction uphill) {
        BlockState state = roof(level, column, height);
        return state != null && RoofShape.edge(slopes(level, place(column, height), state), uphill) == Edge.HIGH;
    }

    /** Whether the next row up starts where this block ends on one side. */
    public static boolean carriesOn(BlockGetter level, BlockPos pos, int height, Direction uphill) {
        BlockState state = roof(level, pos.relative(uphill), height + 1);
        return state != null && RoofShape.edge(slopes(level, place(pos.relative(uphill), height + 1), state), uphill.getOpposite()) == Edge.LOW;
    }

    public static RoofShape shape(BlockGetter level, BlockPos pos, BlockState state) {
        int slopes = slopes(level, pos, state);
        return new RoofShape(slopes, RoofShape.Base.OPEN, eaves(level, pos, state, slopes), true);
    }

    private static int eaves(BlockGetter level, BlockPos pos, BlockState state, int slopes) {
        int height = height(pos, state);
        int eaves = 0;
        int present = 0;
        boolean low = false;
        for (int i = 0; i < 8; i++) {
            present |= bit(RoofShape.slope(slopes, i));
        }
        for (Direction uphill : Direction.Plane.HORIZONTAL) {
            Direction side = uphill.getOpposite();
            if ((present & bit(uphill)) == 0 || RoofShape.edge(slopes, side) != Edge.LOW) {
                continue;
            }
            low = true;
            BlockPos beside = pos.relative(side);
            if (!carries(level, beside, height - 1, uphill) && roof(level, beside, height) == null && !level.getBlockState(beside).isFaceSturdy(level, beside, uphill)) {
                eaves |= bit(uphill);
            }
        }
        if (!low && Integer.bitCount(present) == 2) {
            BlockPos corner = pos;
            for (Direction uphill : Direction.Plane.HORIZONTAL) {
                corner = (present & bit(uphill)) == 0 ? corner : corner.relative(uphill.getOpposite());
            }
            return roof(level, corner, height - 1) == null ? present : 0;
        }
        return eaves;
    }

    /** Whether the eave of a steep roof lies right above the upper end of this block, so that the porch goes on from the main roof. */
    public static boolean isUnderEave(BlockGetter level, BlockPos pos, BlockState state, Direction uphill) {
        return state.getValue(PorchRoofBlock.STEP) == ROWS - 1 && hasEave(level, pos.above().relative(uphill), uphill);
    }

    private static boolean hasEave(BlockGetter level, BlockPos pos, Direction uphill) {
        BlockState state = level.getBlockState(pos);
        if (!RoofShape.isRoof(state)) {
            return false;
        }
        RoofShape shape = RoofShape.of(level, pos, state);
        return (shape.eaves() & bit(uphill)) != 0 && RoofShape.edge(shape.slopes(), uphill.getOpposite()) == Edge.LOW;
    }

    // ---------------------------------------------------------------- fitting a new block

    /** The state that carries on from the blocks around it, for a new block that rises in a direction. */
    public static BlockState fitted(BlockGetter level, BlockPos pos, BlockState state, Direction facing) {
        BlockState turned = state.setValue(PorchRoofBlock.FACING, facing);
        for (Direction side : List.of(facing.getClockWise(), facing.getCounterClockWise())) {
            BlockState beside = level.getBlockState(pos.relative(side));
            if (isRoof(beside) && beside.getValue(PorchRoofBlock.FACING) == facing) {
                return turned.setValue(PorchRoofBlock.STEP, beside.getValue(PorchRoofBlock.STEP));
            }
        }
        for (int step = 0; step < ROWS; step++) {
            int height = pos.getY() * ROWS + step;
            if (rises(level, pos.relative(facing.getOpposite()), height - 1, facing) || rises(level, pos.relative(facing), height + 1, facing)) {
                return turned.setValue(PorchRoofBlock.STEP, step);
            }
        }
        return turned.setValue(PorchRoofBlock.STEP, stepFromHouse(level, pos, facing));
    }

    /** Counts the rows to the house, so that the last one ends right under the main roof or at the top of a block of wall. */
    private static int stepFromHouse(BlockGetter level, BlockPos pos, Direction facing) {
        for (int i = 1; i <= DEPTH; i++) {
            BlockPos next = pos.relative(facing, i);
            if (level.getBlockState(next).isFaceSturdy(level, next, facing.getOpposite()) || hasEave(level, next.above(), facing)) {
                return Math.floorMod(ROWS - i, ROWS);
            }
        }
        return 1;
    }

    // ---------------------------------------------------------------- beams

    /** The beams that this block lays over the posts below it. */
    public static List<Posts.Beam> beams(BlockGetter level, BlockPos pos, BlockState state) {
        List<Posts.Beam> beams = new ArrayList<>(2);
        int slopes = slopes(level, pos, state);
        for (Direction.Axis axis : new Direction.Axis[] {Direction.Axis.X, Direction.Axis.Z}) {
            Posts.Beam beam = runsAlong(slopes, axis) ? Posts.beam(level, pos, axis, (next, other) -> isRoof(other)
                    && height(next, other) == height(pos, state) && runsAlong(slopes(level, next, other), axis)) : null;
            if (beam != null) {
                beams.add(beam);
            }
        }
        return beams;
    }

    /** Whether a part of the block rises across an axis, as every block of a row along that axis does. */
    private static boolean runsAlong(int slopes, Direction.Axis axis) {
        for (int i = 0; i < 8; i++) {
            if (RoofShape.slope(slopes, i).getAxis() != axis) {
                return true;
            }
        }
        return false;
    }

    /** The top of a beam that lies this far up the slope of a block, over the bottom of that block. */
    public static double beamTop(int step, double along) {
        return 4 * step + (along - 2) / 4 - SUNK;
    }

    public static double beamBottom(int step, double along) {
        return beamTop(step, along) - BEAM;
    }

    /** How far up the slope a beam or post lies that has this place across a row. */
    public static double alongSlope(int slopes, Direction.Axis across, Posts.Place place) {
        double nearest = place.at();
        double lowest = 16;
        for (int i = 0; i < 8; i++) {
            Direction uphill = RoofShape.slope(slopes, i);
            if (uphill.getAxis() == across) {
                lowest = Math.min(lowest, place.along(uphill));
            }
        }
        return lowest == 16 ? nearest : lowest;
    }

    // ---------------------------------------------------------------- walking on it

    private static final Map<Integer, VoxelShape> SHAPES = new ConcurrentHashMap<>();

    public static VoxelShape steps(int slopes, int step) {
        return SHAPES.computeIfAbsent(slopes << 2 | step, key -> {
            VoxelShape shape = Shapes.empty();
            for (int x = 0; x < 16; x += 4) {
                for (int z = 0; z < 16; z += 4) {
                    double top = Mth.ceil(4 * step + RoofShape.height(slopes, x + 2, z + 2) / 4);
                    shape = Shapes.joinUnoptimized(shape, Block.box(x, Math.max(0, top - 5), z, x + 4, top, z + 4), BooleanOp.OR);
                }
            }
            return shape.optimize();
        });
    }

    /** Whether a porch roof runs up to the wall right below the eave of a steep roof. */
    public static boolean meetsBelow(BlockGetter level, BlockPos roof, Direction uphill) {
        BlockState state = level.getBlockState(roof.relative(uphill.getOpposite()).below());
        return isRoof(state) && state.getValue(PorchRoofBlock.STEP) == ROWS - 1 && state.getValue(PorchRoofBlock.FACING) == uphill;
    }

}
