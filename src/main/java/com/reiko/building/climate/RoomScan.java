package com.reiko.building.climate;

import com.reiko.building.block.Assembly;
import com.reiko.building.block.FireplaceBlock;
import com.reiko.building.block.FloorFrameBlock;
import com.reiko.building.block.GarageDoorBlock;
import com.reiko.building.block.PorchRoofBlock;
import com.reiko.building.block.RoofFrameBlock;
import com.reiko.building.block.StairFrameBlock;
import com.reiko.building.block.WallFrameBlock;
import com.reiko.building.block.WindowBlock;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * Finds out how large the space around a thermostat is, how well it holds its heat, and which vents blow into it. It
 * spreads through the air a few hundred blocks per tick, so that a large house is no burden. Doors indoors count as
 * open, because air gets through below them.
 */
final class RoomScan {
    /** Larger spaces are cut off there. */
    private static final int MOST_CELLS = 16384;
    private static final int CELLS_PER_TICK = 640;
    /** How far a closed door may be from the open sky to count as a front door, for example under a porch roof. */
    private static final int PORCH = 8;

    /** How much heat gets through a block side in a second for each degree, next to that of a wall without any insulation. */
    private static final double GLASS = 0.5;
    private static final double SOLID = 0.3;
    private static final double OPENING = 4;
    /** How cold it is behind a wall if that is not outdoors, as a share of the way there: in the next room or the attic, and in the ground. */
    private static final double INDOORS = 0.5;
    private static final double GROUND = 0.15;

    /**
     * @param size     how many blocks of air there are
     * @param loss     how much heat it loses
     * @param openings how many block sides lead right out into the open
     * @param cutOff   whether it goes on further than was looked at
     */
    record Room(int size, double loss, int openings, boolean cutOff, List<AirDucts.Vent> vents, Set<BlockPos> fires) {
    }

    private final ServerLevel level;
    private final LongSet seen = new LongOpenHashSet();
    private final LongArrayFIFOQueue open = new LongArrayFIFOQueue();
    /** The sides where the space ends, as the block that ends it and the way there. */
    private final LongArrayList walls = new LongArrayList();
    private final List<Direction> ways = new ArrayList<>();
    private final List<AirDucts.Vent> vents = new ArrayList<>();
    private final Set<BlockPos> fires = new LinkedHashSet<>();
    private double loss;
    private int openings;
    private int nextWall;
    @Nullable
    private LevelChunk chunk;

    RoomScan(ServerLevel level, BlockPos start) {
        this.level = level;
        seen.add(start.asLong());
        open.enqueue(start.asLong());
    }

    /** Goes on for one tick. Returns the room once it is done, and null before. */
    @Nullable
    Room advance() {
        for (int i = 0; i < CELLS_PER_TICK; i++) {
            if (!open.isEmpty()) {
                look(BlockPos.of(open.dequeueLong()));
            } else if (nextWall < walls.size()) {
                loss += lossThrough(BlockPos.of(walls.getLong(nextWall)), ways.get(nextWall));
                nextWall++;
            } else {
                return new Room(seen.size(), loss, openings, seen.size() >= MOST_CELLS, vents, fires);
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- the space

    private void look(BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        for (Direction way : Direction.values()) {
            BlockPos next = pos.relative(way);
            if (seen.contains(next.asLong())) {
                continue;
            }
            if (!isLoaded(next)) {
                walls.add(next.asLong());
                ways.add(way);
                continue;
            }
            BlockState beside = level.getBlockState(next);
            AirDucts.Vent vent = AirDucts.ventAt(level, next, beside, way.getOpposite());
            if (vent != null) {
                vents.add(vent);
            }
            if (beside.getBlock() instanceof FireplaceBlock) {
                fires.add(next);
            }
            if (isShut(state, pos, way, false)) {
                walls.add(pos.asLong());
                ways.add(way);
            } else if (isShut(beside, next, way, true)) {
                walls.add(next.asLong());
                ways.add(way);
            } else if (isOutdoors(next)) {
                openings++;
                loss += OPENING;
            } else if (seen.size() < MOST_CELLS) {
                seen.add(next.asLong());
                open.enqueue(next.asLong());
            }
        }
    }

    private boolean isLoaded(BlockPos pos) {
        int x = SectionPos.blockToSectionCoord(pos.getX());
        int z = SectionPos.blockToSectionCoord(pos.getZ());
        if (chunk == null || chunk.getPos().x != x || chunk.getPos().z != z) {
            chunk = level.getChunkSource().getChunkNow(x, z);
        }
        return chunk != null;
    }

    /** Whether there is nothing above it but sky. */
    private boolean isOutdoors(BlockPos pos) {
        return isLoaded(pos) && pos.getY() > chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX() & 15, pos.getZ() & 15);
    }

    /** Whether a block keeps air from going into it, or out of it on the far side. */
    private boolean isShut(BlockState state, BlockPos pos, Direction way, boolean into) {
        if (state.isAir()) {
            return false;
        }
        return switch (state.getBlock()) {
            case WallFrameBlock ignored -> isCovered(state);
            case FloorFrameBlock ignored -> isCovered(state);
            case RoofFrameBlock ignored -> isCovered(state);
            case PorchRoofBlock ignored -> isCovered(state);
            case StairFrameBlock ignored -> false;
            case WindowBlock ignored -> true;
            case GarageDoorBlock ignored -> !state.getValue(GarageDoorBlock.OPEN);
            case DoorBlock ignored -> into && !state.getValue(DoorBlock.OPEN) && isFrontDoor(pos, way);
            case TrapDoorBlock ignored -> !state.getValue(TrapDoorBlock.OPEN);
            case FenceGateBlock ignored -> false;
            case IronBarsBlock ignored -> !state.is(Blocks.IRON_BARS);
            default -> state.isFaceSturdy(level, pos, into ? way.getOpposite() : way);
        };
    }

    /** Bare studs, joists and rafters let the wind through. */
    private static boolean isCovered(BlockState state) {
        for (EnumProperty<?> surface : ((Assembly) state.getBlock()).surfaces()) {
            if (Assembly.get(state, surface).stage() > 0) {
                return true;
            }
        }
        return false;
    }

    /** Whether one comes out under the open sky, straight on through a door. */
    private boolean isFrontDoor(BlockPos door, Direction way) {
        BlockPos.MutableBlockPos pos = door.mutable();
        for (int i = 0; i < PORCH; i++) {
            pos.move(way);
            if (!isLoaded(pos) || isOutdoors(pos)) {
                return true;
            }
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof DoorBlock) && isShut(state, pos, way, true)) {
                return false;
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- its walls

    private double lossThrough(BlockPos wall, Direction way) {
        BlockPos beyond = wall.relative(way);
        if (seen.contains(beyond.asLong())) {
            return 0;
        }
        if (!isLoaded(wall) || !isLoaded(beyond)) {
            return SOLID * INDOORS;
        }
        double through = transmits(level.getBlockState(wall));
        if (isOutdoors(beyond)) {
            return through;
        }
        BlockState state = level.getBlockState(beyond);
        return through * (isShut(state, beyond, way, true) ? GROUND : INDOORS);
    }

    private static double transmits(BlockState state) {
        if (state.getBlock() instanceof Assembly assembly) {
            return 1 / (1 + assembly.rValue(state));
        }
        return switch (state.getBlock()) {
            case WindowBlock ignored -> GLASS;
            case DoorBlock ignored -> GLASS;
            case TrapDoorBlock ignored -> GLASS;
            case IronBarsBlock ignored -> GLASS;
            default -> state.canOcclude() ? SOLID : GLASS;
        };
    }
}
