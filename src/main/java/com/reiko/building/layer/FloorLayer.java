package com.reiko.building.layer;

import java.util.Locale;

/** The top of a floor. */
public enum FloorLayer implements BuildLayer {
    NONE(0, 0, false),
    SUBFLOOR(1, 0.9, false),
    OAK_HARDWOOD(2, 1.6, false),
    WALNUT_HARDWOOD(2, 1.6, false),
    GRAY_CARPET(2, 2.1, false),
    BEIGE_CARPET(2, 2.1, false),
    CERAMIC_TILE(2, 1, false),
    MARBLE_TILE(2, 1, false),
    /** Boards for decks and the steps up to them. They lie right on the framing, with nothing under them. */
    TREATED_DECKING(1, 0.9, false),
    CEDAR_DECKING(1, 0.9, false),
    COMPOSITE_DECKING(1, 0.9, false);

    private final int stage;
    private final double rValue;
    private final boolean paint;

    FloorLayer(int stage, double rValue, boolean paint) {
        this.stage = stage;
        this.rValue = rValue;
        this.paint = paint;
    }

    public boolean isDecking() {
        return this == TREATED_DECKING || this == CEDAR_DECKING || this == COMPOSITE_DECKING;
    }

    /** What goes on floor joists, which have no room for decking. */
    public static boolean isIndoors(FloorLayer layer) {
        return !layer.isDecking();
    }

    @Override
    public boolean canCover(BuildLayer current) {
        return stage() == 2 ? current == SUBFLOOR : BuildLayer.super.canCover(current);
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
        return isDecking() ? "decking" : "floor";
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
