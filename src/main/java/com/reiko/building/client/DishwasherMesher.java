package com.reiko.building.client;

import com.reiko.building.block.BaseCabinetBlock;
import com.reiko.building.block.DishwasherBlock;
import com.reiko.building.client.CabinetLook.Side;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.client.Pottery.Half;
import com.reiko.building.client.Pottery.Ring;
import com.reiko.building.layer.CounterLayer;
import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Lines up with the base cabinets beside it, under the same countertop. What is on its racks is up to DishwasherRenderer. */
final class DishwasherMesher extends ApplianceMesher {
    /** The front of the box, and of the door and the strip above it. */
    private static final double BOX = 13;
    private static final double FRONT = BaseCabinetBlock.DEPTH;
    private static final double TOP = BaseCabinetBlock.COUNTER_BOTTOM;
    private static final double TOE = 2;
    private static final double TOE_DEPTH = 11.4;
    /** How far a side that can be seen stays under the edge of the countertop. */
    private static final double OVERHANG = 0.4;
    private static final double GAP = 0.13;
    private static final double DOOR = 2.2;
    private static final double DOOR_HEIGHT = DishwasherBlock.CONTROLS - 2 * GAP - DOOR;
    private static final double STRIP_HIGH = 14.4;
    /** The space behind the door. */
    private static final double INSIDE_LEFT = 1.1;
    private static final double INSIDE_RIGHT = 16 - INSIDE_LEFT;
    private static final double INSIDE_LOW = 2.8;
    private static final double INSIDE_HIGH = 12.3;
    private static final double INSIDE_BACK = 1.2;

    /** The racks, which slide out with the door: their floors, their rims, and how far they come. */
    static final double[] RACKS = {8.1, 3.6};
    static final double[] SLIDES = {5, 8.5};
    static final double RACK_BACK = 1.6;
    private static final double[] RIMS = {10.7, 6.7};
    private static final double RACK_LEFT = 1.5;
    private static final double RACK_RIGHT = 16 - RACK_LEFT;
    private static final double RACK_DEPTH = 10.6;
    private static final double WIRE = 0.22;

    private final CabinetLook row;
    private final boolean open;
    private final TextureAtlasSprite steel;

    DishwasherMesher(ApplianceLook look, Function<String, TextureAtlasSprite> sprites, Quads out) {
        super(look, sprites, out);
        row = look.row();
        open = look.state().getValue(DishwasherBlock.OPEN);
        steel = sprites.apply("stainless");
    }

    void build() {
        if (row.corner().isInside()) {
            // Its door could not open there, so only a panel shows.
            CabinetModel.corner(row, ApplianceModel.clad(look.finish()), metal(look.finish()), sprites, out);
            return;
        }
        double left = row.left() == Side.FREE ? OVERHANG : LEFT_END;
        double right = 16 - (row.right() == Side.FREE ? OVERHANG : LEFT_END);
        if (row.counter() == CounterLayer.NONE) {
            place.board(steel, Grain.ACROSS, left, TOP, 0, right, TOP, BOX, Face.UP);
        } else {
            CabinetModel.counter(row, sprites, out);
        }
        box(left, right);
        controls(left + GAP, right - GAP);
        door(left + GAP, right - GAP);
        if (open) {
            inside();
            for (int rack = 0; rack < RACKS.length; rack++) {
                rack(RACKS[rack], RIMS[rack], RACK_BACK + SLIDES[rack]);
            }
        }
    }

    private void box(double left, double right) {
        for (Face face : List.of(Face.LEFT, Face.RIGHT)) {
            if ((face == Face.LEFT ? row.left() : row.right()).isSeen()) {
                double a = face == Face.LEFT ? left : right;
                place.board(clad, Grain.ACROSS, a, TOE, 0, a, TOP, BOX, face);
                place.board(clad, Grain.ACROSS, a, 0, 0, a, TOE, TOE_DEPTH, face);
            }
        }
        if (row.back()) {
            place.board(clad, Grain.ACROSS, left, 0, 0, right, TOP, 0, WALL);
        }
        place.block(out.flat(), dark, Grain.ACROSS, 0.6, left, 0, TOE_DEPTH, right, TOE, TOE_DEPTH, ROOM);
        place.block(out.flat(), dark, Grain.ACROSS, 1, left, 0, 0, right, 0, TOE_DEPTH, Face.DOWN);
        place.block(out.flat(), dark, Grain.ACROSS, 1, left, TOE, TOE_DEPTH, right, TOE, BOX, Face.DOWN);
        // The front of the box, dark in the narrow gaps around the door.
        if (!open) {
            place.block(out.flat(), dark, Grain.ACROSS, 0.6, left, TOE, BOX, right, TOP, BOX, ROOM);
            return;
        }
        for (double[] strip : new double[][] {{left, TOE, right, INSIDE_LOW}, {left, INSIDE_HIGH, right, TOP},
                {left, INSIDE_LOW, INSIDE_LEFT, INSIDE_HIGH}, {INSIDE_RIGHT, INSIDE_LOW, right, INSIDE_HIGH}}) {
            place.block(out.flat(), dark, Grain.ACROSS, 0.6, strip[0], strip[1], BOX, strip[2], strip[3], BOX, ROOM);
        }
    }

