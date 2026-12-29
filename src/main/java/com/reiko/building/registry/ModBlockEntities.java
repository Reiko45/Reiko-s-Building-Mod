package com.reiko.building.registry;

import com.reiko.building.BuildingMod;
import com.reiko.building.block.BathtubBlock;
import com.reiko.building.climate.AirConditionerBlockEntity;
import com.reiko.building.climate.CentralFurnaceBlockEntity;
import com.reiko.building.climate.ThermostatBlockEntity;
import com.reiko.building.compat.BuildCraft;
import com.reiko.building.fireplace.FireplaceBlockEntity;
import com.reiko.building.fixture.BathtubBlockEntity;
import com.reiko.building.fixture.CabinetBlockEntity;
import com.reiko.building.fixture.DishwasherBlockEntity;
import com.reiko.building.fixture.FridgeBlockEntity;
import com.reiko.building.fixture.PlumbedBlockEntity;
import com.reiko.building.fixture.StoveBlockEntity;
import com.reiko.building.garage.GarageDoorBlockEntity;
import com.reiko.building.garage.GarageOpenerBlockEntity;
import com.reiko.building.plumbing.WaterFixtureBlockEntity;
import com.reiko.building.plumbing.WaterMainBlockEntity;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> TYPES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, BuildingMod.MODID);

    /** The cables, boxes, ducts and pipes in a wall, corner or floor. Which class it is depends on whether BuildCraft Reborn is there. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BlockEntity>> FRAME = register("frame", BuildCraft::newFrame,
            ModBlocks.WOOD_WALL_FRAME, ModBlocks.WOOD_PARTITION_FRAME, ModBlocks.WOOD_OUTSIDE_CORNER, ModBlocks.WOOD_INSIDE_CORNER,
            ModBlocks.STEEL_WALL_FRAME, ModBlocks.STEEL_PARTITION_FRAME, ModBlocks.STEEL_OUTSIDE_CORNER, ModBlocks.STEEL_INSIDE_CORNER,
            ModBlocks.FLOOR_JOISTS);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WaterMainBlockEntity>> WATER_MAIN =
            register("water_main", WaterMainBlockEntity::new, ModBlocks.WATER_MAIN);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WaterFixtureBlockEntity>> WATER_FIXTURE =
            register("water_fixture", WaterFixtureBlockEntity::new, ModBlocks.FAUCET, ModBlocks.SHOWER_HEAD);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CabinetBlockEntity>> CABINET =
            register("cabinet", CabinetBlockEntity::new, ModBlocks.BASE_CABINET, ModBlocks.DRAWER_CABINET, ModBlocks.WALL_CABINET, ModBlocks.GLASS_WALL_CABINET);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StoveBlockEntity>> STOVE = register("stove", StoveBlockEntity::new, ModBlocks.STOVE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FridgeBlockEntity>> FRIDGE = register("fridge", FridgeBlockEntity::new, ModBlocks.FRIDGE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DishwasherBlockEntity>> DISHWASHER =
            register("dishwasher", DishwasherBlockEntity::new, ModBlocks.DISHWASHER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PlumbedBlockEntity>> PLUMBED =
            register("plumbed", PlumbedBlockEntity::new, ModBlocks.PEDESTAL_SINK, ModBlocks.TOILET);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BathtubBlockEntity>> BATHTUB =
            register("bathtub", BathtubBlockEntity::new, ModBlocks.ALCOVE_BATHTUB, ModBlocks.CLAWFOOT_BATHTUB);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FireplaceBlockEntity>> FIREPLACE =
            register("fireplace", FireplaceBlockEntity::new, ModBlocks.FIREPLACE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GarageDoorBlockEntity>> GARAGE_DOOR =
            register("garage_door", GarageDoorBlockEntity::new, ModBlocks.GARAGE_DOOR, ModBlocks.CARRIAGE_GARAGE_DOOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GarageOpenerBlockEntity>> GARAGE_OPENER =
            register("garage_opener", GarageOpenerBlockEntity::new, ModBlocks.GARAGE_OPENER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CentralFurnaceBlockEntity>> CENTRAL_FURNACE =
            register("central_furnace", CentralFurnaceBlockEntity::new, ModBlocks.CENTRAL_FURNACE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AirConditionerBlockEntity>> AIR_CONDITIONER =
            register("air_conditioner", AirConditionerBlockEntity::new, ModBlocks.AIR_CONDITIONER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ThermostatBlockEntity>> THERMOSTAT =
            register("thermostat", ThermostatBlockEntity::new, ModBlocks.THERMOSTAT);

    private ModBlockEntities() {
    }

    @SafeVarargs
    private static <T extends BlockEntity> DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> register(
            String name, BlockEntityType.BlockEntitySupplier<T> factory, Supplier<? extends Block>... blocks) {
        return TYPES.register(name, () -> {
            Block[] valid = new Block[blocks.length];
            for (int i = 0; i < blocks.length; i++) {
                valid[i] = blocks[i].get();
            }
            return BlockEntityType.Builder.of(factory, valid).build(null);
        });
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, WATER_MAIN.get(), WaterMainBlockEntity::outletAt);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, WATER_FIXTURE.get(), WaterFixtureBlockEntity::inletAt);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, CABINET.get(), CabinetBlockEntity::inletAt);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CABINET.get(), (cabinet, side) -> new InvWrapper(cabinet));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, STOVE.get(), SidedInvWrapper::new);
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FRIDGE.get(), (fridge, side) -> new InvWrapper(fridge));
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, DISHWASHER.get(), (dishwasher, side) -> new InvWrapper(dishwasher));
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, DISHWASHER.get(), DishwasherBlockEntity::inletAt);
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PLUMBED.get(), PlumbedBlockEntity::inletAt);
        event.registerBlock(Capabilities.FluidHandler.BLOCK, BathtubBlock::inletAt, ModBlocks.ALCOVE_BATHTUB.get(), ModBlocks.CLAWFOOT_BATHTUB.get());
        BuildCraft.registerCapabilities(event);
    }

    @Nullable
    @SuppressWarnings("unchecked")
    public static <T extends BlockEntity, E extends BlockEntity> BlockEntityTicker<T> ticker(BlockEntityType<T> type, BlockEntityType<E> expected, BlockEntityTicker<? super E> ticker) {
        return type == expected ? (BlockEntityTicker<T>) ticker : null;
    }
}
