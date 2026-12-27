package com.reiko.building.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.reiko.building.block.AlcoveBathtubBlock;
import com.reiko.building.block.BathtubBlock;
import com.reiko.building.block.FloorFixtureBlock;
import com.reiko.building.block.ToiletBlock;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.client.Pottery.Half;
import com.reiko.building.client.Pottery.Ring;
import com.reiko.building.layer.TubLayer;
import com.reiko.building.plumbing.Taps;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;

/** The fixtures of a bathroom that stand on the floor. */
public record FixtureModel(List<String> textures, Kind kind) implements IUnbakedGeometry<FixtureModel> {
    public enum Kind {
        PEDESTAL_SINK, TOILET, ALCOVE_BATHTUB, CLAWFOOT_BATHTUB;

        boolean isTub() {
            return this == ALCOVE_BATHTUB || this == CLAWFOOT_BATHTUB;
        }
    }

    /**
     * Everything that decides how a fixture is drawn.
     *
     * @param open    whether the lid is up
     * @param running whether water comes out of the tap or down into the bowl
     * @param right   the right half of a tub
     * @param taps    the half of a tub with the taps
     * @param water   how high the water stands in a tub
     * @param end     whether the outer end of a tub can be seen
     * @param back    whether its back can be seen
     * @param item    in the inventory a tub is whole
     */
    private record Look(Direction facing, boolean open, boolean running, boolean right, boolean taps, int water, TubLayer tile, boolean end, boolean back, boolean item) {
        private static final Look ITEM = new Look(Direction.NORTH, false, false, false, true, 0, TubLayer.NONE, true, true, true);

        private static Look of(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            Direction facing = state.getValue(FloorFixtureBlock.FACING);
            boolean running = is(state, Taps.RUNNING) || is(state, ToiletBlock.FLUSHING);
            if (!(state.getBlock() instanceof BathtubBlock)) {
                return new Look(facing, is(state, ToiletBlock.OPEN), running, false, false, 0, TubLayer.NONE, false, false, false);
            }
            boolean right = state.getValue(BathtubBlock.RIGHT);
            boolean builtIn = state.hasProperty(AlcoveBathtubBlock.TILE);
            Direction outward = right ? FloorFixtureBlock.across(facing) : FloorFixtureBlock.across(facing).getOpposite();
            return new Look(facing, false, running, right, state.getValue(BathtubBlock.TAPS), state.getValue(BathtubBlock.WATER),
                    builtIn ? state.getValue(AlcoveBathtubBlock.TILE) : TubLayer.NONE, builtIn && isSeen(level, pos, outward), builtIn && isSeen(level, pos, facing.getOpposite()), false);
        }

        private static boolean is(BlockState state, BooleanProperty property) {
            return state.hasProperty(property) && state.getValue(property);
        }

        private static boolean isSeen(BlockAndTintGetter level, BlockPos pos, Direction side) {
            BlockPos next = pos.relative(side);
            return !RoofLook.hides(level, next, level.getBlockState(next), side.getOpposite());
        }

