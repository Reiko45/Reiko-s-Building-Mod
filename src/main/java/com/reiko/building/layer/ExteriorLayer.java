package com.reiko.building.layer;

import java.util.Locale;

/** The weather side of a wall. */
public enum ExteriorLayer implements BuildLayer {
    NONE(0, 0, false),
    SHEATHING(1, 0.6, false),
    WRAPPED(2, 0.6, false),
    WHITE_SIDING(3, 1.2, false),
    GRAY_SIDING(3, 1.2, false),
    BLUE_SIDING(3, 1.2, false),
    CEDAR_SHINGLE(3, 1.5, false),
    BOARD_BATTEN(3, 1.4, false),
    RED_BRICK(3, 1.4, false),
    STONE_VENEER(3, 1.1, false),
    STUCCO(3, 0.8, false);

    private final int stage;
    private final double rValue;
    private final boolean paint;

    ExteriorLayer(int stage, double rValue, boolean paint) {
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
        return "exterior";
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
