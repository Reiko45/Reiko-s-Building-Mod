package com.reiko.building.climate;

import com.reiko.building.block.AirConditionerBlock;
import com.reiko.building.item.LayerItem;
import com.reiko.building.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Runs as long as a furnace needs it, and turns its fan. */
public class AirConditionerBlockEntity extends BlockEntity {
    private static final int RUN_TICKS = 40;
    private static final int CHECK_TICKS = 10;
    /** Degrees per tick at full speed, and how much of the way there it gets in a tick. */
    private static final float FAN_SPEED = 34;
    private static final float FAN_START = 0.04F;

    private long runUntil;
    private float speed;
    private float angle;
    private float lastAngle;

    public AirConditionerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.AIR_CONDITIONER.get(), pos, state);
    }

    /** Why it cannot run, as the name of a message, or null if it can. */
    @Nullable
    String problem() {
        if (!getBlockState().getValue(AirConditionerBlock.POWERED)) {
            return "conditioner_without_power";
        }
        BlockPos above = worldPosition.above();
        return level.getBlockState(above).isFaceSturdy(level, above, Direction.DOWN) ? "conditioner_blocked" : null;
    }

    void keepRunning() {
        runUntil = level.getGameTime() + RUN_TICKS;
        setRunning(true);
    }

    private void setRunning(boolean running) {
        if (getBlockState().getValue(AirConditionerBlock.RUNNING) != running) {
            level.setBlockAndUpdate(worldPosition, getBlockState().setValue(AirConditionerBlock.RUNNING, running));
            level.playSound(null, worldPosition, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.15F, running ? 0.6F : 0.5F);
        }
    }

    public static void tick(Level level, BlockPos pos, BlockState state, AirConditionerBlockEntity conditioner) {
        if (level.getGameTime() % CHECK_TICKS != 0) {
            return;
        }
        // The cable may be too far up for this block to be told about it.
        ((AirConditionerBlock) state.getBlock()).checkPower(level, pos, state);
        if (state.getValue(AirConditionerBlock.RUNNING) && (level.getGameTime() >= conditioner.runUntil || conditioner.problem() != null)) {
            conditioner.setRunning(false);
        }
    }

    /** The nearest one around a place. One that can run is better than one that cannot. */
    @Nullable
    static AirConditionerBlockEntity near(ServerLevel level, BlockPos pos, int reach) {
        AirConditionerBlockEntity nearest = null;
        for (int x = SectionPos.blockToSectionCoord(pos.getX() - reach); x <= SectionPos.blockToSectionCoord(pos.getX() + reach); x++) {
            for (int z = SectionPos.blockToSectionCoord(pos.getZ() - reach); z <= SectionPos.blockToSectionCoord(pos.getZ() + reach); z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof AirConditionerBlockEntity other && entity.getBlockPos().closerThan(pos, reach) && (nearest == null || other.isBetterThan(nearest, pos))) {
                        nearest = other;
                    }
                }
            }
        }
        return nearest;
    }

    private boolean isBetterThan(AirConditionerBlockEntity other, BlockPos pos) {
        boolean works = problem() == null;
        return works != (other.problem() == null) ? works : worldPosition.distSqr(pos) < other.worldPosition.distSqr(pos);
    }

    public Component report() {
        String problem = problem();
        return LayerItem.message(problem != null ? problem : getBlockState().getValue(AirConditionerBlock.RUNNING) ? "conditioner_running" : "conditioner_ready");
    }

    // ---------------------------------------------------------------- the fan

    /** It takes a moment to get going, and to come to a stop. */
    public static void spin(Level level, BlockPos pos, BlockState state, AirConditionerBlockEntity conditioner) {
        boolean running = state.getValue(AirConditionerBlock.RUNNING);
        conditioner.speed = Mth.lerp(FAN_START, conditioner.speed, running ? FAN_SPEED : 0);
        if (conditioner.speed < 0.1F) {
            conditioner.speed = 0;
        }
        conditioner.lastAngle = conditioner.angle;
        conditioner.angle += conditioner.speed;
        if (conditioner.angle >= 360) {
            conditioner.angle -= 360;
            conditioner.lastAngle -= 360;
        }
        if (running && Math.floorMod(level.getGameTime() + pos.hashCode(), 60) == 0) {
            level.playLocalSound(pos, SoundEvents.MINECART_INSIDE_UNDERWATER, SoundSource.BLOCKS, 0.09F, 0.6F, false);
        }
    }

    /** How far the fan is turned, in degrees. */
    public float fan(float partialTick) {
        return Mth.lerp(partialTick, lastAngle, angle);
    }
}
