package com.reiko.building.client;

import com.reiko.building.layer.GarageFinish;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * The panels of a garage door, in sections that are hinged to each other. Places are given in sixteenths of a block: from the
 * left as seen from outside, up from the lower edge of the section, and out from its hinges.
 */
final class GarageDoorMesh {
    /**
     * A flat piece.
     *
     * @param corners across, up, out, and the place on the picture
     */
    record Face(double[][] corners, double[] normal, TextureAtlasSprite sprite) {
    }

    /** What moves as one. */
    record Section(List<Face> solid, List<Face> glass) {
    }

    /**
     * What a door looks like.
     *
     * @param carriage looks like the wooden doors of a coach house, instead of having raised panels
     */
    record Look(int width, int height, GarageFinish finish, boolean windows, boolean carriage) {
    }

    /** The space left at the sides, at the floor and at the top. */
    static final double SIDE = 0.45;
    static final double FLOOR = 0.35;
    static final double TOP = 0.55;
    /** How thick the panels are, from the hinges to the outside. */
    static final double THICK = 1.7;

    /** How far the panels are pressed in around their edge. */
    private static final double RECESS = 0.4;
    private static final double PLANKS = 1.3;
    private static final double TRIM = 1.7;
    private static final double GLASS = 0.8;

    private final Look look;
    private final Function<String, TextureAtlasSprite> sprites;
    private final int sections;
    private final double tall;
    private final double wide;
    private final List<Section> out = new ArrayList<>();
    private final TextureAtlasSprite skin;
    private final TextureAtlasSprite back;
    private final TextureAtlasSprite metal;

    private GarageDoorMesh(Look look, Function<String, TextureAtlasSprite> sprites) {
        this.look = look;
        this.sprites = sprites;
        sections = sections(look.height);
        tall = sectionHeight(look.height);
        wide = 16 * look.width;
        String finish = look.finish.getSerializedName();
        skin = sprites.apply((look.carriage ? "carriage_trim_" : "garage_door_") + finish);
        back = sprites.apply("garage_door_back");
        metal = sprites.apply("steel");
        for (int i = 0; i < sections; i++) {
            out.add(new Section(new ArrayList<>(), new ArrayList<>()));
        }
    }

    static int sections(int height) {
        return Math.round(height * 16 / 12F);
    }

    static double sectionHeight(int height) {
        return (16 * height - FLOOR - TOP) / sections(height);
    }

    static List<Section> build(Look look, Function<String, TextureAtlasSprite> sprites) {
        GarageDoorMesh mesh = new GarageDoorMesh(look, sprites);
        if (look.carriage) {
            mesh.carriage();
        } else {
            mesh.raisedPanels();
        }
        mesh.edges();
        mesh.back();
        return mesh.out;
    }

    // ---------------------------------------------------------------- pieces

    /** Adds a piece that faces the given way, cut where one section ends and the next begins. Its heights are measured from the lower edge of the door. */
    private void add(TextureAtlasSprite sprite, boolean glass, double x, double y, double z, double[]... corners) {
        double[] normal = Polygons.normal(corners);
        if (normal == null) {
            return;
        }
        if (normal[0] * x + normal[1] * y + normal[2] * z < 0) {
            corners = Polygons.reversed(corners);
            normal = new double[] {-normal[0], -normal[1], -normal[2]};
        }
        for (int i = 0; i < sections; i++) {
            double[][] part = i == 0 ? corners : Polygons.clip(corners, 1, 1, 1, 0, i * tall);
            part = part.length == 0 || i == sections - 1 ? part : Polygons.clip(part, 1, 1, -1, 0, -(i + 1) * tall);
            if (part.length < 3 || Polygons.normal(part) == null) {
                continue;
            }
            double[][] moved = new double[part.length][];
            for (int k = 0; k < part.length; k++) {
                moved[k] = part[k].clone();
                moved[k][1] -= i * tall;
            }
            (glass ? out.get(i).glass : out.get(i).solid).add(new Face(moved, normal, sprite));
        }
    }

