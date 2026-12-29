package com.reiko.building.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.reiko.building.BuildingMod;
import com.reiko.building.block.ThermostatBlock;
import com.reiko.building.climate.ThermostatBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.network.chat.Component;

/** What is on the screen of a thermostat: the temperature of the room, what it is set to, and what it does. */
public class ThermostatRenderer extends ApplianceRenderer<ThermostatBlockEntity> {
    private static final int VIEW_DISTANCE = 32;
    /** The middle of the screen, from the left. */
    private static final double MIDDLE = 6.7;
    private static final double SCREEN = ThermostatBlock.FRONT + 0.04;

    private static final int WHITE = 0xFFF2F6FA;
    private static final int GRAY = 0xFF9BA5AF;
    private static final int WARM = 0xFFFF9A3C;
    private static final int COOL = 0xFF5CB8FF;

    public ThermostatRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    @Override
    protected void renderParts(ThermostatBlockEntity thermostat, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!thermostat.isReady()) {
            return;
        }
        int color = switch (thermostat.calling()) {
            case WARM -> WARM;
            case COOL -> COOL;
            case STILL -> GRAY;
        };
        boolean off = thermostat.mode() == ThermostatBlockEntity.Mode.OFF;
        renderText(thermostat.shownTemperature() + "°", MIDDLE + 0.15, 8.75, SCREEN, 0.27F, WHITE, pose, buffers);
        String mode = Component.translatable("display." + BuildingMod.MODID + "." + thermostat.mode().getSerializedName()).getString();
        renderText(off ? mode : mode + " " + thermostat.shownTarget(), MIDDLE, 6.45, SCREEN, 0.115F, color, pose, buffers);
    }
}
