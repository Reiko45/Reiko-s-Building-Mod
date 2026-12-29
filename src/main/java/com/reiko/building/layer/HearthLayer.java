package com.reiko.building.layer;

import java.util.Locale;

/** The fireproof slab on the floor in front of a fireplace. */
public enum HearthLayer implements BuildLayer {
    NONE, BRICK_HEARTH, SLATE_HEARTH, MARBLE_HEARTH;

    @Override
    public int stage() {
        return this == NONE ? 0 : 1;
    }

    @Override
    public BuildLayer atStage(int stage) {
        return BuildLayer.firstAtStage(values(), stage);
    }

    @Override
    public String surface() {
        return "hearth";
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
