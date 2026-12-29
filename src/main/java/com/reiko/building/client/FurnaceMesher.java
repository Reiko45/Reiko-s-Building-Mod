package com.reiko.building.client;

import static com.reiko.building.block.CentralFurnaceBlock.DEPTH;
import static com.reiko.building.block.CentralFurnaceBlock.LEFT;

import com.reiko.building.block.CentralFurnaceBlock;
import com.reiko.building.block.DuctBlock;
import com.reiko.building.block.Electric;
import com.reiko.building.block.FloorFixtureBlock;
import com.reiko.building.climate.Air;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/**
 * A furnace: a door for the blower, one for the burners with a window in it, the case of the cooling coil, and on top the
 * box of sheet metal that the ducts start from. Everything is measured across from the left, up, and out from the wall.
 */
final class FurnaceMesher {
    private static final Face ROOM = Face.BACK;
    private static final Face WALL = Face.FRONT;
    private static final double RIGHT = 16 - LEFT;
    /** Where the front of the case is, behind the doors. */
    private static final double CASE = DEPTH - 0.6;
    /** The doors and the coil case, each from and to. The last one goes on into the upper half. The picture of the front has the same. */
    private static final double[] BLOWER_DOOR = {1, 5.8};
    private static final double[] BURNER_DOOR = {6.2, 11.2};
    private static final double COIL_CASE = 11.6;
    private static final double COIL_TOP = 2.4;
    private static final double DOOR_LEFT = LEFT + 0.35;
    /** The window in the upper door. */
    private static final double[] WINDOW = {6.6, 7.3, 9.4, 8.5};
    /** The box on top, how far it stands in, and how high it is. */
    private static final double BOX = 0.7;
    private static final double BOX_TOP = 15.3;
    /** Pipes end just in front of the wall, or their ends would flicker with it. */
    private static final double WALL_GAP = 0.05;

    private final ClimateModel.Look look;
    private final Function<String, TextureAtlasSprite> sprites;
    private final Quads out;
    private final Joinery place;
    private final TextureAtlasSprite casing;
    private final TextureAtlasSprite sheet;
    private final TextureAtlasSprite dark;

    FurnaceMesher(ClimateModel.Look look, Function<String, TextureAtlasSprite> sprites, Quads out) {
        this.look = look;
        this.sprites = sprites;
        this.out = out;
        place = new Joinery(FloorFixtureBlock.across(look.facing()), look.facing(), out);
        casing = sprites.apply("case");
        sheet = sprites.apply("steel");
        dark = sprites.apply("black_metal");
    }

    void build() {
        if (CentralFurnaceBlock.isUpper(look.state())) {
            upper();
        } else {
            lower();
        }
    }

    // ---------------------------------------------------------------- lower half

    private void lower() {
        boolean onDuct = look.ducts().contains(Direction.DOWN);
        place.board(casing, Grain.UP, LEFT, 0, 0, RIGHT, 16, CASE, Face.LEFT, Face.RIGHT, WALL);
        if (!onDuct) {
            place.block(out.below(), casing, Grain.ACROSS, 1, LEFT, 0, 0, RIGHT, 0, CASE, Face.DOWN);
        }
        // The dark front of the case shows as gaps around the doors.
        place.board(dark, Grain.ACROSS, LEFT, 0, CASE, RIGHT, 16, CASE, ROOM);
        door(BLOWER_DOOR);
        door(BURNER_DOOR);
        front(DOOR_LEFT, COIL_CASE, 16 - DOOR_LEFT, 16, DEPTH - 0.15);
        place.block(out.flat(), casing, Grain.ACROSS, 0.9, DOOR_LEFT, COIL_CASE, CASE, 16 - DOOR_LEFT, 16, DEPTH - 0.15, Face.LEFT, Face.RIGHT, Face.DOWN);
        window();
        lines();
        gas();
        powerSwitch();
    }

