package com.reiko.building.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.porch.Posts;
import com.reiko.building.stairs.Railings;
import com.reiko.building.stairs.Railings.End;
import com.reiko.building.stairs.Railings.Kind;
import com.reiko.building.stairs.Railings.Rail;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;

/**
 * A railing: posts, a handrail and what is between it and the floor.
 *
 * @param filling    what is under the handrail
 * @param bottomRail whether that stands on a second rail instead of on the floor or the treads
 * @param slim       whether posts and rails are thin metal bars
 */
public record RailingModel(List<String> textures, Filling filling, boolean bottomRail, boolean slim) implements IUnbakedGeometry<RailingModel> {
    public enum Filling {
        /** Wooden balusters that get thinner from a square foot upwards. */
        TURNED,
        /** Thin iron rods, every other one with a knuckle. */
        IRON,
        /** One pane per block, held by clamps. */
        GLASS
    }

    /** In the inventory: a short level piece, as it stands on the floor. */
    private static final List<Rail> ITEM = List.of(new Rail(Direction.NORTH, Direction.EAST, Kind.LEVEL, false, End.POST, End.POST));

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        return new Baked(context, sprites, this, overrides);
    }

    public static final class Loader implements IGeometryLoader<RailingModel> {
        @Override
        public RailingModel read(JsonObject json, JsonDeserializationContext context) {
            Filling filling = Filling.valueOf(GsonHelper.getAsString(json, "filling").toUpperCase(Locale.ROOT));
            return new RailingModel(BuiltModel.textures(json), filling, GsonHelper.getAsBoolean(json, "bottom_rail", false), GsonHelper.getAsBoolean(json, "slim", false));
        }
    }

    private static final class Baked extends BuiltModel<List<Rail>> {
        private final RailingModel style;

        private Baked(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, RailingModel style, ItemOverrides overrides) {
            super(context, sprites, style.textures, overrides, ITEM);
            this.style = style;
        }

        @Override
        protected List<Rail> lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            return Railings.of(level, pos, state);
        }

        @Override
        protected Quads build(List<Rail> look) {
            Quads out = new Quads();
            for (Rail rail : look) {
                new Mesher(style, rail, this::sprite, out, look == ITEM ? 8 : MIDDLE).build();
            }
            return out;
        }
    }

    /** The middle of a railing, from the edge of the block. */
    private static final double MIDDLE = 1.5;

    /** Everything is measured from the edge inwards, up, and along the railing. */
    private static final class Mesher {
        /** The top of the handrail over the floor, and over the noses of the steps. */
        private static final double TOP = 15;
        private static final double[][] HANDRAIL = {{-0.75, -1.7}, {0.75, -1.7}, {1.15, -1.1}, {1.15, -0.45}, {0.75, 0}, {-0.75, 0}, {-1.15, -0.45}, {-1.15, -1.1}};
        private static final double[][] FLAT_BAR = {{-0.65, -0.7}, {0.65, -0.7}, {0.65, 0}, {-0.65, 0}};
        private static final double[][] BOTTOM_RAIL = {{-0.7, 0}, {0.7, 0}, {0.7, 1}, {-0.7, 1}};
        private static final double[][] ON_WALL = {{-0.55, -1.6}, {0.55, -1.6}, {0.9, -1.1}, {0.9, -0.5}, {0.55, 0}, {-0.55, 0}, {-0.9, -0.5}, {-0.9, -1.1}};
        private static final double POST = 3;
        /** How far a rail goes into the side of a porch post. */
        private static final double INTO = 0.6;

        private final RailingModel style;
        private final Rail rail;
        private final Function<String, TextureAtlasSprite> sprites;
        private final Quads out;
        private final Joinery wood;
        private final double middle;

        private Mesher(RailingModel style, Rail rail, Function<String, TextureAtlasSprite> sprites, Quads out, double middle) {
            this.style = style;
            this.rail = rail;
            this.sprites = sprites;
            this.out = out;
            this.middle = middle;
            wood = new Joinery(rail.side().getOpposite(), rail.along(), out);
        }

        /** Height of the line over the noses of the steps, or of the floor. */
        private double line(double f) {
            return switch (rail.kind()) {
                case LEVEL -> 0;
                case SLOPED -> f - 8;
                case TOP -> Math.min(f - 8, 0);
            };
        }

        /** Height of the floor or the tread below a place. */
        private double floor(double f) {
            return rail.kind() == Kind.LEVEL || f > 8 ? 0 : -8;
        }

        /** The line that a rail follows between two places, raised over the noses. */
        private double[][] path(double from, double to, double raised) {
            boolean bends = rail.kind() == Kind.TOP && from < 8 && to > 8;
            return bends ? new double[][] {{from, line(from) + raised}, {8, raised}, {to, raised}} : new double[][] {{from, line(from) + raised}, {to, line(to) + raised}};
        }

        /** How far the handrail goes on past the block to reach the middle of a post. Less than nothing for a post inside the block. */
        private static double past(End end) {
            return switch (end) {
                case POST, SHARED_POST -> -POST / 2;
                case CORNER, NEXT_POST -> POST / 2;
                case NEAR_COLUMN -> Posts.WIDE - Posts.HALF + INTO;
                case MIDDLE_COLUMN -> 8 - Posts.HALF + INTO;
                case FAR_COLUMN -> 16 - Posts.WIDE - Posts.HALF + INTO;
                default -> 0;
            };
        }

        private static boolean isColumn(End end) {
            return end == End.NEAR_COLUMN || end == End.MIDDLE_COLUMN || end == End.FAR_COLUMN;
        }

        private void build() {
            if (rail.mounted()) {
                onWall();
                return;
            }
            double from = -past(rail.low());
            double to = 16 + past(rail.high());
            if (rail.low() == End.POST) {
                post(POST / 2);
            }
            if (rail.high() == End.POST) {
                post(16 - POST / 2);
            }
            // On the block between two railings around an opening.
            if (rail.low() == End.CORNER) {
                post(-POST / 2);
            }
            if (rail.high() == End.CORNER) {
                post(16 + POST / 2);
            }
            double[][] bar = style.slim ? FLAT_BAR : HANDRAIL;
            wood.rail(sprites.apply("rail"), middle, bar, path(from, to, TOP), false, false);
            if (style.bottomRail) {
                wood.rail(sprites.apply("baluster"), middle, BOTTOM_RAIL, path(from, to, 1), false, false);
            }
            if (style.filling == Filling.GLASS) {
                glass(from > 0 ? POST - 0.3 : isColumn(rail.low()) ? from : 0.15, to < 16 ? 16 - POST + 0.3 : isColumn(rail.high()) ? to : 15.85);
                return;
            }
            // Up to three more on each side, over to a porch post.
            for (int k = -3; k < 7; k++) {
                double f = 2 + 4 * k;
                if (f > from + 1 && f < to - 1) {
                    baluster(f, k);
                }
            }
        }

        private void baluster(double f, int k) {
            TextureAtlasSprite picture = sprites.apply("baluster");
            double bottom = style.bottomRail ? line(f) + 1.8 : floor(f);
            // Into the handrail, which is higher at one side of the baluster than at the other.
            double top = line(f) + TOP - (style.slim ? 0.5 : 1.2);
            if (style.filling == Filling.IRON) {
                wood.rod(picture, middle, f, bottom, top, 0.3, 0.3, false, false);
                if (!style.bottomRail) {
                    wood.rod(picture, middle, f, bottom, bottom + 0.5, 0.65, 0.45, false, true);
                }
                if (k % 2 == 0) {
                    double height = line(f) + 8.5;
                    wood.rod(picture, middle, f, height - 1.1, height, 0.3, 0.75, false, false);
                    wood.rod(picture, middle, f, height, height + 1.1, 0.75, 0.3, false, false);
                }
                return;
            }
            double foot = bottom + (style.bottomRail ? 1.6 : 2.6);
            wood.rod(picture, middle, f, bottom, foot, 0.6, 0.6, false, false);
            wood.rod(picture, middle, f, foot, foot + 0.4, 0.6, 0.35, false, false);
            wood.rod(picture, middle, f, foot + 0.4, foot + 0.9, 0.35, 0.5, false, false);
            wood.rod(picture, middle, f, foot + 0.9, top, 0.5, 0.35, false, false);
        }

        /** Stands on the floor, or on the lower tread at the start of a flight, and ends just over the handrail. */
        private void post(double f) {
            TextureAtlasSprite picture = sprites.apply("post");
            double bottom = floor(f);
            double top = line(f) + TOP + (rail.kind() == Kind.LEVEL ? 1 : 2);
            if (style.slim) {
                wood.rod(picture, middle, f, bottom, bottom + 0.4, 1.4, 1.4, false, true);
                wood.rod(picture, middle, f, bottom + 0.4, top, 0.8, 0.8, false, false);
                wood.rod(picture, middle, f, top, top + 0.4, 1.1, 1.1, true, true);
                return;
            }
            wood.rod(picture, middle, f, bottom, bottom + 3.2, 1.5, 1.5, false, false);
            wood.rod(picture, middle, f, bottom + 3.2, bottom + 3.6, 1.5, 1.2, false, false);
            wood.rod(picture, middle, f, bottom + 3.6, top, 1.2, 1.2, false, false);
            wood.rod(picture, middle, f, top, top + 0.6, 1.2, 1.5, false, false);
            wood.rod(picture, middle, f, top + 0.6, top + 1.1, 1.5, 1.5, false, false);
            wood.rod(picture, middle, f, top + 1.1, top + 1.9, 1.5, 0.5, false, true);
        }

        private void glass(double from, double to) {
            TextureAtlasSprite picture = sprites.apply("glass");
            double[] stops = rail.kind() == Kind.TOP ? new double[] {from, 8, to} : new double[] {from, to};
            for (int i = 0; i + 1 < stops.length; i++) {
                double f0 = stops[i];
                double f1 = stops[i + 1];
                for (Face face : new Face[] {Face.LEFT, Face.RIGHT}) {
                    double a = middle + (face == Face.LEFT ? -0.2 : 0.2);
                    wood.piece(out.glass(), picture, 1, face, wood.strip(a, f0, f1, line(f0) + 2, line(f1) + 2, line(f0) + TOP - 0.6, line(f1) + TOP - 0.6));
                }
            }
            for (double f : new double[] {4, 12}) {
                double height = line(f) + 2.4;
                wood.rod(sprites.apply("post"), middle, f, floor(f), height + 0.8, 0.45, 0.45, false, true);
            }
        }

        /** A handrail on brackets, with room for a hand behind it. */
        private void onWall() {
            double from = rail.low() == End.FREE ? 1 : -past(rail.low());
            double to = rail.high() == End.FREE ? 15 : 16 + past(rail.high());
            double center = middle + 0.7;
            wood.rail(sprites.apply("rail"), center, ON_WALL, path(from, to, TOP), rail.low() == End.FREE, rail.high() == End.FREE);
            TextureAtlasSprite metal = sprites.apply("bracket");
            double height = line(8) + TOP;
            wood.block(out.flat(), metal, Grain.UP, 1, 0, height - 4.2, 7.3, 0.3, height - 2.4, 8.7, Face.values());
            wood.block(out.flat(), metal, Grain.ACROSS, 1, 0.3, height - 3.5, 7.75, center + 0.25, height - 3, 8.25, Face.values());
            wood.block(out.flat(), metal, Grain.UP, 1, center - 0.25, height - 3, 7.75, center + 0.25, height - 1.4, 8.25, Face.values());
        }
    }
}
