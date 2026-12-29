package com.reiko.building.roughin;

import com.reiko.building.block.Electric;
import com.reiko.building.block.BreakerPanelBlock;
import com.reiko.building.block.LightFixture;
import com.reiko.building.climate.AirDucts;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.level.ChunkTicketLevelUpdatedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Works out which cables are live. Cables of one color join wherever two frames with that color touch. The yellow ones
 * are live while a breaker panel next to them is on. A switched color is live while the switches that control it are
 * fed by a live yellow cable and an odd number of them is on, so two switches on one cable make a three-way pair.
 *
 * Nothing here runs until something changes, or a chunk with a part of a circuit is loaded. Changes are collected and
 * looked at once at the end of the tick.
 */
public final class Circuits {
    /** Far more than a large house needs. Beyond it, a circuit just ends. */
    private static final int MOST_FRAMES = 20000;

    private static final Map<ServerLevel, Set<BlockPos>> CHANGED = new WeakHashMap<>();
    /** Chunks that are being loaded and still have to be looked at. */
    private static final Map<ServerLevel, LongSet> ARRIVED = new WeakHashMap<>();

    private Circuits() {
    }

    /** To be called after a cable, device, light, appliance or panel at this place, or the frame itself, has changed. */
    public static void recheck(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            CHANGED.computeIfAbsent(serverLevel, key -> new HashSet<>()).add(pos.immutable());
        }
    }

    /** A circuit may have changed while a part of it was not loaded. This also hears of chunks that never quite left memory. */
    public static void chunkTicketChanged(ChunkTicketLevelUpdatedEvent event) {
        boolean wasLoaded = ChunkLevel.fullStatus(event.getOldTicketLevel()).isOrAfter(FullChunkStatus.FULL);
        boolean isLoaded = ChunkLevel.fullStatus(event.getNewTicketLevel()).isOrAfter(FullChunkStatus.FULL);
        if (wasLoaded != isLoaded) {
            LongSet arrived = ARRIVED.computeIfAbsent(event.getLevel(), key -> new LongOpenHashSet());
            if (isLoaded) {
                arrived.add(event.getChunkPos());
            } else {
                arrived.remove(event.getChunkPos());
            }
        }
    }

    /**
     * Rechecks the frames on both sides of the edges of a chunk that is back.
     *
     * @return false if the chunk is still loading
     */
    private static boolean rejoin(ServerLevel level, ChunkPos arrived) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(arrived.x, arrived.z);
        if (chunk == null) {
            return false;
        }
        AirDucts.rejoin(chunk);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            LevelChunk next = level.getChunkSource().getChunkNow(arrived.x + side.getStepX(), arrived.z + side.getStepZ());
            if (next != null) {
                recheckEdge(chunk, side);
                recheckEdge(next, side.getOpposite());
            }
        }
        return true;
    }

    private static void recheckEdge(LevelChunk chunk, Direction side) {
        chunk.getBlockEntities().forEach((pos, blockEntity) -> {
            if (blockEntity instanceof RoughIn frame && !frame.wiring().isEmpty() && !new ChunkPos(pos.relative(side)).equals(chunk.getPos())) {
                recheck(chunk.getLevel(), pos);
            }
        });
    }

    public static void afterTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) {
            LongSet arrived = ARRIVED.get(level);
            if (arrived != null) {
                arrived.removeIf((long chunk) -> rejoin(level, new ChunkPos(chunk)));
            }
            Set<BlockPos> changed = CHANGED.remove(level);
            if (changed != null) {
                new Survey(level).settle(changed);
            }
        }
    }

    /** Whether the frame here carries a live feed for a light that hangs on it. */
    private static boolean feedsLights(ServerLevel level, BlockPos pos) {
        RoughIn frame = frameAt(level, pos);
        return frame != null && frame.wiring().feedsLights();
    }

    /** Never loads a chunk, because a circuit may run past the edge of what is loaded. */
    @Nullable
    private static RoughIn frameAt(ServerLevel level, BlockPos pos) {
        return isLoaded(level, pos) ? RoughIn.at(level, pos) : null;
    }

    private static boolean isLoaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ())) != null;
    }

    private static final class Survey {
        private final ServerLevel level;
        private final Set<BlockPos> touched = new HashSet<>();
        private final Set<BlockPos> outlets = new HashSet<>();

        private Survey(ServerLevel level) {
            this.level = level;
        }

        private void settle(Collection<BlockPos> changed) {
            Set<BlockPos> around = new HashSet<>();
            for (BlockPos pos : changed) {
                around.add(pos);
                for (Direction side : Direction.values()) {
                    around.add(pos.relative(side));
                }
            }
            around.removeIf(pos -> !isLoaded(level, pos));

            // Power first, because switches pass it on.
            Set<BlockPos> starts = new HashSet<>(around);
            for (List<BlockPos> circuit : circuits(Cable.POWER, around)) {
                boolean live = circuit.stream().anyMatch(this::isAtLivePanel);
                setLive(circuit, Cable.POWER, live);
                starts.addAll(circuit);
            }
            for (Cable cable : Cable.values()) {
                if (cable.isSwitched()) {
                    for (List<BlockPos> circuit : circuits(cable, starts)) {
                        setLive(circuit, cable, isSwitchedOn(circuit, cable));
                    }
                }
            }

            touched.addAll(around);
            touched.forEach(this::updateAround);
            for (BlockPos pos : outlets) {
                level.updateNeighborsAt(pos, level.getBlockState(pos).getBlock());
            }
        }

        /** Every separate run of one color that passes through any of the given places. */
        private List<List<BlockPos>> circuits(Cable cable, Collection<BlockPos> starts) {
            List<List<BlockPos>> circuits = new ArrayList<>();
            LongSet seen = new LongOpenHashSet();
            for (BlockPos start : starts) {
                if (!has(start, cable) || !seen.add(start.asLong())) {
                    continue;
                }
                List<BlockPos> circuit = new ArrayList<>();
                Deque<BlockPos> open = new ArrayDeque<>(List.of(start));
                while (!open.isEmpty() && circuit.size() < MOST_FRAMES) {
                    BlockPos pos = open.poll();
                    circuit.add(pos);
                    for (Direction side : Direction.values()) {
                        BlockPos next = pos.relative(side);
                        if (has(next, cable) && seen.add(next.asLong())) {
                            open.add(next);
                        }
                    }
                }
                circuits.add(circuit);
            }
            return circuits;
        }

        private boolean has(BlockPos pos, Cable cable) {
            RoughIn frame = frameAt(level, pos);
            return frame != null && frame.wiring().has(cable);
        }

        private boolean isAtLivePanel(BlockPos pos) {
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                if (isLoaded(level, next)) {
                    BlockState state = level.getBlockState(next);
                    if (state.getBlock() instanceof BreakerPanelBlock && state.getValue(BreakerPanelBlock.ON)) {
                        return true;
                    }
                }
            }
            return false;
        }

        private boolean isSwitchedOn(List<BlockPos> circuit, Cable cable) {
            boolean fed = false;
            boolean on = false;
            for (BlockPos pos : circuit) {
                Wiring wiring = frameAt(level, pos).wiring();
                for (int side = 0; side < Wiring.SIDES; side++) {
                    if (wiring.controlledBy(side) == cable) {
                        fed |= wiring.isLive(Cable.POWER);
                        on ^= wiring.isOn(side);
                    }
                }
            }
            return fed && on;
        }

        private void setLive(List<BlockPos> circuit, Cable cable, boolean live) {
            for (BlockPos pos : circuit) {
                RoughIn frame = frameAt(level, pos);
                Wiring wiring = frame.wiring();
                touched.add(pos);
                if (wiring.setLive(cable, live)) {
                    // Not setChanged, which looks for comparators and loads the next chunk to do so.
                    level.blockEntityChanged(pos);
                    if (wiring.device(0) == Device.OUTLET || wiring.device(1) == Device.OUTLET) {
                        outlets.add(pos);
                    }
                }
            }
        }

        /** Lights go by the frame they hang on, and appliances by all that is around them. */
        private void updateAround(BlockPos pos) {
            for (Direction side : Direction.values()) {
                BlockPos next = pos.relative(side);
                if (!isLoaded(level, next)) {
                    continue;
                }
                BlockState state = level.getBlockState(next);
                if (state.getBlock() instanceof LightFixture light && light.facing(state) == side) {
                    boolean lit = feedsLights(level, pos);
                    if (state.getValue(LightFixture.LIT) != lit) {
                        level.setBlock(next, state.setValue(LightFixture.LIT, lit), Block.UPDATE_ALL);
                    }
                } else if (state.getBlock() instanceof Electric appliance) {
                    appliance.checkPower(level, next, state);
                }
            }
        }
    }
}
