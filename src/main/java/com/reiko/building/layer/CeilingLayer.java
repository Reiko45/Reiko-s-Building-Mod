package com.reiko.building.layer;

import java.util.Locale;

/** The underside of a floor, seen from the room below. */
public enum CeilingLayer implements BuildLayer {
    NONE(0, 0, false),
    DRYWALL(1, 0.5, false),
    TAPED(2, 0.5, false),
    WHITE_PAINT(3, 0.5, true),
    POPCORN(3, 0.6, false),
    BEADBOARD(3, 1.1, false);

    private final int stage;
    private final double rValue;
    private final boolean paint;

    CeilingLayer(int stage, double rValue, boolean paint) {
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
        return "ceiling";
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** Joint compound cannot be salvaged, so taped drywall comes off as a sheet. */
    @Override
    public BuildLayer afterRemoval() {
        return this == TAPED ? NONE : BuildLayer.super.afterRemoval();
    }

    @Override
    public BuildLayer salvage() {
        return this == TAPED ? DRYWALL : this;
    }
}
