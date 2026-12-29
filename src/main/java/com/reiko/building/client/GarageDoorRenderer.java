package com.reiko.building.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.reiko.building.block.GarageDoorBlock;
import com.reiko.building.block.GarageOpenerBlock;
import com.reiko.building.client.GarageDoorMesh.Face;
import com.reiko.building.client.GarageDoorMesh.Look;
import com.reiko.building.client.GarageDoorMesh.Section;
import com.reiko.building.garage.GarageDoor;
import com.reiko.building.garage.GarageDoorBlockEntity;
import com.reiko.building.garage.GarageDoorBlockEntity.Room;
import com.reiko.building.layer.GarageWindows;
import com.reiko.building.registry.ModBlocks;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Draws a whole garage door with its tracks and springs, and what its opener pulls it with. */
public class GarageDoorRenderer implements BlockEntityRenderer<GarageDoorBlockEntity> {
    private static final int VIEW_DISTANCE = 160;
    /** What the rail, the trolley and the arm of the opener measure from the lower edge of its block. */
    private static final double RAIL = 14.85;
    private static final double ARM = 14.3;

    /** The panels are worked out once for each kind of door. They are gone with the pictures when those are loaded again. */
    private final Map<Look, List<Section>> meshes = new HashMap<>();

    public GarageDoorRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public int getViewDistance() {
        return VIEW_DISTANCE;
    }

    /** All of it, also where it hangs under the ceiling, with the straps that hold it. */
    @Override
    public AABB getRenderBoundingBox(GarageDoorBlockEntity entity) {
        GarageDoor door = entity.door();
        return new AABB(door.point(-0.2, 0, -door.height() - 3), door.point(door.width() + 0.2, door.height() + 4, 1.1));
    }

    @Override
    public void render(GarageDoorBlockEntity entity, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = entity.getBlockState();
        GarageDoor door = entity.door();
        Room room = entity.room();
        boolean windows = state.getValue(GarageDoorBlock.WINDOWS) == GarageWindows.GLASS;
        double travel = 16 * entity.travel(partialTick);
        Vec3 camera = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        Vec3 wall = door.point(0, 0, 0);
        boolean outside = (camera.x - wall.x) * door.facing().getStepX() + (camera.z - wall.z) * door.facing().getStepZ() > 0;

        pose.pushPose();
        pose.translate(0.5F, 1 - door.height(), 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(-door.facing().toYRot()));
        pose.translate(-0.5F, 0, -0.5F);
        pose.scale(1 / 16F, 1 / 16F, 1 / 16F);

        Look look = new Look(door.width(), door.height(), state.getValue(GarageDoorBlock.FINISH), windows, state.is(ModBlocks.CARRIAGE_GARAGE_DOOR));
        List<Section> sections = meshes.computeIfAbsent(look, key -> GarageDoorMesh.build(key, ApplianceRenderer::sprite));
        GarageTrack track = new GarageTrack(door.height(), room.headroom());
        Drawing drawing = new Drawing(entity.getLevel(), door, pose.last(), buffers.getBuffer(RenderType.solid()));
        double[][] joints = track.joints(travel);
        // From outside, nothing else can be seen of a closed door without windows.
        boolean all = travel > 0 || windows || !outside;
        drawing.sections(sections, joints, travel, false, all);
        if (all) {
            new Hardware(drawing, track, room).draw(joints);
        }
        if (windows) {
            drawing.out = buffers.getBuffer(RenderType.translucentMovingBlock());
            drawing.sections(sections, joints, travel, true, true);
        }
        pose.popPose();
    }

    // ---------------------------------------------------------------- drawing

    /** Puts pieces where they are now. Places are across, up and out, in sixteenths of a block. */
    private static final class Drawing {
        private final Level level;
        private final GarageDoor door;
        private final PoseStack.Pose pose;
        private final boolean turned;
        private VertexConsumer out;

        private Drawing(Level level, GarageDoor door, PoseStack.Pose pose, VertexConsumer out) {
            this.level = level;
            this.door = door;
            this.pose = pose;
            this.out = out;
            turned = door.facing().getAxis() == Direction.Axis.X;
        }

        private int light(double a, double y, double f) {
            return LevelRenderer.getLightColor(level, BlockPos.containing(door.point(a / 16, y / 16, f / 16)));
        }

        private float shade(double na, double ny, double nf) {
            return (float) Polygons.shade(turned ? new double[] {nf, ny, na} : new double[] {na, ny, nf});
        }

        private void vertex(TextureAtlasSprite sprite, double a, double y, double f, double u, double v, double na, double ny, double nf, float bright, int light) {
            int level = (int) (255 * Math.min(1, bright));
            out.addVertex(pose, (float) a, (float) y, (float) f).setColor(level, level, level, 255)
                    .setUv(sprite.getU((float) Math.clamp(u / 16, Polygons.INSET, 1 - Polygons.INSET)), sprite.getV((float) Math.clamp(v / 16, Polygons.INSET, 1 - Polygons.INSET)))
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, (float) na, (float) ny, (float) nf);
        }