    private void door(double[] span) {
        front(DOOR_LEFT, span[0], 16 - DOOR_LEFT, span[1], DEPTH);
        place.block(out.flat(), casing, Grain.ACROSS, 0.95, DOOR_LEFT, span[0], CASE, 16 - DOOR_LEFT, span[1], DEPTH, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
    }

    private void front(double a0, double y0, double a1, double y1, double f) {
        place.board(sprites.apply("front"), Grain.ACROSS, a0, y0, f, a1, y1, f, ROOM);
    }

    /** The flames show as a blue and orange glow. */
    private void window() {
        boolean burns = look.state().getValue(CentralFurnaceBlock.AIR) == Air.WARM;
        double front = DEPTH + 0.12;
        place.block(out.flat(), dark, Grain.ACROSS, 1.2, WINDOW[0] - 0.3, WINDOW[1] - 0.3, DEPTH, WINDOW[2] + 0.3, WINDOW[3] + 0.3, front, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN, ROOM);
        List<BakedQuad> pane = new ArrayList<>();
        place.block(pane, sprites.apply(burns ? "flames" : "black_glass"), Grain.ACROSS, 1, WINDOW[0], WINDOW[1], front + 0.06, WINDOW[2], WINDOW[3], front + 0.06, ROOM);
        out.flat().addAll(burns ? PlacedLight.glowing(pane) : pane);
    }

    /** Two refrigerant lines from the coil back to the wall: a thin one of bare copper and a thick one in black foam. */
    private void lines() {
        line(sprites.apply("copper_pipe"), 13, 0.28);
        line(dark, 14.2, 0.55);
    }

    private void line(TextureAtlasSprite picture, double height, double half) {
        double middle = RIGHT + half + 0.02;
        double[][] profile = {{-half, -half}, {half, -half}, {half, half}, {-half, half}};
        place.rail(picture, middle, profile, new double[][] {{WALL_GAP, height}, {11, height}}, true, true);
    }

    /** A black pipe along the left side with a red valve, and a loop below it that catches dirt. */
    private void gas() {
        double middle = LEFT - 0.42;
        double[][] profile = {{-0.38, -0.38}, {0.38, -0.38}, {0.38, 0.38}, {-0.38, 0.38}};
        place.rail(dark, middle, profile, new double[][] {{WALL_GAP, 9}, {11.5, 9}}, true, true);
        place.block(out.flat(), dark, Grain.UP, 1, middle - 0.38, 6.6, 9, middle + 0.38, 8.62, 9.76, Face.LEFT, WALL, ROOM, Face.DOWN);
        place.block(out.flat(), sprites.apply("brass"), Grain.ACROSS, 1, middle - 0.46, 8.4, 4, LEFT, 9.6, 5.6, Face.LEFT, WALL, ROOM, Face.UP, Face.DOWN);
        place.block(out.flat(), sprites.apply("valve_red"), Grain.ALONG, 1, middle - 0.3, 9.6, 4.5, middle + 0.3, 9.95, 7.2, Face.LEFT, Face.RIGHT, WALL, ROOM, Face.UP, Face.DOWN);
    }

    /** A switch in a metal box on the right side, with a light that shows whether there is power. */
    private void powerSwitch() {
        place.block(out.flat(), sheet, Grain.ACROSS, 1, RIGHT, 6, 9.5, RIGHT + 0.8, 9.2, 11.7, Face.RIGHT, Face.UP, Face.DOWN, WALL, ROOM);
        place.block(out.flat(), sprites.apply("vinyl"), Grain.ACROSS, 1, RIGHT + 0.8, 7.6, 10.3, RIGHT + 0.95, 8.7, 10.9, Face.RIGHT, Face.UP, Face.DOWN, WALL, ROOM);
        boolean powered = look.state().getValue(Electric.POWERED);
        List<BakedQuad> lamp = new ArrayList<>();
        place.block(lamp, sprites.apply(powered ? "lamp_green" : "black_glass"), Grain.ACROSS, 1, RIGHT + 0.8, 6.6, 10.4, RIGHT + 0.9, 7, 10.8, Face.RIGHT, Face.UP, Face.DOWN, WALL, ROOM);
        // One more on the front, where it is seen first.
        place.block(lamp, sprites.apply(powered ? "lamp_green" : "black_glass"), Grain.ACROSS, 1, 12.9, 4.7, DEPTH, 13.4, 5.2, DEPTH + 0.08, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN, ROOM);
        out.flat().addAll(powered ? PlacedLight.glowing(lamp) : lamp);
        double middle = RIGHT + 0.4;
        double[][] conduit = {{-0.25, -0.25}, {0.25, -0.25}, {0.25, 0.25}, {-0.25, 0.25}};
        place.rail(sheet, middle, conduit, new double[][] {{WALL_GAP, 8}, {9.5, 8}}, true, false);
    }

    // ---------------------------------------------------------------- upper half

    private void upper() {
        place.board(casing, Grain.UP, LEFT, 0, 0, RIGHT, COIL_TOP, CASE, Face.LEFT, Face.RIGHT, WALL);
        place.board(dark, Grain.ACROSS, LEFT, 0, CASE, RIGHT, COIL_TOP, CASE, ROOM);
        front(DOOR_LEFT, 0, 16 - DOOR_LEFT, COIL_TOP, DEPTH - 0.15);
        place.block(out.flat(), casing, Grain.ACROSS, 0.9, DOOR_LEFT, 0, CASE, 16 - DOOR_LEFT, COIL_TOP, DEPTH - 0.15, Face.LEFT, Face.RIGHT, Face.UP);
        place.block(out.flat(), casing, Grain.ACROSS, 1, LEFT, COIL_TOP, 0, RIGHT, COIL_TOP, CASE, Face.UP);

        double left = LEFT + BOX;
        double right = RIGHT - BOX;
        double front = CASE - BOX;
        place.board(sheet, Grain.ACROSS, left, COIL_TOP, 0, right, BOX_TOP, front, Face.LEFT, Face.RIGHT, WALL, ROOM);
        // Folded edges at its foot and at the top, where they are the lid as well.
        for (double y : new double[] {COIL_TOP, BOX_TOP - 0.7}) {
            place.block(out.flat(), sheet, Grain.ACROSS, 0.93, left - 0.25, y, 0, right + 0.25, y + 0.7, front + 0.25, Face.LEFT, Face.RIGHT, ROOM, Face.UP, Face.DOWN);
        }
        if (look.ducts().contains(Direction.UP)) {
            collar(DuctBlock.NEAR, BOX_TOP, DuctBlock.NEAR, DuctBlock.FAR, 16, DuctBlock.FAR, Face.LEFT, Face.RIGHT, WALL, ROOM);
        }
        Direction across = FloorFixtureBlock.across(look.facing());
        if (look.ducts().contains(across)) {
            collar(right, DuctBlock.NEAR, DuctBlock.NEAR, 16, DuctBlock.FAR, DuctBlock.FAR, Face.UP, Face.DOWN, WALL, ROOM);
        }
        if (look.ducts().contains(across.getOpposite())) {
            collar(0, DuctBlock.NEAR, DuctBlock.NEAR, left, DuctBlock.FAR, DuctBlock.FAR, Face.UP, Face.DOWN, WALL, ROOM);
        }
    }

    /** From the box to the first duct. */
    private void collar(double a0, double y0, double f0, double a1, double y1, double f1, Face... sides) {
        place.block(out.flat(), sheet, Grain.ACROSS, 0.95, a0, y0, f0, a1, y1, f1, sides);
    }
}
