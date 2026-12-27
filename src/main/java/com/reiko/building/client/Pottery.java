package com.reiko.building.client;

import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * Rounded shapes of porcelain and metal. They are made of rings, one above the other, with a skin between them.
 *
 * @param place where across, up and along are
 * @param quads where the finished quads go
 * @param steps how many pieces a round corner has
 * @param half  which part of the rings to make
 * @param turn  moves every point, given as across, up and along. It must not mirror
 */
record Pottery(Joinery place, TextureAtlasSprite sprite, List<BakedQuad> quads, int steps, Half half, UnaryOperator<double[]> turn) {
    /** A thing that goes on in the next block is open on that side. */
    enum Half {
        WHOLE, LEFT, RIGHT
    }

    /** Pieces that meet at less than this angle look like one round surface. */
    private static final double ROUND = Math.cos(Math.toRadians(50));

    Pottery(Joinery place, TextureAtlasSprite sprite, List<BakedQuad> quads, int steps, Half half) {
        this(place, sprite, quads, steps, half, UnaryOperator.identity());
    }

    /**
     * A level rectangle with round corners.
     *
     * @param ra    how far the corners reach across
     * @param rf    how far they reach along
     * @param back  the same for the corners at the wall, as a share of the others
     * @param light how light it is there. The bottom of a bowl gets less than its rim
     */
    record Ring(double y, double a0, double f0, double a1, double f1, double ra, double rf, double back, double light) {
        static Ring of(double y, double a0, double f0, double a1, double f1, double ra, double rf) {
            return new Ring(y, a0, f0, a1, f1, ra, rf, 1, 1);
        }

        Ring square(double share) {
            return new Ring(y, a0, f0, a1, f1, ra, rf, share, light);
        }

        Ring lit(double amount) {
            return new Ring(y, a0, f0, a1, f1, ra, rf, back, amount);
        }

        /** The same ring somewhere else in height, and wider by that much all around. */
        Ring at(double height, double wider) {
            return new Ring(height, a0 - wider, f0 - wider, a1 + wider, f1 + wider, Math.max(ra + wider, 0.01), Math.max(rf + wider, 0.01), back, light);
        }

        /** Seen in a mirror that stands between left and right. */
        Ring mirrored() {
            return new Ring(y, 16 - a1, f0, 16 - a0, f1, ra, rf, back, light);
        }

        /** What a bowl with these rings measures at some height. */
        static Ring between(double height, Ring... rings) {
            for (int i = 0; i + 1 < rings.length; i++) {
                Ring a = rings[i];
                Ring b = rings[i + 1];
                if ((a.y - height) * (b.y - height) <= 0 && a.y != b.y) {
                    double t = (height - a.y) / (b.y - a.y);
                    return new Ring(height, mix(a.a0, b.a0, t), mix(a.f0, b.f0, t), mix(a.a1, b.a1, t), mix(a.f1, b.f1, t),
                            mix(a.ra, b.ra, t), mix(a.rf, b.rf, t), mix(a.back, b.back, t), 1);
                }
            }
            throw new IllegalArgumentException("No ring at " + height);
        }

        private static double mix(double a, double b, double t) {
            return a + (b - a) * t;
        }
    }

    /** The corners of a ring as across and along, turning from across towards along. */
    private double[][] outline(Ring ring) {
        int around = steps + 1;
        int corners = half == Half.WHOLE ? 4 : 2;
        double[][] out = new double[corners * around + (half == Half.WHOLE ? 0 : 2)][];
        int n = 0;
        if (half == Half.LEFT) {
            out[n++] = new double[] {ring.a1, ring.f1};
        } else if (half == Half.RIGHT) {
            out[n++] = new double[] {ring.a0, ring.f0};
        }
        for (int corner : half == Half.WHOLE ? new int[] {0, 1, 2, 3} : half == Half.LEFT ? new int[] {1, 2} : new int[] {3, 0}) {
            boolean left = corner == 1 || corner == 2;
            boolean wall = corner > 1;
            double ra = ring.ra * (wall ? ring.back : 1);
            double rf = ring.rf * (wall ? ring.back : 1);
            double a = left ? ring.a0 + ra : ring.a1 - ra;
            double f = wall ? ring.f0 + rf : ring.f1 - rf;
            for (int k = 0; k <= steps; k++) {
                double angle = (corner + (double) k / steps) * Math.PI / 2;
                out[n++] = new double[] {a + ra * Math.cos(angle), f + rf * Math.sin(angle)};
            }
        }
        if (half == Half.LEFT) {
            out[n] = new double[] {ring.a1, ring.f0};
        } else if (half == Half.RIGHT) {
            out[n] = new double[] {ring.a0, ring.f1};
        }
        return out;
    }