        // ---------------------------------------------------------------- the door

        private void sections(List<Section> sections, double[][] joints, double travel, boolean glass, boolean all) {
            int[][][] lights = lights(joints);
            double tall = GarageDoorMesh.sectionHeight(door.height());
            double shut = Math.max(0, 1 - travel / 8);
            for (int i = 0; i < sections.size(); i++) {
                double[] low = joints[i];
                double[] high = joints[i + 1];
                double ef = (high[0] - low[0]) / tall;
                double ey = (high[1] - low[1]) / tall;
                for (Face face : glass ? sections.get(i).glass() : sections.get(i).solid()) {
                    double[] n = face.normal();
                    if (!all && n[2] < -0.5) {
                        continue;
                    }
                    double ny = ey * n[1] - ef * n[2];
                    double nf = ef * n[1] + ey * n[2];
                    float shade = shade(n[0], ny, nf);
                    int[][] side = lights[n[2] < -0.5 ? 1 : 0];
                    double[][] corners = face.corners();
                    for (int first = 1; first + 1 < corners.length; first += 2) {
                        for (int k = 0; k < 4; k++) {
                            double[] c = corners[k == 0 ? 0 : Math.min(first + k - 1, corners.length - 1)];
                            float bright = shade;
                            if (shut > 0 && n[2] > -0.5) {
                                // The wall around it keeps some light off its edges.
                                double edge = Math.min(Math.min(c[0], 16 * door.width() - c[0]), 16 * door.height() - low[1] - c[1]);
                                bright *= (float) (1 - 0.3 * shut * Math.exp(-Math.max(0, edge) / 4));
                            }
                            vertex(face.sprite(), c[0], low[1] + ey * c[1] - ef * c[2], low[0] + ef * c[1] + ey * c[2], c[3], c[4], n[0], ny, nf, bright,
                                    between(side, i, c[1] / tall, c[0] / 16));
                        }
                    }
                }
            }
        }

        /** The light in front of every hinge and behind it, in the middle of each block. */
        private int[][][] lights(double[][] joints) {
            int[][][] lights = new int[2][joints.length][door.width()];
            for (int i = 0; i < joints.length; i++) {
                double[] before = joints[Math.max(0, i - 1)];
                double[] after = joints[Math.min(joints.length - 1, i + 1)];
                double length = Math.hypot(after[0] - before[0], after[1] - before[1]);
                double nf = (after[1] - before[1]) / length;
                double ny = -(after[0] - before[0]) / length;
                double y = i == 0 ? joints[i][1] + 1 : i == joints.length - 1 ? joints[i][1] - 1 : joints[i][1];
                for (int column = 0; column < door.width(); column++) {
                    double a = 16 * column + 8;
                    for (int side = 0; side < 2; side++) {
                        int way = side == 0 ? 1 : -1;
                        double skin = side == 0 ? GarageDoorMesh.THICK : 0;
                        lights[side][i][column] = PlacedLight.brightest(light(a, y + ny * (skin + 0.5) * way, joints[i][0] + nf * (skin + 0.5) * way),
                                light(a, y + ny * (skin + 4) * way, joints[i][0] + nf * (skin + 4) * way));
                    }
                }
            }
            return lights;
        }

        private static int between(int[][] lights, int joint, double up, double across) {
            up = Math.clamp(up, 0, 1);
            double place = Math.clamp(across - 0.5, 0, lights[0].length - 1);
            int left = (int) place;
            int right = Math.min(left + 1, lights[0].length - 1);
            double t = place - left;
            int block = 0;
            int sky = 0;
            for (int shift = 0; shift <= 16; shift += 16) {
                double low = (lights[joint][left] >> shift & 0xFFFF) * (1 - t) + (lights[joint][right] >> shift & 0xFFFF) * t;
                double high = (lights[joint + 1][left] >> shift & 0xFFFF) * (1 - t) + (lights[joint + 1][right] >> shift & 0xFFFF) * t;
                int value = (int) Math.round(low * (1 - up) + high * up);
                if (shift == 0) {
                    block = value;
                } else {
                    sky = value;
                }
            }
            return sky << 16 | block;
        }

        // ---------------------------------------------------------------- everything else

        private void box(TextureAtlasSprite sprite, double a0, double y0, double f0, double a1, double y1, double f1) {
            prism(sprite, a0, a1, new double[][] {{f0, y0}, {f1, y0}, {f1, y1}, {f0, y1}});
        }

