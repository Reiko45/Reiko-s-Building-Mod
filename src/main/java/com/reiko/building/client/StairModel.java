package com.reiko.building.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.reiko.building.block.StairFrameBlock;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.client.StairLook.Beside;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;

/** Stairs: notched stringers, treads and risers on them, a panel underneath, and white boards along the sides. */
public record StairModel(List<String> textures) implements IUnbakedGeometry<StairModel> {
    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        return new Baked(context, sprites, textures, overrides);
    }

    public static final class Loader implements IGeometryLoader<StairModel> {
        @Override
        public StairModel read(JsonObject json, JsonDeserializationContext context) {
            return new StairModel(BuiltModel.textures(json));
        }
    }

    private static final class Baked extends BuiltModel<StairLook> {
        private Baked(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, List<String> textures, ItemOverrides overrides) {
            super(context, sprites, textures, overrides, StairLook.ITEM);
        }

        @Override
        protected StairLook lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            return StairLook.of(level, pos, state);
        }

        @Nullable
        @Override
        protected LightBelow lightBelow(BlockAndTintGetter level, BlockPos pos, StairLook look) {
            return look.resting() ? null : LightBelow.of(level, pos, look.facing());
        }

        @Override
        protected Quads build(StairLook look) {
            return new Mesher(look, this::sprite).build();
        }

        @Override
        protected TextureAtlasSprite particle(@Nullable StairLook look) {
            return look == null || !look.hasSteps() ? super.particle(look) : sprite(Finish.of(look).tread);
        }
    }

    /**
     * How a step is finished.
     *
     * @param tread  picture on the treads
     * @param riser  picture on the risers
     * @param nose   how far a tread sticks out past the riser
     * @param round  how much its front edge is rounded off
     * @param past   how far it sticks out over an open side
     * @param edging a metal strip along its front edge
     */
    private record Finish(String tread, String riser, double nose, double round, double past, boolean edging) {
        static Finish of(StairLook look) {
            return switch (look.steps()) {
                case NONE, SUBFLOOR -> new Finish("subfloor", "subfloor", 0, 0, 0, false);
                case OAK_HARDWOOD -> new Finish("oak_tread", "vinyl", 1, 0.3, 0.5, false);
                case WALNUT_HARDWOOD -> new Finish("walnut_tread", "vinyl", 1, 0.3, 0.5, false);
                case GRAY_CARPET, BEIGE_CARPET -> new Finish(look.steps().getSerializedName(), look.steps().getSerializedName(), 0.8, 0.55, 0, false);
                case TREATED_DECKING, CEDAR_DECKING, COMPOSITE_DECKING -> new Finish(look.steps().getSerializedName(), Decking.lumber(look.steps()), 0.8, 0.2, 0.5, false);
                case CERAMIC_TILE, MARBLE_TILE -> new Finish(look.steps().getSerializedName(), look.steps().getSerializedName(), 0, 0, 0, true);
            };
        }
    }

    /** Everything is measured looking up the stairs: across from the left, up, and along the way they rise. */
    private static final class Mesher {
        /** Thickness of a tread. */
        private static final double TREAD = 1.2;
        /** Thickness of a riser. */
        private static final double RISER = 0.6;
        /** How far below the line of the steps the stringers go, and the panel under them. */
        private static final double BARE = StairFrameBlock.DEPTH - 1;
        private static final double CLOSED = StairFrameBlock.DEPTH;
        /** Thickness of the board along a wall, and how far it stands up over the noses. */
        private static final double SKIRT = 0.5;
        private static final double OVER = 2.5;
        /** The top of a baseboard on the floor above. */
        private static final double BASEBOARD = 20;

        private final StairLook look;
        private final Function<String, TextureAtlasSprite> sprites;
        private final Finish finish;
        private final Joinery wood;
        private final Quads out = new Quads();
        /** For what can only be seen from under the stairs. */
        private final List<BakedQuad> under;
        private final double shade;
        private final double depth;
        private final String frame;
        /** The parts that finished stairs hide. */
        private final String rough;

        private Mesher(StairLook look, Function<String, TextureAtlasSprite> sprites) {
            this.look = look;
            this.sprites = sprites;
            finish = Finish.of(look);
            wood = new Joinery(look.facing().getClockWise(), look.facing(), out);
            // On top of a solid block there is no space below to take the light from.
            under = look.resting() ? out.flat() : out.below();
            shade = look.resting() ? 0.75 : 1;
            depth = look.isClosedBelow() ? CLOSED : BARE;
            frame = look.steps().isDecking() ? Decking.lumber(look.steps()) : look.isFinished() ? "vinyl" : "lumber";
            rough = look.steps().isDecking() ? frame : "lumber";
        }

        private TextureAtlasSprite sprite(String name) {
            return sprites.apply(name);
        }

        private Quads build() {
            stringer(0, look.left().stairs() ? 1 : 2, look.left().isOpen(), true);
            stringer(7, 9, true, true);
            stringer(look.right().stairs() ? 15 : 14, 16, true, look.right().isOpen());
            if (look.hasSteps()) {
                step(0);
                step(8);
            }
            if (look.isClosedBelow()) {
                underside();
            }
            if (look.isFinished()) {
                skirt(look.left(), 0, SKIRT, Face.RIGHT);
                skirt(look.right(), 16, 16 - SKIRT, Face.LEFT);
            }
            return out;
        }

        /** The bottom of the stringers at a distance along the stairs. */
        private double bottom(double f) {
            return look.resting() ? Math.max(0, f - depth) : f - depth;
        }

        /** A notched board between two places across the stairs. Its left and right side may be hidden. */
        private void stringer(double a0, double a1, boolean left, boolean right) {
            // Closed on both sides, only what lies on the outside of the stairs can be seen.
            boolean open = !look.hasSteps() || !look.isClosedBelow();
            double lowest = look.resting() ? 0 : -16;
            // From the front: under the last tread of the block before, under the lower tread, and under the upper one.
            double[][] parts = {{0, RISER, -TREAD}, {RISER, 8 + RISER, 8 - TREAD}, {8 + RISER, 16, 16 - TREAD}};
            for (double[] part : parts) {
                double front = part[0];
                double top = part[2];
                if (top <= lowest) {
                    continue;
                }
                for (double from = front; from < part[1]; ) {
                    double to = from < depth && depth < part[1] ? depth : part[1];
                    if (left && a0 == 0) {
                        outside(Face.LEFT, 0, from, to, top);
                    } else if (left && open) {
                        inside(Face.LEFT, a0, from, to, top);
                    }
                    if (right && a1 == 16) {
                        outside(Face.RIGHT, 16, from, to, top);
                    } else if (right && open) {
                        inside(Face.RIGHT, a1, from, to, top);
                    }
                    if (!look.isClosedBelow() && to - depth > lowest) {
                        slope(a0, a1, from, to, sprite(frame));
                    }
                    from = to;
                }
                if (!look.hasSteps()) {
                    wood.block(out.flat(), sprite("lumber"), Grain.ALONG, 1, a0, top, front, a1, top, part[1], Face.UP);
                    if (top > 0) {
                        wood.block(out.flat(), sprite("lumber"), Grain.UP, 1, a0, Math.max(top - 8, lowest), front, a1, top, front, Face.FRONT);
                    }
                }
            }
            if (look.ends() && !look.isClosedBelow()) {
                wood.board(sprite(frame), Grain.UP, a0, bottom(16), 16, a1, 16 - TREAD, 16, Face.BACK);
            }
            if (look.first() && !look.resting() && !look.isClosedBelow()) {
                wood.block(out.flat(), sprite(frame), Grain.UP, 1, a0, bottom(0), 0, a1, look.hasSteps() ? 0 : -TREAD, 0, Face.FRONT);
            }
        }

        private void inside(Face toward, double a, double from, double to, double top) {
            wood.piece(look.hasSteps() ? under : out.flat(), sprite(rough), look.hasSteps() ? shade : 0.9, toward,
                    diagonal(a, from, to, bottom(from), bottom(to), top));
        }

        /** The outer side of the stairs has smooth lighting, except for what hangs down out of the block. */
        private void outside(Face toward, double a, double from, double to, double top) {
            double low0 = bottom(from);
            double low1 = bottom(to);
            if (top > 0) {
                wood.smooth(sprite(frame), toward, diagonal(a, from, to, Math.max(0, low0), Math.max(0, low1), top));
            }
            if (low0 < 0) {
                double cut = Math.min(0, top);
                double[][] corners = diagonal(a, from, to, low0, Math.min(cut, low1), cut);
                if ((toward == Face.LEFT ? look.left() : look.right()).ground()) {
                    // As dark near the ground as the game makes the block below it.
                    for (int k = 0; k < corners.length; k++) {
                        corners[k] = Arrays.copyOf(corners[k], 6);
                        corners[k][5] = 1 + corners[k][1] / 16 * 0.4;
                    }
                }
                wood.piece(out.flat(), sprite(frame), 1, toward, corners);
            }
        }

        /** An upright face whose grain runs up the stairs, as it does on a board that was cut into steps. */
        private double[][] diagonal(double a, double f0, double f1, double low0, double low1, double top) {
            double[][] corners = {{f0, low0}, {f1, low1}, {f1, top}, {f0, top}};
            double[][] placed = new double[4][];
            for (int k = 0; k < 4; k++) {
                double f = corners[k][0];
                double y = corners[k][1];
                placed[k] = wood.at(a, y, f, 3 + (f + y) * 0.42, 5 - (y - f) * 0.42);
            }
            return placed;
        }

        /** A strip of the sloped underside. */
        private void slope(double a0, double a1, double from, double to, TextureAtlasSprite picture) {
            wood.piece(under, picture, shade, Face.DOWN, wood.at(a0, from - depth, from, a0, from), wood.at(a1, from - depth, from, a1, from),
                    wood.at(a1, to - depth, to, a1, to), wood.at(a0, to - depth, to, a0, to));
        }

        private void step(double k) {
            TextureAtlasSprite tread = sprite(finish.tread);
            TextureAtlasSprite riser = sprite(finish.riser);
            String rear = look.steps().isDecking() ? finish.riser : "subfloor";
            double top = k + 8;
            double bottom = top - TREAD;
            double nose = k - finish.nose;
            double back = k == 0 ? 8 + RISER : 16;
            boolean leftEnd = !look.left().wall() && !look.left().treads();
            boolean rightEnd = !look.right().wall() && !look.right().treads();
            double a0 = look.left().clear() ? -finish.past : 0;
            double a1 = look.right().clear() ? 16 + finish.past : 16;

            // Smooth lighting turns black where a face reaches out of its block, so what sticks out is lit evenly.
            if (look.steps().isDecking()) {
                // Two boards to a tread, with the joint between them. Their edges have no joints.
                wood.smooth(tread, Face.UP, boards(0, 16, k, back, top, nose));
                wood.piece(out.flat(), tread, 1, Face.UP, boards(a0, a1, nose + finish.round, k, top, nose));
                tread = riser;
            } else {
                wood.board(tread, Grain.ACROSS, 0, bottom, k, 16, top, back, Face.UP);
                wood.block(out.flat(), tread, Grain.ACROSS, 1, a0, bottom, nose + finish.round, a1, top, k, Face.UP);
            }
            wood.block(out.flat(), tread, Grain.ALONG, 1, a0, bottom, k, 0, top, back, Face.UP);
            wood.block(out.flat(), tread, Grain.ALONG, 1, 16, bottom, k, a1, top, back, Face.UP);
            if (finish.round > 0) {
                wood.piece(out.flat(), tread, 1, Face.UP, wood.at(a0, top - finish.round, nose, a0, nose + 8), wood.at(a1, top - finish.round, nose, a1, nose + 8),
                        wood.at(a1, top, nose + finish.round, a1, nose + 8.5), wood.at(a0, top, nose + finish.round, a0, nose + 8.5));
            }
            wood.block(out.flat(), finish.edging ? sprite("steel") : tread, Grain.ACROSS, 1, a0, bottom, nose, a1, top - finish.round, nose, Face.FRONT);
            wood.block(out.flat(), tread, Grain.ACROSS, 1, a0, bottom, nose, a1, bottom, k, Face.DOWN);
            if (finish.edging) {
                wood.block(out.flat(), sprite("steel"), Grain.ACROSS, 1, a0, top + 0.03, nose, a1, top + 0.03, nose + 0.4, Face.UP);
            }
            if (leftEnd) {
                end(Face.LEFT, a0, 0, k, back);
            }
            if (rightEnd) {
                end(Face.RIGHT, a1, 16, k, back);
            }
            if (finish.past > 0) {
                // What sticks out over an open side has an underside and a back of its own.
                if (look.left().clear()) {
                    wood.block(out.flat(), tread, Grain.ALONG, 1, a0, bottom, k, 0, bottom, back, Face.DOWN);
                    wood.block(out.flat(), tread, Grain.ACROSS, 1, a0, bottom, back, 0, top, back, Face.BACK);
                }
                if (look.right().clear()) {
                    wood.block(out.flat(), tread, Grain.ALONG, 1, 16, bottom, k, a1, bottom, back, Face.DOWN);
                    wood.block(out.flat(), tread, Grain.ACROSS, 1, 16, bottom, back, a1, top, back, Face.BACK);
                }
                // A small molding under the nose.
                wood.piece(out.flat(), riser, 1, Face.FRONT, wood.at(0, bottom - 0.6, k, 0, 1), wood.at(16, bottom - 0.6, k, 16, 1),
                        wood.at(16, bottom, k - 0.45, 16, 0), wood.at(0, bottom, k - 0.45, 0, 0));
            }
            wood.board(riser, Grain.ACROSS, 0, k, k, 16, bottom, k, Face.FRONT);
            if (k > 0 && look.ends()) {
                wood.board(sprite(look.isFinished() ? "vinyl" : rear), Grain.ACROSS, 0, bottom, 16, 16, top, 16, Face.BACK);
            }
            if (!look.isClosedBelow()) {
                // The riser goes down past the back of the tread below it.
                double foot = k > 0 ? k - TREAD : look.resting() ? 0 : -TREAD;
                wood.block(under, sprite(rear), Grain.ACROSS, shade, 0, foot, k, 16, bottom, k + RISER, Face.BACK);
                if (k == 0 && !look.resting()) {
                    wood.block(under, sprite(rear), Grain.ACROSS, shade, 0, foot, k, 16, foot, k + RISER, Face.DOWN);
                }
                wood.block(under, sprite(rear), Grain.ACROSS, shade, 0, bottom, k + RISER, 16, bottom, back, Face.DOWN);
            }
        }

        /** The top of the boards from one place along the stairs to another, with the first joint a board's width from the nose. */
        private double[][] boards(double a0, double a1, double from, double to, double top, double nose) {
            return new double[][] {wood.at(a0, top, from, a0, from - nose), wood.at(a1, top, from, a1, from - nose), wood.at(a1, top, to, a1, to - nose), wood.at(a0, top, to, a0, to - nose)};
        }

        /** The end of a tread and of the riser under it. */
        private void end(Face toward, double a, double side, double k, double back) {
            TextureAtlasSprite tread = sprite(look.steps().isDecking() ? finish.riser : finish.tread);
            TextureAtlasSprite riser = sprite(finish.riser);
            double top = k + 8;
            double bottom = top - TREAD;
            double nose = k - finish.nose;
            wood.block(out.flat(), tread, Grain.ALONG, 1, a, bottom, nose + finish.round, a, top, back, toward);
            if (finish.round > 0) {
                wood.piece(out.flat(), tread, 1, toward, wood.at(a, bottom, nose, 0, 16 - bottom), wood.at(a, bottom, nose + finish.round, 1, 16 - bottom),
                        wood.at(a, top, nose + finish.round, 1, 16 - top), wood.at(a, top - finish.round, nose, 0, 16 - top));
            }
            wood.board(riser, Grain.UP, side, k, k, side, bottom, k + RISER, toward);
            if (k == 0 && !look.resting()) {
                // Down past the end of the tread in the block before this one.
                wood.block(out.flat(), look.first() ? sprite(frame) : riser, Grain.UP, 1, side, -TREAD, 0, side, 0, RISER, toward);
            }
        }

        private void underside() {
            TextureAtlasSprite picture = sprite(look.underside().getSerializedName());
            if (!look.resting()) {
                slope(0, 16, 0, 8, picture);
                if (look.first()) {
                    wood.block(out.flat(), sprite(frame), Grain.ACROSS, 1, 0, -depth, 0, 16, 0, 0, Face.FRONT);
                }
            }
            slope(0, 16, 8, 16, picture);
            if (look.ends()) {
                wood.board(sprite(frame), Grain.ACROSS, 0, bottom(16), 16, 16, 16 - TREAD, 16, Face.BACK);
            }
        }

        /** The painted board along a wall, which follows the steps the way a baseboard follows a floor. */
        private void skirt(Beside beside, double wall, double face, Face toward) {
            if (!beside.wall()) {
                return;
            }
            TextureAtlasSprite paint = sprite("vinyl");
            double end = beside.tallWall() ? 99 : 16;
            // The line over the noses, and level from the top step on.
            double level = look.last() ? BASEBOARD - 8 - OVER : 16;
            double[] stops = {0, Math.min(end, 16) - 8 - OVER, 8, level, 16};
            Arrays.sort(stops);
            for (int i = 0; i + 1 < stops.length; i++) {
                double from = stops[i];
                double to = stops[i + 1];
                if (to - from < 1e-3 || from >= 16) {
                    continue;
                }
                double floor = from < 8 - 1e-3 ? 8 : 16;
                double high0 = Math.min(end, Math.min(from, level) + 8 + OVER);
                double high1 = Math.min(end, Math.min(to, level) + 8 + OVER);
                if (high1 <= floor + 1e-3) {
                    continue;
                }
                wood.piece(out.flat(), paint, 1, toward, wood.strip(face, from, to, floor, floor, high0, high1));
                wood.piece(out.flat(), paint, 1, Face.UP, wood.at(wall, high0, from, 0, from), wood.at(face, high0, from, 1, from),
                        wood.at(face, high1, to, 1, to), wood.at(wall, high1, to, 0, to));
            }
            if (look.first()) {
                wood.block(out.flat(), paint, Grain.UP, 1, Math.min(wall, face), 8, 0, Math.max(wall, face), 8 + OVER, 0, Face.FRONT);
            }
            if (look.last()) {
                wood.block(out.flat(), paint, Grain.UP, 1, Math.min(wall, face), 16, 16, Math.max(wall, face), Math.min(end, level + 8 + OVER), 16, Face.BACK);
            }
        }
    }
}
