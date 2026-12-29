package com.reiko.building.client;

import com.reiko.building.BuildingMod;
import com.reiko.building.compat.BuildCraftClient;
import com.reiko.building.registry.ModBlockEntities;
import com.reiko.building.registry.ModBlocks;
import com.reiko.building.registry.ModEntities;
import com.reiko.building.registry.ModMenus;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.resources.model.MultiPartBakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.GrassColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = BuildingMod.MODID, dist = Dist.CLIENT)
public class BuildingModClient {
    public BuildingModClient(IEventBus modBus) {
        modBus.addListener(BuildingModClient::registerLoaders);
        modBus.addListener(BuildingModClient::sharePartLists);
        modBus.addListener(RoughInLook::registerModels);
        modBus.addListener(RoughInLook::collectModels);
        modBus.addListener(BuildCraftClient::registerRenderers);
        modBus.addListener(StoveRenderer::registerModels);
        modBus.addListener((RegisterMenuScreensEvent event) -> event.register(ModMenus.STOVE.get(), StoveScreen::new));
        // Players sit on something that cannot be seen.
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerEntityRenderer(ModEntities.SEAT.get(), NoopRenderer::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerBlockEntityRenderer(ModBlockEntities.STOVE.get(), StoveRenderer::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerBlockEntityRenderer(ModBlockEntities.DISHWASHER.get(), DishwasherRenderer::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerBlockEntityRenderer(ModBlockEntities.GARAGE_DOOR.get(), GarageDoorRenderer::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerBlockEntityRenderer(ModBlockEntities.AIR_CONDITIONER.get(), AirConditionerRenderer::new));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) -> event.registerBlockEntityRenderer(ModBlockEntities.THERMOSTAT.get(), ThermostatRenderer::new));
        modBus.addListener((RegisterColorHandlersEvent.Block event) -> event.register(PavingModel::color, ModBlocks.CONCRETE_WALKWAY.get(), ModBlocks.AGGREGATE_WALKWAY.get(), ModBlocks.STAMPED_WALKWAY.get()));
        modBus.addListener((RegisterColorHandlersEvent.Item event) -> event.register((stack, index) -> index == 0 ? 0xFF000000 | GrassColor.getDefaultColor() : -1,
                ModBlocks.CONCRETE_WALKWAY.get(), ModBlocks.AGGREGATE_WALKWAY.get(), ModBlocks.STAMPED_WALKWAY.get()));
        NeoForge.EVENT_BUS.addListener(RoofOutline::draw);
    }

    private static void registerLoaders(ModelEvent.RegisterGeometryLoaders event) {
        event.register(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "relief"), new ReliefModel.Loader());
        event.register(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "roof"), new RoofModel.Loader());
        event.register(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "stairs"), new StairModel.Loader());
        event.register(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "railing"), new RailingModel.Loader());
        event.register(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "cabinet"), new CabinetModel.Loader());
        event.register(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "fixture"), new FixtureModel.Loader());
        event.register(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "appliance"), new ApplianceModel.Loader());
        event.register(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "deck"), new DeckModel.Loader());
        event.register(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "post"), new PostModel.Loader());
        event.register(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "beam"), new BeamModel.Loader());
        event.register(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "lattice"), new LatticeModel.Loader());
        event.register(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "gutter"), new GutterModel.Loader());
        event.register(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "downspout"), new DownspoutModel.Loader());
        event.register(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "masonry"), new MasonryModel.Loader());
        event.register(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "surround"), new SurroundModel.Loader());
        event.register(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "paving"), new PavingModel.Loader());
        event.register(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "duct"), new DuctModel.Loader());
        event.register(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "climate"), new ClimateModel.Loader());
    }

    /**
     * The game gives every block state its own copy of the block's part list. With thousands of wall states that
     * comes to hundreds of megabytes, so all states of a block are pointed at one list instead. The models
     * themselves stay separate, because each one caches the parts it shows and is read from several threads.
     */
    private static void sharePartLists(ModelEvent.ModifyBakingResult event) {
        Map<ResourceLocation, MultiPartBakedModel> first = new HashMap<>();
        event.getModels().replaceAll((location, model) -> {
            if (!location.id().getNamespace().equals(BuildingMod.MODID) || !(model instanceof MultiPartBakedModel multipart)) {
                return model;
            }
            return new ReliefModel.MultiPart(first.computeIfAbsent(location.id(), id -> multipart).selectors);
        });
    }
}
