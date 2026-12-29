package com.reiko.building.client;

import static com.reiko.building.block.FireplaceBlock.BACK;
import static com.reiko.building.block.FireplaceBlock.FLOOR;
import static com.reiko.building.block.FireplaceBlock.JAMB;
import static com.reiko.building.block.FireplaceBlock.OPENING;

import com.reiko.building.block.FireplaceBlock;
import com.reiko.building.block.FloorFixtureBlock;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;

/** The inside of a fireplace, with its grate, logs and flames. Everything is measured across from the left, up, and from the wall into the room. */
final class FireboxMesher {
    private static final Face ROOM = Face.BACK;
    private static final Face WALL = Face.FRONT;
    /** The sides run straight behind the opening and then lean in towards the back. */
    private static final double STRAIGHT = 13;
    private static final double SPLAY = 1.6;
    /** The grate: the height of its bars, and how far they reach. */
    private static final double GRATE = 2.4;
    private static final double GRATE_BACK = 4.4;
    private static final double GRATE_FRONT = 12;
    private static final double THICKNESS = 0.5;
    private static final double RADIUS = 1.55;
    /** Where the logs lie: height and distance from the wall, and how far they are turned, in degrees. */
    private static final double[][] LOGS = {{GRATE + THICKNESS + RADIUS, 6.1, 3}, {GRATE + THICKNESS + RADIUS, 9.8, -4}, {GRATE + THICKNESS + 2.72 * RADIUS, 7.9, 8}, {GRATE + THICKNESS + 4.3 * RADIUS, 7.4, -19}};
    /** The flames, as places across and along from and to, how high they are, and whether they are mirrored. */
    private static final double[][] FLAMES = {{3.2, 6.2, 12.8, 6.2, 9, 0}, {3.8, 9.6, 12.2, 9.6, 7.6, 1}, {4.4, 4.8, 11.6, 11.2, 8.4, 0}, {4.4, 11.2, 11.6, 4.8, 8.4, 1}};

    private final MasonryLook look;
    private final double joint;
    private final Function<String, TextureAtlasSprite> sprites;
    private final Quads out;
    private final Joinery place;
    private final boolean lit;

    /** @param joint how deep the joints of the masonry around it are */
    FireboxMesher(MasonryLook look, double joint, Function<String, TextureAtlasSprite> sprites, Quads out) {
        this.look = look;
        this.joint = joint;
        this.sprites = sprites;
        this.out = out;
        Direction facing = look.state().getValue(FireplaceBlock.FACING);
        place = new Joinery(FloorFixtureBlock.across(facing), facing, out);
        lit = look.state().getValue(FireplaceBlock.LIT) && !look.logs().isEmpty();
    }

    void build() {
        lining();
        grate();
        for (int i = 0; i < look.logs().size() && i < LOGS.length; i++) {
            log(look.logs().get(i), LOGS[i][0], LOGS[i][1], Math.toRadians(LOGS[i][2]));
        }
        if (lit) {
            fire();
        }
    }

