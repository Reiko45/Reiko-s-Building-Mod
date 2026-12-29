package com.reiko.building;

import com.reiko.building.climate.AirDucts;
import com.reiko.building.registry.ModBlockEntities;
import com.reiko.building.registry.ModBlocks;
import com.reiko.building.registry.ModComponents;
import com.reiko.building.registry.ModEntities;
import com.reiko.building.registry.ModItems;
import com.reiko.building.registry.ModMenus;
import com.reiko.building.registry.ModTabs;
import com.reiko.building.roughin.Circuits;
import com.reiko.building.roughin.RoughIn;
import com.reiko.building.roughin.RoughInPayload;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;

@Mod(BuildingMod.MODID)
public class BuildingMod {
    public static final String MODID = "reikosbuilding";

    public BuildingMod(IEventBus modBus) {
        ModBlocks.BLOCKS.register(modBus);
        ModComponents.TYPES.register(modBus);
        ModItems.ITEMS.register(modBus);
        ModBlockEntities.TYPES.register(modBus);
        ModEntities.TYPES.register(modBus);
        ModMenus.TYPES.register(modBus);
        ModTabs.TABS.register(modBus);
        modBus.addListener(RoughInPayload::register);
        modBus.addListener(ModBlockEntities::registerCapabilities);
        NeoForge.EVENT_BUS.addListener(RoughIn::sendWithChunk);
        NeoForge.EVENT_BUS.addListener(Circuits::chunkTicketChanged);
        NeoForge.EVENT_BUS.addListener(Circuits::afterTick);
        NeoForge.EVENT_BUS.addListener(AirDucts::afterTick);
    }
}
