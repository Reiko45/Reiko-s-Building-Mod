package com.reiko.building.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.reiko.building.roof.RoofShape;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/** Flat shapes in sixteenths of a block, cut to size and turned into quads. A corner is x, y, z and its place on the texture. */
final class Polygons {
    private static final int VERTEX_SIZE = DefaultVertexFormat.BLOCK.getVertexSize() / Integer.BYTES;
    private static final int COLOR = DefaultVertexFormat.BLOCK.getOffset(VertexFormatElement.COLOR) / Integer.BYTES;
    private static final int UV = DefaultVertexFormat.BLOCK.getOffset(VertexFormatElement.UV0) / Integer.BYTES;
    private static final int NORMAL = DefaultVertexFormat.BLOCK.getOffset(VertexFormatElement.NORMAL) / Integer.BYTES;

    /** Stays off the very edge of a picture, where its neighbour on the texture sheet shows through. */
    static final double INSET = 0.001;

    private Polygons() {
    }

    /** Keeps the part of a polygon where a * corner[i] + b * corner[j] is at least c. */
    static double[][] clip(double[][] polygon, int i, int j, double a, double b, double c) {
        List<double[]> kept = new ArrayList<>(polygon.length + 1);
        for (int k = 0; k < polygon.length; k++) {
            double[] from = polygon[k];
            double[] to = polygon[(k + 1) % polygon.length];
            double before = a * from[i] + b * from[j] - c;
            double after = a * to[i] + b * to[j] - c;
            if (before >= -1e-7) {
                kept.add(from);
            }
            if (before > 1e-7 && after < -1e-7 || before < -1e-7 && after > 1e-7) {
                double t = before / (before - after);
                double[] cut = new double[from.length];
                for (int n = 0; n < cut.length; n++) {
                    cut[n] = from[n] + (to[n] - from[n]) * t;
                }
                kept.add(cut);
            }
        }
        return kept.size() < 3 ? new double[0][] : kept.toArray(double[][]::new);
    }

    /** Cuts a polygon to a convex outline given in two of its coordinates. */
    static double[][] clipTo(double[][] polygon, int i, int j, double[][] outline) {
        double turn = area(outline) < 0 ? -1 : 1;
        for (int k = 0; k < outline.length && polygon.length > 0; k++) {
            double[] from = outline[k];
            double[] to = outline[(k + 1) % outline.length];
            double a = -(to[1] - from[1]) * turn;
            double b = (to[0] - from[0]) * turn;
            if (Math.abs(a) + Math.abs(b) > 1e-6) {
                polygon = clip(polygon, i, j, a, b, a * from[0] + b * from[1]);
            }
        }
        return polygon;
    }

    static double area(double[][] outline) {
        double sum = 0;
        for (int k = 0; k < outline.length; k++) {
            double[] from = outline[k];
            double[] to = outline[(k + 1) % outline.length];
            sum += from[0] * to[1] - to[0] * from[1];
        }
        return sum / 2;
    }

    static double[] normal(double[][] corners) {
        double x = 0;
        double y = 0;
        double z = 0;
        for (int k = 0; k < corners.length; k++) {
            double[] a = corners[k];
            double[] b = corners[(k + 1) % corners.length];
            x += (a[1] - b[1]) * (a[2] + b[2]);
            y += (a[2] - b[2]) * (a[0] + b[0]);
            z += (a[0] - b[0]) * (a[1] + b[1]);
        }
        double length = Math.sqrt(x * x + y * y + z * z);
        return length < 1e-6 ? null : new double[] {x / length, y / length, z / length};
    }

    /** The same shading the game gives the sides of a block, blended for faces in between. */
    static double shade(double[] normal) {
        return normal[0] * normal[0] * 0.6 + normal[2] * normal[2] * 0.8 + normal[1] * normal[1] * (normal[1] > 0 ? 1 : 0.5);
    }

    private static int shade(double[] normal, double light) {
        int level = (int) Math.round(255 * Math.min(1, shade(normal) * light));
        return 0xFF000000 | level << 16 | level << 8 | level;
    }

