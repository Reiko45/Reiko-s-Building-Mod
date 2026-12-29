package com.reiko.building.garage;

import com.reiko.building.block.GarageDoorBlock;
import com.reiko.building.registry.ModBlockEntities;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

/** Moves a whole garage door up and down. Only the block at its top left has one. */
public class GarageDoorBlockEntity extends BlockEntity {
    /** Blocks for each tick, once it is under way. */
    private static final double SPEED = 0.06;
    /** The stretch at both ends in which it speeds up and slows down. */
    private static final double GENTLE = 0.45;
    /** How far up its lower edge has to be for a row of blocks to let people through. */
    private static final double CLEAR = 0.8;
    private static final int RATTLE_TICKS = 7;
    private static final int LOOK_TICKS = 20;
    private static final double HIGHEST_CEILING = 8;

    /** How far up it is, in blocks, and how far it was a tick ago. */
    private double travel;
    private double before;
    private boolean opening;
    /** Whether it gets a redstone signal. */
    private boolean signal;
    /** Whether its blocks are known to fit where it is. A copied structure may have brought only them. */
    private boolean settled;
    @Nullable
    private GarageDoor door;
    @Nullable
    private Room room;
    private long looked;
    private long measured;

    /**
     * What is around the door inside, for drawing it.
     *
     * @param headroom see GarageDoor
     * @param left     how high the ceiling is over the left track, or 0 if there is none
     * @param right    the same over the right one
     * @param opener   where the opener hangs, or null if it has none
     * @param middle   how high the ceiling is over the opener
     */
    public record Room(boolean headroom, double left, double right, @Nullable BlockPos opener, double middle) {
    }

    public GarageDoorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GARAGE_DOOR.get(), pos, state);
    }

    /** Measured again every second, because a part of it may not have been there yet. */
    public GarageDoor door() {
        long now = level.getGameTime();
        if (door == null || Math.abs(now - measured) >= LOOK_TICKS) {
            measured = now;
            door = GarageDoor.of(level, worldPosition, getBlockState());
        }
        return door;
    }

    public boolean isOpening() {
        return opening;
    }

    public double travel(float partialTick) {
        return Mth.lerp(partialTick, before, travel);
    }

    public boolean isClosed() {
        return travel == 0 && before == 0;
    }

    // ---------------------------------------------------------------- use

    public void toggle() {
        setOpening(!opening);
    }

    public void setOpening(boolean opening) {
        if (this.opening == opening || level == null || level.isClientSide) {
            return;
        }
        this.opening = opening;
        play(SoundEvents.IRON_TRAPDOOR_OPEN, 0.5F, 0.6F);
        level.gameEvent(null, opening ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, worldPosition);
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Opens while there is a redstone signal at any of its blocks, and closes when that ends. */
    public void checkSignal() {
        boolean now = door().blocks().stream().anyMatch(level::hasNeighborSignal);
        if (now != signal) {
            signal = now;
            setChanged();
            setOpening(now);
        }
    }

    // ---------------------------------------------------------------- movement

    public static void tick(Level level, BlockPos pos, BlockState state, GarageDoorBlockEntity entity) {
        entity.move();
    }

    private void move() {
        before = travel;
        int height = door().height();
        double end = opening ? height : 0;
        if (travel == end) {
            if (!settled && !level.isClientSide) {
                letThrough();
            }
            return;
        }
        if (!level.isClientSide) {
            if (!level.hasChunksAt(door.at(0, 0), door.at(door.width() - 1, height - 1))) {
                return;
            }
            if (!opening && isInTheWay()) {
                setOpening(true);
                return;
            }
        }
        double left = Math.abs(end - travel);
        double run = opening ? travel : height - travel;
        double pace = SPEED * Mth.clamp(Math.min(left, run) / GENTLE, 0.3, 1);
        travel = left <= pace ? end : travel + Math.signum(end - travel) * pace;
        if (level.isClientSide) {
            return;
        }
        letThrough();
        setChanged();
        if (travel == end) {
            play(opening ? SoundEvents.IRON_TRAPDOOR_CLOSE : SoundEvents.IRON_DOOR_CLOSE, 0.6F, opening ? 0.6F : 0.55F);
        } else if (level.getGameTime() % RATTLE_TICKS == 0) {
            play(SoundEvents.CHAIN_STEP, 0.5F, 0.55F + 0.1F * level.random.nextFloat());
        }
    }

    /** Like the light beam near the floor of a real one: nobody gets shut in, and nothing gets hit. */
    private boolean isInTheWay() {
        AABB gap = new AABB(door().point(0.05, 0.05, -0.15), door.point(door.width() - 0.05, Math.max(travel, 0.1), 0.3));
        return !level.getEntitiesOfClass(Entity.class, gap, entity -> !entity.isSpectator() && entity.isAlive()
                && (entity instanceof LivingEntity || entity instanceof VehicleEntity)).isEmpty();
    }

    /** Opens the rows that the door has left, and closes those that it is back in. */
    private void letThrough() {
        settled = true;
        for (int row = 0; row < door().height(); row++) {
            boolean open = travel >= row + CLEAR;
            for (int column = 0; column < door.width(); column++) {
                BlockPos pos = door.at(column, row);
                BlockState state = level.getBlockState(pos);
                if (state.is(getBlockState().getBlock()) && state.getValue(GarageDoorBlock.OPEN) != open) {
                    level.setBlock(pos, state.setValue(GarageDoorBlock.OPEN, open), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                }
            }
        }
    }

    private void play(SoundEvent sound, float volume, float pitch) {
        Vec3 at = door().point(door.width() / 2.0, door.height(), 0);
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
    }

    // ---------------------------------------------------------------- what is around it

    /** Looks around again every second. */
    public Room room() {
        long now = level.getGameTime();
        if (room == null || Math.abs(now - looked) >= LOOK_TICKS) {
            looked = now;
            GarageDoor door = door();
            boolean headroom = door.hasHeadroom(level);
            GarageOpenerBlockEntity opener = GarageOpenerBlockEntity.of(level, door);
            double middle = opener == null ? 0 : ceiling(door.point(door.width() / 2.0, 0, 0.5 - GarageDoor.openerDistance(door.height())));
            room = new Room(headroom, ceiling(door.point(0.1, 0, -door.height() + 0.3)), ceiling(door.point(door.width() - 0.1, 0, -door.height() + 0.3)),
                    opener == null ? null : opener.getBlockPos(), middle);
        }
        return room;
    }

    /** How far the ceiling is above the floor, at a place on the floor. */
    private double ceiling(Vec3 floor) {
        Vec3 from = floor.add(0, door.height() - 0.05, 0);
        if (!level.getBlockState(BlockPos.containing(from)).getCollisionShape(level, BlockPos.containing(from)).isEmpty()) {
            return 0;
        }
        BlockHitResult hit = level.clip(new ClipContext(from, from.add(0, HIGHEST_CEILING, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS ? 0 : hit.getLocation().y - door.corner().getY();
    }

    // ---------------------------------------------------------------- saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("travel", travel);
        tag.putBoolean("opening", opening);
        tag.putBoolean("signal", signal);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        opening = tag.getBoolean("opening");
        signal = tag.getBoolean("signal");
        double there = tag.getDouble("travel");
        // The client moves it along by itself. A small difference is only the time that the news took to get here.
        if (level == null || !level.isClientSide || Math.abs(there - travel) > 0.4) {
            travel = there;
            before = there;
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
