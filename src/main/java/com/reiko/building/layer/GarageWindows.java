package com.reiko.building.layer;

import java.util.Locale;

/** The row of windows at the top of a garage door. */
public enum GarageWindows implements BuildLayer {
    NONE,
    GLASS;

    @Override
    public int stage() {
        return ordinal();
    }

    @Override
    public BuildLayer atStage(int stage) {
        return BuildLayer.firstAtStage(values(), stage);
    }

    @Override
    public String surface() {
        return "garage_windows";
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
