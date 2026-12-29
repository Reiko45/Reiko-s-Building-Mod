package com.reiko.building.block;

import com.reiko.building.BuildingMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Concrete to drive or walk on: driveways, their slopes, and walkways. */
public interface Paving {
    /** What paving is dug into, so that it ends up level with the ground. */
    TagKey<Block> GROUND = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "paving_ground"));

    /** Whether it is level and as high as a whole block. */
    boolean isLevel(BlockState state);

    static boolean isLevelPaving(BlockState state) {
        return state.getBlock() instanceof Paving paving && paving.isLevel(state);
    }
}
