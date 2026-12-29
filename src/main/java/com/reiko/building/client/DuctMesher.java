package com.reiko.building.client;

import com.reiko.building.block.DuctBlock;
import com.reiko.building.climate.DuctWork;
import com.reiko.building.climate.VentFinish;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/**
 * Ducts of sheet metal, and the vents in them. Ducts in a frame fit between its studs, and those out in the open are
 * wider. All faces are lit evenly.
 */
final class DuctMesher {
    static final String METAL = "steel";
    static final String HOLLOW = "black_metal";

    /** Where a duct in a frame begins. It ends as far from the other side. */
    static final double SLIM = 5.1;
    /** The raised joints where two pieces meet. */
    private static final double JOINT = 0.55;
    private static final double RAISED = 0.28;

    private final Function<String, TextureAtlasSprite> sprites;
    private final List<BakedQuad> quads;
    /** Directions that are the same for every piece: across is east and along is south. */
    private final Joinery place;

    DuctMesher(Function<String, TextureAtlasSprite> sprites, List<BakedQuad> quads) {
        this.sprites = sprites;
        this.quads = quads;
        place = new Joinery(Direction.EAST, Direction.SOUTH, new Joinery.Quads());
    }

    private static Face face(Direction side) {
        return switch (side) {
            case DOWN -> Face.DOWN;
            case UP -> Face.UP;
            case NORTH -> Face.FRONT;
            case SOUTH -> Face.BACK;
            case WEST -> Face.LEFT;
            case EAST -> Face.RIGHT;
        };
    }

    // ---------------------------------------------------------------- the duct

    /**
     * @param near   where the duct begins, seen from any side of the block
     * @param arms   the sides on which it goes on
     * @param cut    those of them that end at the boards on a frame, or at a grille
     * @param ends   those of them whose ends can be seen from the next block
     */
    void duct(double near, Set<Direction> arms, Set<Direction> cut, Set<Direction> ends) {
        double far = 16 - near;
        Set<Direction> closed = EnumSet.complementOf(arms.isEmpty() ? EnumSet.noneOf(Direction.class) : EnumSet.copyOf(arms));
        // A straight run is one box, and not three.
        Direction.Axis straight = null;
        if (arms.size() == 2) {
            Direction first = arms.iterator().next();
            straight = arms.contains(first.getOpposite()) ? first.getAxis() : null;
        }
        if (straight == null) {
            box(1, near, near, near, far, far, far, closed);
        }
        for (Direction arm : arms) {
            boolean positive = arm.getAxisDirection() == Direction.AxisDirection.POSITIVE;
            boolean shortened = cut.contains(arm);
            double end = shortened ? 14 : 16;
            double from = straight != null ? 8 : far;
            stretch(1, arm.getAxis(), positive ? from : 16 - end, positive ? end : 16 - from, near, 0);
            if (!shortened) {
                stretch(0.93, arm.getAxis(), positive ? 16 - JOINT : 0, positive ? 16 : JOINT, near, RAISED);
                lip(arm, near, positive ? 16 - JOINT : JOINT, arm.getOpposite());
                if (ends.contains(arm)) {
                    box(0.9, near - RAISED, near - RAISED, near - RAISED, far + RAISED, far + RAISED, far + RAISED, arm, positive ? 16 : 0);
                }
            }
        }
    }

    /** The four sides of a stretch along an axis. */
    private void stretch(double light, Direction.Axis axis, double from, double to, double near, double wider) {
        double low = near - wider;
        double high = 16 - low;
        Set<Direction> sides = EnumSet.allOf(Direction.class);
        sides.removeIf(side -> side.getAxis() == axis);
        boolean x = axis == Direction.Axis.X;
        boolean y = axis == Direction.Axis.Y;
        boolean z = axis == Direction.Axis.Z;
        box(light, x ? from : low, y ? from : low, z ? from : low, x ? to : high, y ? to : high, z ? to : high, sides);
    }

    /** The narrow step from a joint down to the duct. The duct itself hides the middle of it. */
    private void lip(Direction arm, double near, double at, Direction toward) {
        double low = near - RAISED;
        double high = 16 - low;
        box(0.8, low, low, low, high, high, high, toward, at);
    }

