package com.reiko.building.registry;

import com.reiko.building.BuildingMod;
import com.reiko.building.block.AirConditionerBlock;
import com.reiko.building.block.AlcoveBathtubBlock;
import com.reiko.building.block.BaseCabinetBlock;
import com.reiko.building.block.BathtubBlock;
import com.reiko.building.block.BreakerPanelBlock;
import com.reiko.building.block.CasedDoorBlock;
import com.reiko.building.block.CeilingLightBlock;
import com.reiko.building.block.CentralFurnaceBlock;
import com.reiko.building.block.ChimneyBlock;
import com.reiko.building.block.ConcreteFormBlock;
import com.reiko.building.block.DeckFrameBlock;
import com.reiko.building.block.DishwasherBlock;
import com.reiko.building.block.DownspoutBlock;
import com.reiko.building.block.DrivewayBlock;
import com.reiko.building.block.DrivewaySlopeBlock;
import com.reiko.building.block.DuctBlock;
import com.reiko.building.block.FireplaceBlock;
import com.reiko.building.block.FireplaceSurroundBlock;
import com.reiko.building.block.FloorFrameBlock;
import com.reiko.building.block.FoundationBlock;
import com.reiko.building.block.FridgeBlock;
import com.reiko.building.block.GarageButtonBlock;
import com.reiko.building.block.GarageDoorBlock;
import com.reiko.building.block.GarageOpenerBlock;
import com.reiko.building.block.GutterBlock;
import com.reiko.building.block.LatticeBlock;
import com.reiko.building.block.LightFixture;
import com.reiko.building.block.PedestalSinkBlock;
import com.reiko.building.block.PorchBeamBlock;
import com.reiko.building.block.PorchRoofBlock;
import com.reiko.building.block.PostBlock;
import com.reiko.building.block.RailingBlock;
import com.reiko.building.block.RangeHoodBlock;
import com.reiko.building.block.RoofFrameBlock;
import com.reiko.building.block.SinkCabinetBlock;
import com.reiko.building.block.StairFrameBlock;
import com.reiko.building.block.StoveBlock;
import com.reiko.building.block.ThermostatBlock;
import com.reiko.building.block.ToiletBlock;
import com.reiko.building.block.TrimBlock;
import com.reiko.building.block.WalkwayBlock;
import com.reiko.building.block.WallCabinetBlock;
import com.reiko.building.block.WallFrameBlock.Kind;
import com.reiko.building.block.WallFrameBlock;
import com.reiko.building.block.WallLightBlock;
import com.reiko.building.block.WaterFixtureBlock;
import com.reiko.building.block.WaterMainBlock;
import com.reiko.building.block.WindowBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(BuildingMod.MODID);

    // Foundation
    public static final DeferredBlock<Block> COMPACTED_GRAVEL = BLOCKS.registerSimpleBlock("compacted_gravel",
            Properties.of().mapColor(MapColor.STONE).strength(1.0F).sound(SoundType.GRAVEL));
    public static final DeferredBlock<ConcreteFormBlock> CONCRETE_FORM = BLOCKS.registerBlock("concrete_form", ConcreteFormBlock::new, wood());
    public static final DeferredBlock<FoundationBlock> POURED_CONCRETE = BLOCKS.registerBlock("poured_concrete", FoundationBlock::new, concrete(3, 8));
    public static final DeferredBlock<FoundationBlock> REINFORCED_CONCRETE = BLOCKS.registerBlock("reinforced_concrete", FoundationBlock::new, concrete(5, 30));
    public static final DeferredBlock<FoundationBlock> CINDER_BLOCK = BLOCKS.registerBlock("cinder_block", FoundationBlock::new, concrete(2.5F, 6));

    // Structure
    public static final DeferredBlock<RotatedPillarBlock> LVL_BEAM = BLOCKS.registerBlock("lvl_beam", RotatedPillarBlock::new, wood());
    public static final DeferredBlock<RotatedPillarBlock> STEEL_BEAM = BLOCKS.registerBlock("steel_beam", RotatedPillarBlock::new, steel().noOcclusion());

    // Framing
    public static final DeferredBlock<WallFrameBlock> WOOD_WALL_FRAME = wall("wood_wall_frame", Kind.EXTERIOR_WALL, wood());
    public static final DeferredBlock<WallFrameBlock> WOOD_PARTITION_FRAME = wall("wood_partition_frame", Kind.PARTITION, wood());
    public static final DeferredBlock<WallFrameBlock> WOOD_OUTSIDE_CORNER = wall("wood_outside_corner", Kind.OUTSIDE_CORNER, wood());
    public static final DeferredBlock<WallFrameBlock> WOOD_INSIDE_CORNER = wall("wood_inside_corner", Kind.INSIDE_CORNER, wood());
    public static final DeferredBlock<WallFrameBlock> STEEL_WALL_FRAME = wall("steel_wall_frame", Kind.EXTERIOR_WALL, steel());
    public static final DeferredBlock<WallFrameBlock> STEEL_PARTITION_FRAME = wall("steel_partition_frame", Kind.PARTITION, steel());
    public static final DeferredBlock<WallFrameBlock> STEEL_OUTSIDE_CORNER = wall("steel_outside_corner", Kind.OUTSIDE_CORNER, steel());
    public static final DeferredBlock<WallFrameBlock> STEEL_INSIDE_CORNER = wall("steel_inside_corner", Kind.INSIDE_CORNER, steel());
    public static final DeferredBlock<FloorFrameBlock> FLOOR_JOISTS = BLOCKS.registerBlock("floor_joists", FloorFrameBlock::new, wood());
    public static final DeferredBlock<RoofFrameBlock> ROOF_RAFTERS = BLOCKS.registerBlock("roof_rafters", RoofFrameBlock::new, wood());
    public static final DeferredBlock<StairFrameBlock> STAIR_STRINGERS = BLOCKS.registerBlock("stair_stringers", StairFrameBlock::new, wood());

    // Electrical
    public static final DeferredBlock<BreakerPanelBlock> BREAKER_PANEL = BLOCKS.registerBlock("breaker_panel", BreakerPanelBlock::new, fixture());
    public static final DeferredBlock<CeilingLightBlock> RECESSED_LIGHT = ceilingLight("recessed_light", CeilingLightBlock.Kind.RECESSED);
    public static final DeferredBlock<CeilingLightBlock> CEILING_LIGHT = ceilingLight("ceiling_light", CeilingLightBlock.Kind.FLUSH);
    public static final DeferredBlock<CeilingLightBlock> PENDANT_LIGHT = ceilingLight("pendant_light", CeilingLightBlock.Kind.PENDANT);
    public static final DeferredBlock<WallLightBlock> WALL_SCONCE = wallLight("wall_sconce", WallLightBlock.Kind.SCONCE);
    public static final DeferredBlock<WallLightBlock> PORCH_LIGHT = wallLight("porch_light", WallLightBlock.Kind.PORCH_LIGHT);

    // Plumbing
    public static final DeferredBlock<WaterMainBlock> WATER_MAIN = BLOCKS.registerBlock("water_main", WaterMainBlock::new, fixture());
    public static final DeferredBlock<WaterFixtureBlock> FAUCET = BLOCKS.registerBlock("faucet",
            properties -> new WaterFixtureBlock(WaterFixtureBlock.Kind.FAUCET, properties), fixture());
    public static final DeferredBlock<WaterFixtureBlock> SHOWER_HEAD = BLOCKS.registerBlock("shower_head",
            properties -> new WaterFixtureBlock(WaterFixtureBlock.Kind.SHOWER_HEAD, properties), fixture());

    // Heating and cooling. The shape of a duct depends on what is around it.
    public static final DeferredBlock<DuctBlock> DUCT = BLOCKS.registerBlock("duct", DuctBlock::new, steel().strength(1, 3).noOcclusion().dynamicShape().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<CentralFurnaceBlock> CENTRAL_FURNACE = BLOCKS.registerBlock("central_furnace", CentralFurnaceBlock::new, appliance());
    public static final DeferredBlock<AirConditionerBlock> AIR_CONDITIONER = BLOCKS.registerBlock("air_conditioner", AirConditionerBlock::new, appliance());
    public static final DeferredBlock<ThermostatBlock> THERMOSTAT = BLOCKS.registerBlock("thermostat", ThermostatBlock::new, fixture());

    // Cabinets
    public static final DeferredBlock<SinkCabinetBlock> BASE_CABINET = BLOCKS.registerBlock("base_cabinet", SinkCabinetBlock::new, cabinet());
    public static final DeferredBlock<BaseCabinetBlock> DRAWER_CABINET = BLOCKS.registerBlock("drawer_cabinet", BaseCabinetBlock::new, cabinet());
    public static final DeferredBlock<WallCabinetBlock> WALL_CABINET = BLOCKS.registerBlock("wall_cabinet", WallCabinetBlock::new, cabinet());
    public static final DeferredBlock<WallCabinetBlock> GLASS_WALL_CABINET = BLOCKS.registerBlock("glass_wall_cabinet", WallCabinetBlock::new, cabinet());

    // Appliances. The oven glows a little, an open fridge lights up the kitchen, and the hood has a lamp over the stove.
    public static final DeferredBlock<StoveBlock> STOVE = BLOCKS.registerBlock("stove", StoveBlock::new,
            appliance().lightLevel(state -> state.getValue(StoveBlock.LIT) ? 6 : 0));
    public static final DeferredBlock<FridgeBlock> FRIDGE = BLOCKS.registerBlock("fridge", FridgeBlock::new,
            appliance().lightLevel(state -> FridgeBlock.isUpper(state) && state.getValue(FridgeBlock.OPEN) && state.getValue(FridgeBlock.POWERED) ? 9 : 0));

    public static final DeferredBlock<DishwasherBlock> DISHWASHER = BLOCKS.registerBlock("dishwasher", DishwasherBlock::new, appliance().dynamicShape());
    public static final DeferredBlock<RangeHoodBlock> RANGE_HOOD = BLOCKS.registerBlock("range_hood", RangeHoodBlock::new,
            appliance().lightLevel(state -> RangeHoodBlock.shines(state) ? 12 : 0));

    // Sinks, toilet and tubs
    public static final DeferredBlock<PedestalSinkBlock> PEDESTAL_SINK = BLOCKS.registerBlock("pedestal_sink", PedestalSinkBlock::new, ceramic());
    public static final DeferredBlock<ToiletBlock> TOILET = BLOCKS.registerBlock("toilet", ToiletBlock::new, ceramic());
    public static final DeferredBlock<AlcoveBathtubBlock> ALCOVE_BATHTUB = BLOCKS.registerBlock("alcove_bathtub", AlcoveBathtubBlock::new, ceramic());
    public static final DeferredBlock<BathtubBlock> CLAWFOOT_BATHTUB = BLOCKS.registerBlock("clawfoot_bathtub", BathtubBlock::new, ceramic());

    // Fireplaces and chimneys
    public static final DeferredBlock<ChimneyBlock> CHIMNEY = BLOCKS.registerBlock("chimney", ChimneyBlock::new, concrete(2, 6));
    public static final DeferredBlock<FireplaceBlock> FIREPLACE = BLOCKS.registerBlock("fireplace", FireplaceBlock::new,
            concrete(2, 6).lightLevel(state -> state.getValue(FireplaceBlock.LIT) ? 15 : 0));
    public static final DeferredBlock<FireplaceSurroundBlock> FIREPLACE_SURROUND = BLOCKS.registerBlock("fireplace_surround", FireplaceSurroundBlock::new, wood().noLootTable().noOcclusion());

    // Openings and trim
    public static final DeferredBlock<WindowBlock> VINYL_WINDOW = BLOCKS.registerBlock("vinyl_window", WindowBlock::new,
            Properties.of().mapColor(MapColor.NONE).strength(0.6F).sound(SoundType.GLASS).noOcclusion());
    public static final DeferredBlock<CasedDoorBlock> INTERIOR_DOOR = BLOCKS.registerBlock("interior_door",
            properties -> new CasedDoorBlock(BlockSetType.OAK, properties), wood().noOcclusion());
    public static final DeferredBlock<CasedDoorBlock> ENTRY_DOOR = BLOCKS.registerBlock("entry_door",
            properties -> new CasedDoorBlock(BlockSetType.OAK, properties), wood().noOcclusion());
    public static final DeferredBlock<TrimBlock> BASEBOARD = trim("baseboard", 0, 4);
    public static final DeferredBlock<TrimBlock> CHAIR_RAIL = trim("chair_rail", 8, 10);
    public static final DeferredBlock<TrimBlock> CROWN_MOLDING = trim("crown_molding", 13, 16);

    // Garage
    public static final DeferredBlock<GarageDoorBlock> GARAGE_DOOR = BLOCKS.registerBlock("garage_door", GarageDoorBlock::new, garageDoor());
    public static final DeferredBlock<GarageDoorBlock> CARRIAGE_GARAGE_DOOR = BLOCKS.registerBlock("carriage_garage_door", GarageDoorBlock::new, garageDoor());
    public static final DeferredBlock<GarageOpenerBlock> GARAGE_OPENER = BLOCKS.registerBlock("garage_opener", GarageOpenerBlock::new,
            fixture().strength(1.5F, 3).pushReaction(PushReaction.BLOCK).lightLevel(state -> state.getValue(GarageOpenerBlock.LIT) ? 14 : 0));
    public static final DeferredBlock<GarageButtonBlock> GARAGE_BUTTON = BLOCKS.registerBlock("garage_button", GarageButtonBlock::new, fixture());

    // Railings
    public static final DeferredBlock<RailingBlock> OAK_RAILING = railing("oak_railing", wood());
    public static final DeferredBlock<RailingBlock> WALNUT_RAILING = railing("walnut_railing", wood());
    public static final DeferredBlock<RailingBlock> WHITE_RAILING = railing("white_railing", wood());
    public static final DeferredBlock<RailingBlock> IRON_RAILING = railing("iron_railing", steel());
    public static final DeferredBlock<RailingBlock> GLASS_RAILING = railing("glass_railing", steel().sound(SoundType.GLASS));

    // Decks and porches
    public static final DeferredBlock<DeckFrameBlock> DECK_JOISTS = BLOCKS.registerBlock("deck_joists", DeckFrameBlock::new, wood().noOcclusion());
    public static final DeferredBlock<LatticeBlock> WHITE_LATTICE = BLOCKS.registerBlock("white_lattice", LatticeBlock::new, wood().strength(0.6F, 3).noOcclusion());
    public static final DeferredBlock<LatticeBlock> CEDAR_LATTICE = BLOCKS.registerBlock("cedar_lattice", LatticeBlock::new, wood().strength(0.6F, 3).noOcclusion());
    public static final DeferredBlock<PostBlock> DECK_POST = post("deck_post", PostBlock.Kind.DECK);
    public static final DeferredBlock<PostBlock> CEDAR_POST = post("cedar_post", PostBlock.Kind.CEDAR);
    public static final DeferredBlock<PostBlock> SQUARE_COLUMN = post("square_column", PostBlock.Kind.SQUARE);
    public static final DeferredBlock<PostBlock> ROUND_COLUMN = post("round_column", PostBlock.Kind.ROUND);
    public static final DeferredBlock<PorchBeamBlock> CEDAR_BEAM = BLOCKS.registerBlock("cedar_beam", PorchBeamBlock::new, wood().noOcclusion());
    public static final DeferredBlock<PorchBeamBlock> WHITE_BEAM = BLOCKS.registerBlock("white_beam", PorchBeamBlock::new, wood().noOcclusion());
    public static final DeferredBlock<PorchRoofBlock> PORCH_RAFTERS = BLOCKS.registerBlock("porch_rafters", PorchRoofBlock::new, wood().noOcclusion().dynamicShape());

    // Gutters
    public static final DeferredBlock<GutterBlock> WHITE_GUTTER = gutter("white_gutter");
    public static final DeferredBlock<GutterBlock> BRONZE_GUTTER = gutter("bronze_gutter");
    public static final DeferredBlock<GutterBlock> COPPER_GUTTER = gutter("copper_gutter");
    public static final DeferredBlock<DownspoutBlock> WHITE_DOWNSPOUT = BLOCKS.registerBlock("white_downspout", DownspoutBlock::new, fixture());
    public static final DeferredBlock<DownspoutBlock> BRONZE_DOWNSPOUT = BLOCKS.registerBlock("bronze_downspout", DownspoutBlock::new, fixture());
    public static final DeferredBlock<DownspoutBlock> COPPER_DOWNSPOUT = BLOCKS.registerBlock("copper_downspout", DownspoutBlock::new, fixture());

    // Driveways and walkways
    public static final DeferredBlock<DrivewayBlock> CONCRETE_DRIVEWAY = BLOCKS.registerBlock("concrete_driveway", DrivewayBlock::new, paving());
    public static final DeferredBlock<DrivewayBlock> AGGREGATE_DRIVEWAY = BLOCKS.registerBlock("aggregate_driveway", DrivewayBlock::new, paving());
    public static final DeferredBlock<DrivewayBlock> STAMPED_DRIVEWAY = BLOCKS.registerBlock("stamped_driveway", DrivewayBlock::new, paving());
    public static final DeferredBlock<DrivewaySlopeBlock> CONCRETE_DRIVEWAY_SLOPE = BLOCKS.registerBlock("concrete_driveway_slope", DrivewaySlopeBlock::new, paving());
    public static final DeferredBlock<DrivewaySlopeBlock> AGGREGATE_DRIVEWAY_SLOPE = BLOCKS.registerBlock("aggregate_driveway_slope", DrivewaySlopeBlock::new, paving());
    public static final DeferredBlock<DrivewaySlopeBlock> STAMPED_DRIVEWAY_SLOPE = BLOCKS.registerBlock("stamped_driveway_slope", DrivewaySlopeBlock::new, paving());
    public static final DeferredBlock<WalkwayBlock> CONCRETE_WALKWAY = BLOCKS.registerBlock("concrete_walkway", WalkwayBlock::new, paving());
    public static final DeferredBlock<WalkwayBlock> AGGREGATE_WALKWAY = BLOCKS.registerBlock("aggregate_walkway", WalkwayBlock::new, paving());
    public static final DeferredBlock<WalkwayBlock> STAMPED_WALKWAY = BLOCKS.registerBlock("stamped_walkway", WalkwayBlock::new, paving());

    private ModBlocks() {
    }

    /** A post holds up the railings beside it, so its shape depends on them. */
    private static DeferredBlock<PostBlock> post(String name, PostBlock.Kind kind) {
        return BLOCKS.registerBlock(name, p -> new PostBlock(kind, p), wood().noOcclusion().dynamicShape());
    }

    /** Where a gutter hangs depends on the roof behind it. */
    private static DeferredBlock<GutterBlock> gutter(String name) {
        return BLOCKS.registerBlock(name, GutterBlock::new, fixture().dynamicShape());
    }

    private static DeferredBlock<WallFrameBlock> wall(String name, Kind kind, Properties properties) {
        return BLOCKS.registerBlock(name, p -> WallFrameBlock.create(kind, p), properties);
    }

    private static DeferredBlock<TrimBlock> trim(String name, int bottom, int top) {
        return BLOCKS.registerBlock(name, p -> new TrimBlock(bottom, top, p),
                wood().strength(0.4F).noOcclusion().noCollission());
    }

    /** What a railing looks like and how it can be walked past depends on the blocks around it, so its shape is worked out each time. */
    private static DeferredBlock<RailingBlock> railing(String name, Properties properties) {
        return BLOCKS.registerBlock(name, RailingBlock::new, properties.strength(1, 3).noOcclusion().dynamicShape());
    }

    private static DeferredBlock<CeilingLightBlock> ceilingLight(String name, CeilingLightBlock.Kind kind) {
        return BLOCKS.registerBlock(name, p -> new CeilingLightBlock(kind, p), LightFixture.shining(fixture()));
    }

    private static DeferredBlock<WallLightBlock> wallLight(String name, WallLightBlock.Kind kind) {
        return BLOCKS.registerBlock(name, p -> new WallLightBlock(kind, p), LightFixture.shining(fixture()));
    }

    /** Small metal things that come off by hand. */
    private static Properties fixture() {
        return Properties.of().mapColor(MapColor.METAL).strength(0.6F, 3).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.DESTROY);
    }

    private static Properties appliance() {
        return steel().noOcclusion().pushReaction(PushReaction.BLOCK);
    }

    /** It keeps daylight out by its own shape. Water must not wash it away while it is open. */
    private static Properties garageDoor() {
        return steel().strength(2, 6).forceSolidOn().pushReaction(PushReaction.BLOCK);
    }

    private static Properties ceramic() {
        return Properties.of().mapColor(MapColor.SNOW).strength(1.5F, 3).sound(SoundType.CALCITE).noOcclusion().pushReaction(PushReaction.BLOCK);
    }

    /** The shape of a cabinet depends on the ones around it. */
    private static Properties cabinet() {
        return wood().noOcclusion().dynamicShape();
    }

    private static Properties wood() {
        return Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 3).sound(SoundType.WOOD);
    }

    private static Properties steel() {
        return Properties.of().mapColor(MapColor.METAL).strength(2.5F, 6).sound(SoundType.METAL);
    }

    private static Properties paving() {
        return concrete(1.8F, 6);
    }

    private static Properties concrete(float hardness, float resistance) {
        return Properties.of().mapColor(MapColor.STONE).strength(hardness, resistance).sound(SoundType.STONE).requiresCorrectToolForDrops();
    }
}
