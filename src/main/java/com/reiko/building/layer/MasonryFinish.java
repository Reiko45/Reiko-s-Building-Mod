package com.reiko.building.layer;

import java.util.Locale;

/** What a chimney or fireplace is faced with. The bare one is laid from cinder blocks, and only brick takes paint. */
public enum MasonryFinish implements BuildLayer {
    BARE(0),
    RED_BRICK(1),
    STONE_VENEER(1),
    STUCCO(1),
    WHITE_PAINT(2),
    CREAM_PAINT(2),
    GRAY_PAINT(2),
    SAGE_PAINT(2),
    NAVY_PAINT(2),
    TERRACOTTA_PAINT(2),
    BLUSH_PAINT(2),
    CHARCOAL_PAINT(2);

    private final int stage;

    MasonryFinish(int stage) {
        this.stage = stage;
    }

    @Override
    public int stage() {
        return stage;
    }

    @Override
    public boolean isPaint() {
        return stage == 2;
    }

    /** Painted brick is brick underneath. */
    public MasonryFinish shape() {
        return isPaint() ? RED_BRICK : this;
    }

    @Override
    public boolean canCover(BuildLayer current) {
        return current != this && (isPaint() ? current == RED_BRICK || current.isPaint() : current == BARE);
    }

    @Override
    public BuildLayer atStage(int stage) {
        return BuildLayer.firstAtStage(values(), stage);
    }

    @Override
    public String surface() {
        return "masonry";
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
