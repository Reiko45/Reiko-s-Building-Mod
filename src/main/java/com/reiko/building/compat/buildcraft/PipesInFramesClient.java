package com.reiko.building.compat.buildcraft;

import buildcraftreborn.transport.client.model.ModelPipe;
import buildcraftreborn.transport.client.render.RenderPipeHolder;
import buildcraftreborn.transport.tile.TilePipeHolder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.reiko.building.client.BehindBoards;
import com.reiko.building.client.RoughInLook;
import com.reiko.building.registry.ModBlockEntities;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Everything that com.reiko.building.compat.BuildCraftClient passes on. */
public final class PipesInFramesClient {
    private PipesInFramesClient() {
    }

    public static List<BakedQuad> pipeQuads(ModelData data, RenderType layer) {
        return data.has(TilePipeHolder.PROP_CUTOUT) ? ModelPipe.INSTANCE.getQuads(null, null, RandomSource.create(), data, layer) : List.of();
    }

    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.FRAME.get(), context -> new OpenFrameRenderer(new RenderPipeHolder(context)));
    }

    /** Leaves out what goes on inside walls that are closed, and keeps the rest behind the boards that are up. */
    private record OpenFrameRenderer(RenderPipeHolder pipes) implements BlockEntityRenderer<BlockEntity> {
        @Override
        public void render(BlockEntity frame, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            if (frame instanceof PlumbedFrameBlockEntity plumbed && plumbed.getPipe() != null && RoughInLook.isOpen(plumbed.getBlockState())) {
                MultiBufferSource behindBoards = BehindBoards.of(buffers, pose.last(), RoughInLook.closedSides(plumbed.getBlockState()));
                pipes.render(plumbed, partialTick, pose, behindBoards, light, overlay);
            }
        }
    }
}
