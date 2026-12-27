package com.reiko.building.client;

import com.reiko.building.block.FridgeBlock;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import java.util.List;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Heights in a fridge are measured from its foot, up to twice the height of a block. Each half only draws its own part. */
final class FridgeMesher extends ApplianceMesher {
    /** The front of the box, and the back of the doors and the drawer. */
    private static final double BOX = 13.2;
    private static final double DOOR_BACK = 13.4;
    private static final double FRONT = FridgeBlock.DEPTH;
    private static final double TOP = 31.2;
    private static final double TOE = 1.1;
    private static final double TOE_DEPTH = 12.4;
    private static final double DOOR_LEFT = 0.12;
    /** Half the gap between the doors. */
    private static final double GAP = 0.1;
    private static final double DOORS_LOW = FridgeBlock.DOORS + GAP;
    /** The space behind the doors. */
    private static final double INSIDE_LEFT = 0.9;
    private static final double INSIDE_RIGHT = 16 - INSIDE_LEFT;
    private static final double INSIDE_LOW = 12.2;
    private static final double INSIDE_HIGH = 30.3;
    private static final double INSIDE_BACK = 1;
    /** How far the drawer slides out. */
    private static final double SLIDE = 7;

    private final double base;
    private final boolean powered;
    /** Whether the doors are open, and the drawer of the freezer. */
    private final boolean open;
    private final boolean drawer;

    FridgeMesher(ApplianceLook look, Function<String, TextureAtlasSprite> sprites, Quads out) {
        super(look, sprites, out);
        boolean upper = FridgeBlock.isUpper(look.state());
        boolean own = look.state().getValue(FridgeBlock.OPEN);
        base = upper ? 16 : 0;
        powered = look.state().getValue(FridgeBlock.POWERED);
        open = upper ? own : look.otherOpen();
        drawer = upper ? look.otherOpen() : own;
    }

    /** Some sides of a box, as far as they are in this half. Without a list to go to they get smooth lighting. */
    private void part(Joinery at, @Nullable List<BakedQuad> quads, TextureAtlasSprite sprite, Grain grain, double light,
                      double a0, double y0, double f0, double a1, double y1, double f1, Face... faces) {
        double low = Math.max(y0, base);
        double high = Math.min(y1, base + 16);
        for (Face face : faces) {
            boolean level = face == Face.UP || face == Face.DOWN;
            double y = face == Face.UP ? y1 : y0;
            if (level ? y < base || y >= base + 16 : high - low < 1e-3) {
                continue;
            }
            double from = (level ? y0 : low) - base;
            double to = (level ? y1 : high) - base;
            if (quads == null) {
                at.board(sprite, grain, a0, from, f0, a1, to, f1, face);
            } else {
                at.block(quads, sprite, grain, light, a0, from, f0, a1, to, f1, face);
            }
        }
    }

    void build() {
        if (look.left()) {
            part(place, null, clad, Grain.ACROSS, 1, LEFT_END, 0, 0, LEFT_END, TOP, BOX, Face.LEFT);
        }
        if (look.right()) {
            part(place, null, clad, Grain.ACROSS, 1, RIGHT_END, 0, 0, RIGHT_END, TOP, BOX, Face.RIGHT);
        }
        if (look.back()) {
            part(place, null, clad, Grain.ACROSS, 1, LEFT_END, 0, 0, RIGHT_END, TOP, 0, WALL);
        }
        part(place, null, clad, Grain.ACROSS, 1, LEFT_END, TOP, 0, RIGHT_END, TOP, BOX, Face.UP);
        part(place, out.flat(), dark, Grain.ACROSS, 1, LEFT_END, 0, 0, RIGHT_END, 0, TOE_DEPTH, Face.DOWN);
        part(place, out.flat(), dark, Grain.ACROSS, 0.7, LEFT_END, 0, TOE_DEPTH, RIGHT_END, TOE, TOE_DEPTH, ROOM);
        part(place, out.flat(), dark, Grain.ACROSS, 1, LEFT_END, TOE, TOE_DEPTH, RIGHT_END, TOE, BOX, Face.DOWN);
        for (double a : new double[] {0.7, 13.3}) {
            part(place, out.flat(), dark, Grain.ACROSS, 1, a, TOP, 11.4, a + 2, TOP + 0.35, 14.4, Face.LEFT, Face.RIGHT, Face.UP, WALL, ROOM);
        }

        // The seals are all that shows of the box while it is shut.
        if (open) {
            inside();
        } else {
            part(place, out.flat(), dark, Grain.ACROSS, 0.6, LEFT_END, FridgeBlock.DOORS, BOX, RIGHT_END, TOP, BOX, ROOM);
        }
        if (drawer) {
            freezer();
        } else {
            part(place, out.flat(), dark, Grain.ACROSS, 0.6, LEFT_END, TOE, BOX, RIGHT_END, FridgeBlock.DOORS, BOX, ROOM);
        }
        double middle = 8 - GAP;
        if (open) {
            swung(true, middle - DOOR_LEFT);
            swung(false, middle - DOOR_LEFT);
        } else {
            leaf(place, false, DOOR_LEFT, middle, FRONT, false);
            leaf(place, false, 16 - middle, 16 - DOOR_LEFT, FRONT, true);
        }
        drawer();
    }

