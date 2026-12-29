package com.reiko.building.climate;

import com.reiko.building.block.FloorFrameBlock;
import com.reiko.building.roughin.ElectricalWork;
import com.reiko.building.roughin.Wiring;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

/** The duct in one frame and the vents in its sides. Sides are numbered as in Assembly.surfaces(), so they turn along with the frame. */
public final class Ducting {
    public static final int SIDES = Wiring.SIDES;

    private boolean duct;
    private final VentFinish[] vents = {VentFinish.NONE, VentFinish.NONE};
    private final boolean[] shut = new boolean[SIDES];
    private Air air = Air.STILL;

    /** The number of a side that can hold a vent, or -1. Corners are full of studs. */
    public static int sideAt(BlockState frame, Direction face) {
        if (frame.getBlock() instanceof FloorFrameBlock) {
            return face == Direction.UP ? 0 : face == Direction.DOWN ? 1 : -1;
        }
        return ElectricalWork.sideAt(frame, face);
    }

    public boolean isEmpty() {
        return !duct;
    }

    public boolean hasDuct() {
        return duct;
    }

    void setDuct(boolean there) {
        duct = there;
    }

    public VentFinish vent(int side) {
        return vents[side];
    }

    public boolean hasVent(int side) {
        return side >= 0 && vents[side] != VentFinish.NONE;
    }

    public boolean hasVents() {
        return hasVent(0) || hasVent(1);
    }

    void setVent(int side, VentFinish finish) {
        vents[side] = finish;
        if (finish == VentFinish.NONE) {
            shut[side] = false;
        }
        if (!hasVents()) {
            air = Air.STILL;
        }
    }

    public boolean isOpen(int side) {
        return !shut[side];
    }

    void toggle(int side) {
        shut[side] = !shut[side];
    }

    /** What its vents blow out. Only kept up to date where there are any. */
    public Air air() {
        return air;
    }

    void setAir(Air now) {
        air = now;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("duct", duct);
        for (int side = 0; side < SIDES; side++) {
            if (hasVent(side)) {
                CompoundTag vent = new CompoundTag();
                vent.putString("vent", vents[side].getSerializedName());
                vent.putBoolean("shut", shut[side]);
                tag.put("side" + side, vent);
            }
        }
        if (air.moves()) {
            tag.putString("air", air.getSerializedName());
        }
        return tag;
    }

    public void load(CompoundTag tag) {
        duct = tag.getBoolean("duct");
        for (int side = 0; side < SIDES; side++) {
            CompoundTag vent = tag.getCompound("side" + side);
            vents[side] = duct ? VentFinish.byName(vent.getString("vent")) : VentFinish.NONE;
            shut[side] = vent.getBoolean("shut");
        }
        air = Air.byName(tag.getString("air"));
    }
}