    /**
     * Adds a polygon that faces the way its corners turn. Like every quad here it carries its own shading.
     * A corner is x, y, z, the place on the picture and, if it has one, how light it is.
     */
    static void add(List<BakedQuad> out, double[][] corners, TextureAtlasSprite sprite, double light) {
        double[] normal = corners.length < 3 ? null : normal(corners);
        if (normal == null) {
            return;
        }
        int color = shade(normal, light);
        int packedNormal = (int) Math.round(normal[0] * 127) & 255 | ((int) Math.round(normal[1] * 127) & 255) << 8 | ((int) Math.round(normal[2] * 127) & 255) << 16;
        Direction direction = Direction.getNearest(normal[0], normal[1] * 1.001, normal[2]);
        for (int first = 1; first + 1 < corners.length; first += 2) {
            int[] vertices = new int[4 * VERTEX_SIZE];
            for (int k = 0; k < 4; k++) {
                double[] corner = corners[k == 0 ? 0 : Math.min(first + k - 1, corners.length - 1)];
                int at = k * VERTEX_SIZE;
                for (int n = 0; n < 3; n++) {
                    vertices[at + n] = Float.floatToRawIntBits((float) (corner[n] / 16));
                }
                vertices[at + COLOR] = corner.length > 5 ? shade(normal, light * corner[5]) : color;
                vertices[at + UV] = Float.floatToRawIntBits(sprite.getU((float) Math.clamp(corner[3] / 16, INSET, 1 - INSET)));
                vertices[at + UV + 1] = Float.floatToRawIntBits(sprite.getV((float) Math.clamp(corner[4] / 16, INSET, 1 - INSET)));
                vertices[at + NORMAL] = packedNormal;
            }
            out.add(new BakedQuad(vertices, -1, direction, sprite, false, false));
        }
    }

    /** Like add, but turned to face a direction if it does not already. */
    static void addFacing(List<BakedQuad> out, double[][] corners, TextureAtlasSprite sprite, double light, double x, double y, double z) {
        double[] normal = corners.length < 3 ? null : normal(corners);
        if (normal != null) {
            add(out, normal[0] * x + normal[1] * y + normal[2] * z < 0 ? reversed(corners) : corners, sprite, light);
        }
    }

    /** Whether the middle of an upright quad lies on one of the others. */
    static boolean isCovered(BakedQuad quad, List<BakedQuad> others) {
        double[][] box = box(quad);
        for (BakedQuad other : others) {
            double[][] around = box(other);
            boolean covered = true;
            for (int axis = 0; axis < 3; axis++) {
                double middle = (box[0][axis] + box[1][axis]) / 2;
                covered &= middle > around[0][axis] - 1e-3 && middle < around[1][axis] + 1e-3;
            }
            if (covered) {
                return true;
            }
        }
        return false;
    }

    private static double[][] box(BakedQuad quad) {
        double[][] box = {{99, 99, 99}, {-99, -99, -99}};
        for (double[] corner : read(quad, 0, 0, 0)) {
            for (int axis = 0; axis < 3; axis++) {
                box[0][axis] = Math.min(box[0][axis], corner[axis]);
                box[1][axis] = Math.max(box[1][axis], corner[axis]);
            }
        }
        return box;
    }

    static double[][] reversed(double[][] corners) {
        double[][] turned = new double[corners.length][];
        for (int k = 0; k < corners.length; k++) {
            turned[k] = corners[corners.length - 1 - k];
        }
        return turned;
    }

    /**
     * Copies the faces of a block into the roof block above it, cut off a given distance below the slope. This is how
     * a gable wall runs up to its roof.
     *
     * @param floor where the bottom of the roof block is: 16 for a wall that draws its own top, 0 for the roof itself
     * @param eaves the slopes that end in an eave within the block, one bit for each direction. The framing stops behind it
     */
    static void carryUp(List<BakedQuad> quads, int slopes, int eaves, double floor, double gap, double light, List<BakedQuad> out) {
        for (Facet facet : Facet.of(slopes, 0, 0, 16, 16)) {
            for (BakedQuad quad : quads) {
                double[][] corners = read(quad, 0, floor, 0);
                for (double[] side : facet.cuts()) {
                    corners = corners.length == 0 ? corners : clip(corners, 0, 2, side[0], side[1], side[2]);
                }
                // Under a slope that rises with s, y stays below s - gap.
                double[] rise = rise(facet.uphill());
                if ((eaves & 1 << facet.uphill().get2DDataValue()) != 0 && isBehindFinish(corners, rise)) {
                    corners = clip(corners, 0, 2, rise[0], rise[1], RoofShape.EAVE_CUT - 0.9 - rise[2]);
                }
                if (corners.length > 0) {
                    double[][] lifted = new double[corners.length][];
                    for (int k = 0; k < corners.length; k++) {
                        double[] c = corners[k];
                        lifted[k] = new double[] {c[0], c[1], c[2], c[3], c[4], rise[0] * c[0] + rise[1] * c[2] + rise[2] - gap - (c[1] - floor)};
                    }
                    corners = clip(lifted, 5, 5, 1, 0, 0);
                }
                write(quad, corners, light, out);
            }
        }
    }

