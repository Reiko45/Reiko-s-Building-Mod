package com.reiko.building.registry;

import com.reiko.building.BuildingMod;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What items remember. */
public final class ModComponents {
    public static final DeferredRegister.DataComponents TYPES = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, BuildingMod.MODID);

    /** The opener that a garage remote is paired with. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GlobalPos>> GARAGE_OPENER = TYPES.registerComponentType("garage_opener",
            builder -> builder.persistent(GlobalPos.CODEC).networkSynchronized(GlobalPos.STREAM_CODEC));

    private ModComponents() {
    }
}
