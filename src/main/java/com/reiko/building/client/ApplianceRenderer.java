package com.reiko.building.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.reiko.building.BuildingMod;
import com.reiko.building.block.FloorFixtureBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** What changes on an appliance while it is in use. Places are given like in ApplianceMesher. */
abstract class ApplianceRenderer<T extends BlockEntity> implements BlockEntityRenderer<T> {
    private static final int DISPLAY_COLOR = 0xFF8FE6FF;
    private static final float DISPLAY_SCALE = 0.135F;

    protected final BlockEntityRendererProvider.Context context;
    private float partialTick;

    protected ApplianceRenderer(BlockEntityRendererProvider.Context context) {
        this.context = context;
    }

    @Override
    public final void render(T appliance, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        this.partialTick = partialTick;
        pose.pushPose();
        pose.translate(0.5F, 0, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-appliance.getBlockState().getValue(FloorFixtureBlock.FACING).toYRot()));
        pose.translate(-0.5F, 0, -0.5F);
        pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
        renderParts(appliance, pose, buffers, light, overlay);
        pose.popPose();
    }

    /** How far the current tick is, for what moves. */
    protected float partialTick() {
        return partialTick;
    }

    /** From here on it is across from the left, up, and out from the wall, in sixteenths. */
    protected abstract void renderParts(T appliance, PoseStack pose, MultiBufferSource buffers, int light, int overlay);

    /** Bright text in the middle of a display. */
    protected void renderDisplay(String text, double height, double front, PoseStack pose, MultiBufferSource buffers) {
        renderText(text, 8, height, front + 0.03, DISPLAY_SCALE, DISPLAY_COLOR, pose, buffers);
    }

    /** Text that shines by itself, with its middle at a place. */
    protected void renderText(String text, double across, double height, double front, float scale, int color, PoseStack pose, MultiBufferSource buffers) {
        Font font = context.getFont();
        pose.pushPose();
        pose.translate(across, height, front);
        pose.scale(scale, -scale, scale);
        font.drawInBatch(text, (1 - font.width(text)) / 2F, -3.5F, color, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    /** An item where the pose is now. */
    protected void renderItem(T appliance, ItemStack stack, int seed, float size, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.scale(size, size, size);
        context.getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, pose, buffers, appliance.getLevel(), (int) appliance.getBlockPos().asLong() + seed);
    }

    protected static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "block/" + name));
    }
}