    /** A flat piece that looks out, or in, cut at the edges of the blocks so that its picture repeats. */
    private void sheet(TextureAtlasSprite sprite, boolean upright, boolean outward, double a0, double y0, double a1, double y1, double t) {
        for (double from = a0; from < a1 - 1e-6; ) {
            double to = Math.min(a1, 16 * (Math.floor(from / 16 + 1e-6) + 1));
            double column = 16 * Math.floor(from / 16 + 1e-6);
            for (int i = (int) (y0 / tall + 1e-6); i < sections && i * tall < y1 - 1e-6; i++) {
                double low = Math.max(y0, i * tall);
                double high = Math.min(y1, (i + 1) * tall);
                // Every section shows another part of the picture.
                double shift = i * 5 % 4 + (i + 1) * tall;
                add(sprite, false, 0, 0, outward ? 1 : -1, on(upright, from, low, t, from - column, shift - low), on(upright, to, low, t, to - column, shift - low),
                        on(upright, to, high, t, to - column, shift - high), on(upright, from, high, t, from - column, shift - high));
            }
            from = to;
        }
    }

    private static double[] on(boolean upright, double a, double y, double t, double u, double v) {
        return upright ? new double[] {a, y, t, v, u} : new double[] {a, y, t, u, v};
    }

    /** Four strips around a rectangle that slope from one edge to another further in. */
    private void bevel(TextureAtlasSprite sprite, double a0, double y0, double a1, double y1, double t0, double inset, double t1) {
        double b0 = a0 + inset;
        double b1 = a1 - inset;
        double z0 = y0 + inset;
        double z1 = y1 - inset;
        double w = Math.max(0.6, inset);
        double column = 16 * Math.floor((a0 + 1) / 16);
        double u0 = Math.max(0, a0 - column);
        double u1 = a1 - column;
        // Away from the middle it looks up or down, and towards it if it goes in.
        double s = t1 < t0 ? 1 : -1;
        add(sprite, false, 0, s, 0.01, new double[] {a0, y0, t0, u0, 14}, new double[] {a1, y0, t0, u1, 14}, new double[] {b1, z0, t1, u1, 14 - w}, new double[] {b0, z0, t1, u0, 14 - w});
        add(sprite, false, 0, -s, 0.01, new double[] {a0, y1, t0, u0, 2}, new double[] {a1, y1, t0, u1, 2}, new double[] {b1, z1, t1, u1, 2 + w}, new double[] {b0, z1, t1, u0, 2 + w});
        add(sprite, false, s, 0, 0.01, new double[] {a0, y0, t0, 2, 13}, new double[] {a0, y1, t0, 2, 2}, new double[] {b0, z1, t1, 2 + w, 2}, new double[] {b0, z0, t1, 2 + w, 13});
        add(sprite, false, -s, 0, 0.01, new double[] {a1, y0, t0, 5, 13}, new double[] {a1, y1, t0, 5, 2}, new double[] {b1, z1, t1, 5 + w, 2}, new double[] {b1, z0, t1, 5 + w, 13});
    }

    /** A box without its rear side. */
    private void bump(TextureAtlasSprite sprite, double a0, double y0, double a1, double y1, double t0, double t1) {
        double w = Math.min(16, a1 - a0);
        double h = Math.min(16, y1 - y0);
        double d = Math.abs(t1 - t0);
        add(sprite, false, 0, 0, t1 - t0, new double[] {a0, y0, t1, 0, h}, new double[] {a1, y0, t1, w, h}, new double[] {a1, y1, t1, w, 0}, new double[] {a0, y1, t1, 0, 0});
        add(sprite, false, -1, 0, 0, new double[] {a0, y0, t0, 0, h}, new double[] {a0, y0, t1, d, h}, new double[] {a0, y1, t1, d, 0}, new double[] {a0, y1, t0, 0, 0});
        add(sprite, false, 1, 0, 0, new double[] {a1, y0, t0, 0, h}, new double[] {a1, y0, t1, d, h}, new double[] {a1, y1, t1, d, 0}, new double[] {a1, y1, t0, 0, 0});
        add(sprite, false, 0, -1, 0, new double[] {a0, y0, t0, 0, d}, new double[] {a1, y0, t0, w, d}, new double[] {a1, y0, t1, w, 0}, new double[] {a0, y0, t1, 0, 0});
        add(sprite, false, 0, 1, 0, new double[] {a0, y1, t0, 0, d}, new double[] {a1, y1, t0, w, d}, new double[] {a1, y1, t1, w, 0}, new double[] {a0, y1, t1, 0, 0});
    }

