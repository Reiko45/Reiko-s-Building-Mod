package com.reiko.building.fixture;

import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

/** What comes out of a dishwasher: glass, terracotta and other things that can stand hot water, without their dye. */
final class Washing {
    private Washing() {
    }

    /** The same stack when it is clean. Nothing gets lost: names, contents and the like stay. */
    static ItemStack clean(ItemStack stack) {
        Block block = Block.byItem(stack.getItem());
        if (block instanceof StainedGlassBlock) {
            return stack.transmuteCopy(Items.GLASS);
        }
        if (block instanceof StainedGlassPaneBlock) {
            return stack.transmuteCopy(Items.GLASS_PANE);
        }
        if (stack.is(ItemTags.TERRACOTTA)) {
            return stack.transmuteCopy(Items.TERRACOTTA);
        }
        if (block instanceof ShulkerBoxBlock) {
            return stack.transmuteCopy(Items.SHULKER_BOX);
        }
        if (stack.getItem() instanceof BannerItem) {
            stack.set(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
        }
        if (stack.is(ItemTags.DYEABLE)) {
            stack.remove(DataComponents.DYED_COLOR);
        }
        return stack;
    }
}
