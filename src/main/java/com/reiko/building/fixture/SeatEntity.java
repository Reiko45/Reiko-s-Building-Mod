package com.reiko.building.fixture;

import com.reiko.building.block.FloorFixtureBlock;
import com.reiko.building.registry.ModEntities;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Holds someone who sits on a toilet or in a tub. It cannot be seen, and is gone as soon as they get up. */
public class SeatEntity extends Entity {
    public SeatEntity(EntityType<? extends SeatEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** Sits a player down, unless someone else already sits there. */
    public static void sit(Level level, BlockPos pos, Vec3 place, Direction facing, Player player) {
        List<SeatEntity> taken = level.getEntitiesOfClass(SeatEntity.class, new AABB(pos));
        if (!taken.isEmpty() || player.isPassenger()) {
            return;
        }
        SeatEntity seat = new SeatEntity(ModEntities.SEAT.get(), level);
        seat.moveTo(place.x, place.y, place.z, facing.toYRot(), 0);
        level.addFreshEntity(seat);
        player.setYRot(facing.toYRot());
        player.startRiding(seat, true);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && (getPassengers().isEmpty() || !(level().getBlockState(blockPosition()).getBlock() instanceof FloorFixtureBlock))) {
            discard();
        }
    }

    /** Steps out in front of the fixture if there is room, otherwise the game finds a place. */
    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        BlockState fixture = level().getBlockState(blockPosition());
        Direction out = fixture.hasProperty(FloorFixtureBlock.FACING) ? fixture.getValue(FloorFixtureBlock.FACING) : getDirection();
        BlockPos front = blockPosition().relative(out);
        for (BlockPos place : List.of(front, front.below())) {
            Vec3 spot = DismountHelper.findSafeDismountLocation(passenger.getType(), level(), place, false);
            if (spot != null) {
                return spot;
            }
        }
        return super.getDismountLocationForPassenger(passenger);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