    /** The sides of a hole right through the door, its pane and the bars across it. */
    private void window(double a0, double y0, double a1, double y1, double front, int across, int up) {
        double w = front;
        add(skin, false, 1, 0, 0, new double[] {a0, y0, 0, 0, 12}, new double[] {a0, y0, front, w, 12}, new double[] {a0, y1, front, w, 2}, new double[] {a0, y1, 0, 0, 2});
        add(skin, false, -1, 0, 0, new double[] {a1, y0, 0, 0, 12}, new double[] {a1, y0, front, w, 12}, new double[] {a1, y1, front, w, 2}, new double[] {a1, y1, 0, 0, 2});
        add(skin, false, 0, 1, 0, new double[] {a0, y0, 0, 1, w}, new double[] {a1, y0, 0, 15, w}, new double[] {a1, y0, front, 15, 0}, new double[] {a0, y0, front, 1, 0});
        add(skin, false, 0, -1, 0, new double[] {a0, y1, 0, 1, w}, new double[] {a1, y1, 0, 15, w}, new double[] {a1, y1, front, 15, 0}, new double[] {a0, y1, front, 1, 0});
        TextureAtlasSprite pane = sprites.apply("glass");
        for (int side : new int[] {-1, 1}) {
            double t = GLASS + 0.02 * side;
            add(pane, true, 0, 0, side, new double[] {a0, y0, t, 2, 13}, new double[] {a1, y0, t, 14, 13}, new double[] {a1, y1, t, 14, 3}, new double[] {a0, y1, t, 2, 3});
        }
        double bar = 0.35;
        for (int i = 1; i < across; i++) {
            double a = a0 + (a1 - a0) * i / across;
            bump(skin, a - bar, y0, a + bar, y1, GLASS + 0.03, front - 0.25);
            bump(skin, a - bar, y0, a + bar, y1, GLASS - 0.03, 0.35);
        }
        for (int i = 1; i < up; i++) {
            double y = y0 + (y1 - y0) * i / up;
            for (int k = 0; k < across; k++) {
                double from = a0 + (a1 - a0) * k / across + (k > 0 ? bar : 0);
                double to = a0 + (a1 - a0) * (k + 1) / across - (k + 1 < across ? bar : 0);
                bump(skin, from, y - bar, to, y + bar, GLASS + 0.03, front - 0.3);
                bump(skin, from, y - bar, to, y + bar, GLASS - 0.03, 0.4);
            }
        }
    }

    // ---------------------------------------------------------------- raised panels

    private static final double STILE = 1.5;
    private static final double RAIL = 2.1;
    /** The slanted edge that makes the line between two sections. */
    private static final double CHAMFER = 0.4;