    /** One side of a box, moved to a place along its own axis. */
    private void box(double light, double x0, double y0, double z0, double x1, double y1, double z1, Direction side, double at) {
        boolean x = side.getAxis() == Direction.Axis.X;
        boolean y = side.getAxis() == Direction.Axis.Y;
        boolean z = side.getAxis() == Direction.Axis.Z;
        box(light, x ? at : x0, y ? at : y0, z ? at : z0, x ? at : x1, y ? at : y1, z ? at : z1, EnumSet.of(side));
    }

    private void box(double light, double x0, double y0, double z0, double x1, double y1, double z1, Set<Direction> sides) {
        for (Direction side : sides) {
            place.block(quads, sprites.apply(METAL), Grain.ACROSS, light, x0, y0, z0, x1, y1, z1, face(side));
        }
    }

    /** Straps up to the ceiling, or an angle iron at each corner down to the floor. */
    void support(Direction.Axis along, boolean hangs) {
        double near = DuctBlock.NEAR;
        double far = DuctBlock.FAR;
        TextureAtlasSprite metal = sprites.apply(METAL);
        Joinery run = along == Direction.Axis.Z ? place : new Joinery(Direction.SOUTH, Direction.EAST, place.out());
        if (hangs) {
            for (double a : new double[] {near - 0.25, far + 0.05}) {
                run.block(quads, metal, Grain.UP, 0.85, a, near - 0.2, 7.5, a + 0.2, 16, 8.5, Face.LEFT, Face.RIGHT, Face.FRONT, Face.BACK, Face.DOWN);
            }
            run.block(quads, metal, Grain.ACROSS, 0.85, near - 0.05, near - 0.2, 7.5, far + 0.05, near - 0.03, 8.5, Face.FRONT, Face.BACK, Face.DOWN);
            return;
        }
        for (double a : new double[] {near + 0.3, far - 0.9}) {
            run.block(quads, metal, Grain.UP, 0.85, a, 0, 7.5, a + 0.6, near, 8.5, Face.LEFT, Face.RIGHT, Face.FRONT, Face.BACK);
            run.block(quads, metal, Grain.ACROSS, 0.85, a - 0.5, 0, 7, a + 1.1, 0.25, 9, Face.LEFT, Face.RIGHT, Face.FRONT, Face.BACK, Face.UP);
        }
    }

    // ---------------------------------------------------------------- vents

    static String picture(VentFinish finish) {
        return switch (finish) {
            case BLACK -> "black_metal";
            case BRASS -> "brass";
            default -> "vinyl";
        };
    }

    /** A vent in one side of a frame. In a floor it lies along the joists. */
    void ventInFrame(Direction side, Direction.Axis joists, VentFinish finish, boolean open) {
        switch (side) {
            case UP -> floorRegister(joists, 16, DuctWork.FLOOR_ALONG, DuctWork.FLOOR_ACROSS, finish, open);
            case DOWN -> diffuser(0, DuctWork.CEILING, finish, open);
            default -> wallRegister(side, 16, DuctWork.WALL_ACROSS, DuctWork.WALL_UP, finish, open);
        }
    }

    /** A vent on a duct in the open, at the end of a short collar. */
    void ventOnDuct(Direction side, VentFinish finish, boolean open) {
        double wide = 4.5;
        boolean positive = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        double face = 8 + DuctBlock.VENT_FACE;
        stretch(0.95, side.getAxis(), positive ? DuctBlock.FAR : 16 - face, positive ? face : DuctBlock.NEAR, DuctBlock.NEAR + 0.4, 0);
        switch (side) {
            case UP -> floorRegister(Direction.Axis.X, face, wide, wide, finish, open);
            case DOWN -> diffuser(16 - face, wide, finish, open);
            default -> wallRegister(side, face, wide, wide, finish, open);
        }
    }

