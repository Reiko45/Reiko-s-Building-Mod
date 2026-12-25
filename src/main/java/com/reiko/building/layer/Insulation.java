package com.reiko.building.layer;

import java.util.Locale;

/** What fills the cavity between studs or joists. */
public enum Insulation implements BuildLayer {
    NONE(0, 0, false),
    FIBERGLASS(1, 13, false),
    MINERAL_WOOL(1, 15, false),
    SPRAY_FOAM(1, 21, false);

    private final int stage;
    private final double rValue;
    private final boolean paint;

    Insulation(int stage, double rValue, boolean paint) {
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
        return "insulation";
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    @Override
    public boolean canCover(BuildLayer current) {
        return current == NONE;
    }
}
