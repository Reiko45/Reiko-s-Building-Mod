package com.reiko.building.roof;

import com.reiko.building.block.Assembly;
import com.reiko.building.block.ChimneyBlock;
import com.reiko.building.block.FloorFrameBlock;
import com.reiko.building.block.GutterBlock;
import com.reiko.building.block.RoofFrameBlock;
import com.reiko.building.block.WallFrameBlock;
import com.reiko.building.block.WindowBlock;
import com.reiko.building.porch.PorchRoofs;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The slopes of one roof block and what it rests on, worked out from its state and the blocks around it. Nothing here
 * is saved with the world. All measures are in sixteenths of a block.
 *
 * <p>Slopes rise at 45 degrees. A slope is named by the direction it rises in. Every crease a roof block can have runs
 * through the middle of the block, so the slopes are kept for eight equal sectors around it, counted from east towards
 * south, two bits each.
 */
public record RoofShape(int slopes, Base base, int eaves, boolean reach) {
    /** Height of the roof measured straight down, from the decking to the soffit. */
    public static final double THICKNESS = 4;
    /** How far up the slope a roof stops at its eave, to leave a thick edge for the fascia. */
    public static final double EAVE_CUT = 3.5;
    /** How far the roof runs past a wall that it ends on. */
    public static final double EAVE_REACH = 2.5;

    /** How wide a chimney may be for the roof behind it to keep its shape. */
    private static final int CHIMNEY_WIDTH = 4;

    /** What closes the roof underneath. */
    public enum Base {
        /** Nothing below: the underside follows the slope. */
        OPEN,
        /** An eave in front of a wall: flat underneath. */
        BOXED,
        /** On a floor or an open frame: the slope runs down to it. */
        SEATED,
        /** On a closed wall, which carries on up to the slope. */
        WALL,
        /** At the end of some other wall: closed with whatever the wall is made of. */
        FILLED;

        /** Whether the space between the slope and the bottom of the block is closed off at the sides. */
        public boolean isClosed() {
            return this == BOXED || this == WALL || this == FILLED;
        }
    }

    /** How the surface meets one side of the block. */
    public enum Edge { LOW, HIGH, SLOPED }

    private static final Direction[] SIDES = {Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST};
    /** The two sectors that touch each side, in the order of the coordinate along that side. */
    private static final int[][] SIDE_SECTORS = {{2, 1}, {4, 3}, {5, 6}, {7, 0}};
    private static final double[] SAMPLE_X = new double[8];
    private static final double[] SAMPLE_Z = new double[8];

    static {
        for (int i = 0; i < 8; i++) {
            double angle = Math.toRadians(45 * i + 22.5);
            SAMPLE_X[i] = 8 + 6 * Math.cos(angle);
            SAMPLE_Z[i] = 8 + 6 * Math.sin(angle);
        }
    }

    // ---------------------------------------------------------------- reading the surface

    /** The height of a slope that rises towards the given direction. */
    public static double plane(Direction uphill, double x, double z) {
        return switch (uphill) {
            case SOUTH -> z;
            case WEST -> 16 - x;
            case NORTH -> 16 - z;
            default -> x;
        };
    }

    /** Slopes that all rise the same way. */
    public static int uniform(Direction uphill) {
        return uphill.get2DDataValue() * 0x5555;
    }

    public static Direction slope(int slopes, int sector) {
        return SIDES[slopes >> 2 * sector & 3];
    }

    public static Direction slopeAt(int slopes, double x, double z) {
        double angle = Math.toDegrees(Math.atan2(z - 8, x - 8));
        return slope(slopes, Math.floorMod((int) Math.floor(angle / 45), 8));
    }

    public static double height(int slopes, double x, double z) {
        return plane(slopeAt(slopes, x, z), x, z);
    }

    /** The slope along one half of a side; the first half has the lower x or z. */
    public static Direction slopeOnSide(int slopes, Direction side, int half) {
        return slope(slopes, SIDE_SECTORS[side.get2DDataValue()][half]);
    }

    public static Edge edge(int slopes, Direction side) {
        Direction a = slopeOnSide(slopes, side, 0);
        if (a != slopeOnSide(slopes, side, 1) || a.getAxis() != side.getAxis()) {
            return Edge.SLOPED;
        }
        return a == side ? Edge.HIGH : Edge.LOW;
    }

