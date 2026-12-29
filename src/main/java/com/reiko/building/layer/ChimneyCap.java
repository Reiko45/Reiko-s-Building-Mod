package com.reiko.building.layer;

import java.util.Locale;

/** What keeps the rain out of a flue. */
public enum ChimneyCap implements BuildLayer {
    NONE, CLAY_CHIMNEY_POT, STEEL_CHIMNEY_CAP, COPPER_CHIMNEY_CAP;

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
        return "chimney_cap";
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
