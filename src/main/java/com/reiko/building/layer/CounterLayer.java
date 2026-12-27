package com.reiko.building.layer;

import java.util.Locale;

/** The top of a base cabinet. */
public enum CounterLayer implements BuildLayer {
    NONE,
    BUTCHER_BLOCK,
    WHITE_QUARTZ,
    MARBLE,
    BROWN_GRANITE,
    BLACK_GRANITE;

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
        return "counter";
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
