package com.reiko.building.garage;

import com.reiko.building.block.FloorFixtureBlock;
import com.reiko.building.block.GarageDoorBlock;
import com.reiko.building.block.GarageOpenerBlock;
import com.reiko.building.block.WallFrameBlock;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;

/**
 * All the blocks of a garage door, or of an opening for one.
 *
 * @param corner the one at the bottom left, seen from outside
 * @param facing the way outdoors
 */
public record GarageDoor(BlockPos corner, Direction facing, int width, int height) {
    public static final int SMALLEST = 2;
    public static final int WIDEST = 9;
    public static final int HIGHEST = 6;

    /** To the right, seen from outside. */
    public Direction right() {
        return FloorFixtureBlock.across(facing);
    }

    /** One of its blocks, counted from the corner. */
    public BlockPos at(int column, int row) {
        return corner.relative(right(), column).above(row);
    }

    /** The block that keeps track of the whole door: the one at the top left. */
    public BlockPos hub() {
        return at(0, height - 1);
    }

    public List<BlockPos> blocks() {
        List<BlockPos> blocks = new ArrayList<>(width * height);
        for (int row = 0; row < height; row++) {
            for (int column = 0; column < width; column++) {
                blocks.add(at(column, row));
            }
        }
        return blocks;
    }

    /** A place in the world, in blocks to the right of the corner, up from the floor, and outdoors from the inside of the wall. */
    public Vec3 point(double across, double up, double out) {
        Direction right = right();
        return new Vec3(corner.getX() + 0.5 + right.getStepX() * (across - 0.5) + facing.getStepX() * (out - 0.5), corner.getY() + up,
                corner.getZ() + 0.5 + right.getStepZ() * (across - 0.5) + facing.getStepZ() * (out - 0.5));
    }

    // ---------------------------------------------------------------- a door that is there

    /** The door that a block belongs to. The state is that of the block, which may just have been taken away. */
    public static GarageDoor of(BlockGetter level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(GarageDoorBlock.FACING);
        Direction right = FloorFixtureBlock.across(facing);
        int left = reach(level, pos, state, right.getOpposite(), GarageDoorBlock.LEFT, WIDEST);
        int wide = left + 1 + reach(level, pos, state, right, GarageDoorBlock.RIGHT, WIDEST);
        int above = reach(level, pos, state, Direction.UP, GarageDoorBlock.TOP, HIGHEST);
        int below = 0;
        while (below < HIGHEST) {
            BlockState next = level.getBlockState(pos.below(below + 1));
            if (!isSameDoor(state, next) || next.getValue(GarageDoorBlock.TOP)) {
                break;
            }
            below++;
        }
        return new GarageDoor(pos.relative(right, -left).below(below), facing, wide, below + 1 + above);
    }

    private static int reach(BlockGetter level, BlockPos pos, BlockState state, Direction side, BooleanProperty edge, int most) {
        int reach = 0;
        BlockState at = state;
        while (reach < most && !at.getValue(edge)) {
            at = level.getBlockState(pos.relative(side, reach + 1));
            if (!isSameDoor(state, at)) {
                break;
            }
            reach++;
        }
        return reach;
    }

    private static boolean isSameDoor(BlockState state, BlockState other) {
        return other.is(state.getBlock()) && other.getValue(GarageDoorBlock.FACING) == state.getValue(GarageDoorBlock.FACING);
    }

    @Nullable
    public GarageDoorBlockEntity entity(BlockGetter level) {
        return level.getBlockEntity(hub()) instanceof GarageDoorBlockEntity door ? door : null;
    }

    // ---------------------------------------------------------------- under the ceiling

    /**
     * Whether there is a free row above the opening, for the door to slide back under the ceiling. Otherwise the ceiling is level
     * with the top of the opening, and the door hangs a little lower.
     */
    public boolean hasHeadroom(BlockGetter level) {
        for (int column = 0; column < width; column++) {
            for (int back = 1; back <= height + 1; back++) {
                BlockPos pos = at(column, height).relative(facing, -back);
                BlockState state = level.getBlockState(pos);
                if (!(state.getBlock() instanceof GarageOpenerBlock) && !state.getCollisionShape(level, pos).isEmpty()) {
                    return false;
                }
            }
        }
        return true;
    }

