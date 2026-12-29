package com.reiko.building.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.renderer.FaceInfo;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/**
 * Boards, rods and posts for stairs, railings and cabinets. Places are given in sixteenths of a block as across, up and along,
 * so that a piece is worked out once for all four directions.
 *
 * @param across the way the first number grows
 * @param along  the way the third number grows
 * @param out    where the finished quads go
 */
record Joinery(Direction across, Direction along, Quads out) {
    private static final int VERTEX_SIZE = DefaultVertexFormat.BLOCK.getVertexSize() / Integer.BYTES;
    private static final int COLOR = DefaultVertexFormat.BLOCK.getOffset(VertexFormatElement.COLOR) / Integer.BYTES;
    private static final int UV = DefaultVertexFormat.BLOCK.getOffset(VertexFormatElement.UV0) / Integer.BYTES;

    /**
     * @param smooth upright faces with the game's smooth lighting
     * @param flat   faces that slope or stick out of the block, which smooth lighting cannot handle
     * @param below  faces that look down out of the block, lit from the space below it. The game leaves them out if that is solid
     * @param glass  see-through faces
     * @param sides  faces of a solid block, lit from the space beside it on that side. The game leaves them out if that is solid as well
     */
    record Quads(List<BakedQuad> smooth, List<BakedQuad> flat, List<BakedQuad> below, List<BakedQuad> glass, Map<Direction, Quads> sides) {
        Quads() {
            this(new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), new EnumMap<>(Direction.class));
        }

        /** Where the smooth and flat faces of one side go. */
        Quads side(Direction side) {
            return sides.computeIfAbsent(side, key -> new Quads());
        }

        /** Adds what is in the other one, moved by sixteenths of a block. */
        void addMoved(Quads other, double x, double y, double z) {
            move(other.smooth, smooth, x, y, z);
            move(other.flat, flat, x, y, z);
            move(other.below, below, x, y, z);
            move(other.glass, glass, x, y, z);
            other.sides.forEach((side, quads) -> side(side).addMoved(quads, x, y, z));
        }

