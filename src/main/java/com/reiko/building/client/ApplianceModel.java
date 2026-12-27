package com.reiko.building.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.reiko.building.block.ApplianceBlock;
import com.reiko.building.block.FloorFixtureBlock;
import com.reiko.building.block.FridgeBlock;
import com.reiko.building.block.StoveBlock;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.client.Pottery.Half;
import com.reiko.building.client.Pottery.Ring;
import com.reiko.building.layer.ApplianceFinish;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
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

/** The stove, the fridge and the pans on the stove. What changes while the stove is in use is up to StoveRenderer. */
public record ApplianceModel(List<String> textures, Kind kind) implements IUnbakedGeometry<ApplianceModel> {
    public enum Kind {
        STOVE, FRIDGE,
        /** In the middle of the block, on its floor. */
        FRYING_PAN
    }

    /**
     * Everything that decides how an appliance is drawn.
     *
     * @param lit    whether the oven is hot
     * @param open   whether the oven or the doors of the fridge are open
     * @param drawer whether the drawer of the freezer is open
     * @param upper  the upper half of a fridge
     * @param left   whether its left side can be seen, from the front
     * @param right  the same for its right side
     * @param back   the same for its back
     * @param item   in the inventory a fridge is whole
     */
    private record Look(Direction facing, ApplianceFinish finish, boolean powered, boolean lit, boolean open, boolean drawer, boolean upper,
                        boolean left, boolean right, boolean back, boolean item) {
        private static final Look ITEM = new Look(Direction.NORTH, ApplianceFinish.STAINLESS, false, false, false, false, false, true, true, true, true);

        private static Look of(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            Direction facing = state.getValue(ApplianceBlock.FACING);
            Direction right = FloorFixtureBlock.across(facing);
            boolean open = state.getValue(ApplianceBlock.OPEN);
            boolean drawer = false;
            boolean upper = false;
            if (state.getBlock() instanceof FridgeBlock) {
                upper = FridgeBlock.isUpper(state);
                BlockState other = level.getBlockState(upper ? pos.below() : pos.above());
                boolean otherOpen = other.is(state.getBlock()) && other.getValue(ApplianceBlock.OPEN);
                drawer = upper ? otherOpen : open;
                open = upper ? open : otherOpen;
            }
            return new Look(facing, state.getValue(ApplianceBlock.FINISH), state.getValue(ApplianceBlock.POWERED), state.hasProperty(StoveBlock.LIT) && state.getValue(StoveBlock.LIT),
                    open, drawer, upper, isSeen(level, pos, right.getOpposite()), isSeen(level, pos, right), isSeen(level, pos, facing.getOpposite()), false);
        }

        private static boolean isSeen(BlockAndTintGetter level, BlockPos pos, Direction side) {
            BlockPos next = pos.relative(side);
            return !RoofLook.hides(level, next, level.getBlockState(next), side.getOpposite());
        }

        private Look otherHalf() {
            return new Look(facing, finish, powered, lit, open, drawer, !upper, left, right, back, item);
        }
    }

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        return new Baked(context, sprites, this, overrides);
    }

    public static final class Loader implements IGeometryLoader<ApplianceModel> {
        @Override
        public ApplianceModel read(JsonObject json, JsonDeserializationContext context) {
            return new ApplianceModel(BuiltModel.textures(json), Kind.valueOf(GsonHelper.getAsString(json, "kind").toUpperCase(Locale.ROOT)));
        }
    }

    private static String clad(ApplianceFinish finish) {
        return finish == ApplianceFinish.STAINLESS ? "stainless" : finish.getSerializedName();
    }

    private static final class Baked extends BuiltModel<Look> {
        private final Kind kind;

        private Baked(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, ApplianceModel model, ItemOverrides overrides) {
            super(context, sprites, model.textures, overrides, Look.ITEM);
            this.kind = model.kind;
        }

        @Override
        protected Look lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            return Look.of(level, pos, state);
        }

        /** Both halves of a fridge get the light of the brighter one. */
        @Nullable
        @Override
        protected PlacedLight light(BlockAndTintGetter level, BlockPos pos, Look look) {
            if (kind != Kind.FRIDGE) {
                return null;
            }
            int own = LevelRenderer.getLightColor(level, pos);
            int both = PlacedLight.brightest(own, LevelRenderer.getLightColor(level, look.upper ? pos.below() : pos.above()));
            return both == own ? null : (x, z) -> both;
        }

        @Override
        protected Quads build(Look look) {
            if (!look.item || kind != Kind.FRIDGE) {
                return built(look);
            }
            Quads whole = new Quads();
            whole.addMoved(built(look), 0, -8, 0);
            whole.addMoved(built(look.otherHalf()), 0, 8, 0);
            return whole;
        }

        private Quads built(Look look) {
            Quads out = new Quads();
            switch (kind) {
                case STOVE -> new StoveMesher(look, this::sprite, out).build();
                case FRIDGE -> new FridgeMesher(look, this::sprite, out).build();
                case FRYING_PAN -> new Mesher(look, this::sprite, out).fryingPan();
            }
            return out;
        }

        @Override
        protected TextureAtlasSprite particle(@Nullable Look look) {
            return look == null ? super.particle(null) : sprite(clad(look.finish));
        }
    }

    /** Everything is measured across from the left, up, and from the wall into the room. */
    private static class Mesher {
        /** The side of a piece that is turned to the room, and the one turned to the wall. */
        static final Face ROOM = Face.BACK;
        static final Face WALL = Face.FRONT;
        /** The sides stay a hair inside, or they would flicker against what stands beside them. */
        static final double LEFT_END = 0.03;
        static final double RIGHT_END = 16 - LEFT_END;

        final Look look;
        final Function<String, TextureAtlasSprite> sprites;
        final Quads out;
        final Joinery place;
        final TextureAtlasSprite clad;
        final TextureAtlasSprite metal;
        final TextureAtlasSprite dark;

        private Mesher(Look look, Function<String, TextureAtlasSprite> sprites, Quads out) {
            this.look = look;
            this.sprites = sprites;
            this.out = out;
            place = facing(look.facing);
            clad = sprites.apply(clad(look.finish));
            metal = sprites.apply(switch (look.finish) {
                case STAINLESS, WHITE_PAINT, GRAY_PAINT, CHARCOAL_PAINT -> "chrome";
                case TERRACOTTA_PAINT -> "black_metal";
                case CREAM_PAINT, SAGE_PAINT, NAVY_PAINT, BLUSH_PAINT -> "brass";
            });
            dark = sprites.apply("black_metal");
        }

        Joinery facing(Direction direction) {
            return new Joinery(FloorFixtureBlock.across(direction), direction, out);
        }

        /** Where faces go that shine by themselves, if they do. */
        void lit(boolean glows, Consumer<List<BakedQuad>> work) {
            if (!glows) {
                work.accept(out.flat());
                return;
            }
            List<BakedQuad> quads = new ArrayList<>();
            work.accept(quads);
            out.flat().addAll(PlacedLight.glowing(quads));
        }

        private void fryingPan() {
            Pottery iron = new Pottery(place, dark, out.flat(), 3, Half.WHOLE);
            Ring bottom = Ring.of(0, 5.8, 5.8, 10.2, 10.2, 2.2, 2.2);
            Ring rim = bottom.at(1.2, 0.55);
            Ring floor = bottom.at(0.3, -0.05).lit(0.75);
            iron.skin(bottom, rim, rim.at(1.2, -0.3), floor);
            iron.cap(floor, true);
            place.block(out.flat(), dark, Grain.ALONG, 1, 7.6, 0.8, 10.6, 8.4, 1.15, 14, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN, ROOM);
        }
    }

    private static final class StoveMesher extends Mesher {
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

        private StoveMesher(Look look, Function<String, TextureAtlasSprite> sprites, Quads out) {
            super(look, sprites, out);
        }

        private void build() {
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
            TextureAtlasSprite inside = sprites.apply(look.lit() ? "oven_hot" : "oven_inside");
            double light = look.lit() ? 1.25 : look.open() ? 0.8 : 0.5;
            lit(look.lit(), quads -> {
                place.block(quads, inside, Grain.ACROSS, light, OVEN_LEFT, OVEN_FLOOR, OVEN_BACK, OVEN_RIGHT, OVEN_TOP, OVEN_BACK, ROOM);
                place.block(quads, inside, Grain.ACROSS, light, OVEN_LEFT, OVEN_FLOOR, OVEN_BACK, OVEN_LEFT, OVEN_TOP, BOX, Face.RIGHT);
                place.block(quads, inside, Grain.ACROSS, light, OVEN_RIGHT, OVEN_FLOOR, OVEN_BACK, OVEN_RIGHT, OVEN_TOP, BOX, Face.LEFT);
                place.block(quads, inside, Grain.ACROSS, light, OVEN_LEFT, OVEN_FLOOR, OVEN_BACK, OVEN_RIGHT, OVEN_FLOOR, BOX, Face.UP);
                place.block(quads, inside, Grain.ACROSS, light, OVEN_LEFT, OVEN_TOP, OVEN_BACK, OVEN_RIGHT, OVEN_TOP, BOX, Face.DOWN);
                for (double y : StoveRenderer.RACKS) {
                    place.block(quads, sprites.apply("oven_rack"), Grain.ACROSS, look.lit() ? 1 : light, OVEN_LEFT, y, OVEN_BACK, OVEN_RIGHT, y, BOX - 0.4, Face.UP, Face.DOWN);
                }
                if (look.lit()) {
                    place.block(quads, sprites.apply("oven_element"), Grain.ACROSS, 2, OVEN_LEFT, OVEN_FLOOR + 0.3, OVEN_BACK, OVEN_RIGHT, OVEN_FLOOR + 0.3, BOX, Face.UP);
                }
            });
        }

        /** A door with a window. It folds down, so its places are given as across, up from its hinge, and out from its inner side. */
        private void door() {
            double paneLeft = 3;
            double paneLow = 1.7;
            double paneHigh = 5.9;
            double frameLeft = 2;
            double frameLow = 1;
            double frameHigh = 6.6;
            TextureAtlasSprite black = sprites.apply("black_glass");
            TextureAtlasSprite inside = sprites.apply("oven_inside");
            ring(clad, 1, DOOR_LEFT, 0, DOOR_HEIGHT, frameLeft, frameLow, frameHigh, 1, ROOM);
            ring(black, 1, frameLeft, frameLow, frameHigh, paneLeft, paneLow, paneHigh, 1, ROOM);
            ring(inside, 1, DOOR_LEFT, 0, DOOR_HEIGHT, paneLeft, paneLow, paneHigh, 0, WALL);
            leaf(out.flat(), clad, 0.9, DOOR_LEFT, 0, 0, DOOR_RIGHT, DOOR_HEIGHT, 1, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
            leaf(out.flat(), black, 1, paneLeft, paneLow, 0, paneLeft, paneHigh, 1, Face.RIGHT);
            leaf(out.flat(), black, 1, 16 - paneLeft, paneLow, 0, 16 - paneLeft, paneHigh, 1, Face.LEFT);
            leaf(out.flat(), black, 1, paneLeft, paneLow, 0, 16 - paneLeft, paneLow, 1, Face.UP);
            leaf(out.flat(), black, 1, paneLeft, paneHigh, 0, 16 - paneLeft, paneHigh, 1, Face.DOWN);
            leaf(out.glass(), sprites.apply("oven_glass"), 1, paneLeft, paneLow, 0.7, 16 - paneLeft, paneHigh, 0.7, ROOM);
            leaf(out.glass(), sprites.apply("oven_glass"), 1, paneLeft, paneLow, 0.3, 16 - paneLeft, paneHigh, 0.3, WALL);
            leaf(out.flat(), metal, 1, 1.8, 7.2, 1.65, 14.2, 7.75, 2.2, Face.values());
            for (double a : new double[] {2.4, 13.1}) {
                leaf(out.flat(), metal, 1, a, 7.25, 1, a + 0.5, 7.7, 1.65, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
            }
        }

        /** A flat frame around a hole, the same on the left and right. */
        private void ring(TextureAtlasSprite sprite, double light, double left, double low, double high, double holeLeft, double holeLow, double holeHigh, double w, Face face) {
            leaf(null, sprite, light, left, low, w, 16 - left, holeLow, w, face);
            leaf(null, sprite, light, left, holeHigh, w, 16 - left, high, w, face);
            leaf(null, sprite, light, left, holeLow, w, holeLeft, holeHigh, w, face);
            leaf(null, sprite, light, 16 - holeLeft, holeLow, w, 16 - left, holeHigh, w, face);
        }

        /** Some sides of a box in the door. Without a list to go to they get smooth lighting, if the door is shut. */
        private void leaf(@Nullable List<BakedQuad> quads, TextureAtlasSprite sprite, double light, double a0, double u0, double w0, double a1, double u1, double w1, Face... faces) {
            for (Face face : faces) {
                if (look.open()) {
                    // Its inner side is up now, and its hinge in front of the drawer.
                    Face turned = switch (face) {
                        case UP -> ROOM;
                        case DOWN -> WALL;
                        case BACK -> Face.DOWN;
                        case FRONT -> Face.UP;
                        default -> face;
                    };
                    double hinge = FRONT + 0.1;
                    place.block(quads == null ? out.flat() : quads, sprite, Grain.ACROSS, light, a0, DOOR - w1, hinge + u0, a1, DOOR - w0, hinge + u1, turned);
                } else if (quads == null && face == ROOM) {
                    place.board(sprite, Grain.ACROSS, a0, DOOR + u0, BOX + w0, a1, DOOR + u1, BOX + w1, face);
                } else {
                    place.block(quads == null ? out.flat() : quads, sprite, Grain.ACROSS, light, a0, DOOR + u0, BOX + w0, a1, DOOR + u1, BOX + w1, face);
                }
            }
        }
    }

    /** Heights in a fridge are measured from its foot, up to twice the height of a block. Each half only draws its own part. */
    private static final class FridgeMesher extends Mesher {
        /** The front of the box, and the back of the doors and the drawer. */
        private static final double BOX = 13.2;
        private static final double DOOR_BACK = 13.4;
        private static final double FRONT = FridgeBlock.DEPTH;
        private static final double TOP = 31.2;
        private static final double TOE = 1.1;
        private static final double TOE_DEPTH = 12.4;
        private static final double DOOR_LEFT = 0.12;
        /** Half the gap between the doors. */
        private static final double GAP = 0.1;
        private static final double DOORS_LOW = FridgeBlock.DOORS + GAP;
        /** The space behind the doors. */
        private static final double INSIDE_LEFT = 0.9;
        private static final double INSIDE_RIGHT = 16 - INSIDE_LEFT;
        private static final double INSIDE_LOW = 12.2;
        private static final double INSIDE_HIGH = 30.3;
        private static final double INSIDE_BACK = 1;
        /** How far the drawer slides out. */
        private static final double SLIDE = 7;

        private final double base;

        private FridgeMesher(Look look, Function<String, TextureAtlasSprite> sprites, Quads out) {
            super(look, sprites, out);
            base = look.upper() ? 16 : 0;
        }

        /** Some sides of a box, as far as they are in this half. Without a list to go to they get smooth lighting. */
        private void part(Joinery at, @Nullable List<BakedQuad> quads, TextureAtlasSprite sprite, Grain grain, double light,
                          double a0, double y0, double f0, double a1, double y1, double f1, Face... faces) {
            double low = Math.max(y0, base);
            double high = Math.min(y1, base + 16);
            for (Face face : faces) {
                boolean level = face == Face.UP || face == Face.DOWN;
                double y = face == Face.UP ? y1 : y0;
                if (level ? y < base || y >= base + 16 : high - low < 1e-3) {
                    continue;
                }
                double from = (level ? y0 : low) - base;
                double to = (level ? y1 : high) - base;
                if (quads == null) {
                    at.board(sprite, grain, a0, from, f0, a1, to, f1, face);
                } else {
                    at.block(quads, sprite, grain, light, a0, from, f0, a1, to, f1, face);
                }
            }
        }

        private void build() {
            if (look.left()) {
                part(place, null, clad, Grain.ACROSS, 1, LEFT_END, 0, 0, LEFT_END, TOP, BOX, Face.LEFT);
            }
            if (look.right()) {
                part(place, null, clad, Grain.ACROSS, 1, RIGHT_END, 0, 0, RIGHT_END, TOP, BOX, Face.RIGHT);
            }
            if (look.back()) {
                part(place, null, clad, Grain.ACROSS, 1, LEFT_END, 0, 0, RIGHT_END, TOP, 0, WALL);
            }
            part(place, null, clad, Grain.ACROSS, 1, LEFT_END, TOP, 0, RIGHT_END, TOP, BOX, Face.UP);
            part(place, out.flat(), dark, Grain.ACROSS, 1, LEFT_END, 0, 0, RIGHT_END, 0, TOE_DEPTH, Face.DOWN);
            part(place, out.flat(), dark, Grain.ACROSS, 0.7, LEFT_END, 0, TOE_DEPTH, RIGHT_END, TOE, TOE_DEPTH, ROOM);
            part(place, out.flat(), dark, Grain.ACROSS, 1, LEFT_END, TOE, TOE_DEPTH, RIGHT_END, TOE, BOX, Face.DOWN);
            for (double a : new double[] {0.7, 13.3}) {
                part(place, out.flat(), dark, Grain.ACROSS, 1, a, TOP, 11.4, a + 2, TOP + 0.35, 14.4, Face.LEFT, Face.RIGHT, Face.UP, WALL, ROOM);
            }

            boolean open = look.open();
            // The seals are all that shows of the box while it is shut.
            if (open) {
                inside();
            } else {
                part(place, out.flat(), dark, Grain.ACROSS, 0.6, LEFT_END, FridgeBlock.DOORS, BOX, RIGHT_END, TOP, BOX, ROOM);
            }
            if (look.drawer()) {
                freezer();
            } else {
                part(place, out.flat(), dark, Grain.ACROSS, 0.6, LEFT_END, TOE, BOX, RIGHT_END, FridgeBlock.DOORS, BOX, ROOM);
            }
            double middle = 8 - GAP;
            if (open) {
                swung(true, middle - DOOR_LEFT);
                swung(false, middle - DOOR_LEFT);
            } else {
                leaf(place, false, DOOR_LEFT, middle, FRONT, false);
                leaf(place, false, 16 - middle, 16 - DOOR_LEFT, FRONT, true);
            }
            drawer();
        }

        /** A hollow in the front of the box, from one height to another, with a white rim that goes on to the edges of its door. */
        private void hollow(double edgeLow, double low, double high, double edgeHigh, double light) {
            TextureAtlasSprite white = sprites.apply("fridge_inside");
            for (double[] strip : new double[][] {{LEFT_END, edgeLow, RIGHT_END, low}, {LEFT_END, high, RIGHT_END, edgeHigh},
                    {LEFT_END, low, INSIDE_LEFT, high}, {INSIDE_RIGHT, low, RIGHT_END, high}}) {
                part(place, out.flat(), white, Grain.UP, 0.95, strip[0], strip[1], BOX, strip[2], strip[3], BOX, ROOM);
            }
            lit(look.powered(), quads -> {
                part(place, quads, white, Grain.UP, light, INSIDE_LEFT, low, INSIDE_BACK, INSIDE_RIGHT, high, INSIDE_BACK, ROOM);
                part(place, quads, white, Grain.UP, light, INSIDE_LEFT, low, INSIDE_BACK, INSIDE_LEFT, high, BOX, Face.RIGHT);
                part(place, quads, white, Grain.UP, light, INSIDE_RIGHT, low, INSIDE_BACK, INSIDE_RIGHT, high, BOX, Face.LEFT);
                part(place, quads, white, Grain.ACROSS, light, INSIDE_LEFT, low, INSIDE_BACK, INSIDE_RIGHT, low, BOX, Face.UP);
                part(place, quads, white, Grain.ACROSS, light, INSIDE_LEFT, high, INSIDE_BACK, INSIDE_RIGHT, high, BOX, Face.DOWN);
            });
        }

        private void freezer() {
            hollow(TOE, 2, 10.6, FridgeBlock.DOORS, look.powered() ? 1 : 0.6);
        }

        private void inside() {
            TextureAtlasSprite white = sprites.apply("fridge_inside");
            double light = look.powered() ? 1.2 : 0.75;
            hollow(FridgeBlock.DOORS, INSIDE_LOW, INSIDE_HIGH, TOP, light);
            lit(look.powered(), quads -> {
                // The lamp at the top.
                part(place, quads, sprites.apply("fridge_bin"), Grain.ACROSS, look.powered() ? 2 : 0.9, 4, INSIDE_HIGH - 0.4, 7, 12, INSIDE_HIGH, 9.5, Face.LEFT, Face.RIGHT, Face.DOWN, WALL, ROOM);
                // Two drawers for vegetables, and glass shelves with a white edge.
                for (double a : new double[] {INSIDE_LEFT + 0.1, 8.1}) {
                    part(place, quads, sprites.apply("fridge_bin"), Grain.ACROSS, light, a, INSIDE_LOW + 0.2, 3, a + 6.9, INSIDE_LOW + 4.2, 11.6, Face.LEFT, Face.RIGHT, Face.UP, ROOM);
                    part(place, quads, white, Grain.ACROSS, light, a + 1.4, INSIDE_LOW + 3.3, 11.6, a + 5.5, INSIDE_LOW + 3.8, 12, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN, ROOM);
                }
                for (double y : new double[] {17, 21.4, 25.8}) {
                    part(place, quads, white, Grain.ACROSS, light, INSIDE_LEFT, y, 11.6, INSIDE_RIGHT, y + 0.4, 12, Face.UP, Face.DOWN, ROOM);
                }
            });
            for (double y : new double[] {17.2, 21.6, 26}) {
                part(place, out.glass(), sprites.apply("glass"), Grain.ACROSS, 1, INSIDE_LEFT, y, INSIDE_BACK, INSIDE_RIGHT, y, 11.6, Face.UP, Face.DOWN);
            }
        }

        /** A door that stands open, turned by a quarter so that its front looks to the side. */
        private void swung(boolean onLeft, double width) {
            Joinery side = facing(onLeft ? place.across().getOpposite() : place.across());
            double from = onLeft ? DOOR_BACK : 16 - DOOR_BACK - width;
            double front = 16 - DOOR_LEFT;
            double back = front - (FRONT - DOOR_BACK);
            leaf(side, true, from, from + width, front, !onLeft);
            TextureAtlasSprite white = sprites.apply("fridge_inside");
            for (double y : new double[] {13, 18.6, 24.4}) {
                part(side, out.flat(), sprites.apply("fridge_bin"), Grain.ACROSS, 1, from + 0.8, y, back - 1.7, from + width - 0.8, y + 2.4, back, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN, WALL);
                part(side, out.flat(), white, Grain.ACROSS, 1, from + 0.8, y + 2, back - 1.8, from + width - 0.8, y + 2.5, back - 1.7, Face.UP, Face.DOWN, WALL);
            }
        }

        /** @param outside of the block, where the game's smooth lighting does not work */
        private void leaf(Joinery at, boolean outside, double a0, double a1, double front, boolean hingedRight) {
            double back = front - (FRONT - DOOR_BACK);
            part(at, outside ? out.flat() : null, clad, Grain.ACROSS, 1, a0, DOORS_LOW, front, a1, TOP, front, ROOM);
            part(at, out.flat(), clad, Grain.ACROSS, 0.95, a0, DOORS_LOW, back, a1, TOP, front, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
            if (outside) {
                part(at, out.flat(), sprites.apply("fridge_inside"), Grain.UP, 1, a0, DOORS_LOW, back, a1, TOP, back, WALL);
            }
            double a = hingedRight ? a0 + 0.95 : a1 - 0.95;
            part(at, out.flat(), metal, Grain.UP, 1, a - 0.28, 13.8, front + 0.95, a + 0.28, 26.6, front + 1.5, Face.values());
            for (double y : new double[] {14.4, 25.6}) {
                part(at, out.flat(), metal, Grain.UP, 1, a - 0.22, y - 0.25, front, a + 0.22, y + 0.25, front + 0.95, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
            }
        }

        private void drawer() {
            double y0 = TOE + 0.2;
            double y1 = FridgeBlock.DOORS - GAP;
            double slide = look.drawer() ? SLIDE : 0;
            double front = FRONT + slide;
            double back = DOOR_BACK + slide;
            part(place, look.drawer() ? out.flat() : null, clad, Grain.ACROSS, 1, DOOR_LEFT, y0, front, 16 - DOOR_LEFT, y1, front, ROOM);
            part(place, out.flat(), clad, Grain.ACROSS, 0.95, DOOR_LEFT, y0, back, 16 - DOOR_LEFT, y1, front, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
            part(place, out.flat(), metal, Grain.ACROSS, 1, 2.2, 9.4, front + 0.95, 13.8, 9.95, front + 1.5, Face.values());
            for (double a : new double[] {2.8, 12.7}) {
                part(place, out.flat(), metal, Grain.UP, 1, a, 9.45, front, a + 0.5, 9.9, front + 0.95, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
            }
            if (!look.drawer()) {
                return;
            }
            TextureAtlasSprite white = sprites.apply("fridge_inside");
            double left = 1.1;
            double right = 16 - left;
            double high = 8.6;
            part(place, out.flat(), white, Grain.UP, 1, DOOR_LEFT, y0, back, 16 - DOOR_LEFT, y1, back, WALL);
            // The basket behind it. Its rear end is still in the box.
            double end = 2 + slide;
            part(place, out.flat(), white, Grain.ACROSS, 0.8, left, 2.5, end, right, 2.5, back, Face.UP);
            part(place, out.flat(), white, Grain.ACROSS, 1, left, 2.2, end, right, 2.2, back, Face.DOWN);
            part(place, out.flat(), white, Grain.ACROSS, 0.9, left + 0.4, 2.2, end, right - 0.4, high, end + 0.4, Face.UP, ROOM);
            for (double a : new double[] {left, right - 0.4}) {
                part(place, out.flat(), white, Grain.ALONG, 1, a, 2.2, end, a + 0.4, high, back, Face.LEFT, Face.RIGHT, Face.UP);
            }
        }
    }
}
