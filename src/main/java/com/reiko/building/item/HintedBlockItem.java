package com.reiko.building.item;

import com.reiko.building.BuildingMod;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/** A block whose tooltip says what it has to be hooked up to. */
public class HintedBlockItem extends BlockItem {
    private final String[] hints;

    public HintedBlockItem(Block block, Properties properties, String... hints) {
        super(block, properties);
        this.hints = hints;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        for (String hint : hints) {
            tooltip.add(hint(hint).withStyle(ChatFormatting.GRAY));
        }
    }

    static MutableComponent hint(String key, Object... args) {
        return Component.translatable("tooltip." + BuildingMod.MODID + "." + key, args);
    }
}