    /** Slats one above the other in a frame, with a lever at the side. Shut, they lie flat on one another. */
    private void wallRegister(Direction side, double face, double wide, double high, VentFinish finish, boolean open) {
        // Out is where the third number grows.
        Joinery wall = new Joinery(side.getCounterClockWise(), side, place.out());
        TextureAtlasSprite metal = sprites.apply(picture(finish));
        TextureAtlasSprite hollow = sprites.apply(HOLLOW);
        double rim = 0.85;
        double front = face + 0.45;
        double back = face + 0.03;
        rim(wall, metal, wide, high, rim, face, front);
        double left = 8 - wide + rim;
        double right = 8 + wide - rim;
        double low = 8 - high + rim;
        double top = 8 + high - rim;
        wall.block(quads, hollow, Grain.ACROSS, 0.55, left, low, back, right, top, back, Face.BACK);
        int slats = (int) Math.round((top - low) / 0.95);
        double pitch = (top - low) / slats;
        for (int k = 0; k < slats; k++) {
            double y = low + k * pitch;
            double tip = open ? pitch * 0.62 : pitch;
            double shade = finish == VentFinish.BLACK ? 1.35 : 1;
            // The upper edge leans into the wall, so the air goes down into the room.
            wall.piece(quads, metal, shade, Face.BACK, wall.at(left, y, front - 0.08, left, 16 - y), wall.at(right, y, front - 0.08, right, 16 - y),
                    wall.at(right, y + tip, back + (open ? 0.05 : 0.22), right, 16 - y - tip), wall.at(left, y + tip, back + (open ? 0.05 : 0.22), left, 16 - y - tip));
        }
        wall.block(quads, metal, Grain.UP, 1, 7.8, low, back, 8.2, top, front - 0.02, Face.LEFT, Face.RIGHT, Face.BACK);
        double lever = open ? 8.55 : 6.85;
        wall.block(quads, metal, Grain.UP, 1, right + 0.18, lever - 0.3, front, right + 0.58, lever + 0.3, front + 0.45, Face.values());
    }