    /** Whether a face of a wall starts at the framing, and not in the finish in front of it. */
    private static boolean isBehindFinish(double[][] corners, double[] rise) {
        for (double[] corner : corners) {
            if (rise[0] * corner[0] + rise[1] * corner[2] + rise[2] < 1.99) {
                return false;
            }
        }
        return corners.length > 0;
    }

    /** Copies the faces that a neighbour turns towards a roof block, up to the given height. */
    static void carryOver(List<BakedQuad> quads, Direction from, double top, List<BakedQuad> out) {
        for (BakedQuad quad : quads) {
            write(quad, clip(read(quad, 16 * from.getStepX(), 0, 16 * from.getStepZ()), 1, 1, -1, 0, -top), 1, out);
        }
    }

    /** Turns quads upside down within the block. */
    static void flip(List<BakedQuad> quads, List<BakedQuad> out) {
        for (BakedQuad quad : quads) {
            double[][] corners = reversed(read(quad, 0, 0, 0));
            for (double[] corner : corners) {
                corner[1] = 16 - corner[1];
            }
            double[] normal = normal(corners);
            if (normal != null) {
                int color = shade(normal, 1);
                int[] vertices = quad.getVertices().clone();
                vertices[COLOR] = color;
                BakedQuad like = new BakedQuad(vertices, quad.getTintIndex(), Direction.getNearest(normal[0], normal[1] * 1.001, normal[2]), quad.getSprite(), false, false);
                write(like, corners, 1, out);
            }
        }
    }

    private static double[] rise(Direction uphill) {
        return switch (uphill) {
            case SOUTH -> new double[] {0, 1, 0};
            case WEST -> new double[] {-1, 0, 16};
            case NORTH -> new double[] {0, -1, 16};
            default -> new double[] {1, 0, 0};
        };
    }

    /** The corners of a finished quad. Their last two numbers are places on the whole texture sheet. */
    private static double[][] read(BakedQuad quad, double x, double y, double z) {
        int[] vertices = quad.getVertices();
        double[][] corners = new double[4][];
        for (int k = 0; k < 4; k++) {
            int at = k * VERTEX_SIZE;
            corners[k] = new double[] {Float.intBitsToFloat(vertices[at]) * 16 + x, Float.intBitsToFloat(vertices[at + 1]) * 16 + y,
                    Float.intBitsToFloat(vertices[at + 2]) * 16 + z, Float.intBitsToFloat(vertices[at + UV]), Float.intBitsToFloat(vertices[at + UV + 1])};
        }
        return corners;
    }

    private static void write(BakedQuad like, double[][] corners, double light, List<BakedQuad> out) {
        int color = like.getVertices()[COLOR];
        if (light < 1) {
            color = 0xFF000000 | (int) ((color >> 16 & 255) * light) << 16 | (int) ((color >> 8 & 255) * light) << 8 | (int) ((color & 255) * light);
        }
        for (int first = 1; first + 1 < corners.length; first += 2) {
            int[] vertices = like.getVertices().clone();
            for (int k = 0; k < 4; k++) {
                double[] corner = corners[k == 0 ? 0 : Math.min(first + k - 1, corners.length - 1)];
                int at = k * VERTEX_SIZE;
                for (int n = 0; n < 3; n++) {
                    vertices[at + n] = Float.floatToRawIntBits((float) (corner[n] / 16));
                }
                vertices[at + COLOR] = color;
                vertices[at + UV] = Float.floatToRawIntBits((float) corner[3]);
                vertices[at + UV + 1] = Float.floatToRawIntBits((float) corner[4]);
            }
            out.add(new BakedQuad(vertices, like.getTintIndex(), like.getDirection(), like.getSprite(), like.isShade(), false));
        }
    }