    /** Whether two blocks beside each other end in the same outline where they touch. */
    public static boolean meet(int slopes, Direction side, int neighbor) {
        for (int half = 0; half < 2; half++) {
            if (slopeOnSide(slopes, side, half) != slopeOnSide(neighbor, side.getOpposite(), half)) {
                return false;
            }
        }
        return true;
    }

    // ---------------------------------------------------------------- working it out

    public static RoofShape of(BlockGetter level, BlockPos pos, BlockState state) {
        int slopes = slopes(level, pos, state);
        if (state.getValue(RoofFrameBlock.HALF) == Half.TOP) {
            return new RoofShape(slopes, Base.BOXED, 0, false);
        }
        boolean held = holds(level, pos.below(), Direction.UP);
        int eaves = eaves(level, pos, slopes);
        Base base = base(level, pos, state, slopes, held, eaves);
        return new RoofShape(slopes, base, eaves, eaves != 0 && base != Base.BOXED && reaches(level, pos, slopes, held) && !isOverPorch(level, pos, eaves));
    }

    /** A porch roof against the wall right below takes the place of the overhang. */
    private static boolean isOverPorch(BlockGetter level, BlockPos pos, int eaves) {
        for (Direction uphill : SIDES) {
            if ((eaves & bit(uphill)) != 0 && PorchRoofs.meetsBelow(level, pos, uphill)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether an eave ends on a wall below it, rather than hanging free or on single posts. The gable end beside such
     * a wall follows it, so that the eave stays in one line.
     */
    private static boolean reaches(BlockGetter level, BlockPos pos, int slopes, boolean held) {
        for (Direction side : SIDES) {
            BlockPos beside = pos.relative(side);
            if (edge(slopes, side) == Edge.SLOPED && isHeldRoof(level, beside) && (held || isHeldRoof(level, beside.relative(side)))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isHeldRoof(BlockGetter level, BlockPos pos) {
        return isRoof(level.getBlockState(pos)) && holds(level, pos.below(), Direction.UP);
    }

    public static boolean isRoof(BlockState state) {
        return state.getBlock() instanceof RoofFrameBlock && state.getValue(RoofFrameBlock.HALF) == Half.BOTTOM;
    }

    private static int bit(Direction direction) {
        return 1 << direction.get2DDataValue();
    }

    private static Direction second(BlockState state) {
        Direction facing = state.getValue(RoofFrameBlock.FACING);
        return switch (state.getValue(RoofFrameBlock.SHAPE)) {
            case OUTER_LEFT, INNER_LEFT -> facing.getCounterClockWise();
            case OUTER_RIGHT, INNER_RIGHT -> facing.getClockWise();
            default -> facing;
        };
    }

    /**
     * The slope of a side wing that runs into this one in a valley. The game only bends stairs where their row ends,
     * but the row of a roof often runs on below the wing. Returns the block's own slope if there is none.
     */
    private static Direction wing(BlockGetter level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(RoofFrameBlock.FACING);
        BlockState front = level.getBlockState(pos.relative(facing.getOpposite()));
        if (state.getValue(RoofFrameBlock.SHAPE) != StairsShape.STRAIGHT || !isRoof(front)) {
            return facing;
        }
        Direction wing = front.getValue(RoofFrameBlock.FACING);
        return wing.getAxis() != facing.getAxis() && isRoof(level.getBlockState(pos.relative(wing).above())) ? wing : facing;
    }

    /** Whether a roof block reaches full height all along one side, so that the next block up can carry on from it. */
    private static boolean carries(BlockGetter level, BlockPos pos, Direction uphill) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChimneyBlock) {
            return carriesPast(level, pos, uphill.getClockWise(), uphill) || carriesPast(level, pos, uphill.getCounterClockWise(), uphill);
        }
        if (!isRoof(state)) {
            return false;
        }
        return switch (state.getValue(RoofFrameBlock.SHAPE)) {
            case OUTER_LEFT, OUTER_RIGHT -> false;
            case STRAIGHT -> state.getValue(RoofFrameBlock.FACING) == uphill || wing(level, pos, state) == uphill;
            default -> state.getValue(RoofFrameBlock.FACING) == uphill || second(state) == uphill;
        };
    }

    /** A chimney only makes a hole in a roof. The slope there is that of the roof beside it. */
    private static boolean carriesPast(BlockGetter level, BlockPos chimney, Direction side, Direction uphill) {
        BlockPos pos = chimney;
        for (int i = 0; i < CHIMNEY_WIDTH; i++) {
            pos = pos.relative(side);
            if (!(level.getBlockState(pos).getBlock() instanceof ChimneyBlock)) {
                return isRoof(level.getBlockState(pos)) && carries(level, pos, uphill);
            }
        }
        return false;
    }

    /** Where to look for the wall behind an eave. A chimney there is not part of it, so this goes to the side of that. */
    private static BlockPos besideChimney(BlockGetter level, BlockPos pos, Direction side) {
        for (Direction along : new Direction[] {side.getClockWise(), side.getCounterClockWise()}) {
            BlockPos next = pos;
            for (int i = 0; i <= CHIMNEY_WIDTH; i++) {
                if (!(level.getBlockState(next).getBlock() instanceof ChimneyBlock)) {
                    return next;
                }
                next = next.relative(along);
            }
        }
        return pos;
    }

    /** The slopes that carry on from a block one step down. */
    private static int carried(BlockGetter level, BlockPos pos) {
        int from = 0;
        for (Direction uphill : SIDES) {
            if (carries(level, pos.relative(uphill.getOpposite()).below(), uphill)) {
                from |= bit(uphill);
            }
        }
        return from;
    }

    /** Roofs that rise from both sides meet in a ridge along the middle of the block. */
    private static boolean isRidge(BlockGetter level, BlockPos pos, Direction along) {
        if (!isRoof(level.getBlockState(pos))) {
            return false;
        }
        int both = bit(along.getClockWise()) | bit(along.getCounterClockWise());
        return (carried(level, pos) & both) == both;
    }

    /**
     * Whether a hip roof ends in this block. Stairs turn a corner where the row at the end of the roof faces along the
     * ridge, but once only two rows are left there is no room for such a row between them. The corners below then lead
     * the hips on to the ridge, whichever way the last blocks face.
     *
     * @param carried the slopes that carry on from one step down
     */
    private static boolean closesHip(BlockGetter level, BlockPos pos, int carried) {
        if (!followsHip(level, pos, carried)) {
            return false;
        }
        for (Direction uphill : SIDES) {
            if ((carried & bit(uphill)) == 0) {
                continue;
            }
            // The block across the ridge has to end the same way. In a wider roof there is a gable or another row here.
            BlockPos across = pos.relative(uphill);
            int mirrored = carried ^ bit(uphill) ^ bit(uphill.getOpposite());
            if (isRoof(level.getBlockState(across)) && carried(level, across) == mirrored && followsHip(level, across, mirrored)) {
                return true;
            }
        }
        return false;
    }

    /** Whether the block diagonally below is the corner of a hip roof with the same two slopes. */
    private static boolean followsHip(BlockGetter level, BlockPos pos, int slopes) {
        if (Integer.bitCount(slopes) != 2) {
            return false;
        }
        BlockPos corner = pos.below();
        for (Direction uphill : SIDES) {
            if ((slopes & bit(uphill)) != 0) {
                corner = corner.relative(uphill.getOpposite());
            }
        }
        BlockState state = level.getBlockState(corner);
        return isRoof(state) && switch (state.getValue(RoofFrameBlock.SHAPE)) {
            case OUTER_LEFT, OUTER_RIGHT -> (bit(state.getValue(RoofFrameBlock.FACING)) | bit(second(state))) == slopes;
            default -> false;
        };
    }

    /** The slopes the state alone asks for. Each term is a set of slopes that cut each other off; the highest term shows. */
    private static int[] terms(BlockState state) {
        int first = bit(state.getValue(RoofFrameBlock.FACING));
        int second = bit(second(state));
        return switch (state.getValue(RoofFrameBlock.SHAPE)) {
            case STRAIGHT -> new int[] {first};
            case OUTER_LEFT, OUTER_RIGHT -> new int[] {first | second};
            case INNER_LEFT, INNER_RIGHT -> new int[] {first, second};
        };
    }

    public static int slopes(BlockGetter level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(RoofFrameBlock.FACING);
        int[] terms = terms(state);
        if (state.getValue(RoofFrameBlock.HALF) == Half.TOP) {
            return pack(terms);
        }
        int acrossX = bit(Direction.EAST) | bit(Direction.WEST);
        int acrossZ = bit(Direction.NORTH) | bit(Direction.SOUTH);
        int carried = carried(level, pos);
        if ((carried & acrossX) == acrossX || (carried & acrossZ) == acrossZ || closesHip(level, pos, carried)) {
            return pack(carried);
        }
        Direction wing = wing(level, pos, state);
        if (wing != facing) {
            terms = new int[] {bit(facing), bit(wing)};
        }
        int ridges = 0;
        for (Direction side : SIDES) {
            if (isRidge(level, pos.relative(side), side)) {
                ridges |= bit(side);
            }
        }
        if ((ridges & acrossX) != 0 && (ridges & acrossZ) != 0) {
            // Ridges from different directions run into each other here.
            terms = new int[Integer.bitCount(ridges)];
            int n = 0;
            for (Direction side : SIDES) {
                if ((ridges & bit(side)) != 0) {
                    terms[n++] = bit(side) | (side.getAxis() == Direction.Axis.X ? acrossZ : acrossX);
                }
            }
        } else if ((ridges & bit(facing.getOpposite())) != 0) {
            // A lower ridge runs into this slope.
            terms = new int[] {bit(facing), facing.getAxis() == Direction.Axis.X ? acrossZ : acrossX};
        }
        return pack(terms);
    }

    /** The slopes that show where sets of slopes cut each other off, as in {@link #terms}. */
    public static int pack(int... terms) {
        int slopes = 0;
        for (int i = 0; i < 8; i++) {
            double best = -1;
            int shown = 0;
            for (int term : terms) {
                double low = Double.MAX_VALUE;
                int lowest = 0;
                for (Direction uphill : SIDES) {
                    double height = plane(uphill, SAMPLE_X[i], SAMPLE_Z[i]);
                    if ((term & bit(uphill)) != 0 && height < low) {
                        low = height;
                        lowest = uphill.get2DDataValue();
                    }
                }
                if (low > best) {
                    best = low;
                    shown = lowest;
                }
            }
            slopes |= shown << 2 * i;
        }
        return slopes;
    }

    /** Which slopes end here in an eave, one bit each. */
    private static int eaves(BlockGetter level, BlockPos pos, int slopes) {
        int present = 0;
        for (int i = 0; i < 8; i++) {
            present |= bit(slope(slopes, i));
        }
        int eaves = 0;
        boolean low = false;
        for (Direction uphill : SIDES) {
            Direction side = uphill.getOpposite();
            if ((present & bit(uphill)) != 0 && edge(slopes, side) == Edge.LOW) {
                low = true;
                BlockState beside = level.getBlockState(pos.relative(side));
                if (!carries(level, pos.relative(side).below(), uphill) && !isRoof(beside) && !holds(level, pos.relative(side), uphill)) {
                    eaves |= bit(uphill);
                }
            }
        }
        if (!low && Integer.bitCount(present) == 2) {
            // A valley has only its lowest corner at the eave.
            BlockPos corner = pos;
            for (Direction uphill : SIDES) {
                if ((present & bit(uphill)) != 0) {
                    corner = corner.relative(uphill.getOpposite());
                }
            }
            if (corner.distManhattan(pos) == 2 && !isRoof(level.getBlockState(corner.below())) && !holds(level, corner, Direction.UP)) {
                eaves = present;
            }
        }
        return eaves;
    }

    private static Base base(BlockGetter level, BlockPos pos, BlockState state, int slopes, boolean held, int eaves) {
        if (held) {
            BlockState below = level.getBlockState(pos.below());
            if (below.getBlock() instanceof WallFrameBlock wall) {
                for (var surface : wall.surfaces()) {
                    if (Assembly.get(below, surface).stage() == 0) {
                        return Base.SEATED;
                    }
                }
                return Base.WALL;
            }
            for (Direction side : SIDES) {
                BlockPos beside = pos.relative(side);
                // Where the floor or wall below stops, this is the end of it. The block behind closes the rest.
                if (switch (edge(slopes, side)) {
                    case SLOPED -> !holds(level, beside.below(), side.getOpposite());
                    case HIGH -> holds(level, besideChimney(level, beside, side), side.getOpposite());
                    case LOW -> false;
                }) {
                    return Base.FILLED;
                }
            }
            return Base.SEATED;
        }
        boolean high = false;
        for (Direction side : SIDES) {
            if (edge(slopes, side) == Edge.HIGH) {
                high = true;
                BlockPos behind = besideChimney(level, pos.relative(side), side);
                if (holds(level, behind, side.getOpposite()) ? eaves != 0 : isTopOfWall(level, behind.below())) {
                    return Base.BOXED;
                }
            }
        }
        if (!high && eaves != 0) {
            // The corner of an eave goes round the corner of the wall.
            BlockPos inside = pos.relative(state.getValue(RoofFrameBlock.FACING)).relative(second(state));
            if (holds(level, inside, Direction.DOWN) || isTopOfWall(level, inside.below())) {
                return Base.BOXED;
            }
        }
        return Base.OPEN;
    }

    private static boolean isTopOfWall(BlockGetter level, BlockPos pos) {
        return holds(level, pos, Direction.UP) && !(level.getBlockState(pos).getBlock() instanceof RoofFrameBlock);
    }

    /** Whether a block closes off the roof on the given side of it. Frames count even while they are still open. */
    public static boolean holds(BlockGetter level, BlockPos pos, Direction side) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return false;
        }
        Block block = state.getBlock();
        if (block instanceof RoofFrameBlock) {
            return side == Direction.UP;
        }
        if (block instanceof GutterBlock) {
            // Its shape goes by that of the roof, so asking for it would go back and forth between the two.
            return false;
        }
        return block instanceof WallFrameBlock || block instanceof WindowBlock || block instanceof FloorFrameBlock
                || Block.isFaceFull(state.getCollisionShape(level, pos), side);
    }

    // ---------------------------------------------------------------- walking on it

    private static final Map<Integer, VoxelShape> SOLID = new ConcurrentHashMap<>();
    private static final Map<Integer, VoxelShape> OPEN = new ConcurrentHashMap<>();
    private static final Map<Integer, VoxelShape> COVER = new ConcurrentHashMap<>();
    private static final int UPSIDE_DOWN = 1 << 16;

    /** The roof as steps of an eighth of a block, small enough to walk up without noticing. */
    public VoxelShape steps(boolean upsideDown) {
        return base.isClosed() ? solid(slopes, upsideDown) : OPEN.computeIfAbsent(slopes, key -> steps(key, THICKNESS, false));
    }

    private static VoxelShape solid(int slopes, boolean upsideDown) {
        return SOLID.computeIfAbsent(upsideDown ? slopes | UPSIDE_DOWN : slopes, key -> steps(slopes, 16, upsideDown));
    }

    private static VoxelShape steps(int slopes, double thickness, boolean upsideDown) {
        VoxelShape shape = Shapes.empty();
        for (int x = 0; x < 16; x += 2) {
            for (int z = 0; z < 16; z += 2) {
                double top = height(slopes, x + 1, z + 1);
                double bottom = Math.max(0, top - 1 - thickness);
                shape = Shapes.joinUnoptimized(shape, upsideDown ? Block.box(x, 16 - top, z, x + 2, 16 - bottom, z + 2)
                        : Block.box(x, bottom, z, x + 2, top, z + 2), BooleanOp.OR);
            }
        }
        return shape.optimize();
    }

    /**
     * What the roof hides and what it keeps dark: all of its bottom and back, and no more of its sides than the slope
     * really covers.
     */
    public static VoxelShape cover(BlockState state) {
        int slopes = pack(terms(state));
        boolean upsideDown = state.getValue(RoofFrameBlock.HALF) == Half.TOP;
        return COVER.computeIfAbsent(upsideDown ? slopes | UPSIDE_DOWN : slopes, key -> {
            VoxelShape shape = Shapes.or(solid(slopes, upsideDown), upsideDown ? Block.box(0, 15, 0, 16, 16, 16) : Block.box(0, 0, 0, 16, 1, 16));
            for (Direction side : SIDES) {
                if (edge(slopes, side) == Edge.HIGH) {
                    shape = Shapes.or(shape, switch (side) {
                        case SOUTH -> Block.box(0, 0, 15, 16, 16, 16);
                        case WEST -> Block.box(0, 0, 0, 1, 16, 16);
                        case NORTH -> Block.box(0, 0, 0, 16, 16, 1);
                        default -> Block.box(15, 0, 0, 16, 16, 16);
                    });
                }
            }
            return shape;
        });
    }
}
