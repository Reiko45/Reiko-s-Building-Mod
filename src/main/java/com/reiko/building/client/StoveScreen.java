package com.reiko.building.client;

import com.reiko.building.BuildingMod;
import com.reiko.building.fixture.StoveBlockEntity;
import com.reiko.building.fixture.StoveMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/** Shows the four racks of the oven, how far each of them is, and whether the stove has power. */
public class StoveScreen extends AbstractContainerScreen<StoveMenu> {
    private static final ResourceLocation PICTURE = ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "textures/gui/stove.png");
    /** Beside the window in the picture are the parts that light up: an arrow, the plug and the glowing element of the oven. */
    private static final int PARTS = 176;
    private static final int ARROW_WIDTH = 10;
    private static final int ARROW_HEIGHT = 11;
    private static final int PLUG_X = 15;
    private static final int PLUG_Y = 36;
    private static final int PLUG_SIZE = 16;
    private static final int ELEMENT_X = 38;
    private static final int ELEMENT_Y = 16;
    private static final int ELEMENT_WIDTH = 100;
    private static final int ELEMENT_HEIGHT = 2;

    public StoveScreen(StoveMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(PLUG_X, PLUG_Y, PLUG_SIZE, PLUG_SIZE, mouseX, mouseY)) {
            Component text = Component.translatable(menu.isPowered() ? "message." + BuildingMod.MODID + ".has_power" : "message." + BuildingMod.MODID + ".no_power");
            graphics.renderTooltip(font, font.split(text, 170), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(PICTURE, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        if (menu.isPowered()) {
            graphics.blit(PICTURE, leftPos + PLUG_X, topPos + PLUG_Y, PARTS, ARROW_HEIGHT, PLUG_SIZE, PLUG_SIZE);
        }
        boolean hot = false;
        for (int rack = 0; rack < StoveBlockEntity.RACKS; rack++) {
            float progress = menu.progress(rack);
            hot |= progress > 0;
            graphics.blit(PICTURE, leftPos + StoveMenu.LEFT + rack * StoveMenu.PITCH + 3, topPos + StoveMenu.RAW + 19, PARTS, 0, ARROW_WIDTH, Mth.ceil(progress * ARROW_HEIGHT));
        }
        if (hot) {
            graphics.blit(PICTURE, leftPos + ELEMENT_X, topPos + ELEMENT_Y, 0, imageHeight, ELEMENT_WIDTH, ELEMENT_HEIGHT);
        }
    }
}
