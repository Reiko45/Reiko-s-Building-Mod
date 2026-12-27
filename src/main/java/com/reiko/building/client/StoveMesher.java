package com.reiko.building.client;

import com.reiko.building.block.StoveBlock;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.client.Pottery.Half;
import com.reiko.building.client.Pottery.Ring;
import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** See StoveRenderer for what changes while it is in use. */
final class StoveMesher extends ApplianceMesher {
    /** The front of the box, and of the door and the panel on it. */
    private static final double BOX = 13.4;
    private static final double FRONT = 14.4;
    private static final double TOP = 15.2;
    private static final double TOE = 1.3;
    private static final double TOE_DEPTH = 11.9;
    /** The door: where it begins, how high it is, and its edges on the left and right. */
    private static final double DOOR = 4.3;
    private static final double DOOR_HEIGHT = 8.4;
    private static final double DOOR_LEFT = 0.2;
    private static final double DOOR_RIGHT = 16 - DOOR_LEFT;
    /** The oven behind it. */
    private static final double OVEN_LEFT = 1.6;
    private static final double OVEN_RIGHT = 16 - OVEN_LEFT;
    private static final double OVEN_FLOOR = 5;
    private static final double OVEN_TOP = 12.2;
    private static final double OVEN_BACK = 1.6;

    private final boolean lit;
    private final boolean open;

    StoveMesher(ApplianceLook look, Function<String, TextureAtlasSprite> sprites, Quads out) {
        super(look, sprites, out);
        lit = look.state().getValue(StoveBlock.LIT);
        open = look.state().getValue(StoveBlock.OPEN);
    }

