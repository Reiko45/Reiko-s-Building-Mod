package com.reiko.building.layer;

import java.util.Locale;

/** What closes the gap between a low deck and the ground. */
public enum SkirtLayer implements BuildLayer {
    NONE(0),
    WHITE_LATTICE(1),
    CEDAR_LATTICE(1);

    private final int stage;

    SkirtLayer(int stage) {
        this.stage = stage;
    }

    @Override
    public int stage() {
        return stage;
    }

    @Override
    public BuildLayer atStage(int stage) {
        return BuildLayer.firstAtStage(values(), stage);
    }

    @Override
    public String surface() {
        return "skirt";
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
