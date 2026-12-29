package com.reiko.building.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.reiko.building.climate.AirConditionerBlockEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/** The fan of an air conditioner. */
public class AirConditionerRenderer extends ApplianceRenderer<AirConditionerBlockEntity> {
    private TextureAtlasSprite metal;
    private List<BakedQuad> fan = List.of();

    public AirConditionerRenderer(BlockEntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderParts(AirConditionerBlockEntity conditioner, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        TextureAtlasSprite now = sprite("black_metal");
        if (now != metal) {
            // The pictures have been loaded again.
            List<BakedQuad> quads = new ArrayList<>();
            ConditionerMesher.fan(new Joinery(Direction.EAST, Direction.SOUTH, new Joinery.Quads()), now, quads);
            metal = now;
            fan = quads;
        }
        pose.pushPose();
        pose.translate(8, 0, 8);
        pose.mulPose(Axis.YN.rotationDegrees(conditioner.fan(partialTick())));
        pose.translate(-8, 0, -8);
        pose.scale(16, 16, 16);
        VertexConsumer out = buffers.getBuffer(RenderType.cutout());
        for (BakedQuad quad : fan) {
            out.putBulkData(pose.last(), quad, 1, 1, 1, 1, light, overlay, true);
        }
        pose.popPose();
    }
}
