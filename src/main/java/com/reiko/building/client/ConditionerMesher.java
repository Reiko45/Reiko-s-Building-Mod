package com.reiko.building.client;

import static com.reiko.building.block.AirConditionerBlock.INSET;
import static com.reiko.building.block.AirConditionerBlock.PAD;
import static com.reiko.building.block.AirConditionerBlock.TOP;

import com.reiko.building.client.ClimateModel.Wall;
import com.reiko.building.block.FloorFixtureBlock;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/** An air conditioner: louvers on all sides, a grille on top with the fan below it, and the lines to the wall behind it. */
final class ConditionerMesher {
    private static final Face ROOM = Face.BACK;
    private static final Face WALL = Face.FRONT;
    private static final double FAR = 16 - INSET;
    /** The posts at the corners, and how far the louvers lie behind them. */
    private static final double POST = 1.1;
    private static final double DEEP = 0.35;
    /** The lower and the upper edge of the case around the louvers. */
    private static final double SILL = PAD + 1;
    private static final double HEAD = TOP - 1.4;
    /** The panel over the wiring, at the right end of the front. */
    private static final double PANEL = 10.8;
    /** The dark inside, as far as it can be seen through the grille. */
    private static final double FLOOR = 8;
    /** Where the blades of the fan turn, below the grille. */
    static final double FAN = TOP - 1.7;
    private static final double BLADE = 5.1;

    private final ClimateModel.Look look;
    private final Function<String, TextureAtlasSprite> sprites;
    private final Quads out;
    private final Joinery place;
    private final TextureAtlasSprite casing;

    ConditionerMesher(ClimateModel.Look look, Function<String, TextureAtlasSprite> sprites, Quads out) {
        this.look = look;
        this.sprites = sprites;
        this.out = out;
        place = new Joinery(FloorFixtureBlock.across(look.facing()), look.facing(), out);
        casing = sprites.apply("case");
    }

    void build() {
        TextureAtlasSprite concrete = sprites.apply("concrete");
        place.board(concrete, Grain.ACROSS, 0.25, 0, 0.25, 15.75, PAD, 15.75, Face.LEFT, Face.RIGHT, WALL, ROOM);
        place.block(out.flat(), concrete, Grain.ACROSS, 1, 0.25, PAD, 0.25, 15.75, PAD, 15.75, Face.UP);
        place.block(out.below(), concrete, Grain.ACROSS, 1, 0.25, 0, 0.25, 15.75, 0, 15.75, Face.DOWN);
        body();
        top();
        if (look.wall() != Wall.NONE) {
            lines();
        }
        if (look.item()) {
            fan(place, sprites.apply("black_metal"), out.flat());
        }
    }

    private void body() {
        TextureAtlasSprite louvers = sprites.apply("louvers");
        double in = INSET + DEEP;
        place.board(louvers, Grain.ACROSS, in, SILL, in, 16 - in, HEAD, 16 - in, Face.LEFT, Face.RIGHT, WALL, ROOM);
        // The case above and below the louvers goes all around, with its edges over and under them.
        for (double[] band : new double[][] {{PAD, SILL}, {HEAD, TOP}}) {
            place.board(casing, Grain.ACROSS, INSET, band[0], INSET, FAR, band[1], FAR, Face.LEFT, Face.RIGHT, WALL, ROOM);
        }
        place.block(out.flat(), casing, Grain.ACROSS, 1, INSET, SILL, INSET, FAR, SILL, FAR, Face.UP);
        place.block(out.flat(), casing, Grain.ACROSS, 0.7, INSET, HEAD, INSET, FAR, HEAD, FAR, Face.DOWN);
        for (double a : new double[] {INSET, FAR - POST}) {
            for (double f : new double[] {INSET, FAR - POST}) {
                boolean left = a == INSET;
                boolean back = f == INSET;
                place.board(casing, Grain.UP, a, SILL, f, a + POST, HEAD, f + POST, left ? Face.LEFT : Face.RIGHT, back ? WALL : ROOM);
                // The edges beside the louvers, which are only as deep as those lie.
                place.block(out.flat(), casing, Grain.UP, 0.8, left ? a : a + POST - DEEP, SILL, f, left ? a + DEEP : a + POST, HEAD, f + POST, back ? ROOM : WALL);
                if (left || back) {
                    place.block(out.flat(), casing, Grain.UP, 0.8, a, SILL, back ? f : f + POST - DEEP, a + POST, HEAD, back ? f + DEEP : f + POST, left ? Face.RIGHT : Face.LEFT);
                }
            }
        }
        // The panel over the wiring, with a label.
        place.board(casing, Grain.UP, PANEL, SILL, FAR, FAR - POST, HEAD, FAR, ROOM);
        place.block(out.flat(), casing, Grain.UP, 0.8, PANEL, SILL, FAR - DEEP, PANEL, HEAD, FAR, Face.LEFT);
        place.block(out.flat(), sprites.apply("label"), Grain.ACROSS, 1, PANEL + 0.5, 9, FAR + 0.02, FAR - 0.7, 12.4, FAR + 0.02, ROOM);
        place.block(out.flat(), sprites.apply("black_metal"), Grain.ACROSS, 1, PANEL + 0.1, SILL, FAR + 0.02, PANEL + 0.2, HEAD, FAR + 0.02, ROOM);
    }

