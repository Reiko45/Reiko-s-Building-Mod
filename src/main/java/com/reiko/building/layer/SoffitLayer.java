package com.reiko.building.layer;

import java.util.Locale;

/** The underside of a roof, seen from below at the eaves or from a room without a ceiling. */
public enum SoffitLayer implements BuildLayer {
    NONE(0),
    WHITE_SOFFIT(1),
    WOOD_SOFFIT(1),
    BEADBOARD(1);

    private final int stage;

    SoffitLayer(int stage) {
        this.stage = stage;
    }

    @Override
    public int stage() {
        return stage;
    }

    @Override
    public BuildLayer atStage(int stage) {
        return BuildLayer.firstAtStage(values(), stage);
    }

    @Override
    public String surface() {
        return "soffit";
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
