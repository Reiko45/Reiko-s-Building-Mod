package com.reiko.building.garage;

import com.reiko.building.block.GarageDoorBlock;
import com.reiko.building.block.GarageOpenerBlock;
import com.reiko.building.item.LayerItem;
import com.reiko.building.registry.ModBlockEntities;
import com.reiko.building.roughin.RoughIn;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/** Finds the door of a garage opener and its power, and switches its lamp. */
public class GarageOpenerBlockEntity extends BlockEntity {
    /** How long the lamp stays on after the door has been used. */
    private static final int LAMP_TICKS = 1200;
    private static final int CHECK_TICKS = 10;
    /** How far up it looks for a cable in the ceiling. */
    private static final int CORD = 8;

    /** How long the lamp stays on, or -1 if somebody switched it on by hand. */
    private int lamp;

    public GarageOpenerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GARAGE_OPENER.get(), pos, state);
    }

    /** The opener of a door, or null if it has none. */
    @Nullable
    public static GarageOpenerBlockEntity of(BlockGetter level, GarageDoor door) {
        for (boolean headroom : new boolean[] {true, false}) {
            BlockPos spot = door.openerSpot(headroom);
            BlockState state = level.getBlockState(spot);
            if (state.getBlock() instanceof GarageOpenerBlock && state.getValue(GarageOpenerBlock.FACING) == door.facing()
                    && state.getValue(GarageOpenerBlock.SHIFTED) == door.isEven() && level.getBlockEntity(spot) instanceof GarageOpenerBlockEntity opener) {
                return opener;
            }
        }
        return null;
    }

    /** The door that it pulls, or null if there is none any more. */
    @Nullable
    public GarageDoor door() {
        Direction facing = getBlockState().getValue(GarageOpenerBlock.FACING);
        for (int height = GarageDoor.SMALLEST; height <= GarageDoor.HIGHEST; height++) {
            BlockPos level = worldPosition.relative(facing, GarageDoor.openerDistance(height));
            for (BlockPos pos : new BlockPos[] {level.below(), level}) {
                BlockState state = this.level.getBlockState(pos);
                if (state.getBlock() instanceof GarageDoorBlock && state.getValue(GarageDoorBlock.TOP) && state.getValue(GarageDoorBlock.FACING) == facing) {
                    GarageDoor door = GarageDoor.of(this.level, pos, state);
                    if (door.openerSpot(!pos.equals(level)).equals(worldPosition) && door.isEven() == getBlockState().getValue(GarageOpenerBlock.SHIFTED)) {
                        return door;
                    }
                }
            }
        }
        return null;
    }

    public boolean isPowered() {
        return getBlockState().getValue(GarageOpenerBlock.POWERED);
    }

    // ---------------------------------------------------------------- use

    /** Somebody pressed a button. Says why if nothing happens. */
    public boolean press(@Nullable Player player) {
        GarageDoor door = door();
        GarageDoorBlockEntity mover = door == null ? null : door.entity(level);
        if (!isPowered() || mover == null) {
            if (player != null) {
                player.displayClientMessage(LayerItem.message(isPowered() ? "opener_without_door" : "opener_without_power"), true);
            }
            return false;
        }
        mover.toggle();
        if (lamp >= 0) {
            lamp = LAMP_TICKS;
        }
        update();
        setChanged();
        return true;
    }

    /** Switches the lamp by hand. */
    public void switchLamp(@Nullable Player player) {
        if (!isPowered()) {
            if (player != null) {
                player.displayClientMessage(LayerItem.message("opener_without_power"), true);
            }
            return;
        }
        lamp = lamp == 0 ? -1 : 0;
        update();
        setChanged();
    }

    // ---------------------------------------------------------------- power and lamp

    public static void tick(Level level, BlockPos pos, BlockState state, GarageOpenerBlockEntity entity) {
        if (entity.lamp > 0) {
            entity.lamp--;
            level.blockEntityChanged(pos);
        }
        if (entity.lamp == 0 && state.getValue(GarageOpenerBlock.LIT) || Math.floorMod(level.getGameTime() + pos.hashCode(), CHECK_TICKS) == 0) {
            entity.update();
        }
    }

    private void update() {
        BlockState state = getBlockState();
        boolean powered = level.hasNeighborSignal(worldPosition) || isPluggedIn();
        BlockState now = state.setValue(GarageOpenerBlock.POWERED, powered).setValue(GarageOpenerBlock.LIT, powered && lamp != 0);
        if (now != state) {
            level.setBlockAndUpdate(worldPosition, now);
        }
    }

    /** Whether there is a live yellow cable in the ceiling over it, or in the wall over the door. */
    private boolean isPluggedIn() {
        for (int up = 1; up <= CORD; up++) {
            BlockPos pos = worldPosition.above(up);
            if (isLive(pos)) {
                return true;
            }
            if (!level.getBlockState(pos).isAir()) {
                break;
            }
        }
        GarageDoor door = door();
        if (door != null) {
            for (int column = 0; column < door.width(); column++) {
                if (isLive(door.at(column, door.height()))) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isLive(BlockPos pos) {
        RoughIn frame = RoughIn.at(level, pos);
        return frame != null && frame.wiring().feedsOutlets();
    }

    // ---------------------------------------------------------------- the button on the wall

    /** The nearest one that a button at a place could be wired to. */
    @Nullable
    public static GarageOpenerBlockEntity near(Level level, BlockPos pos, int reach, int up) {
        GarageOpenerBlockEntity nearest = null;
        for (int x = SectionPos.blockToSectionCoord(pos.getX() - reach); x <= SectionPos.blockToSectionCoord(pos.getX() + reach); x++) {
            for (int z = SectionPos.blockToSectionCoord(pos.getZ() - reach); z <= SectionPos.blockToSectionCoord(pos.getZ() + reach); z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity entity : chunk.getBlockEntities().values()) {
                    if (entity instanceof GarageOpenerBlockEntity opener && Math.abs(entity.getBlockPos().getX() - pos.getX()) <= reach
                            && Math.abs(entity.getBlockPos().getZ() - pos.getZ()) <= reach && Math.abs(entity.getBlockPos().getY() - pos.getY()) <= up
                            && (nearest == null || opener.isBetterThan(nearest, pos))) {
                        nearest = opener;
                    }
                }
            }
        }
        return nearest;
    }

    /** One that works is better than one that does not. */
    private boolean isBetterThan(GarageOpenerBlockEntity other, BlockPos pos) {
        return isPowered() != other.isPowered() ? isPowered() : worldPosition.distSqr(pos) < other.worldPosition.distSqr(pos);
    }

    // ---------------------------------------------------------------- saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("lamp", lamp);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        lamp = tag.getInt("lamp");
    }
}
