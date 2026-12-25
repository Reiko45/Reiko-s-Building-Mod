package com.reiko.building.registry;

import com.reiko.building.BuildingMod;
import com.reiko.building.block.CasedDoorBlock;
import com.reiko.building.block.ConcreteFormBlock;
import com.reiko.building.block.FloorFrameBlock;
import com.reiko.building.block.FoundationBlock;
import com.reiko.building.block.RoofFrameBlock;
import com.reiko.building.block.TrimBlock;
import com.reiko.building.block.WallFrameBlock;
import com.reiko.building.block.WallFrameBlock.Kind;
import com.reiko.building.block.WindowBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.material.MapColor;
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

    private ModBlocks() {
    }

    private static DeferredBlock<WallFrameBlock> wall(String name, Kind kind, Properties properties) {
        return BLOCKS.registerBlock(name, p -> WallFrameBlock.create(kind, p), properties);
    }

    private static DeferredBlock<TrimBlock> trim(String name, int bottom, int top) {
        return BLOCKS.registerBlock(name, p -> new TrimBlock(bottom, top, p),
                wood().strength(0.4F).noOcclusion().noCollission());
    }

    private static Properties wood() {
        return Properties.of().mapColor(MapColor.WOOD).strength(1.5F, 3).sound(SoundType.WOOD);
    }

    private static Properties steel() {
        return Properties.of().mapColor(MapColor.METAL).strength(2.5F, 6).sound(SoundType.METAL);
    }

    private static Properties concrete(float hardness, float resistance) {
        return Properties.of().mapColor(MapColor.STONE).strength(hardness, resistance).sound(SoundType.STONE).requiresCorrectToolForDrops();
    }
}
