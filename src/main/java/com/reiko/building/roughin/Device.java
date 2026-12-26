package com.reiko.building.roughin;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** What is mounted at the middle of one side of a wall. */
public enum Device implements StringRepresentable {
    NONE,
    /** An empty electrical box, which goes in before the drywall. The others are mounted on it. */
    BOX,
    OUTLET,
    SWITCH;

    static Device byName(String name) {
        for (Device device : values()) {
            if (device.getSerializedName().equals(name)) {
                return device;
            }
        }
        return NONE;
    }

    public boolean needsBox() {
        return ordinal() > BOX.ordinal();
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