    void build() {
        sides();
        top();
        panel();
        oven();
        door();
        // The drawer for pots, with a lip to pull it out.
        place.board(clad, Grain.ACROSS, DOOR_LEFT, 1.5, FRONT, DOOR_RIGHT, 4.1, FRONT, ROOM);
        place.block(out.flat(), clad, Grain.ACROSS, 0.9, DOOR_LEFT, 1.5, BOX, DOOR_RIGHT, 4.1, FRONT, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
        place.block(out.flat(), metal, Grain.ACROSS, 1, 3, 3.45, FRONT, 13, 3.75, FRONT + 0.6, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN, ROOM);
    }

    private void sides() {
        for (Face face : List.of(Face.LEFT, Face.RIGHT)) {
            if (face == Face.LEFT ? look.left() : look.right()) {
                double a = face == Face.LEFT ? LEFT_END : RIGHT_END;
                place.board(clad, Grain.ACROSS, a, TOE, 0, a, TOP, BOX, face);
                place.board(clad, Grain.ACROSS, a, 0, 0, a, TOE, TOE_DEPTH, face);
            }
        }
        if (look.back()) {
            place.board(clad, Grain.ACROSS, LEFT_END, 0, 0, RIGHT_END, 16, 0, WALL);
        }
        place.block(out.flat(), dark, Grain.ACROSS, 0.6, LEFT_END, 0, TOE_DEPTH, RIGHT_END, TOE, TOE_DEPTH, ROOM);
        place.block(out.flat(), dark, Grain.ACROSS, 1, LEFT_END, 0, 0, RIGHT_END, 0, TOE_DEPTH, Face.DOWN);
        place.block(out.flat(), dark, Grain.ACROSS, 1, LEFT_END, TOE, TOE_DEPTH, RIGHT_END, TOE, BOX, Face.DOWN);
    }

    /** Black glass in a steel rim that is level with the countertops beside it, and a low guard along the wall. */
    private void top() {
        TextureAtlasSprite steel = sprites.apply("stainless");
        double front = StoveBlock.DEPTH;
        double guard = 0.8;
        double edge = 14.3;
        double rim = 0.55;
        place.board(steel, Grain.ACROSS, LEFT_END, 16, edge, RIGHT_END, 16, front, Face.UP);
        place.board(steel, Grain.ALONG, LEFT_END, 16, guard, rim, 16, edge, Face.UP);
        place.board(steel, Grain.ALONG, 16 - rim, 16, guard, RIGHT_END, 16, edge, Face.UP);
        place.board(sprites.apply("cooktop"), Grain.ACROSS, rim, 16, guard, 16 - rim, 16, edge, Face.UP);
        place.board(steel, Grain.ACROSS, LEFT_END, TOP, front, RIGHT_END, 16, front, ROOM);
        place.board(steel, Grain.ACROSS, LEFT_END, TOP, 0, RIGHT_END, 16, front, Face.LEFT, Face.RIGHT);
        place.block(out.flat(), steel, Grain.ACROSS, 1, LEFT_END, TOP, FRONT, RIGHT_END, TOP, front, Face.DOWN);
        place.block(out.flat(), steel, Grain.ACROSS, 1, LEFT_END, 16, 0, RIGHT_END, 16.7, guard, Face.LEFT, Face.RIGHT, Face.UP, ROOM);
        if (look.back()) {
            place.block(out.flat(), steel, Grain.ACROSS, 1, LEFT_END, 16, 0, RIGHT_END, 16.7, 0, WALL);
        }
    }

    private void panel() {
        place.board(clad, Grain.ACROSS, LEFT_END, StoveBlock.PANEL, FRONT, RIGHT_END, TOP, FRONT, ROOM);
        place.block(out.flat(), clad, Grain.ACROSS, 0.9, LEFT_END, StoveBlock.PANEL, BOX, RIGHT_END, TOP, FRONT, Face.LEFT, Face.RIGHT, Face.DOWN);
        place.block(out.flat(), sprites.apply("black_glass"), Grain.ACROSS, 1, StoveRenderer.CLOCK_LEFT, 13.3, FRONT, 16 - StoveRenderer.CLOCK_LEFT, 14.8, StoveRenderer.CLOCK_FRONT, Face.values());
        for (double a : StoveBlock.KNOBS_AT) {
            // Lying down, so that it turns its top to the room.
            UnaryOperator<double[]> lying = p -> new double[] {p[0], StoveRenderer.KNOB_HEIGHT - p[2], FRONT + p[1]};
            Pottery knob = new Pottery(place, metal, out.flat(), 2, Half.WHOLE, lying);
            Ring base = Ring.of(0, a - 0.9, -0.9, a + 0.9, 0.9, 0.9, 0.9);
            Ring grip = base.at(0.25, -0.2);
            Ring end = grip.at(StoveRenderer.KNOB_LENGTH, -0.08);
            knob.skin(base, base.at(0.25, 0), grip, end);
            knob.cap(end, true);
        }
    }

    private void oven() {
        // The front of the box, dark in the narrow gaps around the door.
        for (double[] strip : new double[][] {{LEFT_END, TOE, RIGHT_END, OVEN_FLOOR}, {LEFT_END, OVEN_TOP, RIGHT_END, StoveBlock.PANEL},
                {LEFT_END, OVEN_FLOOR, OVEN_LEFT, OVEN_TOP}, {OVEN_RIGHT, OVEN_FLOOR, RIGHT_END, OVEN_TOP}}) {
            place.block(out.flat(), dark, Grain.ACROSS, 0.6, strip[0], strip[1], BOX, strip[2], strip[3], BOX, ROOM);
        }
        TextureAtlasSprite inside = sprites.apply(lit ? "oven_hot" : "oven_inside");
        double light = lit ? 1.25 : open ? 0.8 : 0.5;
        glow(lit, quads -> {
            place.block(quads, inside, Grain.ACROSS, light, OVEN_LEFT, OVEN_FLOOR, OVEN_BACK, OVEN_RIGHT, OVEN_TOP, OVEN_BACK, ROOM);
            place.block(quads, inside, Grain.ACROSS, light, OVEN_LEFT, OVEN_FLOOR, OVEN_BACK, OVEN_LEFT, OVEN_TOP, BOX, Face.RIGHT);
            place.block(quads, inside, Grain.ACROSS, light, OVEN_RIGHT, OVEN_FLOOR, OVEN_BACK, OVEN_RIGHT, OVEN_TOP, BOX, Face.LEFT);
            place.block(quads, inside, Grain.ACROSS, light, OVEN_LEFT, OVEN_FLOOR, OVEN_BACK, OVEN_RIGHT, OVEN_FLOOR, BOX, Face.UP);
            place.block(quads, inside, Grain.ACROSS, light, OVEN_LEFT, OVEN_TOP, OVEN_BACK, OVEN_RIGHT, OVEN_TOP, BOX, Face.DOWN);
            for (double y : StoveRenderer.RACKS) {
                place.block(quads, sprites.apply("oven_rack"), Grain.ACROSS, lit ? 1 : light, OVEN_LEFT, y, OVEN_BACK, OVEN_RIGHT, y, BOX - 0.4, Face.UP, Face.DOWN);
            }
            if (lit) {
                place.block(quads, sprites.apply("oven_element"), Grain.ACROSS, 2, OVEN_LEFT, OVEN_FLOOR + 0.3, OVEN_BACK, OVEN_RIGHT, OVEN_FLOOR + 0.3, BOX, Face.UP);
            }
        });
    }

    /** A door with a window. */
    private void door() {
        FoldingDoor door = new FoldingDoor(place, out, DOOR, BOX, FRONT, open);
        double paneLeft = 3;
        double paneLow = 1.7;
        double paneHigh = 5.9;
        double frameLeft = 2;
        double frameLow = 1;
        double frameHigh = 6.6;
        TextureAtlasSprite black = sprites.apply("black_glass");
        TextureAtlasSprite inside = sprites.apply("oven_inside");
        ring(door, clad, 1, DOOR_LEFT, 0, DOOR_HEIGHT, frameLeft, frameLow, frameHigh, 1, ROOM);
        ring(door, black, 1, frameLeft, frameLow, frameHigh, paneLeft, paneLow, paneHigh, 1, ROOM);
        ring(door, inside, 1, DOOR_LEFT, 0, DOOR_HEIGHT, paneLeft, paneLow, paneHigh, 0, WALL);
        door.part(out.flat(), clad, 0.9, DOOR_LEFT, 0, 0, DOOR_RIGHT, DOOR_HEIGHT, 1, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
        door.part(out.flat(), black, 1, paneLeft, paneLow, 0, paneLeft, paneHigh, 1, Face.RIGHT);
        door.part(out.flat(), black, 1, 16 - paneLeft, paneLow, 0, 16 - paneLeft, paneHigh, 1, Face.LEFT);
        door.part(out.flat(), black, 1, paneLeft, paneLow, 0, 16 - paneLeft, paneLow, 1, Face.UP);
        door.part(out.flat(), black, 1, paneLeft, paneHigh, 0, 16 - paneLeft, paneHigh, 1, Face.DOWN);
        door.part(out.glass(), sprites.apply("oven_glass"), 1, paneLeft, paneLow, 0.7, 16 - paneLeft, paneHigh, 0.7, ROOM);
        door.part(out.glass(), sprites.apply("oven_glass"), 1, paneLeft, paneLow, 0.3, 16 - paneLeft, paneHigh, 0.3, WALL);
        door.part(out.flat(), metal, 1, 1.8, 7.2, 1.65, 14.2, 7.75, 2.2, Face.values());
        for (double a : new double[] {2.4, 13.1}) {
            door.part(out.flat(), metal, 1, a, 7.25, 1, a + 0.5, 7.7, 1.65, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
        }
    }

    /** A flat frame around a hole, the same on the left and right. */
    private void ring(FoldingDoor door, TextureAtlasSprite sprite, double light, double left, double low, double high, double holeLeft, double holeLow, double holeHigh, double w, Face face) {
        door.part(null, sprite, light, left, low, w, 16 - left, holeLow, w, face);
        door.part(null, sprite, light, left, holeHigh, w, 16 - left, high, w, face);
        door.part(null, sprite, light, left, holeLow, w, holeLeft, holeHigh, w, face);
        door.part(null, sprite, light, 16 - holeLeft, holeLow, w, 16 - left, holeHigh, w, face);
    }
}