    /** A hollow in the front of the box, from one height to another, with a white rim that goes on to the edges of its door. */
    private void hollow(double edgeLow, double low, double high, double edgeHigh, double light) {
        TextureAtlasSprite white = sprites.apply("fridge_inside");
        for (double[] strip : new double[][] {{LEFT_END, edgeLow, RIGHT_END, low}, {LEFT_END, high, RIGHT_END, edgeHigh},
                {LEFT_END, low, INSIDE_LEFT, high}, {INSIDE_RIGHT, low, RIGHT_END, high}}) {
            part(place, out.flat(), white, Grain.UP, 0.95, strip[0], strip[1], BOX, strip[2], strip[3], BOX, ROOM);
        }
        glow(powered, quads -> {
            part(place, quads, white, Grain.UP, light, INSIDE_LEFT, low, INSIDE_BACK, INSIDE_RIGHT, high, INSIDE_BACK, ROOM);
            part(place, quads, white, Grain.UP, light, INSIDE_LEFT, low, INSIDE_BACK, INSIDE_LEFT, high, BOX, Face.RIGHT);
            part(place, quads, white, Grain.UP, light, INSIDE_RIGHT, low, INSIDE_BACK, INSIDE_RIGHT, high, BOX, Face.LEFT);
            part(place, quads, white, Grain.ACROSS, light, INSIDE_LEFT, low, INSIDE_BACK, INSIDE_RIGHT, low, BOX, Face.UP);
            part(place, quads, white, Grain.ACROSS, light, INSIDE_LEFT, high, INSIDE_BACK, INSIDE_RIGHT, high, BOX, Face.DOWN);
        });
    }

    private void freezer() {
        hollow(TOE, 2, 10.6, FridgeBlock.DOORS, powered ? 1 : 0.6);
    }

    private void inside() {
        TextureAtlasSprite white = sprites.apply("fridge_inside");
        double light = powered ? 1.2 : 0.75;
        hollow(FridgeBlock.DOORS, INSIDE_LOW, INSIDE_HIGH, TOP, light);
        glow(powered, quads -> {
            // The lamp at the top.
            part(place, quads, sprites.apply("fridge_bin"), Grain.ACROSS, powered ? 2 : 0.9, 4, INSIDE_HIGH - 0.4, 7, 12, INSIDE_HIGH, 9.5, Face.LEFT, Face.RIGHT, Face.DOWN, WALL, ROOM);
            // Two drawers for vegetables, and glass shelves with a white edge.
            for (double a : new double[] {INSIDE_LEFT + 0.1, 8.1}) {
                part(place, quads, sprites.apply("fridge_bin"), Grain.ACROSS, light, a, INSIDE_LOW + 0.2, 3, a + 6.9, INSIDE_LOW + 4.2, 11.6, Face.LEFT, Face.RIGHT, Face.UP, ROOM);
                part(place, quads, white, Grain.ACROSS, light, a + 1.4, INSIDE_LOW + 3.3, 11.6, a + 5.5, INSIDE_LOW + 3.8, 12, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN, ROOM);
            }
            for (double y : new double[] {17, 21.4, 25.8}) {
                part(place, quads, white, Grain.ACROSS, light, INSIDE_LEFT, y, 11.6, INSIDE_RIGHT, y + 0.4, 12, Face.UP, Face.DOWN, ROOM);
            }
        });
        for (double y : new double[] {17.2, 21.6, 26}) {
            part(place, out.glass(), sprites.apply("glass"), Grain.ACROSS, 1, INSIDE_LEFT, y, INSIDE_BACK, INSIDE_RIGHT, y, 11.6, Face.UP, Face.DOWN);
        }
    }

