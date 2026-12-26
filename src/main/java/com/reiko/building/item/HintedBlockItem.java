package com.reiko.building.item;

import com.reiko.building.BuildingMod;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/** A block whose tooltip says what it has to be hooked up to. */
public class HintedBlockItem extends BlockItem {
    private final String hint;

    public HintedBlockItem(Block block, String hint, Properties properties) {
        super(block, properties);
        this.hint = hint;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip." + BuildingMod.MODID + "." + hint).withStyle(ChatFormatting.GRAY));
    }
}
