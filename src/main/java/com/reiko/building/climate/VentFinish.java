package com.reiko.building.climate;

import java.util.Locale;
import net.minecraft.util.StringRepresentable;

/** The grille over an opening in a duct, if there is one. */
public enum VentFinish implements StringRepresentable {
    NONE, WHITE, BLACK, BRASS;

    static VentFinish byName(String name) {
        for (VentFinish finish : values()) {
            if (finish.getSerializedName().equals(name)) {
                return finish;
            }
        }
        return NONE;
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