        /** A bar from left to right, cut like this outline, which is given as out and up. */
        private void prism(TextureAtlasSprite sprite, double a0, double a1, double[][] outline) {
            if (Polygons.area(outline) < 0) {
                outline = Polygons.reversed(outline);
            }
            double f = 0;
            double y = 0;
            double left = Double.MAX_VALUE;
            double low = Double.MAX_VALUE;
            for (double[] corner : outline) {
                left = Math.min(left, corner[0]);
                low = Math.min(low, corner[1]);
                f += corner[0] / outline.length;
                y += corner[1] / outline.length;
            }
            int light = light((a0 + a1) / 2, y, f);
            int last = outline.length;
            for (int k = 0; k < last; k++) {
                double[] p = outline[k];
                double[] q = outline[(k + 1) % last];
                double length = Math.hypot(q[0] - p[0], q[1] - p[1]);
                if (length < 1e-6) {
                    continue;
                }
                double nf = (q[1] - p[1]) / length;
                double ny = -(q[0] - p[0]) / length;
                float bright = shade(0, ny, nf);
                double w = Math.min(16, a1 - a0);
                double h = Math.min(16, length);
                vertex(sprite, a0, p[1], p[0], 0, h, 0, ny, nf, bright, light);
                vertex(sprite, a1, p[1], p[0], w, h, 0, ny, nf, bright, light);
                vertex(sprite, a1, q[1], q[0], w, 0, 0, ny, nf, bright, light);
                vertex(sprite, a0, q[1], q[0], 0, 0, 0, ny, nf, bright, light);
            }
            for (int side = -1; side <= 1; side += 2) {
                double a = side < 0 ? a0 : a1;
                float bright = shade(side, 0, 0);
                for (int first = 1; first + 1 < last; first += 2) {
                    int[] order = {0, first, first + 1, Math.min(first + 2, last - 1)};
                    for (int k = 0; k < 4; k++) {
                        double[] c = outline[order[side < 0 ? k : 3 - k]];
                        vertex(sprite, a, c[1], c[0], c[0] - left, c[1] - low, side, 0, 0, bright, light);
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- tracks, springs and opener

    private static final class Hardware {
        private final Drawing drawing;
        private final GarageTrack track;
        private final Room room;
        private final double wide;
        private final double tall;
        private final TextureAtlasSprite steel = ApplianceRenderer.sprite("steel");
        private final TextureAtlasSprite dark = ApplianceRenderer.sprite("black_metal");
        private final TextureAtlasSprite vinyl = ApplianceRenderer.sprite("vinyl");

        private Hardware(Drawing drawing, GarageTrack track, Room room) {
            this.drawing = drawing;
            this.track = track;
            this.room = room;
            wide = 16 * drawing.door.width();
            tall = 16 * drawing.door.height();
        }

        private void draw(double[][] joints) {
            track(0.4, 1.7, room.left());
            track(wide - 1.7, wide - 0.4, room.right());
            for (double y = 0; y < tall; y += 16) {
                // The inner edge of the frame around the opening.
                drawing.box(vinyl, -1.7, y, -0.5, GarageDoorMesh.SIDE - 0.05, y + 16, 0);
                drawing.box(vinyl, wide - GarageDoorMesh.SIDE + 0.05, y, -0.5, wide + 1.7, y + 16, 0);
            }
            drawing.box(vinyl, 0, tall - 0.42, -0.12, wide, tall, -0.02);
            if (room.headroom()) {
                springs();
            }
            if (room.opener() != null) {
                opener(joints[joints.length - 1], joints[joints.length - 2]);
            }
        }

        /** One of the two that the door runs in, with what holds it to the ceiling. */
        private void track(double a0, double a1, double ceiling) {
            double inner = -1.3;
            double outer = -0.25;
            double bend = track.bend();
            for (double y = 0.2; y < bend; y += 16) {
                strip(a0, a1, track.at(y), track.at(Math.min(bend, y + 16)), inner, outer);
            }
            int pieces = 6;
            double length = track.at(bend + 1000).f() + 1000;
            double turn = (track.level() - bend) * Math.PI / 2;
            for (int i = 0; i < pieces; i++) {
                strip(a0, a1, track.at(bend + turn * i / pieces), track.at(bend + turn * (i + 1) / pieces), inner, outer);
            }
            double start = track.at(bend + turn).f();
            double end = track.end();
            for (double f = start; f > end; f -= 16) {
                double to = Math.max(end, f - 16);
                drawing.box(steel, a0, track.level() + inner, to, a1, track.level() + outer, f);
            }
            double top = 16 * ceiling;
            if (top > track.level() + 1) {
                double middle = (a0 + a1) / 2;
                for (double f : new double[] {end + 1.5, (start + end) / 2 + 2}) {
                    // Beside the door, which runs through here.
                    double a = a0 < wide / 2 ? a0 - 0.25 : a1 + 0.05;
                    drawing.box(steel, a, track.level() + inner - 0.2, f - 0.5, a + 0.2, top, f + 0.5);
                    drawing.box(steel, Math.min(a, middle), track.level() + inner - 0.4, f - 0.5, Math.max(a + 0.2, middle), track.level() + inner - 0.02, f + 0.5);
                }
            }
        }

        private void strip(double a0, double a1, GarageTrack.Point from, GarageTrack.Point to, double inner, double outer) {
            drawing.prism(steel, a0, a1, new double[][] {{from.f() + from.nf() * inner, from.y() + from.ny() * inner}, {from.f() + from.nf() * outer, from.y() + from.ny() * outer},
                    {to.f() + to.nf() * outer, to.y() + to.ny() * outer}, {to.f() + to.nf() * inner, to.y() + to.ny() * inner}});
        }

        /** The shaft over the door that carries its weight. */
        private void springs() {
            double y = tall + 8.6;
            double f = -2.7;
            double coil = Math.min(20, wide * 0.32);
            round(steel, -0.6, wide + 0.6, f, y, 0.4);
            for (double from : new double[] {wide / 2 - 1.2 - coil, wide / 2 + 1.2}) {
                round(ApplianceRenderer.sprite("garage_spring"), from, from + coil, f, y, 1.05);
                round(dark, from < wide / 2 ? from - 0.8 : from + coil, from < wide / 2 ? from : from + coil + 0.8, f, y, 1.2);
            }
            for (double a : new double[] {wide / 2, 0.2, wide - 0.2}) {
                drawing.box(steel, a - 0.9, y - 1.6, -0.35, a + 0.9, y + 1.6, -0.02);
                drawing.box(steel, a - 0.15, y - 1.3, f - 0.9, a + 0.15, y + 1.3, -0.35);
            }
            for (double a : new double[] {1.1, wide - 2.3}) {
                round(steel, a, a + 1.2, f, y, 1.7);
            }
        }

        private void round(TextureAtlasSprite sprite, double a0, double a1, double f, double y, double radius) {
            double[][] outline = new double[8][];
            for (int k = 0; k < 8; k++) {
                double angle = Math.PI / 4 * (k + 0.5);
                outline[k] = new double[] {f + radius * Math.cos(angle), y + radius * Math.sin(angle)};
            }
            for (double a = a0; a < a1 - 1e-6; a += 16) {
                drawing.prism(sprite, a, Math.min(a1, a + 16), outline);
            }
        }

        /** The rail from the motor to the wall, and the arm that runs along it with the door. */
        private void opener(double[] edge, double[] hinge) {
            double middle = wide / 2;
            double base = 16.0 * (room.opener().getY() - drawing.door.corner().getY());
            double motor = -16.0 * (GarageDoor.openerDistance(drawing.door.height()) - 1) - GarageOpenerBlock.FRONT;
            double start = room.headroom() ? -0.02 : -1.5;
            for (double f = start; f > motor - 6; f -= 16) {
                drawing.box(steel, middle - 0.55, base + RAIL, Math.max(motor - 6, f - 16), middle + 0.55, base + RAIL + 0.8, f);
            }
            if (room.headroom()) {
                drawing.box(dark, middle - 1, base + RAIL - 0.6, -0.7, middle + 1, base + RAIL + 1.1, -0.01);
            }
            double length = Math.hypot(edge[0] - hinge[0], edge[1] - hinge[1]);
            double ef = (edge[0] - hinge[0]) / length;
            double ey = (edge[1] - hinge[1]) / length;
            double f = edge[0] + 0.7 * ey - 0.4 * ef;
            double y = edge[1] - 0.7 * ef - 0.4 * ey;
            double reach = room.headroom() ? 18 : 8;
            double rise = Math.min(base + ARM - y, reach - 0.1);
            double trolley = f - Math.sqrt(reach * reach - rise * rise);
            drawing.box(dark, middle - 0.95, base + RAIL - 0.85, trolley - 1.3, middle + 0.95, base + RAIL - 0.01, trolley + 1.3);
            double across = Math.hypot(trolley - f, rise);
            double nf = -rise / across * 0.35;
            double ny = (trolley - f) / across * 0.35;
            drawing.prism(steel, middle - 0.3, middle + 0.3, new double[][] {{f + nf, y + ny}, {f - nf, y - ny}, {trolley - nf, y + rise - ny}, {trolley + nf, y + rise + ny}});
            double ceiling = 16 * room.middle();
            if (ceiling > base + 16.5) {
                for (double a : new double[] {middle - 3.4, middle + 2.6}) {
                    drawing.box(steel, a, base + 15.5, motor - 5.3, a + 0.8, ceiling, motor - 4.8);
                }
            }
        }
    }
}