    private void lining() {
        boolean left = look.state().getValue(FireplaceBlock.LEFT);
        boolean right = look.state().getValue(FireplaceBlock.RIGHT);
        double a0 = left ? 0 : JAMB;
        double a1 = right ? 16 : 16 - JAMB;
        double back0 = left ? 0 : a0 + SPLAY;
        double back1 = right ? 16 : a1 - SPLAY;
        double front = 16 - joint;
        TextureAtlasSprite brick = sprites.apply(lit ? "firebrick_lit" : "firebrick");
        TextureAtlasSprite soot = sprites.apply("soot");
        double deep = lit ? 1 : 0.62;
        double middle = lit ? 1 : 0.85;
        face(brick, ROOM, corner(back0, FLOOR, BACK, back0, 16 - FLOOR, deep), corner(back1, FLOOR, BACK, back1, 16 - FLOOR, deep), corner(back1, OPENING, BACK, back1, 16 - OPENING, 0.8 * deep),
                corner(back0, OPENING, BACK, back0, 16 - OPENING, 0.8 * deep));
        for (Face face : new Face[] {Face.RIGHT, Face.LEFT}) {
            if (face == Face.RIGHT ? left : right) {
                continue;
            }
            double a = face == Face.RIGHT ? a0 : a1;
            double b = face == Face.RIGHT ? back0 : back1;
            face(brick, face, corner(a, FLOOR, front, front, 16 - FLOOR, 1), corner(a, FLOOR, STRAIGHT, STRAIGHT, 16 - FLOOR, middle), corner(a, OPENING, STRAIGHT, STRAIGHT, 16 - OPENING, middle),
                    corner(a, OPENING, front, front, 16 - OPENING, 1));
            face(brick, face, corner(a, FLOOR, STRAIGHT, STRAIGHT, 16 - FLOOR, middle), corner(b, FLOOR, BACK, BACK, 16 - FLOOR, deep), corner(b, OPENING, BACK, BACK, 16 - OPENING, 0.8 * deep),
                    corner(a, OPENING, STRAIGHT, STRAIGHT, 16 - OPENING, middle));
        }
        // The floor and the way up to the chimney.
        for (Face face : new Face[] {Face.UP, Face.DOWN}) {
            double y = face == Face.UP ? FLOOR : OPENING;
            TextureAtlasSprite sprite = face == Face.UP ? brick : soot;
            face(sprite, face, corner(a0, y, front, a0, front, 1), corner(a1, y, front, a1, front, 1), corner(a1, y, STRAIGHT, a1, STRAIGHT, middle), corner(a0, y, STRAIGHT, a0, STRAIGHT, middle));
            face(sprite, face, corner(a0, y, STRAIGHT, a0, STRAIGHT, middle), corner(a1, y, STRAIGHT, a1, STRAIGHT, middle), corner(back1, y, BACK, back1, BACK, deep), corner(back0, y, BACK, back0, BACK, deep));
        }
    }

    /** A corner with the light at it. */
    private double[] corner(double a, double y, double f, double u, double v, double light) {
        double[] at = place.at(a, y, f, u, v);
        return new double[] {at[0], at[1], at[2], at[3], at[4], light};
    }

    private void face(TextureAtlasSprite sprite, Face face, double[]... corners) {
        place.piece(out.flat(), sprite, 1, face, corners);
    }