    /** How many blocks behind the door the opener hangs, so that the open door ends in front of it. */
    public static int openerDistance(int height) {
        return height + 2;
    }

    /** Where the opener hangs: in the middle of the door or, if that is between two blocks, in the left one. */
    public BlockPos openerSpot(boolean headroom) {
        return at((width - 1) / 2, headroom ? height : height - 1).relative(facing, -openerDistance(height));
    }

    /** Whether the middle of the door is between two blocks. */
    public boolean isEven() {
        return width % 2 == 0;
    }

    // ---------------------------------------------------------------- an opening for a new one

    /**
     * The opening in a wall around a place.
     *
     * @param toward the way the player looks. The wall is across that way, or else along it
     * @return null if there is none, or if no door fits it
     */
    @Nullable
    public static GarageDoor opening(BlockGetter level, BlockPos start, Direction toward) {
        for (Direction front : new Direction[] {toward.getOpposite(), toward.getClockWise()}) {
            GarageDoor found = measure(level, start, front);
            if (found == null) {
                continue;
            }
            boolean open = found.isOpenToward(level, front);
            boolean openBehind = found.isOpenToward(level, front.getOpposite());
            if (!open && !openBehind) {
                // This is not a gap in a wall, but the space between two walls of a room.
                continue;
            }
            Direction facing = found.outdoors(level);
            if (facing == null) {
                facing = open ? front : front.getOpposite();
            }
            return facing == front ? found : measure(level, start, facing);
        }
        return null;
    }

    @Nullable
    private static GarageDoor measure(BlockGetter level, BlockPos start, Direction facing) {
        if (!isFree(level, start)) {
            return null;
        }
        Direction right = FloorFixtureBlock.across(facing);
        BlockPos corner = start;
        for (int i = 0; isFree(level, corner.below()); i++) {
            if (i == HIGHEST) {
                return null;
            }
            corner = corner.below();
        }
        for (int i = 0; isFree(level, corner.relative(right, -1)); i++) {
            if (i == WIDEST) {
                return null;
            }
            corner = corner.relative(right, -1);
        }
        int width = 1;
        while (isFree(level, corner.relative(right, width))) {
            if (++width > WIDEST) {
                return null;
            }
        }
        int height = 0;
        while (isRowFree(level, corner.above(height), right, width)) {
            // Both sides have to be there all the way up.
            if (isFree(level, corner.above(height).relative(right, -1)) || isFree(level, corner.above(height).relative(right, width)) || ++height > HIGHEST) {
                return null;
            }
        }
        return width < SMALLEST || height < SMALLEST ? null : new GarageDoor(corner, facing, width, height);
    }

    private static boolean isRowFree(BlockGetter level, BlockPos start, Direction right, int width) {
        for (int column = 0; column < width; column++) {
            if (!isFree(level, start.relative(right, column))) {
                return false;
            }
        }
        return true;
    }

    private static boolean isFree(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos).canBeReplaced();
    }

    private boolean isOpenToward(BlockGetter level, Direction side) {
        return isFree(level, at(-1, 1).relative(side)) && isFree(level, at(width, 1).relative(side));
    }

    /** The outside of the stud wall that the opening is in, or null if it is in some other wall. */
    @Nullable
    private Direction outdoors(BlockGetter level) {
        for (int column : new int[] {-1, width}) {
            BlockState jamb = level.getBlockState(at(column, 0));
            if (jamb.getBlock() instanceof WallFrameBlock wall) {
                Direction out = jamb.getValue(WallFrameBlock.FACING);
                for (Direction side : new Direction[] {facing, facing.getOpposite()}) {
                    if (wall.kind() == WallFrameBlock.Kind.EXTERIOR_WALL && side == out
                            || wall.kind() == WallFrameBlock.Kind.OUTSIDE_CORNER && (side == out || side == out.getClockWise())) {
                        return side;
                    }
                }
            }
        }
        return null;
    }
}
