package com.reiko.building.client;

import static com.reiko.building.block.RangeHoodBlock.BOTTOM;
import static com.reiko.building.block.RangeHoodBlock.CHIMNEY_DEPTH;
import static com.reiko.building.block.RangeHoodBlock.CHIMNEY_LEFT;
import static com.reiko.building.block.RangeHoodBlock.DEPTH;
import static com.reiko.building.block.RangeHoodBlock.EDGE;
import static com.reiko.building.block.RangeHoodBlock.SLOPE;

import com.reiko.building.block.RangeHoodBlock;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.client.Pottery.Half;
import com.reiko.building.client.Pottery.Ring;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.level.block.state.BlockState;

/** A canopy with a lamp and filters underneath, and a chimney on top. */
final class HoodMesher extends ApplianceMesher {
    private static final double CHIMNEY_RIGHT = 16 - CHIMNEY_LEFT;
    /** The upper part of the chimney slides into the lower one, so it is a little narrower. */
    private static final double SLEEVE = 0.15;
    /** The filters: how far they reach from the left and from the wall, and how deep they lie in the canopy. */
    private static final double FILTER_LEFT = 0.8;
    private static final double FILTER_BACK = 0.8;
    private static final double FILTER_FRONT = 9;
    private static final double FILTER = BOTTOM + 0.5;
    private static final double[] LAMPS_AT = {4, 12};
    private static final double LAMP = 0.85;
    /** The strip with the two buttons. Its picture has both side by side and is finer than the others. */
    private static final double PANEL_LEFT = 5;
    private static final double PANEL_LOW = 7.25;
    private static final double PANEL_HIGH = 8.5;
    private static final double FINER = 16 / (16 - 2 * PANEL_LEFT);

    HoodMesher(ApplianceLook look, Function<String, TextureAtlasSprite> sprites, Quads out) {
        super(look, sprites, out);
    }

    void build() {
        if (look.state().getValue(RangeHoodBlock.CHIMNEY)) {
            chimney(0, SLEEVE);
            return;
        }
        chimney(SLOPE, 0);
        canopy();
        underside();
        buttons();
    }

    private void chimney(double low, double inset) {
        double left = CHIMNEY_LEFT + inset;
        double right = CHIMNEY_RIGHT - inset;
        double front = CHIMNEY_DEPTH - inset;
        place.board(clad, Grain.UP, left, low, 0, right, 16, front, Face.LEFT, Face.RIGHT, ROOM);
        if (look.top()) {
            place.board(clad, Grain.ACROSS, left, 16, 0, right, 16, front, Face.UP);
        }
        if (look.back()) {
            place.board(clad, Grain.UP, left, low, 0, right, 16, 0, WALL);
        }
    }

    private void canopy() {
        place.board(clad, Grain.ACROSS, LEFT_END, BOTTOM, DEPTH, RIGHT_END, EDGE, DEPTH, ROOM);
        if (look.left()) {
            place.board(clad, Grain.ACROSS, LEFT_END, BOTTOM, 0, LEFT_END, EDGE, DEPTH, Face.LEFT);
        }
        if (look.right()) {
            place.board(clad, Grain.ACROSS, RIGHT_END, BOTTOM, 0, RIGHT_END, EDGE, DEPTH, Face.RIGHT);
        }
        double[] low = {LEFT_END, RIGHT_END, 16 - EDGE};
        double[] high = {CHIMNEY_LEFT, CHIMNEY_RIGHT, 16 - SLOPE};
        place.piece(out.flat(), clad, 1, ROOM, place.at(low[0], EDGE, DEPTH, low[0], low[2]), place.at(low[1], EDGE, DEPTH, low[1], low[2]),
                place.at(high[1], SLOPE, CHIMNEY_DEPTH, high[1], high[2]), place.at(high[0], SLOPE, CHIMNEY_DEPTH, high[0], high[2]));
        for (int side = 0; side < 2; side++) {
            place.piece(out.flat(), clad, 1, side == 0 ? Face.LEFT : Face.RIGHT, place.at(low[side], EDGE, 0, 0, low[2]), place.at(low[side], EDGE, DEPTH, DEPTH, low[2]),
                    place.at(high[side], SLOPE, CHIMNEY_DEPTH, CHIMNEY_DEPTH, high[2]), place.at(high[side], SLOPE, 0, 0, high[2]));
        }
        if (look.back()) {
            place.board(clad, Grain.ACROSS, LEFT_END, BOTTOM, 0, RIGHT_END, EDGE, 0, WALL);
            place.piece(out.flat(), clad, 1, WALL, place.at(low[0], EDGE, 0, low[0], low[2]), place.at(low[1], EDGE, 0, low[1], low[2]),
                    place.at(high[1], SLOPE, 0, high[1], high[2]), place.at(high[0], SLOPE, 0, high[0], high[2]));
        }
    }

