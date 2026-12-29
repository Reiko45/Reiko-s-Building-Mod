package com.reiko.building.registry;

import com.reiko.building.BuildingMod;
import com.reiko.building.block.FireplaceSurroundBlock;
import com.reiko.building.climate.VentFinish;
import com.reiko.building.item.CableItem;
import com.reiko.building.item.ChimneyItem;
import com.reiko.building.item.DampProofingItem;
import com.reiko.building.item.DeckJoistsItem;
import com.reiko.building.item.DeviceItem;
import com.reiko.building.item.DownspoutItem;
import com.reiko.building.item.DuctItem;
import com.reiko.building.item.FramingHammerItem;
import com.reiko.building.item.GarageDoorItem;
import com.reiko.building.item.GarageOpenerItem;
import com.reiko.building.item.GarageRemoteItem;
import com.reiko.building.item.GutterItem;
import com.reiko.building.item.HintedBlockItem;
import com.reiko.building.item.InspectionMeterItem;
import com.reiko.building.item.LatticeItem;
import com.reiko.building.item.LayerItem;
import com.reiko.building.item.PavingItem;
import com.reiko.building.item.PorchRaftersItem;
import com.reiko.building.item.PostItem;
import com.reiko.building.item.PryBarItem;
import com.reiko.building.item.RailingItem;
import com.reiko.building.item.StairStringersItem;
import com.reiko.building.item.SurroundItem;
import com.reiko.building.item.VentItem;
import com.reiko.building.layer.ApplianceFinish;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.layer.CabinetFinish;
import com.reiko.building.layer.CeilingLayer;
import com.reiko.building.layer.ChimneyCap;
import com.reiko.building.layer.CounterLayer;
import com.reiko.building.layer.ExteriorLayer;
import com.reiko.building.layer.FloorLayer;
import com.reiko.building.layer.GarageFinish;
import com.reiko.building.layer.HearthLayer;
import com.reiko.building.layer.Insulation;
import com.reiko.building.layer.InteriorLayer;
import com.reiko.building.layer.MantelLayer;
import com.reiko.building.layer.MasonryFinish;
import com.reiko.building.layer.RoofLayer;
import com.reiko.building.layer.SinkLayer;
import com.reiko.building.layer.SkirtLayer;
import com.reiko.building.layer.SoffitLayer;
import com.reiko.building.layer.TubLayer;
import com.reiko.building.roughin.Cable;
import com.reiko.building.roughin.Device;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(BuildingMod.MODID);

    // Tools
    public static final DeferredItem<FramingHammerItem> FRAMING_HAMMER = ITEMS.registerItem("framing_hammer", FramingHammerItem::new, new Item.Properties().durability(500));
    public static final DeferredItem<PryBarItem> PRY_BAR = ITEMS.registerItem("pry_bar", PryBarItem::new, new Item.Properties().durability(500));
    public static final DeferredItem<InspectionMeterItem> INSPECTION_METER = ITEMS.registerItem("inspection_meter", InspectionMeterItem::new, new Item.Properties().stacksTo(1));

    // Parts
    public static final DeferredItem<Item> LUMBER = ITEMS.registerSimpleItem("lumber");
    public static final DeferredItem<Item> METAL_STUD = ITEMS.registerSimpleItem("metal_stud");
    public static final DeferredItem<Item> REBAR = ITEMS.registerSimpleItem("rebar");
    public static final DeferredItem<Item> READY_MIX = ITEMS.registerSimpleItem("ready_mix");

    // Foundation
    public static final DeferredItem<BlockItem> COMPACTED_GRAVEL = ITEMS.registerSimpleBlockItem(ModBlocks.COMPACTED_GRAVEL);
    public static final DeferredItem<BlockItem> CONCRETE_FORM = ITEMS.registerSimpleBlockItem(ModBlocks.CONCRETE_FORM);
    public static final DeferredItem<BlockItem> POURED_CONCRETE = ITEMS.registerSimpleBlockItem(ModBlocks.POURED_CONCRETE);
    public static final DeferredItem<BlockItem> REINFORCED_CONCRETE = ITEMS.registerSimpleBlockItem(ModBlocks.REINFORCED_CONCRETE);
    public static final DeferredItem<BlockItem> CINDER_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.CINDER_BLOCK);
    public static final DeferredItem<DampProofingItem> DAMP_PROOFING = ITEMS.registerItem("damp_proofing", DampProofingItem::new, new Item.Properties().durability(32));

    // Framing
    public static final DeferredItem<BlockItem> LVL_BEAM = ITEMS.registerSimpleBlockItem(ModBlocks.LVL_BEAM);
    public static final DeferredItem<BlockItem> STEEL_BEAM = ITEMS.registerSimpleBlockItem(ModBlocks.STEEL_BEAM);
    public static final DeferredItem<BlockItem> WOOD_WALL_FRAME = ITEMS.registerSimpleBlockItem(ModBlocks.WOOD_WALL_FRAME);
    public static final DeferredItem<BlockItem> WOOD_PARTITION_FRAME = ITEMS.registerSimpleBlockItem(ModBlocks.WOOD_PARTITION_FRAME);
    public static final DeferredItem<BlockItem> WOOD_OUTSIDE_CORNER = ITEMS.registerSimpleBlockItem(ModBlocks.WOOD_OUTSIDE_CORNER);
    public static final DeferredItem<BlockItem> WOOD_INSIDE_CORNER = ITEMS.registerSimpleBlockItem(ModBlocks.WOOD_INSIDE_CORNER);
    public static final DeferredItem<BlockItem> STEEL_WALL_FRAME = ITEMS.registerSimpleBlockItem(ModBlocks.STEEL_WALL_FRAME);
    public static final DeferredItem<BlockItem> STEEL_PARTITION_FRAME = ITEMS.registerSimpleBlockItem(ModBlocks.STEEL_PARTITION_FRAME);
    public static final DeferredItem<BlockItem> STEEL_OUTSIDE_CORNER = ITEMS.registerSimpleBlockItem(ModBlocks.STEEL_OUTSIDE_CORNER);
    public static final DeferredItem<BlockItem> STEEL_INSIDE_CORNER = ITEMS.registerSimpleBlockItem(ModBlocks.STEEL_INSIDE_CORNER);
    public static final DeferredItem<BlockItem> FLOOR_JOISTS = ITEMS.registerSimpleBlockItem(ModBlocks.FLOOR_JOISTS);
    public static final DeferredItem<BlockItem> ROOF_RAFTERS = ITEMS.registerSimpleBlockItem(ModBlocks.ROOF_RAFTERS);
    public static final DeferredItem<StairStringersItem> STAIR_STRINGERS = ITEMS.registerItem("stair_stringers",
            properties -> new StairStringersItem(ModBlocks.STAIR_STRINGERS.get(), properties));

    // Shell
    public static final DeferredItem<LayerItem> OSB_SHEATHING = layer("osb_sheathing", SoundEvents.WOOD_PLACE, ExteriorLayer.SHEATHING, RoofLayer.DECKING);
    public static final DeferredItem<LayerItem> HOUSE_WRAP = layer("house_wrap", SoundEvents.WOOL_PLACE, ExteriorLayer.WRAPPED);
    public static final DeferredItem<LayerItem> ROOFING_UNDERLAYMENT = layer("roofing_underlayment", SoundEvents.WOOL_PLACE, RoofLayer.UNDERLAYMENT);

    // Rough-in: what goes into the open walls
    public static final DeferredItem<HintedBlockItem> BREAKER_PANEL = hinted(ModBlocks.BREAKER_PANEL, "breaker_panel");
    public static final Map<Cable, DeferredItem<CableItem>> CABLES = cables();
    public static final DeferredItem<DeviceItem> ELECTRICAL_BOX = device("electrical_box", Device.BOX);
    public static final DeferredItem<HintedBlockItem> WATER_MAIN = hinted(ModBlocks.WATER_MAIN, "water_main");

    // Heating and cooling
    public static final DeferredItem<HintedBlockItem> CENTRAL_FURNACE = hinted(ModBlocks.CENTRAL_FURNACE, "central_furnace.1", "central_furnace.2");
    public static final DeferredItem<HintedBlockItem> AIR_CONDITIONER = hinted(ModBlocks.AIR_CONDITIONER, "air_conditioner.1", "air_conditioner.2");
    public static final DeferredItem<HintedBlockItem> THERMOSTAT = hinted(ModBlocks.THERMOSTAT, "thermostat.1", "thermostat.2", "thermostat.3");
    public static final DeferredItem<DuctItem> DUCT = ITEMS.registerItem("duct", properties -> new DuctItem(ModBlocks.DUCT.get(), properties));
    public static final Map<VentFinish, DeferredItem<VentItem>> VENTS = vents();

    // Insulation
    public static final DeferredItem<LayerItem> FIBERGLASS_BATT = layer("fiberglass_batt", SoundEvents.WOOL_PLACE, Insulation.FIBERGLASS);
    public static final DeferredItem<LayerItem> MINERAL_WOOL_BATT = layer("mineral_wool_batt", SoundEvents.WOOL_PLACE, Insulation.MINERAL_WOOL);
    public static final DeferredItem<LayerItem> SPRAY_FOAM = tub("spray_foam", 16, SoundEvents.SLIME_BLOCK_PLACE, Insulation.SPRAY_FOAM);

    // Drywall
    public static final DeferredItem<LayerItem> DRYWALL_SHEET = layer("drywall_sheet", SoundEvents.STONE_PLACE, InteriorLayer.DRYWALL, CeilingLayer.DRYWALL);
    public static final DeferredItem<LayerItem> JOINT_COMPOUND = tub("joint_compound", 32, SoundEvents.MUD_PLACE, InteriorLayer.TAPED, CeilingLayer.TAPED);

    // Exterior finishes
    public static final DeferredItem<LayerItem> WHITE_SIDING = layer("white_siding", SoundEvents.WOOD_PLACE, ExteriorLayer.WHITE_SIDING);
    public static final DeferredItem<LayerItem> GRAY_SIDING = layer("gray_siding", SoundEvents.WOOD_PLACE, ExteriorLayer.GRAY_SIDING);
    public static final DeferredItem<LayerItem> BLUE_SIDING = layer("blue_siding", SoundEvents.WOOD_PLACE, ExteriorLayer.BLUE_SIDING);
    public static final DeferredItem<LayerItem> CEDAR_SHINGLE = layer("cedar_shingle", SoundEvents.WOOD_PLACE, ExteriorLayer.CEDAR_SHINGLE);
    public static final DeferredItem<LayerItem> BOARD_BATTEN = layer("board_batten", SoundEvents.WOOD_PLACE, ExteriorLayer.BOARD_BATTEN);
    public static final DeferredItem<LayerItem> RED_BRICK = layer("red_brick", SoundEvents.STONE_PLACE, ExteriorLayer.RED_BRICK, MasonryFinish.RED_BRICK);
    public static final DeferredItem<LayerItem> STONE_VENEER = layer("stone_veneer", SoundEvents.STONE_PLACE, ExteriorLayer.STONE_VENEER, MasonryFinish.STONE_VENEER);
    public static final DeferredItem<LayerItem> STUCCO = tub("stucco", 32, SoundEvents.MUD_PLACE, ExteriorLayer.STUCCO, MasonryFinish.STUCCO);
    public static final DeferredItem<LayerItem> CHARCOAL_SHINGLE = layer("charcoal_shingle", SoundEvents.STONE_PLACE, RoofLayer.CHARCOAL_SHINGLE);
    public static final DeferredItem<LayerItem> BROWN_SHINGLE = layer("brown_shingle", SoundEvents.STONE_PLACE, RoofLayer.BROWN_SHINGLE);
    public static final DeferredItem<LayerItem> STANDING_SEAM = layer("standing_seam", SoundEvents.METAL_PLACE, RoofLayer.STANDING_SEAM);
    public static final DeferredItem<LayerItem> CLAY_TILE = layer("clay_tile", SoundEvents.STONE_PLACE, RoofLayer.CLAY_TILE);
    public static final DeferredItem<LayerItem> SLATE = layer("slate", SoundEvents.STONE_PLACE, RoofLayer.SLATE);
    public static final DeferredItem<LayerItem> CEDAR_SHAKE = layer("cedar_shake", SoundEvents.WOOD_PLACE, RoofLayer.CEDAR_SHAKE);
    public static final DeferredItem<LayerItem> WHITE_SOFFIT = layer("white_soffit", SoundEvents.WOOD_PLACE, SoffitLayer.WHITE_SOFFIT);
    public static final DeferredItem<LayerItem> WOOD_SOFFIT = layer("wood_soffit", SoundEvents.WOOD_PLACE, SoffitLayer.WOOD_SOFFIT);

    // Interior finishes
    public static final DeferredItem<LayerItem> WHITE_PAINT = tub("white_paint", 32, SoundEvents.SLIME_BLOCK_PLACE, InteriorLayer.WHITE_PAINT, CeilingLayer.WHITE_PAINT, CabinetFinish.WHITE_PAINT, ApplianceFinish.WHITE_PAINT,
            MasonryFinish.WHITE_PAINT, MantelLayer.WHITE_PAINT, GarageFinish.WHITE_PAINT);
    public static final DeferredItem<LayerItem> CREAM_PAINT = tub("cream_paint", 32, SoundEvents.SLIME_BLOCK_PLACE, InteriorLayer.CREAM_PAINT, CabinetFinish.CREAM_PAINT, ApplianceFinish.CREAM_PAINT,
            MasonryFinish.CREAM_PAINT, MantelLayer.CREAM_PAINT, GarageFinish.CREAM_PAINT);
    public static final DeferredItem<LayerItem> GRAY_PAINT = tub("gray_paint", 32, SoundEvents.SLIME_BLOCK_PLACE, InteriorLayer.GRAY_PAINT, CabinetFinish.GRAY_PAINT, ApplianceFinish.GRAY_PAINT,
            MasonryFinish.GRAY_PAINT, MantelLayer.GRAY_PAINT, GarageFinish.GRAY_PAINT);
    public static final DeferredItem<LayerItem> SAGE_PAINT = tub("sage_paint", 32, SoundEvents.SLIME_BLOCK_PLACE, InteriorLayer.SAGE_PAINT, CabinetFinish.SAGE_PAINT, ApplianceFinish.SAGE_PAINT,
            MasonryFinish.SAGE_PAINT, MantelLayer.SAGE_PAINT, GarageFinish.SAGE_PAINT);
    public static final DeferredItem<LayerItem> NAVY_PAINT = tub("navy_paint", 32, SoundEvents.SLIME_BLOCK_PLACE, InteriorLayer.NAVY_PAINT, CabinetFinish.NAVY_PAINT, ApplianceFinish.NAVY_PAINT,
            MasonryFinish.NAVY_PAINT, MantelLayer.NAVY_PAINT, GarageFinish.NAVY_PAINT);
    public static final DeferredItem<LayerItem> TERRACOTTA_PAINT = tub("terracotta_paint", 32, SoundEvents.SLIME_BLOCK_PLACE, InteriorLayer.TERRACOTTA_PAINT, CabinetFinish.TERRACOTTA_PAINT, ApplianceFinish.TERRACOTTA_PAINT,
            MasonryFinish.TERRACOTTA_PAINT, MantelLayer.TERRACOTTA_PAINT, GarageFinish.TERRACOTTA_PAINT);
    public static final DeferredItem<LayerItem> BLUSH_PAINT = tub("blush_paint", 32, SoundEvents.SLIME_BLOCK_PLACE, InteriorLayer.BLUSH_PAINT, CabinetFinish.BLUSH_PAINT, ApplianceFinish.BLUSH_PAINT,
            MasonryFinish.BLUSH_PAINT, MantelLayer.BLUSH_PAINT, GarageFinish.BLUSH_PAINT);
    public static final DeferredItem<LayerItem> CHARCOAL_PAINT = tub("charcoal_paint", 32, SoundEvents.SLIME_BLOCK_PLACE, InteriorLayer.CHARCOAL_PAINT, CabinetFinish.CHARCOAL_PAINT, ApplianceFinish.CHARCOAL_PAINT,
            MasonryFinish.CHARCOAL_PAINT, MantelLayer.CHARCOAL_PAINT, GarageFinish.CHARCOAL_PAINT);
    public static final DeferredItem<LayerItem> WALLPAPER = layer("wallpaper", SoundEvents.WOOL_PLACE, InteriorLayer.WALLPAPER);
    public static final DeferredItem<LayerItem> SHIPLAP = layer("shiplap", SoundEvents.WOOD_PLACE, InteriorLayer.SHIPLAP);
    public static final DeferredItem<LayerItem> WAINSCOTING = layer("wainscoting", SoundEvents.WOOD_PLACE, InteriorLayer.WAINSCOTING);
    public static final DeferredItem<LayerItem> WOOD_PANELING = layer("wood_paneling", SoundEvents.WOOD_PLACE, InteriorLayer.WOOD_PANELING);
    public static final DeferredItem<LayerItem> SUBWAY_TILE = layer("subway_tile", SoundEvents.STONE_PLACE, InteriorLayer.SUBWAY_TILE, TubLayer.SUBWAY_TILE);
    public static final DeferredItem<LayerItem> POPCORN_TEXTURE = tub("popcorn_texture", 32, SoundEvents.MUD_PLACE, CeilingLayer.POPCORN);
    public static final DeferredItem<LayerItem> BEADBOARD = layer("beadboard", SoundEvents.WOOD_PLACE, CeilingLayer.BEADBOARD, SoffitLayer.BEADBOARD);

    // Floors
    public static final DeferredItem<LayerItem> SUBFLOOR = layer("subfloor", SoundEvents.WOOD_PLACE, FloorLayer.SUBFLOOR);
    public static final DeferredItem<LayerItem> OAK_HARDWOOD = layer("oak_hardwood", SoundEvents.WOOD_PLACE, FloorLayer.OAK_HARDWOOD);
    public static final DeferredItem<LayerItem> WALNUT_HARDWOOD = layer("walnut_hardwood", SoundEvents.WOOD_PLACE, FloorLayer.WALNUT_HARDWOOD);
    public static final DeferredItem<LayerItem> GRAY_CARPET = layer("gray_carpet", SoundEvents.WOOL_PLACE, FloorLayer.GRAY_CARPET);
    public static final DeferredItem<LayerItem> BEIGE_CARPET = layer("beige_carpet", SoundEvents.WOOL_PLACE, FloorLayer.BEIGE_CARPET);
    public static final DeferredItem<LayerItem> CERAMIC_TILE = layer("ceramic_tile", SoundEvents.STONE_PLACE, FloorLayer.CERAMIC_TILE, TubLayer.CERAMIC_TILE);
    public static final DeferredItem<LayerItem> MARBLE_TILE = layer("marble_tile", SoundEvents.STONE_PLACE, FloorLayer.MARBLE_TILE, TubLayer.MARBLE_TILE);

    // Outlets, switches, lights and faucets
    public static final DeferredItem<DeviceItem> OUTLET = device("outlet", Device.OUTLET);
    public static final DeferredItem<DeviceItem> LIGHT_SWITCH = device("light_switch", Device.SWITCH);
    public static final DeferredItem<HintedBlockItem> RECESSED_LIGHT = hinted(ModBlocks.RECESSED_LIGHT, "light");
    public static final DeferredItem<HintedBlockItem> CEILING_LIGHT = hinted(ModBlocks.CEILING_LIGHT, "light");
    public static final DeferredItem<HintedBlockItem> PENDANT_LIGHT = hinted(ModBlocks.PENDANT_LIGHT, "light");
    public static final DeferredItem<HintedBlockItem> WALL_SCONCE = hinted(ModBlocks.WALL_SCONCE, "light");
    public static final DeferredItem<HintedBlockItem> PORCH_LIGHT = hinted(ModBlocks.PORCH_LIGHT, "light");
    public static final DeferredItem<HintedBlockItem> FAUCET = hinted(ModBlocks.FAUCET, "water_fixture");
    public static final DeferredItem<HintedBlockItem> SHOWER_HEAD = hinted(ModBlocks.SHOWER_HEAD, "water_fixture");

    // Cabinets and counters
    public static final DeferredItem<HintedBlockItem> BASE_CABINET = hinted(ModBlocks.BASE_CABINET, "base_cabinet");
    public static final DeferredItem<HintedBlockItem> DRAWER_CABINET = hinted(ModBlocks.DRAWER_CABINET, "drawer_cabinet");
    public static final DeferredItem<HintedBlockItem> WALL_CABINET = hinted(ModBlocks.WALL_CABINET, "wall_cabinet");
    public static final DeferredItem<HintedBlockItem> GLASS_WALL_CABINET = hinted(ModBlocks.GLASS_WALL_CABINET, "wall_cabinet");
    public static final DeferredItem<LayerItem> WALNUT_STAIN = tub("walnut_stain", 32, SoundEvents.SLIME_BLOCK_PLACE, CabinetFinish.WALNUT_STAIN, MantelLayer.WALNUT_STAIN, GarageFinish.WALNUT_STAIN);
    public static final DeferredItem<LayerItem> BUTCHER_BLOCK = layer("butcher_block", SoundEvents.WOOD_PLACE, CounterLayer.BUTCHER_BLOCK);
    public static final DeferredItem<LayerItem> WHITE_QUARTZ = layer("white_quartz", SoundEvents.STONE_PLACE, CounterLayer.WHITE_QUARTZ);
    public static final DeferredItem<LayerItem> MARBLE = layer("marble", SoundEvents.STONE_PLACE, CounterLayer.MARBLE);
    public static final DeferredItem<LayerItem> BROWN_GRANITE = layer("brown_granite", SoundEvents.STONE_PLACE, CounterLayer.BROWN_GRANITE);
    public static final DeferredItem<LayerItem> BLACK_GRANITE = layer("black_granite", SoundEvents.STONE_PLACE, CounterLayer.BLACK_GRANITE);

    // Appliances
    public static final DeferredItem<HintedBlockItem> STOVE = hinted(ModBlocks.STOVE, "stove.1", "stove.2");
    public static final DeferredItem<HintedBlockItem> FRIDGE = hinted(ModBlocks.FRIDGE, "fridge.1", "fridge.2");
    public static final DeferredItem<HintedBlockItem> DISHWASHER = hinted(ModBlocks.DISHWASHER, "dishwasher.1", "dishwasher.2");
    public static final DeferredItem<HintedBlockItem> RANGE_HOOD = hinted(ModBlocks.RANGE_HOOD, "range_hood.1", "range_hood.2");

    // Sinks, toilet and tubs
    public static final DeferredItem<LayerItem> STAINLESS_SINK = layer("stainless_sink", SoundEvents.METAL_PLACE, SinkLayer.STAINLESS_SINK);
    public static final DeferredItem<LayerItem> FARMHOUSE_SINK = layer("farmhouse_sink", SoundEvents.STONE_PLACE, SinkLayer.FARMHOUSE_SINK);
    public static final DeferredItem<LayerItem> VANITY_SINK = layer("vanity_sink", SoundEvents.STONE_PLACE, SinkLayer.VANITY_SINK);
    public static final DeferredItem<HintedBlockItem> PEDESTAL_SINK = hinted(ModBlocks.PEDESTAL_SINK, "floor_fixture");
    public static final DeferredItem<HintedBlockItem> TOILET = hinted(ModBlocks.TOILET, "floor_fixture");
    public static final DeferredItem<HintedBlockItem> ALCOVE_BATHTUB = hinted(ModBlocks.ALCOVE_BATHTUB, "bathtub");
    public static final DeferredItem<HintedBlockItem> CLAWFOOT_BATHTUB = hinted(ModBlocks.CLAWFOOT_BATHTUB, "bathtub");

    // Fireplaces and chimneys
    public static final DeferredItem<HintedBlockItem> FIREPLACE = hinted(ModBlocks.FIREPLACE, "fireplace.1", "fireplace.2", "fireplace.3");
    public static final DeferredItem<ChimneyItem> CHIMNEY = ITEMS.registerItem("chimney", properties -> new ChimneyItem(ModBlocks.CHIMNEY.get(), properties));
    public static final DeferredItem<LayerItem> CLAY_CHIMNEY_POT = layer("clay_chimney_pot", SoundEvents.DECORATED_POT_PLACE, ChimneyCap.CLAY_CHIMNEY_POT);
    public static final DeferredItem<LayerItem> STEEL_CHIMNEY_CAP = layer("steel_chimney_cap", SoundEvents.METAL_PLACE, ChimneyCap.STEEL_CHIMNEY_CAP);
    public static final DeferredItem<LayerItem> COPPER_CHIMNEY_CAP = layer("copper_chimney_cap", SoundEvents.COPPER_PLACE, ChimneyCap.COPPER_CHIMNEY_CAP);
    public static final DeferredItem<SurroundItem> FIREPLACE_MANTEL = ITEMS.registerItem("fireplace_mantel", properties ->
            new SurroundItem(ModBlocks.FIREPLACE_SURROUND.get(), FireplaceSurroundBlock.MANTEL, MantelLayer.OAK, SoundEvents.WOOD_PLACE, properties, "fireplace_mantel"));
    public static final DeferredItem<SurroundItem> BRICK_HEARTH = hearth("brick_hearth", HearthLayer.BRICK_HEARTH);
    public static final DeferredItem<SurroundItem> SLATE_HEARTH = hearth("slate_hearth", HearthLayer.SLATE_HEARTH);
    public static final DeferredItem<SurroundItem> MARBLE_HEARTH = hearth("marble_hearth", HearthLayer.MARBLE_HEARTH);

    // Openings and trim
    public static final DeferredItem<BlockItem> VINYL_WINDOW = ITEMS.registerSimpleBlockItem(ModBlocks.VINYL_WINDOW);
    public static final DeferredItem<DoubleHighBlockItem> INTERIOR_DOOR = ITEMS.registerItem("interior_door",
            properties -> new DoubleHighBlockItem(ModBlocks.INTERIOR_DOOR.get(), properties));
    public static final DeferredItem<DoubleHighBlockItem> ENTRY_DOOR = ITEMS.registerItem("entry_door",
            properties -> new DoubleHighBlockItem(ModBlocks.ENTRY_DOOR.get(), properties));
    public static final DeferredItem<BlockItem> BASEBOARD = ITEMS.registerSimpleBlockItem(ModBlocks.BASEBOARD);
    public static final DeferredItem<BlockItem> CHAIR_RAIL = ITEMS.registerSimpleBlockItem(ModBlocks.CHAIR_RAIL);
    public static final DeferredItem<BlockItem> CROWN_MOLDING = ITEMS.registerSimpleBlockItem(ModBlocks.CROWN_MOLDING);

    // Garage
    public static final DeferredItem<GarageDoorItem> GARAGE_DOOR = ITEMS.registerItem("garage_door", properties -> new GarageDoorItem(ModBlocks.GARAGE_DOOR.get(), properties));
    public static final DeferredItem<GarageDoorItem> CARRIAGE_GARAGE_DOOR = ITEMS.registerItem("carriage_garage_door",
            properties -> new GarageDoorItem(ModBlocks.CARRIAGE_GARAGE_DOOR.get(), properties));
    public static final DeferredItem<GarageOpenerItem> GARAGE_OPENER = ITEMS.registerItem("garage_opener", properties -> new GarageOpenerItem(ModBlocks.GARAGE_OPENER.get(), properties));
    public static final DeferredItem<HintedBlockItem> GARAGE_BUTTON = hinted(ModBlocks.GARAGE_BUTTON, "garage_button.1", "garage_button.2");
    public static final DeferredItem<GarageRemoteItem> GARAGE_REMOTE = ITEMS.registerItem("garage_remote", GarageRemoteItem::new, new Item.Properties().stacksTo(1));

    // Railings
    public static final DeferredItem<RailingItem> OAK_RAILING = railing(ModBlocks.OAK_RAILING);
    public static final DeferredItem<RailingItem> WALNUT_RAILING = railing(ModBlocks.WALNUT_RAILING);
    public static final DeferredItem<RailingItem> WHITE_RAILING = railing(ModBlocks.WHITE_RAILING);
    public static final DeferredItem<RailingItem> IRON_RAILING = railing(ModBlocks.IRON_RAILING);
    public static final DeferredItem<RailingItem> GLASS_RAILING = railing(ModBlocks.GLASS_RAILING);

    // Decks and porches
    public static final DeferredItem<DeckJoistsItem> DECK_JOISTS = ITEMS.registerItem("deck_joists", properties -> new DeckJoistsItem(ModBlocks.DECK_JOISTS.get(), properties));
    public static final DeferredItem<LayerItem> TREATED_DECKING = layer("treated_decking", SoundEvents.WOOD_PLACE, FloorLayer.TREATED_DECKING);
    public static final DeferredItem<LayerItem> CEDAR_DECKING = layer("cedar_decking", SoundEvents.WOOD_PLACE, FloorLayer.CEDAR_DECKING);
    public static final DeferredItem<LayerItem> COMPOSITE_DECKING = layer("composite_decking", SoundEvents.WOOD_PLACE, FloorLayer.COMPOSITE_DECKING);
    public static final DeferredItem<LatticeItem> WHITE_LATTICE = lattice(ModBlocks.WHITE_LATTICE, SkirtLayer.WHITE_LATTICE);
    public static final DeferredItem<LatticeItem> CEDAR_LATTICE = lattice(ModBlocks.CEDAR_LATTICE, SkirtLayer.CEDAR_LATTICE);
    public static final DeferredItem<PostItem> DECK_POST = post(ModBlocks.DECK_POST, "deck_post");
    public static final DeferredItem<PostItem> CEDAR_POST = post(ModBlocks.CEDAR_POST, "porch_post");
    public static final DeferredItem<PostItem> SQUARE_COLUMN = post(ModBlocks.SQUARE_COLUMN, "porch_post");
    public static final DeferredItem<PostItem> ROUND_COLUMN = post(ModBlocks.ROUND_COLUMN, "porch_post");
    public static final DeferredItem<HintedBlockItem> CEDAR_BEAM = hinted(ModBlocks.CEDAR_BEAM, "porch_beam");
    public static final DeferredItem<HintedBlockItem> WHITE_BEAM = hinted(ModBlocks.WHITE_BEAM, "porch_beam");
    public static final DeferredItem<PorchRaftersItem> PORCH_RAFTERS = ITEMS.registerItem("porch_rafters", properties -> new PorchRaftersItem(ModBlocks.PORCH_RAFTERS.get(), properties));

    // Gutters
    public static final DeferredItem<GutterItem> WHITE_GUTTER = gutter(ModBlocks.WHITE_GUTTER);
    public static final DeferredItem<GutterItem> BRONZE_GUTTER = gutter(ModBlocks.BRONZE_GUTTER);
    public static final DeferredItem<GutterItem> COPPER_GUTTER = gutter(ModBlocks.COPPER_GUTTER);
    public static final DeferredItem<DownspoutItem> WHITE_DOWNSPOUT = downspout(ModBlocks.WHITE_DOWNSPOUT);
    public static final DeferredItem<DownspoutItem> BRONZE_DOWNSPOUT = downspout(ModBlocks.BRONZE_DOWNSPOUT);
    public static final DeferredItem<DownspoutItem> COPPER_DOWNSPOUT = downspout(ModBlocks.COPPER_DOWNSPOUT);

    // Driveways and walkways
    public static final DeferredItem<PavingItem> CONCRETE_DRIVEWAY = paving(ModBlocks.CONCRETE_DRIVEWAY, "driveway");
    public static final DeferredItem<PavingItem> AGGREGATE_DRIVEWAY = paving(ModBlocks.AGGREGATE_DRIVEWAY, "driveway");
    public static final DeferredItem<PavingItem> STAMPED_DRIVEWAY = paving(ModBlocks.STAMPED_DRIVEWAY, "driveway");
    public static final DeferredItem<PavingItem> CONCRETE_DRIVEWAY_SLOPE = paving(ModBlocks.CONCRETE_DRIVEWAY_SLOPE, "driveway_slope");
    public static final DeferredItem<PavingItem> AGGREGATE_DRIVEWAY_SLOPE = paving(ModBlocks.AGGREGATE_DRIVEWAY_SLOPE, "driveway_slope");
    public static final DeferredItem<PavingItem> STAMPED_DRIVEWAY_SLOPE = paving(ModBlocks.STAMPED_DRIVEWAY_SLOPE, "driveway_slope");
    public static final DeferredItem<PavingItem> CONCRETE_WALKWAY = paving(ModBlocks.CONCRETE_WALKWAY, "walkway");
    public static final DeferredItem<PavingItem> AGGREGATE_WALKWAY = paving(ModBlocks.AGGREGATE_WALKWAY, "walkway");
    public static final DeferredItem<PavingItem> STAMPED_WALKWAY = paving(ModBlocks.STAMPED_WALKWAY, "walkway");

    private ModItems() {
    }

    /** The item for a box, or for what is mounted on one. */
    public static DeviceItem deviceItem(Device device) {
        return switch (device) {
            case BOX -> ELECTRICAL_BOX.get();
            case OUTLET -> OUTLET.get();
            case SWITCH -> LIGHT_SWITCH.get();
            case NONE -> throw new IllegalArgumentException("There is no item for nothing");
        };
    }

    private static DeferredItem<HintedBlockItem> hinted(DeferredBlock<?> block, String... hints) {
        return ITEMS.registerItem(block.getId().getPath(), properties -> new HintedBlockItem(block.get(), properties, hints));
    }

    private static DeferredItem<SurroundItem> hearth(String name, HearthLayer layer) {
        return ITEMS.registerItem(name, properties -> new SurroundItem(ModBlocks.FIREPLACE_SURROUND.get(), FireplaceSurroundBlock.HEARTH, layer, SoundEvents.STONE_PLACE, properties, "hearth"));
    }

    private static DeferredItem<PavingItem> paving(DeferredBlock<?> block, String hint) {
        return ITEMS.registerItem(block.getId().getPath(), properties -> new PavingItem(block.get(), properties, hint + ".1", hint + ".2"));
    }

    private static DeferredItem<LatticeItem> lattice(DeferredBlock<?> block, SkirtLayer layer) {
        return ITEMS.registerItem(block.getId().getPath(), properties -> new LatticeItem(block.get(), layer, properties));
    }

    private static DeferredItem<PostItem> post(DeferredBlock<?> block, String hint) {
        return ITEMS.registerItem(block.getId().getPath(), properties -> new PostItem(block.get(), properties, hint));
    }

    private static DeferredItem<GutterItem> gutter(DeferredBlock<?> block) {
        return ITEMS.registerItem(block.getId().getPath(), properties -> new GutterItem(block.get(), properties));
    }

    private static DeferredItem<DownspoutItem> downspout(DeferredBlock<?> block) {
        return ITEMS.registerItem(block.getId().getPath(), properties -> new DownspoutItem(block.get(), properties));
    }

    private static DeferredItem<RailingItem> railing(DeferredBlock<?> block) {
        return ITEMS.registerItem(block.getId().getPath(), properties -> new RailingItem(block.get(), properties));
    }

    private static DeferredItem<DeviceItem> device(String name, Device device) {
        return ITEMS.registerItem(name, properties -> new DeviceItem(device, properties));
    }

    private static Map<VentFinish, DeferredItem<VentItem>> vents() {
        Map<VentFinish, DeferredItem<VentItem>> vents = new EnumMap<>(VentFinish.class);
        for (VentFinish finish : VentFinish.values()) {
            if (finish != VentFinish.NONE) {
                vents.put(finish, ITEMS.registerItem(finish.getSerializedName() + "_vent", properties -> new VentItem(finish, properties)));
            }
        }
        return vents;
    }

    private static Map<Cable, DeferredItem<CableItem>> cables() {
        Map<Cable, DeferredItem<CableItem>> cables = new EnumMap<>(Cable.class);
        for (Cable cable : Cable.values()) {
            cables.put(cable, ITEMS.registerItem(cable.getSerializedName() + "_cable", properties -> new CableItem(cable, properties)));
        }
        return cables;
    }

    /** A sheet, board or roll: one item covers one block and can be salvaged. */
    private static DeferredItem<LayerItem> layer(String name, SoundEvent sound, BuildLayer... layers) {
        return ITEMS.registerItem(name, properties -> new LayerItem(properties, () -> sound, layers));
    }

    /** A can or tub that covers several blocks before it runs out. */
    private static DeferredItem<LayerItem> tub(String name, int uses, SoundEvent sound, BuildLayer... layers) {
        return ITEMS.registerItem(name, properties -> new LayerItem(properties, () -> sound, layers), new Item.Properties().durability(uses));
    }
}
