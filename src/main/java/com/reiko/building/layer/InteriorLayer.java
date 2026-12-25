package com.reiko.building.layer;

import java.util.Locale;

/** The room side of a wall. */
public enum InteriorLayer implements BuildLayer {
    NONE(0, 0, false),
    DRYWALL(1, 0.5, false),
    TAPED(2, 0.5, false),
    WHITE_PAINT(3, 0.5, true),
    CREAM_PAINT(3, 0.5, true),
    GRAY_PAINT(3, 0.5, true),
    SAGE_PAINT(3, 0.5, true),
    NAVY_PAINT(3, 0.5, true),
    TERRACOTTA_PAINT(3, 0.5, true),
    BLUSH_PAINT(3, 0.5, true),
    CHARCOAL_PAINT(3, 0.5, true),
    WALLPAPER(3, 0.5, false),
    SHIPLAP(3, 1.5, false),
    WAINSCOTING(3, 1.2, false),
    WOOD_PANELING(3, 1.2, false),
    SUBWAY_TILE(3, 0.6, false);

    private final int stage;
    private final double rValue;
    private final boolean paint;

    InteriorLayer(int stage, double rValue, boolean paint) {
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
        return "interior";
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
