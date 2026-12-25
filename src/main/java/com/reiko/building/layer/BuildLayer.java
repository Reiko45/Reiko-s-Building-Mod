package com.reiko.building.layer;

import com.reiko.building.BuildingMod;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

/**
 * One layer of a wall, floor, ceiling or roof. Layers of a surface go on in stage order: a layer
 * can only be installed over the stage directly beneath it.
 */
public interface BuildLayer extends StringRepresentable {
    /** 0 is the bare frame; the highest stage of a surface holds its finishes. */
    int stage();

    /** The first layer of this surface at the given stage. */
    BuildLayer atStage(int stage);

    /** Used in translation keys, e.g. "interior". */
    String surface();

    /** Rough imperial R-value this layer adds to the assembly. */
    default double rValue() {
        return 0;
    }

    /** Paint can go straight over paint. */
    default boolean isPaint() {
        return false;
    }

    /** What is left when this layer is pried off. */
    default BuildLayer afterRemoval() {
        return atStage(stage() - 1);
    }

    /** The layer whose item comes back when this one is pried off. */
    default BuildLayer salvage() {
        return this;
    }

    default boolean canCover(BuildLayer current) {
        return current.stage() == stage() - 1 || (isPaint() && current.isPaint() && current != this);
    }

    default Component displayName() {
        return Component.translatable("layer." + BuildingMod.MODID + "." + surface() + "." + getSerializedName());
    }

    static <T extends BuildLayer> T firstAtStage(T[] values, int stage) {
        for (T value : values) {
            if (value.stage() == stage) {
                return value;
            }
        }
        return values[0];
    }
}
