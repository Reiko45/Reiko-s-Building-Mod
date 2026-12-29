package com.reiko.building.climate;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** What a furnace blows into its ducts. */
public enum Air implements StringRepresentable {
    STILL, WARM, COOL;

    public boolean moves() {
        return this != STILL;
    }

    static Air byName(String name) {
        for (Air air : values()) {
            if (air.getSerializedName().equals(name)) {
                return air;
            }
        }
        return STILL;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
