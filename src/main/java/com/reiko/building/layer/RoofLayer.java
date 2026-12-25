package com.reiko.building.layer;

import java.util.Locale;

/** The outside of a roof. */
public enum RoofLayer implements BuildLayer {
    RAFTERS(0, 0, false),
    DECKING(1, 0.6, false),
    UNDERLAYMENT(2, 0.7, false),
    CHARCOAL_SHINGLE(3, 1.1, false),
    BROWN_SHINGLE(3, 1.1, false),
    STANDING_SEAM(3, 1.1, false),
    CLAY_TILE(3, 1.1, false),
    SLATE(3, 1.1, false),
    CEDAR_SHAKE(3, 1.1, false);

    private final int stage;
    private final double rValue;
    private final boolean paint;

    RoofLayer(int stage, double rValue, boolean paint) {
        this.stage = stage;
        this.rValue = rValue;
        this.paint = paint;
    }

    @Override
    public int stage() {
        return stage;
    }

    @Override
    public double rValue() {
        return rValue;
    }

    @Override
    public boolean isPaint() {
        return paint;
    }

    @Override
    public BuildLayer atStage(int stage) {
        return BuildLayer.firstAtStage(values(), stage);
    }

    @Override
    public String surface() {
        return "roof";
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
