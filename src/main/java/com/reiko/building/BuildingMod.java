package com.reiko.building;

import com.reiko.building.registry.ModBlocks;
import com.reiko.building.registry.ModItems;
import com.reiko.building.registry.ModTabs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(BuildingMod.MODID)
public class BuildingMod {
    public static final String MODID = "reikosbuilding";

    public BuildingMod(IEventBus modBus) {
        ModBlocks.BLOCKS.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModTabs.TABS.register(modBus);
    }
}