    private void raisedPanels() {
        for (int i = 0; i < sections; i++) {
            double low = i * tall;
            double y0 = low + CHAMFER;
            double y1 = low + tall - CHAMFER;
            boolean glazed = look.windows && i == sections - 1;
            for (int column = 0; column < look.width; column++) {
                double left = 16 * column;
                double a0 = Math.max(left, SIDE);
                double a1 = Math.min(left + 16, wide - SIDE);
                for (int side = -1; side <= 1; side += 2) {
                    double edge = side < 0 ? low : low + tall;
                    double inner = side < 0 ? y0 : y1;
                    add(skin, false, 0, side, 1, new double[] {a0, edge, THICK - CHAMFER, a0 - left, 1}, new double[] {a1, edge, THICK - CHAMFER, a1 - left, 1},
                            new double[] {a1, inner, THICK, a1 - left, 2}, new double[] {a0, inner, THICK, a0 - left, 2});
                }
                double b0 = left + STILE;
                double b1 = left + 16 - STILE;
                double z0 = low + RAIL;
                double z1 = low + tall - RAIL;
                sheet(skin, false, true, a0, y0, a1, z0, THICK);
                sheet(skin, false, true, a0, z1, a1, y1, THICK);
                sheet(skin, false, true, a0, z0, b0, z1, THICK);
                sheet(skin, false, true, b1, z0, a1, z1, THICK);
                if (glazed) {
                    window(b0, z0, b1, z1, THICK, 2, 1);
                } else {
                    double in = 0.45;
                    double raised = 1.3;
                    bevel(skin, b0, z0, b1, z1, THICK, in, THICK - RECESS);
                    bevel(skin, b0 + in, z0 + in, b1 - in, z1 - in, THICK - RECESS, raised, THICK - 0.05);
                    sheet(skin, false, true, b0 + in + raised, z0 + in + raised, b1 - in - raised, z1 - in - raised, THICK - 0.05);
                }
            }
        }
        bump(sprites.apply("black_metal"), wide / 2 - 1.8, 0.7, wide / 2 + 1.8, 1.4, THICK, THICK + 0.6);
    }

    // ---------------------------------------------------------------- carriage house

    private void carriage() {
        double top = sections * tall;
        double joint = top - tall;
        double rail0 = joint - 1.1;
        double rail1 = joint + 1.1;
        double head = top - 1.9;
        double foot = 2.4;
        double stile = 2.1;
        TextureAtlasSprite planks = sprites.apply("carriage_planks_" + look.finish.getSerializedName());
        TextureAtlasSprite iron = sprites.apply("black_metal");
        int pairs = Math.max(1, (int) Math.round(look.width / 2.8));
        double leaf = (wide - 2 * SIDE) / (2 * pairs);

        if (look.windows) {
            sheet(planks, false, true, SIDE, 0, wide - SIDE, rail1, PLANKS);
            sheet(planks, false, true, SIDE, head, wide - SIDE, top, PLANKS);
        } else {
            sheet(planks, false, true, SIDE, 0, wide - SIDE, top, PLANKS);
        }
        for (int i = 0; i < 2 * pairs; i++) {
            double gap = 0.2;
            double a0 = SIDE + i * leaf + (i > 0 ? gap : 0);
            double a1 = SIDE + (i + 1) * leaf - (i < 2 * pairs - 1 ? gap : 0);
            double b0 = a0 + stile;
            double b1 = a1 - stile;
            trim(true, a0, 0, b0, top);
            trim(true, b1, 0, a1, top);
            trim(false, b0, 0, b1, foot);
            trim(false, b0, rail0, b1, rail1);
            trim(false, b0, head, b1, top);
            brace(b0, foot, b1, rail0, false);
            brace(b0, foot, b1, rail0, true);
            if (look.windows) {
                // Behind the gap between two leaves.
                sheet(planks, false, true, a0 - (i > 0 ? gap : 0), rail1, b0, head, PLANKS);
                sheet(planks, false, true, b1, rail1, a1 + (i < 2 * pairs - 1 ? gap : 0), head, PLANKS);
                window(b0, rail1, b1, head, TRIM, Math.max(2, (int) Math.round((b1 - b0) / 5.5)), 2);
            }
            boolean hingedLeft = i % 2 == 0;
            double hinge = hingedLeft ? a0 + 0.3 : a1 - 0.3;
            double way = hingedLeft ? 1 : -1;
            for (double y : new double[] {foot / 2, joint}) {
                strap(iron, hinge, way, y + (y == joint ? -0.55 : 0), Math.min(7, leaf * 0.5));
            }
            // The handles are on the boards where the two leaves meet.
            double handle = hingedLeft ? a1 - stile / 2 : a0 + stile / 2;
            double middle = Math.min((int) (joint * 0.45 / tall) * tall + tall / 2, rail0 - 3);
            bump(iron, handle - 0.35, middle - 2.2, handle + 0.35, middle + 2.2, TRIM + 0.45, TRIM + 0.8);
            bump(iron, handle - 0.45, middle - 2.6, handle + 0.45, middle - 1.7, TRIM, TRIM + 0.5);
            bump(iron, handle - 0.45, middle + 1.7, handle + 0.45, middle + 2.6, TRIM, TRIM + 0.5);
        }
    }

