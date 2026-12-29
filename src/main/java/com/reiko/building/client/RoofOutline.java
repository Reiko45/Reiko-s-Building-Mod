package com.reiko.building.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.reiko.building.block.PorchRoofBlock;
import com.reiko.building.block.RoofFrameBlock;
import com.reiko.building.client.Polygons.Facet;
import com.reiko.building.porch.PorchRoofs;
import com.reiko.building.porch.Row;
import com.reiko.building.roof.RoofShape;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;

/** Outlines the slope a player looks at, instead of the small steps the game walks on. */
final class RoofOutline {
    private RoofOutline() {
    }

    static void draw(RenderHighlightEvent.Block event) {
        Level level = Minecraft.getInstance().level;
        BlockPos pos = event.getTarget().getBlockPos();
        BlockState state = level == null ? null : level.getBlockState(pos);
        boolean low = state != null && PorchRoofs.isRoof(state);
        if (state == null || !low && !(state.getBlock() instanceof RoofFrameBlock) || !level.getWorldBorder().isWithinBounds(pos)) {
            return;
        }
        event.setCanceled(true);
        RoofShape shape = low ? PorchRoofs.shape(level, pos, state) : RoofShape.of(level, pos, state);
        boolean upsideDown = !low && state.getValue(RoofFrameBlock.HALF) == Half.TOP;
        // Clear of the shingles, which would hide parts of the lines.
        double raised = state.getValue(RoofFrameBlock.COVER).stage() == 3 ? 1.3 : 0.05;
        double thickness = shape.base().isClosed() ? 16 : RoofShape.THICKNESS;
        Vec3 offset = Vec3.atLowerCornerOf(pos).subtract(event.getCamera().getPosition());
        PoseStack.Pose pose = event.getPoseStack().last();
        VertexConsumer lines = event.getMultiBufferSource().getBuffer(RenderType.lines());
        for (Facet facet : Facet.of(shape.slopes(), 0, 0, 16, 16)) {
            double[][] outline = facet.outline();
            for (int k = 0; k < outline.length; k++) {
                double[] a = facet.point(outline[k], raised);
                double[] b = facet.point(outline[(k + 1) % outline.length], raised);
                if (low) {
                    lower(state, a, outline[k][1]);
                    lower(state, b, outline[(k + 1) % outline.length][1]);
                }
                line(lines, pose, offset, a, b, upsideDown);
                if (!isOnRim(a, b)) {
                    continue;
                }
                double under = raised + thickness;
                if (low) {
                    double[] underA = {a[0], a[1] - under, a[2]};
                    line(lines, pose, offset, underA, new double[] {b[0], b[1] - under, b[2]}, false);
                    if (isCorner(a)) {
                        line(lines, pose, offset, a, underA, false);
                    }
                    continue;
                }
                double[] underA = {a[0], Math.max(0, a[1] - under), a[2]};
                double[] underB = {b[0], Math.max(0, b[1] - under), b[2]};
                if ((a[1] - under) * (b[1] - under) < 0) {
                    double t = (under - a[1]) / (b[1] - a[1]);
                    double[] bend = {a[0] + (b[0] - a[0]) * t, 0, a[2] + (b[2] - a[2]) * t};
                    line(lines, pose, offset, underA, bend, upsideDown);
                    line(lines, pose, offset, bend, underB, upsideDown);
                } else {
                    line(lines, pose, offset, underA, underB, upsideDown);
                }
                if (isCorner(a)) {
                    line(lines, pose, offset, a, underA, upsideDown);
                }
            }
        }
    }

    /** Brings a point of a steep roof down to the slope of a porch roof. */
    private static void lower(BlockState state, double[] point, double height) {
        point[1] += Row.foot(state) + height * state.getValue(PorchRoofBlock.PITCH).slope() - height;
    }

    private static boolean isOnRim(double[] a, double[] b) {
        return Math.abs(a[0] - b[0]) < 1e-3 && isRim(a[0]) || Math.abs(a[2] - b[2]) < 1e-3 && isRim(a[2]);
    }

    private static boolean isCorner(double[] a) {
        return isRim(a[0]) && isRim(a[2]);
    }

    private static boolean isRim(double at) {
        return at < 1e-3 || at > 16 - 1e-3;
    }

    private static void line(VertexConsumer lines, PoseStack.Pose pose, Vec3 offset, double[] a, double[] b, boolean upsideDown) {
        float ay = (float) (upsideDown ? 16 - a[1] : a[1]) / 16;
        float by = (float) (upsideDown ? 16 - b[1] : b[1]) / 16;
        float dx = (float) (b[0] - a[0]) / 16;
        float dz = (float) (b[2] - a[2]) / 16;
        float length = (float) Math.sqrt(dx * dx + (by - ay) * (by - ay) + dz * dz);
        if (length < 1e-4F) {
            return;
        }
        float x = (float) (offset.x + a[0] / 16);
        float y = (float) offset.y;
        float z = (float) (offset.z + a[2] / 16);
        lines.addVertex(pose, x, y + ay, z).setColor(0, 0, 0, 102).setNormal(pose, dx / length, (by - ay) / length, dz / length);
        lines.addVertex(pose, x + dx, y + by, z + dz).setColor(0, 0, 0, 102).setNormal(pose, dx / length, (by - ay) / length, dz / length);
    }
}
