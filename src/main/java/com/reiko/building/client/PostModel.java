package com.reiko.building.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.reiko.building.block.PostBlock.Kind;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.client.Pottery.Half;
import com.reiko.building.client.Pottery.Ring;
import com.reiko.building.porch.Posts;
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

/** Posts and columns of decks and porches. */
public record PostModel(List<String> textures, Kind kind) implements IUnbakedGeometry<PostModel> {
    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        return new Baked(context, sprites, textures, kind, overrides);
    }

    public static final class Loader implements IGeometryLoader<PostModel> {
        @Override
        public PostModel read(JsonObject json, JsonDeserializationContext context) {
            return new PostModel(BuiltModel.textures(json), Kind.valueOf(GsonHelper.getAsString(json, "kind").toUpperCase(Locale.ROOT)));
        }
    }

    private static final class Baked extends BuiltModel<PostLook> {
        private final Kind kind;

        private Baked(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, List<String> textures, Kind kind, ItemOverrides overrides) {
            super(context, sprites, textures, overrides, PostLook.ITEM);
            this.kind = kind;
        }

        @Override
        protected PostLook lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            return PostLook.of(level, pos, state);
        }

        @Override
        protected Quads build(PostLook look) {
            Quads out = new Quads();
            new Mesher(look, this::sprite, out).build(kind);
            return out;
        }
    }

    /** Everything is measured east, up and south. */
    private static final class Mesher {
        private final PostLook look;
        private final Function<String, TextureAtlasSprite> sprites;
        private final Quads out;
        private final Joinery wood;
        private final double x;
        private final double z;

        private Mesher(PostLook look, Function<String, TextureAtlasSprite> sprites, Quads out) {
            this.look = look;
            this.sprites = sprites;
            this.out = out;
            wood = new Joinery(Direction.EAST, Direction.SOUTH, out);
            x = look.x().at();
            z = look.z().at();
        }

        private void build(Kind kind) {
            switch (kind) {
                case DECK -> deckPost();
                case CEDAR -> cedarPost();
                case SQUARE -> squareColumn();
                case ROUND -> roundColumn();
            }
        }

        private void rod(String picture, double y0, double y1, double half0, double half1, boolean bottom, boolean top) {
            wood.rod(sprites.apply(picture), x, z, y0, y1, half0, half1, bottom, top);
        }

        private Ring ring(double y, double radius) {
            // A round shape is a square whose corners reach to the middle.
            return Ring.of(y, x - radius, z - radius, x + radius, z + radius, radius, radius);
        }

        private Pottery round(String picture) {
            return new Pottery(wood, sprites.apply(picture), out.flat(), 3, Half.WHOLE);
        }

        /** The upper end of a wooden post that carries nothing. */
        private void beveled(String picture, double y0) {
            rod(picture, y0, look.free() ? 15 : look.top(), Posts.HALF, Posts.HALF, y0 > 0, look.head() && !look.free());
            if (look.free()) {
                rod(picture, 15, 16, Posts.HALF, 2, false, true);
            }
        }

        private void deckPost() {
            double foot = 0;
            if (look.foot() && look.ground()) {
                Pottery footing = round("concrete");
                footing.skin(ring(0, 3.5), ring(1.4, 3.5));
                footing.cap(ring(1.4, 3.5), true);
                rod("steel", 1.4, 2, 1.6, 1.6, false, false);
                foot = 2;
            }
            beveled("treated_lumber", foot);
            if (foot > 0) {
                rod("steel", foot - 0.15, foot + 1.4, Posts.HALF + 0.12, Posts.HALF + 0.12, true, true);
            }
        }

        private void cedarPost() {
            beveled("cedar_lumber", look.foot() ? 0.5 : 0);
            if (look.foot()) {
                rod("black_metal", 0, 0.5, 3.4, 3.4, true, true);
                rod("black_metal", 0.5, 2.4, Posts.HALF + 0.15, Posts.HALF + 0.15, false, true);
            }
            for (Direction toward : Direction.Plane.HORIZONTAL) {
                if ((look.braces() >> toward.get2DDataValue() & 1) != 0) {
                    brace(toward);
                }
            }
        }

        /** A slanting piece from the post up to the beam. */
        private void brace(Direction toward) {
            Joinery place = new Joinery(toward.getClockWise(), toward, out);
            TextureAtlasSprite cedar = sprites.apply("cedar_lumber");
            double a = toward.getAxis() == Direction.Axis.X ? z : x;
            a = toward.getClockWise().getAxisDirection() == Direction.AxisDirection.POSITIVE ? a : 16 - a;
            double post = (toward.getAxis() == Direction.Axis.X ? look.x() : look.z()).along(toward) + Posts.HALF;
            double long0 = 7.5;
            double deep = 2.6;
            double top = look.top();
            double a0 = a - 1.1;
            double a1 = a + 1.1;
            // The corners seen from the side: on the post, and under the beam.
            double[][] line = {{post, top - long0 - deep}, {post + long0 + deep, top}, {post + long0, top}, {post, top - long0}};
            for (int side = 0; side < 2; side++) {
                double[][] corners = new double[4][];
                for (int k = 0; k < 4; k++) {
                    double f = line[k][0];
                    double y = line[k][1];
                    corners[k] = place.at(side == 0 ? a0 : a1, y, f, ((f - post) + (y - top)) * 0.7 + 8, ((f - post) - (y - top)) * 0.7);
                }
                place.piece(out.flat(), cedar, 1, side == 0 ? Face.LEFT : Face.RIGHT, corners);
            }
            double length = (long0 + deep) * 1.4;
            place.piece(out.flat(), cedar, 0.85, Face.DOWN, place.at(a0, line[0][1], line[0][0], 0, 0), place.at(a1, line[0][1], line[0][0], 0, 2.2),
                    place.at(a1, line[1][1], line[1][0], length, 2.2), place.at(a0, line[1][1], line[1][0], length, 0));
            place.piece(out.flat(), cedar, 1, Face.UP, place.at(a0, line[3][1], line[3][0], 0, 4), place.at(a1, line[3][1], line[3][0], 0, 6.2),
                    place.at(a1, line[2][1], line[2][0], length, 6.2), place.at(a0, line[2][1], line[2][0], length, 4));
        }

        /** Boxed in, with a foot and head of wider boards and a molding along them. */
        private void squareColumn() {
            double top = look.top();
            double low = 0;
            if (look.foot()) {
                rod("vinyl", 0, 3.6, 3.8, 3.8, true, false);
                rod("vinyl", 3.6, 4.2, 3.8, 3, false, false);
                low = 4.2;
            }
            if (!look.head()) {
                rod("vinyl", low, 16, 2.8, 2.8, false, false);
                return;
            }
            rod("vinyl", low, top - 5.4, 2.8, 2.8, false, false);
            rod("vinyl", top - 5.4, top - 4.8, 3.3, 3.3, true, true);
            rod("vinyl", top - 4.8, top - 2.2, 2.8, 2.8, false, false);
            rod("vinyl", top - 2.2, top - 1.4, 2.8, 3.6, false, false);
            rod("vinyl", top - 1.4, top, 3.7, 3.7, true, true);
        }

        /** Turned, on a square plinth. */
        private void roundColumn() {
            double top = look.top();
            double radius = 2.9;
            Pottery turned = round("vinyl");
            double low = 0;
            if (look.foot()) {
                rod("vinyl", 0, 1.3, 3.8, 3.8, true, true);
                turned.skin(ring(1.3, 3.3), ring(1.8, 3.65), ring(2.4, 3.65), ring(2.9, 3.3), ring(3.2, 3.1), ring(3.8, radius));
                low = 3.8;
            }
            if (!look.head()) {
                turned.skin(ring(low, radius), ring(16, radius));
                return;
            }
            double narrow = 2.6;
            turned.skin(ring(low, radius), ring(top - 4.4, narrow));
            turned.skin(ring(top - 4.4, narrow), ring(top - 4.2, 3), ring(top - 3.8, 3), ring(top - 3.6, narrow));
            turned.skin(ring(top - 3.6, narrow), ring(top - 2.4, narrow), ring(top - 1.8, 3.1), ring(top - 1.3, 3.4));
            rod("vinyl", top - 1.3, top, 3.7, 3.7, true, true);
        }
    }
}