    /** A board on the planks. */
    private void trim(boolean upright, double a0, double y0, double a1, double y1) {
        sheet(skin, upright, true, a0, y0, a1, y1, TRIM);
        if (upright) {
            add(skin, false, -1, 0, 0, new double[] {a0, y0, PLANKS, 0, 0}, new double[] {a0, y0, TRIM, 0.4, 0}, new double[] {a0, y1, TRIM, 0.4, 16}, new double[] {a0, y1, PLANKS, 0, 16});
            add(skin, false, 1, 0, 0, new double[] {a1, y0, PLANKS, 0, 0}, new double[] {a1, y0, TRIM, 0.4, 0}, new double[] {a1, y1, TRIM, 0.4, 16}, new double[] {a1, y1, PLANKS, 0, 16});
        } else {
            add(skin, false, 0, -1, 0, new double[] {a0, y0, PLANKS, 0, 0.4}, new double[] {a1, y0, PLANKS, 16, 0.4}, new double[] {a1, y0, TRIM, 16, 0}, new double[] {a0, y0, TRIM, 0, 0});
            add(skin, false, 0, 1, 0, new double[] {a0, y1, PLANKS, 0, 0.4}, new double[] {a1, y1, PLANKS, 16, 0.4}, new double[] {a1, y1, TRIM, 16, 0}, new double[] {a0, y1, TRIM, 0, 0});
        }
    }

    /** A board from corner to corner. The two of a cross lie at slightly different depths. */
    private void brace(double a0, double y0, double a1, double y1, boolean falling) {
        double half = 0.85;
        double length = Math.hypot(a1 - a0, y1 - y0);
        double along = (a1 - a0) / length;
        double up = (y1 - y0) / length * (falling ? -1 : 1);
        double t = TRIM - (falling ? 0.18 : 0.08);
        double start = falling ? y1 : y0;
        double[][] frame = {{a0, y0}, {a1, y0}, {a1, y1}, {a0, y1}};
        // In pieces no longer than its picture.
        int pieces = (int) Math.ceil(length / 16);
        for (int i = 0; i < pieces; i++) {
            double from = i == 0 ? -4 : length * i / pieces;
            double to = i == pieces - 1 ? length + 4 : length * (i + 1) / pieces;
            double[][] board = new double[4][];
            double[][] places = {{from, -half}, {to, -half}, {to, half}, {from, half}};
            for (int k = 0; k < 4; k++) {
                double s = places[k][0];
                double c = places[k][1];
                board[k] = new double[] {a0 + along * s - up * c, start + up * s + along * c, t, Math.clamp((s - from) * 16 / Math.max(16, to - from), 0, 16), 6 + i + c};
            }
            double[][] cut = Polygons.clipTo(board, 0, 1, frame);
            if (cut.length < 3) {
                continue;
            }
            add(skin, false, 0, 0, 1, cut);
            for (int side = -1; side <= 1; side += 2) {
                double[] p = {a0 + along * from - up * half * side, start + up * from + along * half * side};
                double[] q = {a0 + along * to - up * half * side, start + up * to + along * half * side};
                double[][] edge = {{p[0], p[1], t, 0, 0}, {q[0], q[1], t, 16, 0}, {q[0], q[1], PLANKS, 16, 0.4}, {p[0], p[1], PLANKS, 0, 0.4}};
                edge = Polygons.clip(edge, 0, 0, 1, 0, a0);
                edge = edge.length == 0 ? edge : Polygons.clip(edge, 0, 0, -1, 0, -a1);
                edge = edge.length == 0 ? edge : Polygons.clip(edge, 1, 1, 1, 0, y0);
                edge = edge.length == 0 ? edge : Polygons.clip(edge, 1, 1, -1, 0, -y1);
                if (edge.length >= 3) {
                    add(skin, false, -up * side, along * side, 0, edge);
                }
            }
        }
    }