    /** The strip over the door, with a display in its middle and the button that starts it on the right. */
    private void controls(double left, double right) {
        double low = DishwasherBlock.CONTROLS;
        place.board(clad, Grain.ACROSS, left, low, FRONT, right, STRIP_HIGH, FRONT, ROOM);
        place.block(out.flat(), clad, Grain.ACROSS, 0.9, left, low, BOX, right, STRIP_HIGH, FRONT, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
        double display = DishwasherRenderer.DISPLAY_LEFT;
        double middle = DishwasherRenderer.DISPLAY_HEIGHT;
        place.block(out.flat(), sprites.apply("black_glass"), Grain.ACROSS, 1, display, middle - 0.65, FRONT, 16 - display, middle + 0.65, DishwasherRenderer.DISPLAY_FRONT,
                Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN, ROOM);
        // Lying down, so that it turns its top to the room.
        UnaryOperator<double[]> lying = p -> new double[] {p[0], middle - p[2], FRONT + p[1]};
        Ring button = Ring.of(0, 12.45, -0.55, 13.55, 0.55, 0.55, 0.55);
        Ring end = button.at(0.25, -0.1);
        Pottery round = new Pottery(place, metal, out.flat(), 2, Half.WHOLE, lying);
        round.skin(button, button.at(0.2, 0), end);
        boolean running = look.state().getValue(DishwasherBlock.RUNNING) && look.state().getValue(DishwasherBlock.POWERED);
        if (running) {
            round.skin(end, end.at(0.25, -0.2));
            glow(true, quads -> new Pottery(place, sprites.apply("display_glow"), quads, 2, Half.WHOLE, lying).cap(end.at(0.25, -0.2), true));
        } else {
            round.cap(end, true);
        }
    }

    private void door(double left, double right) {
        FoldingDoor door = new FoldingDoor(place, out, DOOR, BOX, FRONT, open);
        door.part(null, clad, 1, left, 0, 0, right, DOOR_HEIGHT, 1, ROOM);
        door.part(out.flat(), clad, 0.9, left, 0, 0, right, DOOR_HEIGHT, 1, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
        door.part(out.flat(), metal, 1, 2, 8.5, 1.5, 14, 9.05, 2, Face.values());
        for (double a : new double[] {2.6, 12.9}) {
            door.part(out.flat(), metal, 1, a, 8.55, 1, a + 0.5, 9, 1.5, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
        }
        if (open) {
            door.part(out.flat(), steel, 1, left, 0, 0, right, DOOR_HEIGHT, 0, WALL);
            // The sill, which closes the gap that the door leaves behind it.
            place.block(out.flat(), steel, Grain.ACROSS, 0.9, left, TOE, BOX, right, DOOR, FRONT + FoldingDoor.HINGE, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
            // The flap for the soap.
            TextureAtlasSprite plastic = sprites.apply("gray_paint");
            door.part(out.flat(), plastic, 0.75, 5.6, 5, -0.15, 10.4, 7.4, 0, WALL, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
            door.part(out.flat(), plastic, 1, 5.9, 5.3, -0.25, 8.4, 7.1, -0.15, WALL, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
        }
    }

    private void inside() {
        List<BakedQuad> quads = out.flat();
        double light = 0.8;
        place.block(quads, steel, Grain.ACROSS, light, INSIDE_LEFT, INSIDE_LOW, INSIDE_BACK, INSIDE_RIGHT, INSIDE_HIGH, INSIDE_BACK, ROOM);
        place.block(quads, steel, Grain.ACROSS, light, INSIDE_LEFT, INSIDE_LOW, INSIDE_BACK, INSIDE_LEFT, INSIDE_HIGH, BOX, Face.RIGHT);
        place.block(quads, steel, Grain.ACROSS, light, INSIDE_RIGHT, INSIDE_LOW, INSIDE_BACK, INSIDE_RIGHT, INSIDE_HIGH, BOX, Face.LEFT);
        place.block(quads, steel, Grain.ACROSS, light, INSIDE_LEFT, INSIDE_LOW, INSIDE_BACK, INSIDE_RIGHT, INSIDE_LOW, BOX, Face.UP);
        place.block(quads, steel, Grain.ACROSS, light, INSIDE_LEFT, INSIDE_HIGH, INSIDE_BACK, INSIDE_RIGHT, INSIDE_HIGH, BOX, Face.DOWN);
        // The arm that sprays the water.
        place.block(quads, sprites.apply("gray_paint"), Grain.ACROSS, 0.8, 3, 3.1, 6.4, 13, 3.4, 7.6, Face.LEFT, Face.RIGHT, Face.UP, ROOM, WALL);
    }

    /** A basket of coated wire, with rows of pegs to stand plates between. */
    private void rack(double low, double high, double back) {
        TextureAtlasSprite wires = sprites.apply("dish_rack");
        TextureAtlasSprite coated = sprites.apply("gray_paint");
        List<BakedQuad> quads = out.flat();
        double front = back + RACK_DEPTH;
        place.block(quads, wires, Grain.ACROSS, 1, RACK_LEFT, low, back, RACK_RIGHT, low, front, Face.UP, Face.DOWN);
        for (double f : new double[] {back, front}) {
            place.block(quads, wires, Grain.ACROSS, 1, RACK_LEFT, low, f, RACK_RIGHT, high, f, ROOM, WALL);
            place.block(quads, coated, Grain.ACROSS, 1, RACK_LEFT - WIRE / 2, high, f - WIRE / 2, RACK_RIGHT + WIRE / 2, high + WIRE, f + WIRE / 2, Face.values());
        }
        for (double a : new double[] {RACK_LEFT, RACK_RIGHT}) {
            place.block(quads, wires, Grain.ACROSS, 1, a, low, back, a, high, front, Face.LEFT, Face.RIGHT);
            place.block(quads, coated, Grain.ALONG, 1, a - WIRE / 2, high, back + WIRE / 2, a + WIRE / 2, high + WIRE, front - WIRE / 2, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
        }
        for (double f : DishwasherRenderer.ROWS) {
            place.block(quads, sprites.apply("dish_pegs"), Grain.ACROSS, 1, RACK_LEFT, low, back + f - 0.9, RACK_RIGHT, low + 1.5, back + f - 0.9, ROOM, WALL);
        }
    }
}
