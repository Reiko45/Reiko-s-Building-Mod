package com.reiko.building.layer;

import java.util.Locale;

/** The wood of a cabinet, or what it is painted with. */
public enum CabinetFinish implements BuildLayer {
    OAK,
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
        return this == OAK ? 0 : 1;
    }

    @Override
    public boolean isPaint() {
        return stage() > 0 && this != WALNUT_STAIN;
    }

    /** Paint hides whatever is under it, but stain needs bare wood. */
    @Override
    public boolean canCover(BuildLayer current) {
        return current != this && (isPaint() || current == OAK);
    }

    @Override
    public BuildLayer atStage(int stage) {
        return BuildLayer.firstAtStage(values(), stage);
    }

    @Override
    public String surface() {
        return "cabinet";
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
