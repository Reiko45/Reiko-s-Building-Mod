package com.reiko.building.layer;

import java.util.Locale;

/** What the outside of a stove or fridge is made of, or painted with. */
public enum ApplianceFinish implements BuildLayer {
    STAINLESS,
    WHITE_PAINT,
    CREAM_PAINT,
    GRAY_PAINT,
    SAGE_PAINT,
    NAVY_PAINT,
    TERRACOTTA_PAINT,
    BLUSH_PAINT,
    CHARCOAL_PAINT;

    @Override
    public int stage() {
        return this == STAINLESS ? 0 : 1;
    }

    @Override
    public boolean isPaint() {
        return this != STAINLESS;
    }

    @Override
    public BuildLayer atStage(int stage) {
        return BuildLayer.firstAtStage(values(), stage);
    }

    @Override
    public String surface() {
        return "appliance";
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