    private double[] point(double a, double y, double f, double u, double v, double light) {
        double[] moved = turn.apply(new double[] {a, y, f});
        double[] at = place.at(moved[0], moved[1], moved[2], u, v);
        return new double[] {at[0], at[1], at[2], at[3], at[4], light};
    }

    /** Joins rings into a skin. It faces outwards where they go up, inwards where they go down, and up where they get smaller. */
    void skin(Ring... rings) {
        double run = 0;
        for (int i = 0; i + 1 < rings.length; i++) {
            Ring low = rings[i];
            Ring high = rings[i + 1];
            double width = Math.max(Math.abs(high.y - low.y), Math.max(Math.abs(high.a0 - low.a0), Math.abs(high.f0 - low.f0)));
            band(outline(low), low, outline(high), high, run, run + width);
            run += width;
        }
    }

    private void band(double[][] low, Ring from, double[][] high, Ring to, double v0, double v1) {
        int count = half == Half.WHOLE ? low.length : low.length - 1;
        double[][][] pieces = new double[count][][];
        double[][] normals = new double[count][];
        double u = 0;
        for (int k = 0; k < count; k++) {
            int next = (k + 1) % low.length;
            double width = Math.max(Math.hypot(low[next][0] - low[k][0], low[next][1] - low[k][1]), Math.hypot(high[next][0] - high[k][0], high[next][1] - high[k][1]));
            pieces[k] = new double[][] {point(low[next][0], from.y, low[next][1], u + width, v0, from.light), point(low[k][0], from.y, low[k][1], u, v0, from.light),
                    point(high[k][0], to.y, high[k][1], u, v1, to.light), point(high[next][0], to.y, high[next][1], u + width, v1, to.light)};
            normals[k] = Polygons.normal(pieces[k]);
            u += width;
        }
        for (int k = 0; k < count; k++) {
            if (normals[k] == null) {
                continue;
            }
            double[][] corners = pieces[k];
            double own = Polygons.shade(normals[k]);
            double before = Polygons.shade(blended(normals, k, -1)) / own;
            double after = Polygons.shade(blended(normals, k, 1)) / own;
            corners[0][5] *= after;
            corners[1][5] *= before;
            corners[2][5] *= before;
            corners[3][5] *= after;
            Joinery.wrap(corners, 3);
            Joinery.wrap(corners, 4);
            Polygons.add(quads, corners, sprite, 1);
        }
    }

    /** The way the surface faces where a piece meets the next one. */
    private double[] blended(double[][] normals, int k, int step) {
        double[] own = normals[k];
        int count = normals.length;
        for (int i = k + step; half == Half.WHOLE || i >= 0 && i < count; i += step) {
            double[] other = normals[Math.floorMod(i, count)];
            if (other != null) {
                double[] sum = {own[0] + other[0], own[1] + other[1], own[2] + other[2]};
                double length = Math.sqrt(sum[0] * sum[0] + sum[1] * sum[1] + sum[2] * sum[2]);
                boolean round = own[0] * other[0] + own[1] * other[1] + own[2] * other[2] > ROUND;
                return round ? new double[] {sum[0] / length, sum[1] / length, sum[2] / length} : own;
            }
        }
        return own;
    }

    /** Closes a ring with a flat piece that faces up or down. */
    void cap(Ring ring, boolean up) {
        double[][] outline = outline(ring);
        double[][] corners = new double[outline.length][];
        for (int k = 0; k < outline.length; k++) {
            double[] c = outline[up ? outline.length - 1 - k : k];
            corners[k] = point(c[0], ring.y, c[1], c[0], c[1], ring.light);
        }
        Joinery.wrap(corners, 3);
        Joinery.wrap(corners, 4);
        Polygons.add(quads, corners, sprite, 1);
    }
}