        private Look otherHalf() {
            return new Look(facing, open, running, !right, !taps, water, tile, end, back, item);
        }
    }

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        return new Baked(context, sprites, this, overrides);
    }

    public static final class Loader implements IGeometryLoader<FixtureModel> {
        @Override
        public FixtureModel read(JsonObject json, JsonDeserializationContext context) {
            return new FixtureModel(BuiltModel.textures(json), Kind.valueOf(GsonHelper.getAsString(json, "kind").toUpperCase(Locale.ROOT)));
        }
    }

    private static final class Baked extends BuiltModel<Look> {
        private final Kind kind;

        private Baked(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, FixtureModel model, ItemOverrides overrides) {
            super(context, sprites, model.textures, overrides, Look.ITEM);
            this.kind = model.kind;
        }

        @Override
        protected Look lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            return Look.of(level, pos, state);
        }

        @Nullable
        @Override
        protected PlacedLight light(BlockAndTintGetter level, BlockPos pos, Look look) {
            Direction across = FloorFixtureBlock.across(look.facing);
            return kind.isTub() ? LightAcross.of(level, pos, look.right ? across.getOpposite() : across) : null;
        }

        @Override
        protected Quads build(Look look) {
            Quads out = built(look);
            if (!look.item || !kind.isTub()) {
                return out;
            }
            // The halves meet in the middle of the block, so that the icon is centered.
            Quads whole = new Quads();
            Direction across = FloorFixtureBlock.across(look.facing);
            whole.addMoved(out, -8 * across.getStepX(), 0, -8 * across.getStepZ());
            whole.addMoved(built(look.otherHalf()), 8 * across.getStepX(), 0, 8 * across.getStepZ());
            return whole;
        }

        private Quads built(Look look) {
            Quads out = new Quads();
            Mesher mesher = new Mesher(look, this::sprite, out);
            switch (kind) {
                case PEDESTAL_SINK -> mesher.pedestalSink();
                case TOILET -> mesher.toilet();
                case ALCOVE_BATHTUB -> mesher.alcoveTub();
                case CLAWFOOT_BATHTUB -> mesher.clawfootTub();
            }
            return out;
        }
    }

    /** Everything is measured across from the left, up, and from the wall into the room. */
    private static final class Mesher {
        /** The side of a piece that is turned to the room, and the one turned to the wall. */
        private static final Face ROOM = Face.BACK;
        private static final Face WALL = Face.FRONT;

        private final Look look;
        private final Function<String, TextureAtlasSprite> sprites;
        private final Quads out;
        private final Joinery place;
        private final TextureAtlasSprite chrome;

        private Mesher(Look look, Function<String, TextureAtlasSprite> sprites, Quads out) {
            this.look = look;
            this.sprites = sprites;
            this.out = out;
            place = new Joinery(FloorFixtureBlock.across(look.facing), look.facing, out);
            chrome = sprites.apply("chrome");
        }

        private Pottery porcelain(int steps, Half half) {
            return new Pottery(place, sprites.apply("porcelain"), out.flat(), steps, half);
        }

        private void water(Ring ring, Half half) {
            new Pottery(place, sprites.apply("still"), out.glass(), 4, half).cap(ring, true);
        }

        // ---------------------------------------------------------------- sink

        private void pedestalSink() {
            Pottery white = porcelain(6, Half.WHOLE);
            Ring foot = Ring.of(0, 5, 2, 11, 8.4, 2.4, 2.4);
            white.skin(foot, foot.at(1.1, 0), foot.at(1.6, -0.6), foot.at(2.6, -1.1), Ring.of(7, 6.3, 3.2, 9.7, 7.2, 1.5, 1.6), Ring.of(11.4, 5.4, 2.4, 10.6, 8.2, 2.2, 2.4));
            Ring under = Ring.of(11, 4.2, 1.2, 11.8, 8.8, 3.2, 3.4).square(0.5);
            Ring rim = Ring.of(13.9, 1.9, 0, 14.1, 11.2, 4.4, 4.8).square(0.3);
            white.cap(under, false);
            Ring bowl = Ring.of(14.6, 3.2, 3.5, 12.8, 10.3, 4, 3.4);
            white.skin(under, Ring.of(12.3, 2.8, 0.4, 13.2, 10.2, 4, 4.4).square(0.4), rim.at(13.4, 0), rim.at(14.3, 0), rim.at(14.6, -0.3), bowl);
            Ring floor = bowl.at(11.8, -2.6).lit(0.8);
            white.skin(bowl, bowl.at(14.2, -0.25), bowl.at(12.8, -1).lit(0.9), floor);
            white.cap(floor, true);
            Fittings.drain(place, chrome, 8, 6.9, 11.8);
            Fittings.spread(place, chrome, 1.8, 14.6, 3.6, look.running);
            if (look.running) {
                Fittings.stream(place, sprites.apply("water"), 5.4, 11.9, 16.1);
            }
        }

        // ---------------------------------------------------------------- toilet

        private static final double HINGE = 5.9;
        private static final double SEAT = 7.7;

        private void toilet() {
            Pottery white = porcelain(5, Half.WHOLE);
            Ring foot = Ring.of(0, 5.2, 2.6, 10.8, 12.6, 2.4, 3.2).square(0.5);
            Ring rim = Ring.of(7.2, 4, 2, 12, 15, 3.9, 5.6).square(0.2);
            Ring opening = Ring.of(7.7, 5.2, 6.2, 10.8, 13.8, 2.7, 3.7);
            white.skin(foot, foot.at(0.9, 0), foot.at(1.5, -0.45), Ring.of(3.4, 5.5, 2.6, 10.5, 12.4, 2.4, 4).square(0.4), Ring.of(5.4, 4.7, 2.2, 11.3, 14, 3.3, 5).square(0.3),
                    rim.at(6.6, -0.1), rim.at(7.4, 0), rim.at(7.7, -0.3), opening);
            Ring floor = Ring.of(3.6, 6.9, 8.2, 9.1, 11, 1, 1.3).lit(0.6);
            Ring[] bowl = {opening, opening.at(7.2, 0.15).lit(0.9), opening.at(5.6, -0.6).lit(0.8), floor};
            white.skin(bowl);
            white.cap(floor, true);
            water(Ring.between(look.running ? 4.4 : 5.5, bowl).lit(0.9), Half.WHOLE);

            // The seat is a ring that lies on the rim.
            Ring seat = Ring.of(SEAT, 3.7, HINGE, 12.3, 15.4, 4, 5.4).square(0.5);
            Ring hole = opening.at(SEAT + 0.55, -0.1);
            white.skin(seat.at(SEAT + 0.05, 0), seat.at(SEAT + 0.35, 0), seat.at(SEAT + 0.55, -0.25), hole, hole.at(SEAT, 0));
            // The lid turns around its hinge and leans on the tank.
            double angle = Math.toRadians(look.open ? 97 : 0);
            UnaryOperator<double[]> lift = p -> new double[] {p[0], SEAT + 0.7 + (p[1] - SEAT - 0.7) * Math.cos(angle) + (p[2] - HINGE) * Math.sin(angle),
                    HINGE + (p[2] - HINGE) * Math.cos(angle) - (p[1] - SEAT - 0.7) * Math.sin(angle)};
            Pottery cover = new Pottery(place, sprites.apply("porcelain"), out.flat(), 4, Half.WHOLE, lift);
            Ring lid = seat.at(SEAT + 0.65, -0.05);
            cover.cap(lid, false);
            cover.skin(lid, lid.at(SEAT + 0.95, 0), lid.at(SEAT + 1.2, -0.35));
            cover.cap(lid.at(SEAT + 1.2, -0.35), true);
            for (double a : new double[] {5.9, 10.1}) {
                place.block(out.flat(), sprites.apply("porcelain"), Grain.UP, 0.95, a - 0.6, SEAT, HINGE - 0.6, a + 0.6, SEAT + 0.9, HINGE + 0.3, Face.LEFT, Face.RIGHT, Face.UP, WALL, ROOM);
            }

            Ring tank = Ring.of(7.5, 3.2, 0.3, 12.8, 4.7, 0.9, 0.9);
            white.cap(tank, false);
            Ring lip = Ring.of(14.4, 2.3, 0, 13.7, 5.4, 0.9, 0.9);
            white.skin(tank, Ring.of(14.4, 2.7, 0.3, 13.3, 5.1, 0.9, 0.9));
            white.cap(lip, false);
            white.skin(lip, lip.at(15.2, 0), lip.at(15.6, -0.35));
            white.cap(lip.at(15.6, -0.35), true);
            // The lever on the front of the tank.
            double low = look.running ? 11.7 : 12.7;
            place.block(out.flat(), chrome, Grain.UP, 1, 3.7, 12.6, 5, 4.6, 13.5, 5.45, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN, ROOM);
            place.block(out.flat(), chrome, Grain.ACROSS, 1, 3.9, low, 5.45, 6.3, low + 0.55, 5.8, Face.values());
        }

        // ---------------------------------------------------------------- tubs

        /** Rings for the left half. The right one is its mirror image. */
        private Ring[] halves(Ring... rings) {
            Ring[] placed = new Ring[rings.length];
            for (int i = 0; i < rings.length; i++) {
                placed[i] = look.right ? rings[i].mirrored() : rings[i];
            }
            return placed;
        }

        private Half half() {
            return look.right ? Half.RIGHT : Half.LEFT;
        }

        /** A box in the left half, or its mirror image in the right one. */
        private void smooth(TextureAtlasSprite sprite, Grain grain, double a0, double y0, double f0, double a1, double y1, double f1, Face... faces) {
            for (Face face : faces) {
                Face seen = !look.right ? face : face == Face.LEFT ? Face.RIGHT : face == Face.RIGHT ? Face.LEFT : face;
                place.board(sprite, grain, look.right ? 16 - a1 : a0, y0, f0, look.right ? 16 - a0 : a1, y1, f1, seen);
            }
        }

        private void inside(Ring... rings) {
            Ring[] bowl = halves(rings);
            Pottery white = porcelain(5, half());
            white.skin(bowl);
            white.cap(bowl[bowl.length - 1], true);
            if (look.water > 0) {
                double floor = bowl[bowl.length - 1].y();
                water(Ring.between(floor + (bowl[0].y() - 1.2 - floor) * look.water / 4, bowl), half());
            }
        }

        /** The tap end is steep. The other one slopes, to lean back on. */
        private double slope(double steep, double leaning) {
            return look.taps ? steep : leaning;
        }

        private void tap(double from, double base, double floor) {
            if (!look.taps) {
                return;
            }
            Direction along = look.right ? place.across().getOpposite() : place.across();
            Joinery end = new Joinery(FloorFixtureBlock.across(along), along, out);
            Fittings.spread(end, chrome, from, base, 4.4, look.running);
            Fittings.drain(end, chrome, 8, 7.4, floor);
            if (look.running) {
                Fittings.stream(end, sprites.apply("water"), from + 4.4, look.water > 0 ? floor + 1.4 * look.water : floor + 0.1, base + 1.5);
            }
        }

        /** Built in: a front and a rim, white or tiled, with the tub let into it. */
        private void alcoveTub() {
            TextureAtlasSprite face = sprites.apply(look.tile == TubLayer.NONE ? "porcelain" : look.tile.getSerializedName());
            double deck = 9.2;
            double hole = 2.6;
            smooth(face, Grain.ACROSS, 0, deck, 0, 16, deck, hole, Face.UP);
            smooth(face, Grain.ACROSS, 0, deck, 16 - hole, 16, deck, 16, Face.UP);
            smooth(face, Grain.ACROSS, 0, deck, hole, hole, deck, 16 - hole, Face.UP);
            if (look.tile == TubLayer.NONE) {
                // A white front has a lip, and under it a wide sunken panel.
                smooth(face, Grain.ACROSS, 0, 8, 16, 16, deck, 16, ROOM);
                place.block(out.flat(), face, Grain.ACROSS, 1, 0, 8, 15.5, 16, 8, 16, Face.DOWN);
                smooth(face, Grain.ACROSS, 0, 0, 15.5, 16, 1.2, 15.5, ROOM);
                smooth(face, Grain.ACROSS, 0, 7, 15.5, 16, 8, 15.5, ROOM);
                smooth(face, Grain.UP, 0, 1.2, 15.5, 1.6, 7, 15.5, ROOM);
                smooth(face, Grain.ACROSS, 1.6, 1.2, 15.1, 16, 7, 15.1, ROOM);
                place.block(out.flat(), face, Grain.ACROSS, 0.95, look.right ? 0 : 1.6, 1.2, 15.1, look.right ? 14.4 : 16, 1.2, 15.5, Face.UP);
                place.block(out.flat(), face, Grain.ACROSS, 0.95, look.right ? 0 : 1.6, 7, 15.1, look.right ? 14.4 : 16, 7, 15.5, Face.DOWN);
                double edge = look.right ? 14.4 : 1.6;
                place.block(out.flat(), face, Grain.UP, 0.95, edge, 1.2, 15.1, edge, 7, 15.5, look.right ? Face.LEFT : Face.RIGHT);
            } else {
                smooth(face, Grain.ACROSS, 0, 0, 16, 16, deck, 16, ROOM);
            }
            if (look.end) {
                double front = look.tile == TubLayer.NONE ? 15.5 : 16;
                smooth(face, Grain.ACROSS, 0, 0, 0, 0, deck, front, Face.LEFT);
                if (front < 16) {
                    smooth(face, Grain.ACROSS, 0, 8, front, 0, deck, 16, Face.LEFT);
                }
            }
            if (look.back) {
                smooth(face, Grain.ACROSS, 0, 0, 0, 16, deck, 0, WALL);
            }

            Ring rim = Ring.of(deck, 1.6, 1.6, 16, 14.4, 3, 3);
            Ring opening = Ring.of(9.6, 2.9, 2.9, 16, 13.1, 3.6, 3.6);
            porcelain(5, half()).skin(halves(rim, open(rim, 9.4, 0), open(rim, 9.6, -0.2), opening));
            Ring floor = Ring.of(2.6, slope(5, 8.4), 4.8, 16, 11.2, 2.4, 2.4).lit(0.82);
            inside(opening, open(opening, 9.3, -0.2), Ring.of(3.4, slope(3.9, 6.8), 3.8, 16, 12.2, 3.2, 3.2).lit(0.88), floor);
            tap(1, deck, 2.6);
        }

        /** A ring that is wider by that much, except where the tub goes on in the next block. */
        private static Ring open(Ring ring, double y, double wider) {
            Ring moved = ring.at(y, wider);
            return new Ring(y, moved.a0(), moved.f0(), 16, moved.f1(), moved.ra(), moved.rf(), moved.back(), moved.light());
        }

        /** Free on the floor, with a rolled rim and four feet. */
        private void clawfootTub() {
            Ring rim = Ring.of(9.6, 0.7, 0.9, 16, 15.1, 5.6, 5.6);
            Ring bottom = Ring.of(2.2, 5.4, 4.8, 16, 11.2, 3.6, 3);
            Pottery white = porcelain(5, half());
            white.cap(halves(bottom)[0], false);
            Ring opening = open(rim, 10.3, -1.2);
            white.skin(halves(bottom, Ring.of(3, slope(3.6, 4), 3.4, 16, 12.6, 4.2, 4), Ring.of(6, slope(2.2, 2.4), 2.2, 16, 13.8, 5, 5), open(rim, 9.4, -0.8), open(rim, 9.5, -0.2),
                    open(rim, 9.8, 0), open(rim, 10.2, -0.1), open(rim, 10.4, -0.5), opening));
            Ring floor = Ring.of(2.8, slope(5.8, 8.4), 5, 16, 11, 2.6, 2.6).lit(0.82);
            inside(opening, open(opening, 9.9, -0.3), Ring.of(6, slope(3, 4.4), 3, 16, 13, 4.4, 4.4).lit(0.94), Ring.of(3.6, slope(4.4, 6.8), 4, 16, 12, 3.6, 3.6).lit(0.88), floor);
            double a = look.right ? 11.2 : 4.8;
            for (double f : new double[] {4.6, 11.4}) {
                place.rod(chrome, a, f, 0, 0.9, 0.9, 0.75, false, true);
                place.rod(chrome, a, f, 0.9, 2, 0.45, 0.6, false, false);
                place.rod(chrome, a, f, 2, 3.8, 0.6, 1.1, false, true);
            }
            tap(1.3, 10.3, 2.8);
        }
    }
}