    /** A door that stands open, turned by a quarter so that its front looks to the side. */
    private void swung(boolean onLeft, double width) {
        Joinery side = facing(onLeft ? place.across().getOpposite() : place.across());
        double from = onLeft ? DOOR_BACK : 16 - DOOR_BACK - width;
        double front = 16 - DOOR_LEFT;
        double back = front - (FRONT - DOOR_BACK);
        leaf(side, true, from, from + width, front, !onLeft);
        TextureAtlasSprite white = sprites.apply("fridge_inside");
        for (double y : new double[] {13, 18.6, 24.4}) {
            part(side, out.flat(), sprites.apply("fridge_bin"), Grain.ACROSS, 1, from + 0.8, y, back - 1.7, from + width - 0.8, y + 2.4, back, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN, WALL);
            part(side, out.flat(), white, Grain.ACROSS, 1, from + 0.8, y + 2, back - 1.8, from + width - 0.8, y + 2.5, back - 1.7, Face.UP, Face.DOWN, WALL);
        }
    }

    /** @param outside of the block, where the game's smooth lighting does not work */
    private void leaf(Joinery at, boolean outside, double a0, double a1, double front, boolean hingedRight) {
        double back = front - (FRONT - DOOR_BACK);
        part(at, outside ? out.flat() : null, clad, Grain.ACROSS, 1, a0, DOORS_LOW, front, a1, TOP, front, ROOM);
        part(at, out.flat(), clad, Grain.ACROSS, 0.95, a0, DOORS_LOW, back, a1, TOP, front, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
        if (outside) {
            part(at, out.flat(), sprites.apply("fridge_inside"), Grain.UP, 1, a0, DOORS_LOW, back, a1, TOP, back, WALL);
        }
        double a = hingedRight ? a0 + 0.95 : a1 - 0.95;
        part(at, out.flat(), metal, Grain.UP, 1, a - 0.28, 13.8, front + 0.95, a + 0.28, 26.6, front + 1.5, Face.values());
        for (double y : new double[] {14.4, 25.6}) {
            part(at, out.flat(), metal, Grain.UP, 1, a - 0.22, y - 0.25, front, a + 0.22, y + 0.25, front + 0.95, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
        }
    }

    private void drawer() {
        double y0 = TOE + 0.2;
        double y1 = FridgeBlock.DOORS - GAP;
        double slide = drawer ? SLIDE : 0;
        double front = FRONT + slide;
        double back = DOOR_BACK + slide;
        part(place, drawer ? out.flat() : null, clad, Grain.ACROSS, 1, DOOR_LEFT, y0, front, 16 - DOOR_LEFT, y1, front, ROOM);
        part(place, out.flat(), clad, Grain.ACROSS, 0.95, DOOR_LEFT, y0, back, 16 - DOOR_LEFT, y1, front, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
        part(place, out.flat(), metal, Grain.ACROSS, 1, 2.2, 9.4, front + 0.95, 13.8, 9.95, front + 1.5, Face.values());
        for (double a : new double[] {2.8, 12.7}) {
            part(place, out.flat(), metal, Grain.UP, 1, a, 9.45, front, a + 0.5, 9.9, front + 0.95, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
        }
        if (!drawer) {
            return;
        }
        TextureAtlasSprite white = sprites.apply("fridge_inside");
        double left = 1.1;
        double right = 16 - left;
        double high = 8.6;
        part(place, out.flat(), white, Grain.UP, 1, DOOR_LEFT, y0, back, 16 - DOOR_LEFT, y1, back, WALL);
        // The basket behind it. Its rear end is still in the box.
        double end = 2 + slide;
        part(place, out.flat(), white, Grain.ACROSS, 0.8, left, 2.5, end, right, 2.5, back, Face.UP);
        part(place, out.flat(), white, Grain.ACROSS, 1, left, 2.2, end, right, 2.2, back, Face.DOWN);
        part(place, out.flat(), white, Grain.ACROSS, 0.9, left + 0.4, 2.2, end, right - 0.4, high, end + 0.4, Face.UP, ROOM);
        for (double a : new double[] {left, right - 0.4}) {
            part(place, out.flat(), white, Grain.ALONG, 1, a, 2.2, end, a + 0.4, high, back, Face.LEFT, Face.RIGHT, Face.UP);
        }
    }
}
