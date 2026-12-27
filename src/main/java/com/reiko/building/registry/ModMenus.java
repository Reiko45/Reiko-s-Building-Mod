package com.reiko.building.registry;

import com.reiko.building.BuildingMod;
import com.reiko.building.fixture.StoveMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> TYPES = DeferredRegister.create(Registries.MENU, BuildingMod.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<StoveMenu>> STOVE = TYPES.register("stove", () -> new MenuType<>(StoveMenu::new, FeatureFlags.VANILLA_SET));

    private ModMenus() {
    }
}