    private void underside() {
        double right = 16 - FILTER_LEFT;
        for (double[] strip : new double[][] {{LEFT_END, 0, RIGHT_END, FILTER_BACK}, {LEFT_END, FILTER_FRONT, RIGHT_END, DEPTH},
                {LEFT_END, FILTER_BACK, FILTER_LEFT, FILTER_FRONT}, {right, FILTER_BACK, RIGHT_END, FILTER_FRONT}}) {
            place.block(out.flat(), clad, Grain.ACROSS, 1, strip[0], BOTTOM, strip[1], strip[2], BOTTOM, strip[3], Face.DOWN);
        }
        place.block(out.flat(), clad, Grain.ACROSS, 0.8, FILTER_LEFT, BOTTOM, FILTER_BACK, right, FILTER, FILTER_BACK, ROOM);
        place.block(out.flat(), clad, Grain.ACROSS, 0.8, FILTER_LEFT, BOTTOM, FILTER_FRONT, right, FILTER, FILTER_FRONT, WALL);
        place.block(out.flat(), clad, Grain.ACROSS, 0.8, FILTER_LEFT, BOTTOM, FILTER_BACK, FILTER_LEFT, FILTER, FILTER_FRONT, Face.RIGHT);
        place.block(out.flat(), clad, Grain.ACROSS, 0.8, right, BOTTOM, FILTER_BACK, right, FILTER, FILTER_FRONT, Face.LEFT);
        place.block(out.flat(), sprites.apply("hood_filter"), Grain.ACROSS, 1, FILTER_LEFT, FILTER, FILTER_BACK, right, FILTER, FILTER_FRONT, Face.DOWN);

        boolean shines = RangeHoodBlock.shines(look.state());
        double middle = (FILTER_FRONT + DEPTH) / 2;
        // Upside down, so that they turn their tops to the stove.
        UnaryOperator<double[]> hanging = p -> new double[] {p[0], BOTTOM - p[1], middle - p[2]};
        for (double a : LAMPS_AT) {
            Ring rim = Ring.of(0, a - LAMP, -LAMP, a + LAMP, LAMP, LAMP, LAMP);
            Ring glass = rim.at(0.05, -0.2);
            new Pottery(place, sprites.apply("chrome"), out.flat(), 3, Half.WHOLE, hanging).skin(rim, rim.at(0.15, 0), rim.at(0.15, -0.2), glass);
            glow(shines, quads -> new Pottery(place, sprites.apply(shines ? "lamp_on" : "lamp"), quads, 3, Half.WHOLE, hanging).cap(glass, true));
        }
    }

    /** One for the lamp on the left and one for the fan on the right. They light up while they are on. */
    private void buttons() {
        double right = 16 - PANEL_LEFT;
        double front = DEPTH + 0.1;
        place.block(out.flat(), sprites.apply("black_glass"), Grain.ACROSS, 1, PANEL_LEFT, PANEL_LOW, DEPTH, right, PANEL_HIGH, front, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
        BlockState state = look.state();
        boolean powered = state.getValue(RangeHoodBlock.POWERED);
        for (int side = 0; side < 2; side++) {
            boolean on = powered && state.getValue(side == 0 ? RangeHoodBlock.LIT : RangeHoodBlock.FAN);
            double from = side == 0 ? PANEL_LEFT : 8;
            double to = from + 8 - PANEL_LEFT;
            double u0 = (from - PANEL_LEFT) * FINER;
            double u1 = (to - PANEL_LEFT) * FINER;
            double v = (PANEL_HIGH - PANEL_LOW) * FINER;
            glow(on, quads -> place.piece(quads, sprites.apply(on ? "hood_buttons_on" : "hood_buttons"), 1, ROOM, place.at(from, PANEL_LOW, front, u0, v), place.at(to, PANEL_LOW, front, u1, v),
                    place.at(to, PANEL_HIGH, front, u1, 0), place.at(from, PANEL_HIGH, front, u0, 0)));
        }
    }
}