    /** A long black hinge that ends in a point. */
    private void strap(TextureAtlasSprite iron, double a, double way, double y, double length) {
        double t = TRIM + 0.25;
        double[][] shape = {{0, -0.55}, {length - 1.2, -0.4}, {length - 0.7, -0.75}, {length, 0}, {length - 0.7, 0.75}, {length - 1.2, 0.4}, {0, 0.55}};
        // The point makes a corner that goes in, so the two parts are drawn on their own.
        double[][] arm = {shape[0], shape[1], shape[5], shape[6]};
        double[][] tip = {shape[2], shape[3], shape[4]};
        for (double[][] part : new double[][][] {arm, tip}) {
            double[][] front = new double[part.length][];
            for (int k = 0; k < part.length; k++) {
                front[k] = new double[] {a + way * part[k][0], y + part[k][1], t, part[k][0], 8 + part[k][1]};
            }
            add(iron, false, 0, 0, 1, front);
            for (int k = 0; k < part.length; k++) {
                double[] p = front[k];
                double[] q = front[(k + 1) % part.length];
                double[] middle = {(p[0] + q[0]) / 2, (p[1] + q[1]) / 2};
                double[] center = {a + way * (part == arm ? length / 2 - 0.6 : length - 0.45), y};
                double x = (q[1] - p[1]);
                double z = -(q[0] - p[0]);
                double sign = x * (middle[0] - center[0]) + z * (middle[1] - center[1]) < 0 ? -1 : 1;
                add(iron, false, x * sign, z * sign, 0, new double[] {p[0], p[1], PLANKS, 0, 0}, new double[] {q[0], q[1], PLANKS, 3, 0}, new double[] {q[0], q[1], t, 3, 1}, new double[] {p[0], p[1], t, 0, 1});
            }
        }
        bump(iron, a - 0.35, y - 0.8, a + 0.35, y + 0.8, TRIM, t + 0.2);
    }

    // ---------------------------------------------------------------- the other sides

