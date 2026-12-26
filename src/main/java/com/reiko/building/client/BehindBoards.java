package com.reiko.building.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Set;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Keeps what a block entity draws inside a frame behind the boards on it. A pipe that leads to a faucet carries its water
 * all the way to the face of the wall, where it would show through the finish.
 *
 * @param toBlock from where the game draws to the space of the block
 * @param min the near corner of the space between the boards, and max the far one, in blocks
 */
public record BehindBoards(MultiBufferSource buffers, Matrix4f toBlock, Matrix4f fromBlock, Vector3f min, Vector3f max) implements MultiBufferSource {
    /** Things may stick out of a frame on the sides that have no boards. */
    private static final float FAR = 100;

    public static MultiBufferSource of(MultiBufferSource buffers, PoseStack.Pose pose, Set<Direction> closed) {
        if (closed.isEmpty()) {
            return buffers;
        }
        Vector3f min = new Vector3f(-FAR);
        Vector3f max = new Vector3f(FAR);
        for (Direction side : closed) {
            boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            float board = RoughInLook.BOARDS / 16;
            (positive ? max : min).setComponent(side.getAxis().ordinal(), positive ? 1 - board : board);
        }
        Matrix4f fromBlock = new Matrix4f(pose.pose());
        return new BehindBoards(buffers, fromBlock.invert(new Matrix4f()), fromBlock, min, max);
    }

    @Override
    public VertexConsumer getBuffer(RenderType type) {
        return new Vertices(buffers.getBuffer(type));
    }

    private final class Vertices implements VertexConsumer {
        private final VertexConsumer vertices;

        private Vertices(VertexConsumer vertices) {
            this.vertices = vertices;
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            Vector3f at = toBlock.transformPosition(x, y, z, new Vector3f());
            fromBlock.transformPosition(at.max(min).min(max));
            vertices.addVertex(at.x, at.y, at.z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            vertices.setColor(red, green, blue, alpha);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            vertices.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            vertices.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            vertices.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            vertices.setNormal(x, y, z);
            return this;
        }
    }
}