    /** The flat frame around a vent in a wall, and its back for whoever looks through bare studs. */
    private void rim(Joinery wall, TextureAtlasSprite metal, double wide, double high, double rim, double face, double front) {
        double left = 8 - wide;
        double right = 8 + wide;
        double low = 8 - high;
        double top = 8 + high;
        wall.block(quads, metal, Grain.ACROSS, 1, left, low, face, right, top, front, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
        wall.block(quads, metal, Grain.ACROSS, 1, left, top - rim, face, right, top, front, Face.BACK, Face.DOWN);
        wall.block(quads, metal, Grain.ACROSS, 1, left, low, face, right, low + rim, front, Face.BACK, Face.UP);
        wall.block(quads, metal, Grain.UP, 1, left, low + rim, face, left + rim, top - rim, front, Face.BACK, Face.RIGHT);
        wall.block(quads, metal, Grain.UP, 1, right - rim, low + rim, face, right, top - rim, front, Face.BACK, Face.LEFT);
        wall.block(quads, metal, Grain.ACROSS, 0.7, left, low, face + 0.01, right, top, face + 0.01, Face.FRONT);
    }

    /** Low bars across a long opening. */
    private void floorRegister(Direction.Axis along, double floor, double half, double halfAcross, VentFinish finish, boolean open) {
        // The first number runs along the register.
        Joinery flat = along == Direction.Axis.X ? place : new Joinery(Direction.SOUTH, Direction.EAST, place.out());
        TextureAtlasSprite metal = sprites.apply(picture(finish));
        double top = floor + 0.35;
        double rim = 0.7;
        double left = 8 - half;
        double right = 8 + half;
        double front = 8 - halfAcross;
        double back = 8 + halfAcross;
        flat.block(quads, metal, Grain.ACROSS, 1, left, floor, front, right, top, back, Face.LEFT, Face.RIGHT, Face.FRONT, Face.BACK);
        flat.block(quads, metal, Grain.ACROSS, 0.7, left, floor + 0.01, front, right, floor + 0.01, back, Face.DOWN);
        flat.block(quads, metal, Grain.ACROSS, 1, left, floor, front, right, top, front + rim, Face.UP, Face.BACK);
        flat.block(quads, metal, Grain.ACROSS, 1, left, floor, back - rim, right, top, back, Face.UP, Face.FRONT);
        flat.block(quads, metal, Grain.ALONG, 1, left, floor, front + rim, left + rim, top, back - rim, Face.UP, Face.RIGHT);
        flat.block(quads, metal, Grain.ALONG, 1, right - rim, floor, front + rim, right, top, back - rim, Face.UP, Face.LEFT);
        // The damper below the bars is dark while it is open.
        flat.block(quads, sprites.apply(open ? HOLLOW : picture(finish)), Grain.ACROSS, open ? 0.5 : 0.62, left + rim, floor + 0.04, front + rim, right - rim, floor + 0.04, back - rim, Face.UP);
        int bars = (int) Math.round((right - left - 2 * rim) / 1.0);
        double pitch = (right - left - 2 * rim) / bars;
        for (int k = 1; k < bars; k++) {
            double a = left + rim + k * pitch;
            flat.block(quads, metal, Grain.ALONG, 0.96, a - 0.24, floor + 0.04, front + rim, a + 0.24, top - 0.05, back - rim, Face.UP, Face.LEFT, Face.RIGHT);
        }
        flat.block(quads, metal, Grain.ACROSS, 1, left + rim, floor + 0.04, 7.8, right - rim, top - 0.02, 8.2, Face.UP);
    }

    /** Sloping frames, one inside the other, that send the air to all four sides along the ceiling. */
    private void diffuser(double ceiling, double half, VentFinish finish, boolean open) {
        TextureAtlasSprite metal = sprites.apply(picture(finish));
        TextureAtlasSprite hollow = sprites.apply(HOLLOW);
        double low = ceiling - 0.55;
        place.block(quads, metal, Grain.ACROSS, 1, 8 - half, low, 8 - half, 8 + half, ceiling, 8 + half, Face.LEFT, Face.RIGHT, Face.FRONT, Face.BACK);
        place.block(quads, metal, Grain.ACROSS, 0.7, 8 - half, ceiling - 0.01, 8 - half, 8 + half, ceiling - 0.01, 8 + half, Face.UP);
        double rim = 0.75;
        ring(metal, 1.75, Face.DOWN, half, low, half - rim, low);
        double hole = half - rim;
        double above = ceiling - 0.05;
        place.block(quads, metal, Grain.ACROSS, 0.95, 8 - half, low, 8 - hole, 8 - hole, above, 8 + hole, Face.RIGHT);
        place.block(quads, metal, Grain.ACROSS, 0.95, 8 + hole, low, 8 - hole, 8 + half, above, 8 + hole, Face.LEFT);
        place.block(quads, metal, Grain.ACROSS, 0.95, 8 - hole, low, 8 - half, 8 + hole, above, 8 - hole, Face.BACK);
        place.block(quads, metal, Grain.ACROSS, 0.95, 8 - hole, low, 8 + hole, 8 + hole, above, 8 + half, Face.FRONT);
        place.block(quads, open ? hollow : metal, Grain.ACROSS, open ? 0.9 : 1.3, 8 - hole, above, 8 - hole, 8 + hole, above, 8 + hole, Face.DOWN);
        int rings = 3;
        double pitch = (hole - 1.1) / rings;
        for (int k = 0; k < rings; k++) {
            double outer = hole - k * pitch - pitch * (open ? 0.45 : 0.12);
            double inner = hole - (k + 1) * pitch;
            ring(metal, 1.6, Face.DOWN, outer, low - 0.05, inner, ceiling - 0.1);
            // Their backs show to whoever stands to one side.
            ring(metal, 0.72, Face.UP, outer, low - 0.05, inner, ceiling - 0.1);
        }
        place.block(quads, metal, Grain.ACROSS, 1.75, 8 - 1.1, low + 0.1, 8 - 1.1, 8 + 1.1, low + 0.1, 8 + 1.1, Face.DOWN);
    }

    /** Four sloping strips that look down or up, from a square to a smaller one. */
    private void ring(TextureAtlasSprite metal, double light, Face face, double outer, double outerHeight, double inner, double innerHeight) {
        double[][] big = {{8 - outer, 8 - outer}, {8 + outer, 8 - outer}, {8 + outer, 8 + outer}, {8 - outer, 8 + outer}};
        double[][] small = {{8 - inner, 8 - inner}, {8 + inner, 8 - inner}, {8 + inner, 8 + inner}, {8 - inner, 8 + inner}};
        for (int k = 0; k < 4; k++) {
            double[] a = big[k];
            double[] b = big[(k + 1) % 4];
            double[] c = small[(k + 1) % 4];
            double[] d = small[k];
            // Sides that look away from the light of the room are a little darker, so that the frames can be told apart.
            place.piece(quads, metal, light * (k % 2 == 0 ? 1 : 0.9), face, place.at(a[0], outerHeight, a[1], a[0], a[1]), place.at(b[0], outerHeight, b[1], b[0], b[1]),
                    place.at(c[0], innerHeight, c[1], c[0], c[1]), place.at(d[0], innerHeight, d[1], d[0], d[1]));
        }
    }
}