    private void edges() {
        double front = look.carriage ? PLANKS : THICK - CHAMFER;
        double top = sections * tall;
        for (int i = 0; i < sections; i++) {
            double low = i * tall;
            double high = low + tall;
            for (int column = 0; column < look.width; column++) {
                double left = 16 * column;
                double a0 = Math.max(left, SIDE);
                double a1 = Math.min(left + 16, wide - SIDE);
                own(i, 0, -1, 0, new double[] {a0, 0, 0, a0 - left, 0}, new double[] {a1, 0, 0, a1 - left, 0}, new double[] {a1, 0, front, a1 - left, 1.5}, new double[] {a0, 0, front, a0 - left, 1.5});
                own(i, 0, 1, 0, new double[] {a0, tall, 0, a0 - left, 0}, new double[] {a1, tall, 0, a1 - left, 0}, new double[] {a1, tall, front, a1 - left, 1.5}, new double[] {a0, tall, front, a0 - left, 1.5});
            }
            for (int side = 0; side < 2; side++) {
                double a = side == 0 ? SIDE : wide - SIDE;
                add(back, false, side == 0 ? -1 : 1, 0, 0, new double[] {a, low, 0, 0, 14}, new double[] {a, low, front, 1.5, 14}, new double[] {a, high, front, 1.5, 14 - tall}, new double[] {a, high, 0, 0, 14 - tall});
            }
        }
        // The rubber at the floor.
        TextureAtlasSprite rubber = sprites.apply("black_metal");
        for (int column = 0; column < look.width; column++) {
            double a0 = Math.max(16 * column, SIDE);
            double a1 = Math.min(16 * column + 16, wide - SIDE);
            for (int side = -1; side <= 1; side += 2) {
                double t = side < 0 ? 0.25 : front - 0.1;
                add(rubber, false, 0, 0, side, new double[] {a0, -FLOOR + 0.02, t, 0, 1}, new double[] {a1, -FLOOR + 0.02, t, 16, 1}, new double[] {a1, 0, t, 16, 0}, new double[] {a0, 0, t, 0, 0});
            }
            add(rubber, false, 0, -1, 0, new double[] {a0, -FLOOR + 0.02, 0.25, 0, 0}, new double[] {a1, -FLOOR + 0.02, 0.25, 16, 0}, new double[] {a1, -FLOOR + 0.02, front - 0.1, 16, 1}, new double[] {a0, -FLOOR + 0.02, front - 0.1, 0, 1});
        }
    }

    /** A piece at the very edge of a section, whose heights are measured from there. */
    private void own(int section, double x, double y, double z, double[]... corners) {
        double[] normal = Polygons.normal(corners);
        boolean turned = normal[0] * x + normal[1] * y + normal[2] * z < 0;
        out.get(section).solid.add(new Face(turned ? Polygons.reversed(corners) : corners, new double[] {x, y, z}, back));
    }

    private void back() {
        double top = sections * tall;
        double joint = top - tall;
        double solid = look.windows ? joint : top;
        for (int i = 0; i < sections && i * tall < solid - 1e-6; i++) {
            sheet(back, false, false, SIDE, i * tall, wide - SIDE, (i + 1) * tall, 0);
        }
        if (look.windows) {
            List<double[]> holes = holes(joint, top);
            double from = SIDE;
            double y0 = holes.getFirst()[1];
            double y1 = holes.getFirst()[3];
            sheet(back, false, false, SIDE, joint, wide - SIDE, y0, 0);
            sheet(back, false, false, SIDE, y1, wide - SIDE, top, 0);
            for (double[] hole : holes) {
                sheet(back, false, false, from, y0, hole[0], y1, 0);
                from = hole[2];
            }
            sheet(back, false, false, from, y0, wide - SIDE, y1, 0);
        }
        for (int i = 1; i < sections; i++) {
            for (int line = 0; line <= look.width; line++) {
                double a = Math.clamp(16.0 * line, SIDE + 1.9, wide - SIDE - 1.9);
                bump(metal, a - 0.8, i * tall - 1.4, a + 0.8, i * tall - 0.1, 0, -0.18);
                bump(metal, a - 0.8, i * tall + 0.1, a + 0.8, i * tall + 1.4, 0, -0.18);
            }
        }
    }

    /** Where the windows are, as left, bottom, right and top. */
    private List<double[]> holes(double joint, double top) {
        List<double[]> holes = new ArrayList<>();
        if (!look.carriage) {
            for (int column = 0; column < look.width; column++) {
                holes.add(new double[] {16 * column + STILE, joint + RAIL, 16 * column + 16 - STILE, top - RAIL});
            }
            return holes;
        }
        int leaves = 2 * Math.max(1, (int) Math.round(look.width / 2.8));
        double leaf = (wide - 2 * SIDE) / leaves;
        for (int i = 0; i < leaves; i++) {
            holes.add(new double[] {SIDE + i * leaf + (i > 0 ? 0.2 : 0) + 2.1, joint + 1.1, SIDE + (i + 1) * leaf - (i < leaves - 1 ? 0.2 : 0) - 2.1, top - 1.9});
        }
        return holes;
    }
}
