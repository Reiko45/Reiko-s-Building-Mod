package com.reiko.building.porch;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** How steep a porch roof is, by the rows of blocks it takes to rise by one block. */
public enum Pitch implements StringRepresentable {
    /** The only one before 0.10.2, so saved roofs that don't name theirs have it. */
    STEEP(4),
    GENTLE(8);

    private final int rows;

    Pitch(int rows) {
        this.rows = rows;
    }

    public int rows() {
        return rows;
    }

    /** How far one row rises, in sixteenths of a block. */
    public double rise() {
        return 16.0 / rows;
    }

    /** How far the roof rises for each unit of its depth. */
    public double slope() {
        return 1.0 / rows;
    }

    public Pitch other() {
        return this == STEEP ? GENTLE : STEEP;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
