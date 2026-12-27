package com.reiko.building.layer;

import java.util.Locale;

/** What covers the front and the rim around a built-in tub. */
public enum TubLayer implements BuildLayer {
    NONE,
    SUBWAY_TILE,
    CERAMIC_TILE,
    MARBLE_TILE;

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
        return "tub";
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