    /**
     * One flat piece of roof. Its outline is given on the slope itself: how far to the right, looking uphill, and how
     * high.
     */
    record Facet(Direction uphill, double[][] outline, List<double[]> cuts) {
        /** The pieces of roof over a rectangle, which may be larger than the block. */
        static List<Facet> of(int slopes, double x0, double z0, double x1, double z1) {
            List<Facet> facets = new ArrayList<>();
            int start = 0;
            while (start < 8 && RoofShape.slope(slopes, start) == RoofShape.slope(slopes, start + 7 & 7)) {
                start++;
            }
            if (start == 8) {
                facets.add(cut(slopes, 0, 8, x0, z0, x1, z1));
                return facets;
            }
            for (int at = start; at < start + 8; ) {
                int length = 1;
                // Half a turn at most, so that every piece is convex.
                while (length < 4 && at + length < start + 8 && RoofShape.slope(slopes, at + length & 7) == RoofShape.slope(slopes, at & 7)) {
                    length++;
                }
                facets.add(cut(slopes, at, length, x0, z0, x1, z1));
                at += length;
            }
            return facets;
        }

        private static Facet cut(int slopes, int sector, int length, double x0, double z0, double x1, double z1) {
            Direction uphill = RoofShape.slope(slopes, sector & 7);
            double[][] flat = {{x0, z0}, {x1, z0}, {x1, z1}, {x0, z1}};
            List<double[]> cuts = new ArrayList<>();
            if (length < 8) {
                for (int end = 0; end < 2; end++) {
                    double angle = Math.toRadians(45 * (sector + end * length));
                    double a = -Math.sin(angle) * (end == 0 ? 1 : -1);
                    double b = Math.cos(angle) * (end == 0 ? 1 : -1);
                    double[] side = {a, b, a * 8 + b * 8};
                    cuts.add(side);
                    flat = flat.length == 0 ? flat : clip(flat, 0, 1, side[0], side[1], side[2]);
                }
            }
            double[][] outline = new double[flat.length][];
            for (int k = 0; k < flat.length; k++) {
                outline[k] = new double[] {across(uphill, flat[k][0], flat[k][1]), RoofShape.plane(uphill, flat[k][0], flat[k][1])};
            }
            return new Facet(uphill, outline, cuts);
        }

        /** A corner of the outline as a place in the block, raised by a distance. */
        double[] point(double[] corner, double raised) {
            return RoofMesher.at(uphill, corner[0], corner[1], corner[1] + raised, 0, 0);
        }

        /** Distance to the right, looking uphill. */
        static double across(Direction uphill, double x, double z) {
            return RoofShape.plane(uphill.getClockWise(), x, z);
        }

        /** Only the part between two heights. */
        Facet between(double low, double high) {
            double[][] part = outline.length == 0 ? outline : clip(outline, 1, 1, 1, 0, low);
            part = part.length == 0 ? part : clip(part, 1, 1, -1, 0, -high);
            return new Facet(uphill, part, cuts);
        }

        /** Only the part between two places from left to right. */
        Facet strip(double left, double right) {
            double[][] part = outline.length == 0 ? outline : clip(outline, 0, 0, 1, 0, left);
            part = part.length == 0 ? part : clip(part, 0, 0, -1, 0, -right);
            return new Facet(uphill, part, cuts);
        }

        boolean isEmpty() {
            return outline.length < 3 || Math.abs(area(outline)) < 1e-3;
        }

        /** The left and right end of the piece at a height, or null if it does not get there. */
        double[] widthAt(double height) {
            double low = Double.MAX_VALUE;
            double high = -Double.MAX_VALUE;
            for (int k = 0; k < outline.length; k++) {
                double[] a = outline[k];
                double[] b = outline[(k + 1) % outline.length];
                if (Math.min(a[1], b[1]) <= height + 1e-6 && Math.max(a[1], b[1]) >= height - 1e-6) {
                    double t = Math.abs(b[1] - a[1]) < 1e-6 ? 0 : Math.clamp((height - a[1]) / (b[1] - a[1]), 0, 1);
                    double u = a[0] + (b[0] - a[0]) * t;
                    low = Math.min(low, u);
                    high = Math.max(high, u);
                    if (Math.abs(b[1] - a[1]) < 1e-6) {
                        low = Math.min(low, b[0]);
                        high = Math.max(high, b[0]);
                    }
                }
            }
            return high - low > 1e-3 ? new double[] {low, high} : null;
        }
    }
}
