package com.reiko.building.layer;

import java.util.Locale;

/** The mantel in front of a fireplace. It starts out in oak, and is stained or painted like a cabinet. */
public enum MantelLayer implements BuildLayer {
    NONE(0),
    OAK(1),
    WALNUT_STAIN(2),
    WHITE_PAINT(2),
    CREAM_PAINT(2),
    GRAY_PAINT(2),
    SAGE_PAINT(2),
    NAVY_PAINT(2),
    TERRACOTTA_PAINT(2),
    BLUSH_PAINT(2),
    CHARCOAL_PAINT(2);

    private final int stage;

    MantelLayer(int stage) {
        this.stage = stage;
    }

    @Override
    public int stage() {
        return stage;
    }

    @Override
    public boolean isPaint() {
        return stage == 2 && this != WALNUT_STAIN;
    }

    /** Paint hides whatever is under it, but stain needs bare wood. */
    @Override
    public boolean canCover(BuildLayer current) {
        return current != this && (this == OAK ? current == NONE : current == OAK || isPaint() && current != NONE);
    }

    @Override
    public BuildLayer atStage(int stage) {
        return BuildLayer.firstAtStage(values(), stage);
    }

    @Override
    public String surface() {
        return "mantel";
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
