package com.reiko.building.layer;

import java.util.Locale;

/** What is let into a countertop. */
public enum SinkLayer implements BuildLayer {
    NONE,
    STAINLESS_SINK,
    FARMHOUSE_SINK,
    VANITY_SINK;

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
        return "sink";
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