    private void grate() {
        TextureAtlasSprite iron = sprites.apply("black_metal");
        for (int i = 0; i < 5; i++) {
            double a = 4.5 + 1.75 * i - THICKNESS / 2;
            place.block(out.flat(), iron, Grain.ALONG, 1, a, GRATE, GRATE_BACK, a + THICKNESS, GRATE + THICKNESS, GRATE_FRONT, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
            // The bars turn up in front, so that no log rolls out.
            place.block(out.flat(), iron, Grain.UP, 1, a, GRATE, GRATE_FRONT, a + THICKNESS, GRATE + 2, GRATE_FRONT + THICKNESS, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN, ROOM, WALL);
        }
        for (double f : new double[] {GRATE_BACK + 0.8, GRATE_FRONT - 1.4}) {
            place.block(out.flat(), iron, Grain.ACROSS, 1, 4, GRATE - THICKNESS, f, 12, GRATE, f + THICKNESS, ROOM, WALL, Face.LEFT, Face.RIGHT, Face.DOWN);
            for (double a : new double[] {4, 12 - THICKNESS}) {
                place.block(out.flat(), iron, Grain.UP, 1, a, FLOOR, f, a + THICKNESS, GRATE - THICKNESS, f + THICKNESS, ROOM, WALL, Face.LEFT, Face.RIGHT);
            }
        }
    }

    /** An eight-sided log across the grate, with the bark and rings of the block that it comes from. */
    private void log(BlockState block, double y, double f, double turn) {
        TextureAtlasSprite bark = picture(block, Direction.NORTH);
        TextureAtlasSprite rings = picture(block, Direction.UP);
        double half = 4.6;
        double cos = Math.cos(turn);
        double sin = Math.sin(turn);
        double[][][] ends = new double[2][8][];
        for (int end = 0; end < 2; end++) {
            double along = end == 0 ? -half : half;
            for (int k = 0; k < 8; k++) {
                double angle = Math.PI / 4 * k + Math.PI / 8;
                double out = RADIUS * Math.cos(angle);
                double up = RADIUS * Math.sin(angle);
                // Seen from its end, a log lies on the grate as a circle. The fire chars it from below.
                double light = lit ? 0.45 + 0.3 * Math.sin(angle) : 1;
                ends[end][k] = corner(8 + along * cos - out * sin, y + up, f + along * sin + out * cos, 8 + 4.2 * Math.cos(angle), 8 + 4.2 * Math.sin(angle), Math.max(light, 0.25));
            }
        }
        for (int k = 0; k < 8; k++) {
            int next = (k + 1) % 8;
            double u = 1.2 * k;
            double[][] corners = {ends[0][k].clone(), ends[1][k].clone(), ends[1][next].clone(), ends[0][next].clone()};
            for (int n = 0; n < 4; n++) {
                corners[n][3] = n < 2 ? u : u + 1.2;
                corners[n][4] = n == 0 || n == 3 ? 0 : 2 * half;
            }
            double angle = Math.PI / 4 * (k + 1);
            double[] middle = {Math.cos(angle), Math.sin(angle)};
            Direction across = place.across();
            Direction along = place.along();
            Polygons.addFacing(out.flat(), corners, bark, 1, -middle[0] * sin * across.getStepX() + middle[0] * cos * along.getStepX(), middle[1],
                    -middle[0] * sin * across.getStepZ() + middle[0] * cos * along.getStepZ());
        }
        place.piece(out.flat(), rings, 1, Face.LEFT, ends[0]);
        place.piece(out.flat(), rings, 1, Face.RIGHT, ends[1]);
    }

    private TextureAtlasSprite picture(BlockState block, Direction side) {
        List<BakedQuad> quads = Minecraft.getInstance().getBlockRenderer().getBlockModel(block).getQuads(block, side, RandomSource.create(42), ModelData.EMPTY, null);
        return quads.isEmpty() ? sprites.apply("log") : quads.getFirst().getSprite();
    }

    /** Embers under the logs, and flames that can be seen from every side. All of it shines by itself. */
    private void fire() {
        List<BakedQuad> glowing = new ArrayList<>();
        bright(glowing, sprites.apply("embers"), new double[][] {place.at(4.2, FLOOR + 0.4, 12.4, 4.2, 12.4), place.at(11.8, FLOOR + 0.4, 12.4, 11.8, 12.4), place.at(11.6, FLOOR + 0.4, BACK + 1, 11.6, 4),
                place.at(4.4, FLOOR + 0.4, BACK + 1, 4.4, 4)}, Direction.UP);
        TextureAtlasSprite flames = sprites.apply("fire");
        // A small fire for one log, and a large one for four.
        double size = 0.7 + 0.1 * Math.min(look.logs().size(), 3);
        double low = GRATE + 0.6;
        for (double[] flame : FLAMES) {
            double high = Math.min(low + flame[4] * size, OPENING - 0.05);
            double left = flame[5] == 0 ? 0 : 16;
            double[][] corners = {place.at(flame[0], low, flame[1], left, 16), place.at(flame[2], low, flame[3], 16 - left, 16), place.at(flame[2], high, flame[3], 16 - left, 0),
                    place.at(flame[0], high, flame[1], left, 0)};
            bright(glowing, flames, corners, null);
            bright(glowing, flames, Polygons.reversed(corners), null);
        }
        out.flat().addAll(PlacedLight.glowing(glowing));
    }

    /** Without the shading that a face would get from the way it looks. */
    private static void bright(List<BakedQuad> quads, TextureAtlasSprite sprite, double[][] corners, Direction toward) {
        double[] normal = Polygons.normal(corners);
        double light = 1 / Polygons.shade(new double[] {normal[0], Math.abs(normal[1]), normal[2]});
        if (toward == null) {
            Polygons.add(quads, corners, sprite, light);
        } else {
            Polygons.addFacing(quads, corners, sprite, light, toward.getStepX(), toward.getStepY(), toward.getStepZ());
        }
    }
}
