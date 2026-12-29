package com.reiko.building.layer;

import java.util.Locale;

/** The color of a garage door. It comes in white from the factory, and any other goes right over the last one. */
public enum GarageFinish implements BuildLayer {
    FACTORY_WHITE,
    WALNUT_STAIN,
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
        return this == FACTORY_WHITE ? 0 : 1;
    }

    @Override
    public boolean isPaint() {
        return this != FACTORY_WHITE;
    }

    @Override
    public BuildLayer atStage(int stage) {
        return BuildLayer.firstAtStage(values(), stage);
    }

    @Override
    public String surface() {
        return "garage_door";
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