    /** The picture of the grille is clear between its wires, so the fan shows through. */
    private void top() {
        place.block(out.flat(), sprites.apply("grille"), Grain.ACROSS, 1, INSET, TOP, INSET, FAR, TOP, FAR, Face.UP);
        TextureAtlasSprite dark = sprites.apply("black_metal");
        double in = 2;
        // Seen from inside.
        place.block(out.flat(), dark, Grain.ACROSS, 0.75, in, FLOOR, in, in, TOP, 16 - in, Face.RIGHT);
        place.block(out.flat(), dark, Grain.ACROSS, 0.75, 16 - in, FLOOR, in, 16 - in, TOP, 16 - in, Face.LEFT);
        place.block(out.flat(), dark, Grain.ACROSS, 0.75, in, FLOOR, in, 16 - in, TOP, in, ROOM);
        place.block(out.flat(), dark, Grain.ACROSS, 0.75, in, FLOOR, 16 - in, 16 - in, TOP, 16 - in, WALL);
        place.block(out.flat(), dark, Grain.ACROSS, 0.55, in, FLOOR, in, 16 - in, FLOOR, 16 - in, Face.UP);
    }

    /** Three blades and a hub, around the middle of the block. */
    static void fan(Joinery place, TextureAtlasSprite metal, List<BakedQuad> quads) {
        int blades = 3;
        for (int k = 0; k < blades; k++) {
            double turn = 2 * Math.PI * k / blades;
            double[][] outline = {{1.1, -0.62}, {BLADE, -0.8}, {BLADE, 0.95}, {1.1, 0.62}};
            double[][] corners = new double[outline.length][];
            for (int n = 0; n < outline.length; n++) {
                double angle = turn + outline[n][1];
                double a = 8 + outline[n][0] * Math.cos(angle);
                double f = 8 + outline[n][0] * Math.sin(angle);
                // One edge is higher than the other, or it would not move any air.
                corners[n] = place.at(a, FAN + (outline[n][1] > 0 ? 0.7 : -0.7), f, a, f);
            }
            place.piece(quads, metal, 2.6, Face.UP, corners);
        }
        place.block(quads, metal, Grain.ACROSS, 2, 8 - 1.2, FAN - 0.8, 8 - 1.2, 8 + 1.2, FAN + 0.9, 8 + 1.2, Face.UP, Face.LEFT, Face.RIGHT, Face.FRONT, Face.BACK);
    }

    /** Two refrigerant lines and the power, each through the wall. In front of a foundation they go up to the wall on top of it. */
    private void lines() {
        double[][] thin = {{-0.25, -0.25}, {0.25, -0.25}, {0.25, 0.25}, {-0.25, 0.25}};
        double[][] thick = {{-0.45, -0.45}, {0.45, -0.45}, {0.45, 0.45}, {-0.45, 0.45}};
        line(sprites.apply("copper_pipe"), 11.2, thin, 3.1, 18.2);
        line(sprites.apply("black_metal"), 12.4, thick, 3.4, 18.5);
        line(sprites.apply("steel"), 4.5, thin, 6, 18);
        if (look.wall() == Wall.FOUNDATION) {
            // The switch for whoever repairs it.
            place.block(out.flat(), sprites.apply("steel"), Grain.UP, 1, 3, 18, 0, 6, 22.5, 1.4, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN, ROOM);
            place.block(out.flat(), sprites.apply("steel"), Grain.UP, 1.08, 2.8, 22.1, 0, 6.2, 22.7, 1.6, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN, ROOM);
            place.block(out.flat(), sprites.apply("black_metal"), Grain.ACROSS, 1, 4, 18.8, 1.4, 5, 19.2, 1.6, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN, ROOM);
        }
    }

    private void line(TextureAtlasSprite picture, double middle, double[][] profile, double height, double above) {
        double end = INSET + DEEP;
        double apart = INSET / 2;
        place.rail(picture, middle, profile, look.wall() == Wall.FOUNDATION ? new double[][] {{0, above}, {apart, above}, {apart, height}, {end, height}}
                : new double[][] {{0, height}, {end, height}}, false, false);
    }
}
