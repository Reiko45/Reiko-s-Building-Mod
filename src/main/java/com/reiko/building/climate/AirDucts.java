package com.reiko.building.climate;

import com.reiko.building.block.CentralFurnaceBlock;
import com.reiko.building.block.DuctBlock;
import com.reiko.building.roughin.RoughIn;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Works out which vents blow. Ducts join wherever two of them touch, in frames or out in the open, and all vents on them
 * blow while a furnace on them runs. As with the cables in Circuits, changes are collected and looked at once at the end
 * of the tick.
 */
public final class AirDucts {
    /** Far more than a large house needs. Beyond it, a duct just ends. */
    private static final int MOST_DUCTS = 4096;

    private static final Map<ServerLevel, Set<BlockPos>> CHANGED = new WeakHashMap<>();

    /** An opening with a grille, on one side of a duct. */
    public record Vent(BlockPos pos, Direction side) {
        /** Whether it is still there and has not been shut. */
        public boolean isOpen(BlockGetter level) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof DuctBlock) {
                return DuctBlock.hasVent(state, side) && state.getValue(DuctBlock.OPEN);
            }
            RoughIn frame = RoughIn.at(level, pos);
            int number = frame == null ? -1 : Ducting.sideAt(state, side);
            return number >= 0 && frame.ducting().hasVent(number) && frame.ducting().isOpen(number);
        }

        public Air air(BlockGetter level) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof DuctBlock) {
                return state.getValue(DuctBlock.AIR);
            }
            RoughIn frame = RoughIn.at(level, pos);
            return frame == null ? Air.STILL : frame.ducting().air();
        }
    }

    /** @param furnaces the lower halves of all furnaces that blow into these ducts */
    public record Network(List<BlockPos> ducts, List<Vent> vents, Set<BlockPos> furnaces) {
        Air air(BlockGetter level) {
            Air air = Air.STILL;
            for (BlockPos pos : furnaces) {
                Air own = level.getBlockState(pos).getValue(CentralFurnaceBlock.AIR);
                // Two furnaces that work against each other: the burner wins.
                air = own == Air.WARM || air == Air.STILL ? own : air;
            }
            return air;
        }
    }

    private AirDucts() {
    }

    // ---------------------------------------------------------------- ducts

    public static boolean isDuct(BlockGetter level, BlockPos pos) {
        RoughIn frame = RoughIn.at(level, pos);
        return frame != null ? frame.ducting().hasDuct() : level.getBlockState(pos).getBlock() instanceof DuctBlock;
    }

    /** Whether a duct here goes on to that side, into another duct or a furnace. */
    public static boolean leadsOn(BlockGetter level, BlockPos pos, Direction side) {
        BlockPos next = pos.relative(side);
        return isDuct(level, next) || CentralFurnaceBlock.takesDuct(level.getBlockState(next), side.getOpposite());
    }

    /** The vent in that side of a block, or null if there is none. */
    @Nullable
    static Vent ventAt(BlockGetter level, BlockPos pos, BlockState state, Direction side) {
        if (state.getBlock() instanceof DuctBlock) {
            return DuctBlock.hasVent(state, side) ? new Vent(pos, side) : null;
        }
        int number = Ducting.sideAt(state, side);
        RoughIn frame = number < 0 ? null : RoughIn.at(level, pos);
        return frame != null && frame.ducting().hasVent(number) ? new Vent(pos, side) : null;
    }

    /** All that hangs together with the duct at a place. It never loads a chunk. */
    public static Network survey(ServerLevel level, BlockPos start) {
        return survey(level, start, new LongOpenHashSet());
    }

    private static Network survey(ServerLevel level, BlockPos start, LongSet seen) {
        Network network = new Network(new ArrayList<>(), new ArrayList<>(), new LinkedHashSet<>());
        if (!isLoaded(level, start) || !isDuct(level, start) || !seen.add(start.asLong())) {
            return network;
        }
        Deque<BlockPos> open = new ArrayDeque<>(List.of(start));
        while (!open.isEmpty() && network.ducts.size() < MOST_DUCTS) {
            BlockPos pos = open.poll();
            BlockState state = level.getBlockState(pos);
            network.ducts.add(pos);
            for (Direction side : Direction.values()) {
                Vent vent = ventAt(level, pos, state, side);
                if (vent != null) {
                    network.vents.add(vent);
                }
                BlockPos next = pos.relative(side);
                if (!isLoaded(level, next)) {
                    continue;
                }
                BlockState beside = level.getBlockState(next);
                if (CentralFurnaceBlock.takesDuct(beside, side.getOpposite())) {
                    network.furnaces.add(CentralFurnaceBlock.lower(next, beside));
                } else if (isDuct(level, next) && seen.add(next.asLong())) {
                    open.add(next);
                }
            }
        }
        return network;
    }

    /** What goes through the duct at a place. */
    public static Air airIn(ServerLevel level, BlockPos pos) {
        return survey(level, pos).air(level);
    }

    static boolean isLoaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(SectionPos.blockToSectionCoord(pos.getX()), SectionPos.blockToSectionCoord(pos.getZ())) != null;
    }

    // ---------------------------------------------------------------- changes

    /** To be called after a duct, a vent or a furnace at this place has changed. */
    public static void recheck(Level level, BlockPos pos) {
        if (level instanceof ServerLevel serverLevel) {
            CHANGED.computeIfAbsent(serverLevel, key -> new HashSet<>()).add(pos.immutable());
        }
    }

    /** A furnace may have been switched while a part of its ducts was not loaded. */
    public static void rejoin(LevelChunk chunk) {
        chunk.getBlockEntities().forEach((pos, entity) -> {
            if (entity instanceof RoughIn frame && frame.ducting().hasDuct() || entity instanceof CentralFurnaceBlockEntity) {
                recheck(chunk.getLevel(), pos);
            }
        });
    }

    public static void afterTick(LevelTickEvent.Post event) {
        Set<BlockPos> changed = event.getLevel() instanceof ServerLevel level ? CHANGED.remove(level) : null;
        if (changed != null) {
            settle((ServerLevel) event.getLevel(), changed);
        }
    }

    private static void settle(ServerLevel level, Set<BlockPos> changed) {
        Set<BlockPos> starts = new LinkedHashSet<>();
        for (BlockPos pos : changed) {
            starts.add(pos);
            for (Direction side : Direction.values()) {
                starts.add(pos.relative(side));
            }
        }
        LongSet seen = new LongOpenHashSet();
        for (BlockPos start : starts) {
            Network network = survey(level, start, seen);
            Air air = network.air(level);
            for (Vent vent : network.vents) {
                blow(level, vent.pos, air);
            }
        }
    }

    private static void blow(ServerLevel level, BlockPos pos, Air air) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof DuctBlock) {
            if (state.getValue(DuctBlock.AIR) != air) {
                level.setBlock(pos, state.setValue(DuctBlock.AIR, air), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            return;
        }
        RoughIn frame = RoughIn.at(level, pos);
        if (frame.ducting().air() != air) {
            frame.ducting().setAir(air);
            // Not setChanged, which looks for comparators and loads the next chunk to do so.
            level.blockEntityChanged(pos);
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }
}
