package com.reiko.building.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.BakedQuad;

/** Light for a single block that goes by the block beside it as well, so that a thing in both of them is lit evenly. */
interface PlacedLight {
    int VERTEX_SIZE = 8;
    int LIGHT = 6;

    /** The light at a place in the block, each from 0 to 1, packed like the game does. */
    int at(double x, double z);

    static int brightest(int a, int b) {
        return Math.max(a >> 16, b >> 16) << 16 | Math.max(a & 0xFFFF, b & 0xFFFF);
    }

    /** The same faces, as bright in the dark as by day. */
    static List<BakedQuad> glowing(List<BakedQuad> quads) {
        PlacedLight full = (x, z) -> LightTexture.FULL_BRIGHT;
        return full.on(quads);
    }

    /** The same faces with this light on them. Those that glow keep their own. */
    default List<BakedQuad> on(List<BakedQuad> quads) {
        List<BakedQuad> lit = new ArrayList<>(quads.size());
        for (BakedQuad quad : quads) {
            int[] vertices = quad.getVertices().clone();
            for (int at = 0; at < vertices.length; at += VERTEX_SIZE) {
                vertices[at + LIGHT] = brightest(vertices[at + LIGHT], at(Float.intBitsToFloat(vertices[at]), Float.intBitsToFloat(vertices[at + 2])));
            }
            lit.add(new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade(), quad.hasAmbientOcclusion()));
        }
        return lit;
    }
}
