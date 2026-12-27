package com.reiko.building.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.reiko.building.BuildingMod;
import com.reiko.building.block.StoveBlock;
import com.reiko.building.fixture.StoveBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

/** What changes on a stove while it is in use: glowing burners, pans and food, the marks on the knobs and the clock. */
public class StoveRenderer implements BlockEntityRenderer<StoveBlockEntity> {
    /** The clock between the knobs, in sixteenths of a block like everything here. */
    static final double CLOCK_LEFT = 5.8;
    static final double CLOCK_FRONT = 14.5;
    static final double KNOB_HEIGHT = 14.05;
    static final double KNOB_LENGTH = 1.1;
    /** The heights of the racks in the oven. */
    static final double[] RACKS = {6.7, 9.3};

    private static final double KNOB_FRONT = 14.4 + KNOB_LENGTH + 0.03;
    /** Just above the glass, which has the same rings in gray. */
    private static final float GLOW = 16.05F;
    private static final double[] GLOW_RADIUS = {2.5, 3, 3, 2.5};
    /** The way the handle of each pan points, in degrees from straight out. */
    private static final float[] HANDLES = {-60, -25, 60, 25};
    private static final int CLOCK_COLOR = 0xFF8FE6FF;
    private static final float CLOCK_SCALE = 0.135F;
    private static final int TICKS_PER_HOUR = 1000;

    private static final ModelResourceLocation PAN = ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "block/frying_pan"));

    private final BlockEntityRendererProvider.Context context;

    public StoveRenderer(BlockEntityRendererProvider.Context context) {
        this.context = context;
    }

    static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(PAN);
    }

    /** Pans stick out above the block. */
    @Override
    public AABB getRenderBoundingBox(StoveBlockEntity stove) {
        return new AABB(stove.getBlockPos()).inflate(0.2);
    }

    @Override
    public void render(StoveBlockEntity stove, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = stove.getBlockState();
        pose.pushPose();
        // From here on it is across from the left, up, and out from the wall, in sixteenths.
        pose.translate(0.5F, 0, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-state.getValue(StoveBlock.FACING).toYRot()));
        pose.translate(-0.5F, 0, -0.5F);
        pose.scale(1 / 16F, 1 / 16F, 1 / 16F);
        for (int burner = 0; burner < StoveBlockEntity.BURNERS; burner++) {
            renderBurner(stove, burner, pose, buffers, light, overlay);
        }
        renderKnobs(stove, pose, buffers, light);
        boolean lit = state.getValue(StoveBlock.LIT);
        if (lit || state.getValue(StoveBlock.OPEN)) {
            renderOven(stove, pose, buffers, lit ? LightTexture.FULL_BRIGHT : light, overlay);
        }
        if (state.getValue(StoveBlock.POWERED)) {
            renderClock(stove, pose, buffers);
        }
        pose.popPose();
    }

    private void renderBurner(StoveBlockEntity stove, int burner, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        float a = (float) StoveBlock.BURNERS[burner][0];
        float f = (float) StoveBlock.BURNERS[burner][1];
        if (stove.isHot(burner)) {
            float r = (float) GLOW_RADIUS[burner];
            VertexConsumer glow = buffers.getBuffer(RenderType.cutout());
            TextureAtlasSprite sprite = sprite("burner_glow");
            for (float[] corner : new float[][] {{a - r, f - r}, {a - r, f + r}, {a + r, f + r}, {a + r, f - r}}) {
                glow.addVertex(pose.last(), corner[0], GLOW, corner[1]).setColor(-1).setUv(sprite.getU(corner[0] / 16), sprite.getV(corner[1] / 16))
                        .setLight(LightTexture.FULL_BRIGHT).setNormal(pose.last(), 0, 1, 0);
            }
        }
        ItemStack food = stove.getItem(StoveBlockEntity.PANS + burner);
        if (food.isEmpty()) {
            return;
        }
        pose.pushPose();
        pose.translate(a, 16, f);
        pose.mulPose(Axis.YP.rotationDegrees(HANDLES[burner]));
        pose.pushPose();
        // The pan is made for a block that faces north.
        pose.scale(16, 16, 16);
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.translate(-0.5F, 0, -0.5F);
        BakedModel pan = Minecraft.getInstance().getModelManager().getModel(PAN);
        context.getBlockRenderDispatcher().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), null, pan, 1, 1, 1, light, overlay, ModelData.EMPTY, null);
        pose.popPose();
        pose.translate(0, 0.65F, 0);
        renderFood(stove, food, burner, 4.2F, pose, buffers, light, overlay);
        pose.popPose();
    }

    /** Two pieces of food lie side by side on each rack. */
    private void renderOven(StoveBlockEntity stove, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        for (int rack = 0; rack < StoveBlockEntity.RACKS; rack++) {
            ItemStack food = stove.onRack(rack);
            if (!food.isEmpty()) {
                pose.pushPose();
                pose.translate(rack % 2 == 0 ? 5.2 : 10.8, RACKS[rack / 2] + 0.2, 9.4);
                renderFood(stove, food, rack, 5, pose, buffers, light, overlay);
                pose.popPose();
            }
        }
    }

    private void renderFood(StoveBlockEntity stove, ItemStack food, int seed, float size, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.scale(size, size, size);
        context.getItemRenderer().renderStatic(food, ItemDisplayContext.FIXED, light, overlay, pose, buffers, stove.getLevel(), (int) stove.getBlockPos().asLong() + seed);
    }

    /** A white mark on each knob, which points up while it is off. */
    private void renderKnobs(StoveBlockEntity stove, PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer marks = buffers.getBuffer(RenderType.cutout());
        TextureAtlasSprite white = sprite("vinyl");
        for (int knob = 0; knob < StoveBlock.KNOBS.length; knob++) {
            pose.pushPose();
            pose.translate(StoveBlock.KNOBS_AT[knob], KNOB_HEIGHT, KNOB_FRONT);
            if (stove.isOn(StoveBlock.KNOBS[knob])) {
                pose.mulPose(Axis.ZP.rotationDegrees(-120));
            }
            for (float[] corner : new float[][] {{-0.13F, 0.1F}, {0.13F, 0.1F}, {0.13F, 0.56F}, {-0.13F, 0.56F}}) {
                marks.addVertex(pose.last(), corner[0], corner[1], 0).setColor(0xFF202226).setUv(white.getU(0.5F + corner[0]), white.getV(0.5F + corner[1] / 2))
                        .setLight(light).setNormal(pose.last(), 0, 0, 1);
            }
            pose.popPose();
        }
    }

    /** The day begins at six in the morning. */
    private void renderClock(StoveBlockEntity stove, PoseStack pose, MultiBufferSource buffers) {
        int time = (int) ((stove.getLevel().getDayTime() + 6 * TICKS_PER_HOUR) % (24 * TICKS_PER_HOUR));
        int hour = (time / TICKS_PER_HOUR + 11) % 12 + 1;
        String text = String.format("%d:%02d", hour, time % TICKS_PER_HOUR * 60 / TICKS_PER_HOUR);
        Font font = context.getFont();
        pose.pushPose();
        pose.translate(8, KNOB_HEIGHT, CLOCK_FRONT + 0.03);
        pose.scale(CLOCK_SCALE, -CLOCK_SCALE, CLOCK_SCALE);
        font.drawInBatch(text, (1 - font.width(text)) / 2F, -3.5F, CLOCK_COLOR, false, pose.last().pose(), buffers, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    private static TextureAtlasSprite sprite(String name) {
        return Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "block/" + name));
    }
}
