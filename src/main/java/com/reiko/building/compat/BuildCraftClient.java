package com.reiko.building.compat;

import com.reiko.building.compat.buildcraft.PipesInFramesClient;
import java.util.List;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

/** The part of BuildCraft that has to do with drawing. A dedicated server must not touch it. */
public final class BuildCraftClient {
    private BuildCraftClient() {
    }

    /** The still parts of the pipe that is described by the model data of a frame. */
    public static List<BakedQuad> pipeQuads(ModelData data, RenderType layer) {
        return BuildCraft.LOADED ? PipesInFramesClient.pipeQuads(data, layer) : List.of();
    }

    /** Draws the fluid in the pipes. */
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        if (BuildCraft.LOADED) {
            PipesInFramesClient.registerRenderers(event);
        }
    }
}
