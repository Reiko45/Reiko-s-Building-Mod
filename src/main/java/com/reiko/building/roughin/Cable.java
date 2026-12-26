package com.reiko.building.roughin;

import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.util.StringRepresentable;

/**
 * Cable is told apart by the color of its jacket. Yellow carries power from the breaker panel. The others run from a
 * switch to its lights, and there are several so that switches in the same wall can be kept apart.
 */
public enum Cable implements StringRepresentable {
    YELLOW,
    RED,
    BLUE,
    WHITE;

    public static final Cable POWER = YELLOW;
    private static final Cable[] VALUES = values();

    public boolean isSwitched() {
        return this != POWER;
    }

    int bit() {
        return 1 << ordinal();
    }

    @Nullable
    static Cable byName(String name) {
        for (Cable cable : VALUES) {
            if (cable.getSerializedName().equals(name)) {
                return cable;
            }
        }
        return null;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
