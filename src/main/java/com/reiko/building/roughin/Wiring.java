package com.reiko.building.roughin;

import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;

/**
 * The electrical work in one frame: the cables that run through it and the device on each side. Sides are numbered as
 * in Assembly.surfaces(), so they turn along with the frame.
 */
public final class Wiring {
    public static final int SIDES = 2;

    private int cables;
    private int live;
    private final Device[] devices = {Device.NONE, Device.NONE};
    private final boolean[] on = new boolean[SIDES];
    private final Cable[] controls = new Cable[SIDES];

    public boolean isEmpty() {
        return cables == 0 && devices[0] == Device.NONE && devices[1] == Device.NONE;
    }

    public boolean has(Cable cable) {
        return (cables & cable.bit()) != 0;
    }

    void add(Cable cable) {
        cables |= cable.bit();
    }

    void remove(Cable cable) {
        cables &= ~cable.bit();
        live &= ~cable.bit();
    }

    /** The cable to pull out first: switched ones before the power that feeds them. */
    @Nullable
    public Cable last() {
        return cables == 0 ? null : Cable.values()[31 - Integer.numberOfLeadingZeros(cables)];
    }

    public boolean isLive(Cable cable) {
        return (live & cable.bit()) != 0;
    }

    /** @return whether that is a change */
    boolean setLive(Cable cable, boolean isLive) {
        if (isLive(cable) == isLive) {
            return false;
        }
        live ^= cable.bit();
        return true;
    }

    /** Lights go by the switched cables around them, and are always on if there are none. */
    boolean feedsLights() {
        return (cables & ~Cable.POWER.bit()) == 0 ? isLive(Cable.POWER) : (live & ~Cable.POWER.bit()) != 0;
    }

    /** Outlets and appliances are always on, unless only a switched cable reaches them. */
    public boolean feedsOutlets() {
        return has(Cable.POWER) ? isLive(Cable.POWER) : live != 0;
    }

    public Device device(int side) {
        return devices[side];
    }

    void setDevice(int side, Device device) {
        devices[side] = device;
        on[side] = false;
        controls[side] = null;
    }

    public boolean isOn(int side) {
        return on[side];
    }

    void flip(int side) {
        on[side] = !on[side];
    }

    /** The cable that a switch turns on and off, or null if no switched cable reaches it. */
    @Nullable
    public Cable controlledBy(int side) {
        if (devices[side] != Device.SWITCH) {
            return null;
        }
        if (controls[side] != null && has(controls[side])) {
            return controls[side];
        }
        for (Cable cable : Cable.values()) {
            if (cable.isSwitched() && has(cable)) {
                return cable;
            }
        }
        return null;
    }

    void control(int side, Cable cable) {
        controls[side] = cable;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("cables", cables);
        tag.putInt("live", live);
        for (int side = 0; side < SIDES; side++) {
            if (devices[side] != Device.NONE) {
                CompoundTag device = new CompoundTag();
                device.putString("device", devices[side].getSerializedName());
                device.putBoolean("on", on[side]);
                if (controls[side] != null) {
                    device.putString("controls", controls[side].getSerializedName());
                }
                tag.put("side" + side, device);
            }
        }
        return tag;
    }

    public void load(CompoundTag tag) {
        cables = tag.getInt("cables") & (1 << Cable.values().length) - 1;
        live = tag.getInt("live") & cables;
        for (int side = 0; side < SIDES; side++) {
            CompoundTag device = tag.getCompound("side" + side);
            devices[side] = Device.byName(device.getString("device"));
            on[side] = device.getBoolean("on");
            controls[side] = Cable.byName(device.getString("controls"));
        }
    }
}