        private static void move(List<BakedQuad> from, List<BakedQuad> to, double... by) {
            for (BakedQuad quad : from) {
                int[] vertices = quad.getVertices().clone();
                for (int at = 0; at < vertices.length; at += VERTEX_SIZE) {
                    for (int n = 0; n < 3; n++) {
                        vertices[at + n] = Float.floatToRawIntBits(Float.intBitsToFloat(vertices[at + n]) + (float) (by[n] / 16));
                    }
                }
                to.add(new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade(), quad.hasAmbientOcclusion()));
            }
        }
    }

    enum Face {
        LEFT, RIGHT, DOWN, UP, FRONT, BACK
    }

    /** Which way the grain of a board runs: across, up or along. */
    enum Grain {
        ACROSS, UP, ALONG
    }

    static final Set<Face> SIDES = EnumSet.of(Face.LEFT, Face.RIGHT, Face.FRONT, Face.BACK);

    // ---------------------------------------------------------------- places

    private static double onAxis(Direction direction, double value) {
        return direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ? value : 16 - value;
    }

    /** A corner in the block, with its place on the picture. */
    double[] at(double a, double y, double f, double u, double v) {
        double first = onAxis(across, a);
        double second = onAxis(along, f);
        return across.getAxis() == Direction.Axis.X ? new double[] {first, y, second, u, v} : new double[] {second, y, first, u, v};
    }

    private Direction toward(Face face) {
        return switch (face) {
            case LEFT -> across.getOpposite();
            case RIGHT -> across;
            case DOWN -> Direction.DOWN;
            case UP -> Direction.UP;
            case FRONT -> along.getOpposite();
            case BACK -> along;
        };
    }

    // ---------------------------------------------------------------- pictures

    /** Moves a stretch of a picture back onto it, by whole pictures where that is enough. */
    static void wrap(double[][] corners, int index) {
        double low = Double.MAX_VALUE;
        double high = -Double.MAX_VALUE;
        for (double[] corner : corners) {
            low = Math.min(low, corner[index]);
            high = Math.max(high, corner[index]);
        }
        double scale = high - low > 16 ? 16 / (high - low) : 1;
        double start = scale < 1 ? low : Math.floor((low + 1e-6) / 16) * 16;
        if (scale == 1 && high - start > 16) {
            start = high - 16;
        }
        for (double[] corner : corners) {
            corner[index] = Math.clamp((corner[index] - start) * scale, 0, 16);
        }
    }

    /** The place on the picture for a corner of an upright face, by where it is. */
    private double[] point(Face face, Grain grain, double a, double y, double f) {
        double down = 16 - y;
        return switch (face) {
            case LEFT, RIGHT -> grain == Grain.UP ? at(a, y, f, down, f) : at(a, y, f, f, down);
            case UP, DOWN -> grain == Grain.ALONG ? at(a, y, f, f, a) : at(a, y, f, a, f);
            case FRONT, BACK -> grain == Grain.UP ? at(a, y, f, down, a) : at(a, y, f, a, down);
        };
    }

    // ---------------------------------------------------------------- upright boards

    /** The four corners of one side of a box. */
    private double[][] side(Face face, Grain grain, double a0, double y0, double f0, double a1, double y1, double f1) {
        return switch (face) {
            case LEFT, RIGHT -> {
                double a = face == Face.LEFT ? a0 : a1;
                yield new double[][] {point(face, grain, a, y0, f0), point(face, grain, a, y0, f1), point(face, grain, a, y1, f1), point(face, grain, a, y1, f0)};
            }
            case DOWN, UP -> {
                double y = face == Face.DOWN ? y0 : y1;
                yield new double[][] {point(face, grain, a0, y, f0), point(face, grain, a1, y, f0), point(face, grain, a1, y, f1), point(face, grain, a0, y, f1)};
            }
            case FRONT, BACK -> {
                double f = face == Face.FRONT ? f0 : f1;
                yield new double[][] {point(face, grain, a0, y0, f), point(face, grain, a1, y0, f), point(face, grain, a1, y1, f), point(face, grain, a0, y1, f)};
            }
        };
    }

    /** Some sides of a box, with smooth lighting. */
    void board(TextureAtlasSprite sprite, Grain grain, double a0, double y0, double f0, double a1, double y1, double f1, Face... faces) {
        for (Face face : faces) {
            smooth(sprite, face, side(face, grain, a0, y0, f0, a1, y1, f1));
        }
    }

    /** Some sides of a box, lit evenly. */
    void block(List<BakedQuad> quads, TextureAtlasSprite sprite, Grain grain, double light, double a0, double y0, double f0, double a1, double y1, double f1, Face... faces) {
        for (Face face : faces) {
            flat(quads, sprite, light, toward(face), side(face, grain, a0, y0, f0, a1, y1, f1));
        }
    }

    /** Some sides of a board whose lower and upper edges may slope from left to right. */
    void slanted(List<BakedQuad> quads, TextureAtlasSprite sprite, Grain grain, double a0, double a1, double low0, double low1, double high0, double high1,
                 double f0, double f1, Face... faces) {
        for (Face face : faces) {
            double[][] corners = switch (face) {
                case LEFT -> side(face, grain, a0, low0, f0, a1, high0, f1);
                case RIGHT -> side(face, grain, a0, low1, f0, a1, high1, f1);
                case DOWN, UP -> new double[][] {point(face, grain, a0, face == Face.UP ? high0 : low0, f0), point(face, grain, a1, face == Face.UP ? high1 : low1, f0),
                        point(face, grain, a1, face == Face.UP ? high1 : low1, f1), point(face, grain, a0, face == Face.UP ? high0 : low0, f1)};
                case FRONT, BACK -> {
                    double f = face == Face.FRONT ? f0 : f1;
                    yield new double[][] {point(face, grain, a0, low0, f), point(face, grain, a1, low1, f), point(face, grain, a1, high1, f), point(face, grain, a0, high0, f)};
                }
            };
            flat(quads, sprite, 1, toward(face), corners);
        }
    }

    /** An upright strip across the stairs or along them, whose top and bottom may slope. */
    double[][] strip(double a, double f0, double f1, double low0, double low1, double high0, double high1) {
        return new double[][] {point(Face.LEFT, Grain.ALONG, a, low0, f0), point(Face.LEFT, Grain.ALONG, a, low1, f1),
                point(Face.LEFT, Grain.ALONG, a, high1, f1), point(Face.LEFT, Grain.ALONG, a, high0, f0)};
    }

    /** Adds a face that the game lights smoothly. That needs its corners in the game's own order. */
    void smooth(TextureAtlasSprite sprite, Face face, double[][] corners) {
        wrap(corners, 3);
        wrap(corners, 4);
        Direction direction = toward(face);
        double[] low = corners[0].clone();
        double[] high = corners[0].clone();
        for (double[] corner : corners) {
            for (int n = 0; n < 3; n++) {
                low[n] = Math.min(low[n], corner[n]);
                high[n] = Math.max(high[n], corner[n]);
            }
        }
        int[] vertices = new int[4 * VERTEX_SIZE];
        for (int k = 0; k < 4; k++) {
            FaceInfo.VertexInfo info = FaceInfo.fromFacing(direction).getVertexInfo(k);
            double x = info.xFace == FaceInfo.Constants.MIN_X ? low[0] : high[0];
            double z = info.zFace == FaceInfo.Constants.MIN_Z ? low[2] : high[2];
            boolean top = info.yFace == FaceInfo.Constants.MAX_Y;
            double[] corner = null;
            for (double[] other : corners) {
                if (Math.abs(other[0] - x) < 1e-4 && Math.abs(other[2] - z) < 1e-4 && (corner == null || (other[1] > corner[1]) == top)) {
                    corner = other;
                }
            }
            write(vertices, k, corner, sprite);
        }
        out.smooth.add(new BakedQuad(vertices, -1, direction, sprite, true, true));
    }

    private static void write(int[] vertices, int k, double[] corner, TextureAtlasSprite sprite) {
        int at = k * VERTEX_SIZE;
        for (int n = 0; n < 3; n++) {
            vertices[at + n] = Float.floatToRawIntBits((float) (corner[n] / 16));
        }
        vertices[at + COLOR] = -1;
        vertices[at + UV] = Float.floatToRawIntBits(sprite.getU((float) Math.clamp(corner[3] / 16, Polygons.INSET, 1 - Polygons.INSET)));
        vertices[at + UV + 1] = Float.floatToRawIntBits(sprite.getV((float) Math.clamp(corner[4] / 16, Polygons.INSET, 1 - Polygons.INSET)));
    }

    // ---------------------------------------------------------------- anything else

    private static void flat(List<BakedQuad> quads, TextureAtlasSprite sprite, double light, Direction toward, double[][] corners) {
        wrap(corners, 3);
        wrap(corners, 4);
        Polygons.addFacing(quads, corners, sprite, light, toward.getStepX(), toward.getStepY(), toward.getStepZ());
    }

    /** A flat piece with straight edges. It faces the given side, or as near to it as its slope allows. */
    void piece(List<BakedQuad> quads, TextureAtlasSprite sprite, double light, Face face, double[]... corners) {
        flat(quads, sprite, light, toward(face), corners);
    }

    /** An upright rod or a part of a post, which may get wider or narrower towards the top. */
    void rod(TextureAtlasSprite sprite, double a, double f, double y0, double y1, double half0, double half1, boolean bottom, boolean top) {
        if (y1 - y0 < 1e-3) {
            return;
        }
        for (Face face : SIDES) {
            double[][] corners = side(face, Grain.UP, a - half0, y0, f - half0, a + half0, y1, f + half0);
            double[][] upper = side(face, Grain.UP, a - half1, y0, f - half1, a + half1, y1, f + half1);
            corners[2] = upper[2];
            corners[3] = upper[3];
            flat(out.flat, sprite, 1, toward(face), corners);
        }
        if (bottom) {
            block(out.flat, sprite, Grain.ACROSS, 1, a - half0, y0, f - half0, a + half0, y0, f + half0, Face.DOWN);
        }
        if (top) {
            block(out.flat, sprite, Grain.ACROSS, 1, a - half1, y1, f - half1, a + half1, y1, f + half1, Face.UP);
        }
    }

    /**
     * A rail with the same profile all along a bent line.
     *
     * @param profile corners as distance to the right of the line and distance above it
     * @param line    corners as along and up
     * @param startCap whether its start can be seen
     * @param endCap  whether its end can be seen
     */
    void rail(TextureAtlasSprite sprite, double a, double[][] profile, double[][] line, boolean startCap, boolean endCap) {
        double[][] up = new double[line.length][];
        for (int i = 0; i < line.length; i++) {
            double[] before = normal(line, Math.max(i - 1, 0));
            double[] after = normal(line, Math.min(i, line.length - 2));
            double scale = 1 + before[0] * after[0] + before[1] * after[1];
            up[i] = new double[] {(before[0] + after[0]) / scale, (before[1] + after[1]) / scale};
        }
        double run = 0;
        for (int i = 0; i + 1 < line.length; i++) {
            double length = Math.hypot(line[i + 1][0] - line[i][0], line[i + 1][1] - line[i][1]);
            double around = 0;
            for (int k = 0; k < profile.length; k++) {
                double[] p = profile[k];
                double[] q = profile[(k + 1) % profile.length];
                double width = Math.hypot(q[0] - p[0], q[1] - p[1]);
                double[][] corners = {onRail(a, p, line[i], up[i], run, around), onRail(a, p, line[i + 1], up[i + 1], run + length, around),
                        onRail(a, q, line[i + 1], up[i + 1], run + length, around + width), onRail(a, q, line[i], up[i], run, around + width)};
                // Outwards is to the right of each edge of the profile, which turns anticlockwise.
                double[] normal = normal(line, i);
                Direction side = across;
                double right = q[1] - p[1];
                double above = p[0] - q[0];
                wrap(corners, 3);
                wrap(corners, 4);
                Polygons.addFacing(out.flat, corners, sprite, 1, right * side.getStepX() + above * normal[0] * along.getStepX(), above * normal[1],
                        right * side.getStepZ() + above * normal[0] * along.getStepZ());
                around += width;
            }
            run += length;
        }
        if (startCap) {
            cap(sprite, a, profile, line[0], up[0], Face.FRONT);
        }
        if (endCap) {
            cap(sprite, a, profile, line[line.length - 1], up[line.length - 1], Face.BACK);
        }
    }

    private void cap(TextureAtlasSprite sprite, double a, double[][] profile, double[] point, double[] up, Face face) {
        double[][] corners = new double[profile.length][];
        for (int k = 0; k < profile.length; k++) {
            corners[k] = onRail(a, profile[k], point, up, 8 + profile[k][0], 8 + profile[k][1]);
        }
        piece(out.flat, sprite, 1, face, corners);
    }

    private double[] onRail(double a, double[] corner, double[] point, double[] up, double u, double v) {
        return at(a + corner[0], point[1] + corner[1] * up[1], point[0] + corner[1] * up[0], u, v);
    }

    /** Straight up from one stretch of a line, as along and up. */
    private static double[] normal(double[][] line, int i) {
        double f = line[i + 1][0] - line[i][0];
        double y = line[i + 1][1] - line[i][1];
        double length = Math.hypot(f, y);
        return new double[] {-y / length, f / length};
    }
}
