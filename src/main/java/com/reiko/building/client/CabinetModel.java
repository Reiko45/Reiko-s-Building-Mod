package com.reiko.building.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.reiko.building.block.BaseCabinetBlock;
import com.reiko.building.block.CabinetBlock.Corner;
import com.reiko.building.block.FloorFixtureBlock;
import com.reiko.building.block.WallCabinetBlock;
import com.reiko.building.client.CabinetLook.Side;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.client.Pottery.Half;
import com.reiko.building.client.Pottery.Ring;
import com.reiko.building.layer.CabinetFinish;
import com.reiko.building.layer.CounterLayer;
import com.reiko.building.layer.SinkLayer;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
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
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;

/**
 * A cabinet with its countertop and its sink.
 *
 * @param alone a sink to show without a cabinet, in the inventory
 */
public record CabinetModel(List<String> textures, Style style, SinkLayer alone) implements IUnbakedGeometry<CabinetModel> {
    public enum Style {
        /** On the floor, two drawers over two doors. */
        DOORS,
        /** On the floor, three wide drawers. */
        DRAWERS,
        /** On the wall. */
        WALL,
        /** On the wall, with panes in its doors. */
        GLASS;

        boolean hangs() {
            return this == WALL || this == GLASS;
        }
    }

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        return new Baked(context, sprites, this, overrides);
    }

    public static final class Loader implements IGeometryLoader<CabinetModel> {
        @Override
        public CabinetModel read(JsonObject json, JsonDeserializationContext context) {
            Style style = Style.valueOf(GsonHelper.getAsString(json, "style", "doors").toUpperCase(Locale.ROOT));
            return new CabinetModel(BuiltModel.textures(json), style, SinkLayer.valueOf(GsonHelper.getAsString(json, "sink", "none").toUpperCase(Locale.ROOT)));
        }
    }

    private static final class Baked extends BuiltModel<CabinetLook> {
        private final Style style;
        private final SinkLayer alone;

        private Baked(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, CabinetModel model, ItemOverrides overrides) {
            super(context, sprites, model.textures, overrides, CabinetLook.ITEM);
            this.style = model.style;
            this.alone = model.alone;
        }

        @Override
        protected CabinetLook lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            return CabinetLook.of(level, pos, state);
        }

        @Override
        protected Quads build(CabinetLook look) {
            Quads out = new Quads();
            Mesher mesher = new Mesher(style, look, wood(look.finish()), metal(look.finish()), this::sprite, out);
            if (alone == SinkLayer.NONE) {
                mesher.build();
                return out;
            }
            mesher.sink(alone, true);
            Quads centered = new Quads();
            centered.addMoved(out, 0, -8, 0);
            return centered;
        }

        @Override
        protected TextureAtlasSprite particle(@Nullable CabinetLook look) {
            return sprite(wood(look == null ? CabinetFinish.OAK : look.finish()));
        }
    }

    private static String wood(CabinetFinish finish) {
        return switch (finish) {
            case OAK -> "oak";
            case WALNUT_STAIN -> "walnut";
            default -> finish.getSerializedName();
        };
    }

    /** Handles that suit the color. */
    private static String metal(CabinetFinish finish) {
        return switch (finish) {
            case WALNUT_STAIN, CREAM_PAINT, SAGE_PAINT, NAVY_PAINT, BLUSH_PAINT -> "brass";
            case WHITE_PAINT, GRAY_PAINT, CHARCOAL_PAINT -> "chrome";
            case OAK, TERRACOTTA_PAINT -> "black_metal";
        };
    }

    /** The countertop, for something else that stands in a row of base cabinets. */
    static void counter(CabinetLook look, Function<String, TextureAtlasSprite> sprites, Quads out) {
        new Mesher(Style.DOORS, look, "stainless", "chrome", sprites, out).counter();
    }

    /** The same in the corner of a room, where it looks like a cabinet of its own material. */
    static void corner(CabinetLook look, String material, String metal, Function<String, TextureAtlasSprite> sprites, Quads out) {
        new Mesher(Style.DOORS, look, material, metal, sprites, out).build();
    }

    /** Everything is measured across from the left, up, and from the wall into the room. */
    private static final class Mesher {
        /** The side of a piece that is turned to the room, and the one turned to the wall. */
        private static final Face ROOM = Face.BACK;
        private static final Face WALL = Face.FRONT;

        /** How thick doors and drawer fronts are, and how far their panels lie back. */
        private static final double DOOR = 0.8;
        private static final double RECESS = 0.35;
        private static final double STILE = 1.5;
        /** Half the space between two doors. */
        private static final double GAP = 0.13;
        /** The space for toes under the doors. */
        private static final double TOE = 2;
        private static final double TOE_DEPTH = 2.6;
        /** How thick the box is. */
        private static final double BOARD = 0.7;
        /** How far a countertop sticks out over a side that can be seen. */
        private static final double OVERHANG = 0.4;
        /** Other sides stay a hair inside, or they would flicker against the casing of a window beside them. */
        private static final double HAIR = 0.03;
        /** The back of the inside lies in front of anything that is on the wall. */
        private static final double INSIDE = 1;
        private static final double DRAWERS = 11.2;
        private static final double FRONT_TOP = 14.4;
        /** Where a farmhouse sink begins. */
        private static final double APRON = 1.7;
        /** How far a drawer slides out. */
        private static final double SLIDE = 6;

        private static final double COUNTER = BaseCabinetBlock.COUNTER_BOTTOM;
        private static final double COUNTER_DEPTH = BaseCabinetBlock.COUNTER_DEPTH;

        private final Style style;
        private final CabinetLook look;
        private final Function<String, TextureAtlasSprite> sprites;
        private final Quads out;
        private final Joinery main;
        private final TextureAtlasSprite wood;
        private final TextureAtlasSprite metal;
        private final double depth;
        private final double bottom;
        private final double top;

        private Mesher(Style style, CabinetLook look, String wood, String metal, Function<String, TextureAtlasSprite> sprites, Quads out) {
            this.style = style;
            this.look = look;
            this.sprites = sprites;
            this.out = out;
            main = facing(look.facing());
            this.wood = sprites.apply(wood);
            this.metal = sprites.apply(metal);
            depth = style.hangs() ? WallCabinetBlock.DEPTH : BaseCabinetBlock.DEPTH;
            bottom = style.hangs() ? look.raised() ? WallCabinetBlock.RAISED_BOTTOM : 0 : TOE;
            top = style.hangs() ? 16 : COUNTER;
        }

        private Joinery facing(Direction direction) {
            return new Joinery(FloorFixtureBlock.across(direction), direction, out);
        }

        private void build() {
            Direction across = main.across();
            Corner corner = look.corner();
            double left = corner == Corner.OUTSIDE_LEFT ? 16 - depth : inset(look.left());
            double right = corner == Corner.OUTSIDE_RIGHT ? depth : 16 - inset(look.right());

            // Around a corner the panel on the end covers the side of the doors.
            double from = corner == Corner.OUTSIDE_LEFT ? left + DOOR : left;
            double to = corner == Corner.OUTSIDE_RIGHT ? right - DOOR : right;
            fronts(main, corner == Corner.INSIDE_LEFT ? depth : from, corner == Corner.INSIDE_RIGHT ? 16 - depth : to,
                    corner == Corner.INSIDE_LEFT ? -1 : corner == Corner.OUTSIDE_LEFT ? 1 : 0, corner == Corner.INSIDE_RIGHT ? -1 : corner == Corner.OUTSIDE_RIGHT ? 1 : 0);
            switch (corner) {
                // The part that runs on to the cabinets that turn away.
                case INSIDE_LEFT -> fronts(facing(across), 0, 16 - depth, 0, -1);
                case INSIDE_RIGHT -> fronts(facing(across.getOpposite()), depth, 16, -1, 0);
                case OUTSIDE_LEFT -> end(facing(across.getOpposite()), 0, depth, 0, 1);
                case OUTSIDE_RIGHT -> end(facing(across), 16 - depth, 16, 1, 0);
                case NONE -> {
                }
            }
            if (corner != Corner.OUTSIDE_LEFT && look.left().isSeen()) {
                side(left, Face.LEFT, corner == Corner.INSIDE_LEFT);
            }
            if (corner != Corner.OUTSIDE_RIGHT && look.right().isSeen()) {
                side(right, Face.RIGHT, corner == Corner.INSIDE_RIGHT);
            }
            if (look.back()) {
                main.board(wood, Grain.UP, from, bottom, 0, to, top, 0, WALL);
                if (!style.hangs()) {
                    main.board(wood, Grain.UP, corner == Corner.OUTSIDE_LEFT ? left + TOE_DEPTH : left, 0, 0, corner == Corner.OUTSIDE_RIGHT ? right - TOE_DEPTH : right, TOE, 0, WALL);
                }
            }
            if (!style.hangs()) {
                if (look.counter() == CounterLayer.NONE) {
                    level(sprites.apply("inside"), COUNTER, from, to, depth - DOOR, Face.UP);
                } else {
                    counter();
                }
                return;
            }
            if (look.top()) {
                level(wood, 16 - HAIR, from, to, depth - DOOR, Face.UP);
            }
            if (look.bottom()) {
                level(wood, bottom, from, to, depth - DOOR, Face.DOWN);
            }
        }

        private double inset(Side side) {
            return !side.isSeen() ? 0 : side == Side.FREE && !style.hangs() ? OVERHANG : HAIR;
        }

        /** The top or the bottom of the box, with the part that goes on around a corner. */
        private void level(TextureAtlasSprite sprite, double y, double left, double right, double front, Face face) {
            double corner = depth - DOOR;
            main.board(sprite, Grain.ACROSS, left, y, 0, right, y, front, face);
            if (look.corner() == Corner.INSIDE_LEFT) {
                main.board(sprite, Grain.ACROSS, 0, y, corner, corner, y, 16, face);
            } else if (look.corner() == Corner.INSIDE_RIGHT) {
                main.board(sprite, Grain.ACROSS, 16 - corner, y, corner, 16, y, 16, face);
            }
        }

        private void side(double a, Face face, boolean corner) {
            double box = depth - DOOR;
            main.board(wood, Grain.UP, a, bottom, 0, a, top, corner ? 16 : box, face);
            if (!style.hangs()) {
                main.board(wood, Grain.UP, a, 0, 0, a, TOE, corner ? 16 : depth - TOE_DEPTH, face);
            }
        }

        // ---------------------------------------------------------------- fronts

        /** The dark strip that the cabinet stands on. It is set back, so it is longer in a corner and shorter around one. */
        private void toe(Joinery place, double from, double to, int left, int right) {
            double front = depth - TOE_DEPTH;
            double a0 = from + left * TOE_DEPTH;
            double a1 = to - right * TOE_DEPTH;
            place.block(out.flat(), wood, Grain.ACROSS, 0.6, a0, 0, front, a1, TOE, front, ROOM);
            // In a corner the two would cover each other from below.
            place.block(out.flat(), wood, Grain.ACROSS, 0.6, place == main ? a0 : Math.max(a0, from), TOE, front, place == main ? a1 : Math.min(a1, to), TOE, depth - DOOR, Face.DOWN);
        }

        /**
         * One stretch of doors or drawers.
         *
         * @param left  1 if the cabinet ends in a corner that sticks out on the left, -1 if it meets others in a corner there
         * @param right the same for the right
         */
        private void fronts(Joinery place, double from, double to, int left, int right) {
            if (!style.hangs()) {
                toe(place, left > 0 ? from - DOOR : from, right > 0 ? to + DOOR : to, left, right);
            }
            double box = depth - DOOR;
            if (to - from < 3) {
                // Too narrow for a door, which could not open there anyway.
                place.board(wood, Grain.UP, from, bottom, depth, to, top, depth, ROOM);
                place.block(out.flat(), wood, Grain.UP, 0.9, from, bottom, box, to, top, depth, Face.LEFT, Face.RIGHT);
                return;
            }
            double low = bottom + (style.hangs() ? 0.15 : 0.2);
            double high = style.hangs() ? 15.85 : FRONT_TOP;
            double doors = style != Style.DOORS ? high : look.sink() == SinkLayer.FARMHOUSE_SINK ? 9.1 : DRAWERS - GAP;
            boolean shown = style == Style.GLASS || look.open() && style != Style.DRAWERS;
            if (shown) {
                box(place, from, to, bottom + 0.1, doors);
            }
            // The front of the box, dark in the narrow gaps between the doors.
            if (!shown) {
                place.block(out.flat(), wood, Grain.UP, 0.45, from, bottom, box, to, top, box, ROOM);
            } else {
                place.block(out.flat(), wood, Grain.ACROSS, 0.7, from, bottom, box, to, bottom + BOARD, box, ROOM);
                place.block(out.flat(), wood, Grain.ACROSS, 0.7, from, doors - BOARD, box, to, top, box, ROOM);
                for (double a : new double[] {from, to - BOARD}) {
                    place.block(out.flat(), wood, Grain.UP, 0.7, a, bottom + BOARD, box, a + BOARD, doors - BOARD, box, ROOM);
                }
            }

            double a0 = from + GAP;
            double a1 = to - GAP;
            if (style == Style.DRAWERS) {
                double[] rows = {low, 6.7, DRAWERS, FRONT_TOP + GAP};
                for (int row = 0; row < 3; row++) {
                    drawer(place, a0, rows[row] + (row > 0 ? GAP : 0), a1, rows[row + 1] - GAP, row < 2, look.open() && row == 2);
                }
                return;
            }
            boolean single = to - from < 10;
            double middle = (from + to) / 2;
            if (single) {
                // Its handle is on the side that is not in the corner.
                door(place, a0, low, a1, doors, right < 0);
            } else {
                door(place, a0, low, middle - GAP, doors, false);
                door(place, middle + GAP, low, a1, doors, true);
            }
            if (look.sink() == SinkLayer.FARMHOUSE_SINK) {
                // Two boards that close the box beside the front of the sink.
                for (double[] board : new double[][] {{a0, APRON}, {16 - APRON, a1}}) {
                    if (board[1] > board[0]) {
                        place.board(wood, Grain.UP, board[0], doors + GAP, depth, board[1], FRONT_TOP, depth, ROOM);
                        place.block(out.flat(), wood, Grain.UP, 0.9, board[0], doors + GAP, box, board[1], FRONT_TOP, depth, Face.LEFT, Face.RIGHT, Face.DOWN);
                    }
                }
            } else if (style == Style.DOORS) {
                if (single) {
                    drawer(place, a0, DRAWERS + GAP, a1, FRONT_TOP, false, false);
                } else {
                    drawer(place, a0, DRAWERS + GAP, middle - GAP, FRONT_TOP, false, false);
                    drawer(place, middle + GAP, DRAWERS + GAP, a1, FRONT_TOP, false, false);
                }
            }
        }

        /** The end of a row around a corner, which lines up with the fronts behind it. */
        private void end(Joinery place, double from, double to, int left, int right) {
            if (!style.hangs()) {
                toe(place, from, to, left, right);
            }
            shaker(place, false, wood, from, bottom + (style.hangs() ? 0 : 0.2), to, style.hangs() ? 16 : FRONT_TOP, depth, false);
            if (!style.hangs()) {
                place.block(out.flat(), wood, Grain.ACROSS, 0.45, from, FRONT_TOP, depth - DOOR, to, top, depth - DOOR, ROOM);
            }
        }

        /** What is behind the doors: a box with a shelf. */
        private void box(Joinery place, double from, double to, double low, double high) {
            TextureAtlasSprite inside = sprites.apply("inside");
            double a0 = from + BOARD;
            double a1 = to - BOARD;
            double y0 = low + BOARD;
            double y1 = high - BOARD;
            double front = depth - DOOR;
            place.block(out.flat(), inside, Grain.UP, 0.75, a0, y0, INSIDE, a1, y1, INSIDE, ROOM);
            place.block(out.flat(), inside, Grain.UP, 0.85, a0, y0, INSIDE, a0, y1, front, Face.RIGHT);
            place.block(out.flat(), inside, Grain.UP, 0.85, a1, y0, INSIDE, a1, y1, front, Face.LEFT);
            place.block(out.flat(), inside, Grain.ACROSS, 0.75, a0, y0, INSIDE, a1, y0, front, Face.UP);
            place.block(out.flat(), inside, Grain.ACROSS, 1, a0, y1, INSIDE, a1, y1, front, Face.DOWN);
            double shelf = (y0 + y1) / 2;
            double edge = front - (style.hangs() ? 0.9 : 3);
            place.block(out.flat(), inside, Grain.ACROSS, 0.85, a0, shelf - 0.25, INSIDE, a1, shelf + 0.25, edge, Face.UP, Face.DOWN, ROOM);
        }

        private void door(Joinery place, double a0, double y0, double a1, double y1, boolean hingedRight) {
            boolean glass = style == Style.GLASS;
            double handle = style.hangs() ? y0 + 2.2 : y1 - 2.4;
            if (!look.open()) {
                shaker(place, false, wood, a0, y0, a1, y1, depth, glass);
                pull(place, false, hingedRight ? a0 + STILE / 2 : a1 - STILE / 2, handle, depth, true, 2.6);
                return;
            }
            // Swung out by a quarter turn, its front looks to the side.
            double width = a1 - a0;
            Joinery side = facing(hingedRight ? place.across() : place.across().getOpposite());
            double from = hingedRight ? 16 - depth - width : depth;
            double front = hingedRight ? a1 : 16 - a0;
            shaker(side, true, wood, from, y0, from + width, y1, front, glass);
            if (glass) {
                frame(side, true, from, y0, from + width, y1, front - DOOR, WALL);
            } else {
                side.block(out.flat(), wood, Grain.UP, 1, from, y0, front - DOOR, from + width, y1, front - DOOR, WALL);
            }
            pull(side, true, hingedRight ? from + STILE / 2 : from + width - STILE / 2, handle, front, true, 2.6);
        }

        /** The four boards around a panel. Those outside of the block cannot have the game's smooth lighting. */
        private void frame(Joinery place, boolean outside, double a0, double y0, double a1, double y1, double f, Face face) {
            double stile = Math.min(STILE, (a1 - a0) / 4);
            face(place, outside, wood, Grain.UP, a0, y0, a0 + stile, y1, f, face);
            face(place, outside, wood, Grain.UP, a1 - stile, y0, a1, y1, f, face);
            face(place, outside, wood, Grain.ACROSS, a0 + stile, y0, a1 - stile, y0 + STILE, f, face);
            face(place, outside, wood, Grain.ACROSS, a0 + stile, y1 - STILE, a1 - stile, y1, f, face);
        }

        private void face(Joinery place, boolean outside, TextureAtlasSprite sprite, Grain grain, double a0, double y0, double a1, double y1, double f, Face face) {
            if (outside) {
                place.block(out.flat(), sprite, grain, 1, a0, y0, f, a1, y1, f, face);
            } else {
                place.board(sprite, grain, a0, y0, f, a1, y1, f, face);
            }
        }

        /** A front with a frame around a flat panel that lies a little back, or around a pane. */
        private void shaker(Joinery place, boolean outside, TextureAtlasSprite sprite, double a0, double y0, double a1, double y1, double f, boolean glass) {
            double stile = Math.min(STILE, (a1 - a0) / 4);
            double back = f - (glass ? DOOR : RECESS);
            double l = a0 + stile;
            double r = a1 - stile;
            double b = y0 + STILE;
            double t = y1 - STILE;
            frame(place, outside, a0, y0, a1, y1, f, ROOM);
            if (glass) {
                place.block(out.glass(), sprites.apply("glass"), Grain.UP, 1, l, b, f - DOOR / 2, r, t, f - DOOR / 2, ROOM);
                if (outside) {
                    place.block(out.glass(), sprites.apply("glass"), Grain.UP, 1, l, b, f - DOOR / 2, r, t, f - DOOR / 2, WALL);
                }
            } else {
                face(place, outside, sprite, Grain.UP, l, b, r, t, back, ROOM);
            }
            // Around the panel, looking inwards.
            place.block(out.flat(), sprite, Grain.ACROSS, 0.9, l, b, back, r, b, f, Face.UP);
            place.block(out.flat(), sprite, Grain.ACROSS, 0.9, l, t, back, r, t, f, Face.DOWN);
            place.block(out.flat(), sprite, Grain.UP, 0.9, l, b, back, l, t, f, Face.RIGHT);
            place.block(out.flat(), sprite, Grain.UP, 0.9, r, b, back, r, t, f, Face.LEFT);
            place.block(out.flat(), sprite, Grain.UP, 0.9, a0, y0, f - DOOR, a1, y1, f, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
        }

        private void drawer(Joinery place, double a0, double y0, double a1, double y1, boolean framed, boolean open) {
            double f = open ? depth + SLIDE : depth;
            if (framed) {
                shaker(place, open, wood, a0, y0, a1, y1, f, false);
            } else {
                face(place, open, wood, Grain.ACROSS, a0, y0, a1, y1, f, ROOM);
                place.block(out.flat(), wood, Grain.ACROSS, 0.9, a0, y0, f - DOOR, a1, y1, f, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
            }
            pull(place, open, (a0 + a1) / 2, (y0 + y1) / 2, f, false, a1 - a0 > 9 ? 4.5 : 2.6);
            if (!open) {
                return;
            }
            // The drawer itself, seen from above.
            TextureAtlasSprite inside = sprites.apply("inside");
            double l = a0 + 0.5;
            double r = a1 - 0.5;
            double back = depth - DOOR;
            double front = f - DOOR;
            double high = y1 - 0.5;
            place.block(out.flat(), inside, Grain.ACROSS, 1, a0, y0, front, a1, y1, front, WALL);
            place.block(out.flat(), inside, Grain.ACROSS, 0.7, l, y0 + 0.3, back, r, y0 + 0.3, front, Face.UP);
            place.block(out.flat(), inside, Grain.ACROSS, 1, l, y0, back, r, y0, front, Face.DOWN);
            for (double a : new double[] {l, r - 0.4}) {
                place.block(out.flat(), inside, Grain.ALONG, 1, a, y0, back, a + 0.4, high, front, Face.LEFT, Face.RIGHT, Face.UP);
            }
        }

        /** A bar on two posts. */
        private void pull(Joinery place, boolean outside, double a, double y, double f, boolean upright, double length) {
            double half = length / 2;
            double da = upright ? 0.22 : half;
            double dy = upright ? half : 0.22;
            place.block(out.flat(), metal, upright ? Grain.UP : Grain.ACROSS, 1, a - da, y - dy, f + 0.55, a + da, y + dy, f + 0.95, Face.values());
            double off = half - 0.45;
            for (int end = -1; end <= 1; end += 2) {
                double pa = a + (upright ? 0 : end * off);
                double py = y + (upright ? end * off : 0);
                place.block(out.flat(), metal, Grain.UP, 1, pa - 0.17, py - 0.17, f, pa + 0.17, py + 0.17, f + 0.55, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
            }
        }

        // ---------------------------------------------------------------- countertop and sink

        private void counter() {
            TextureAtlasSprite stone = sprites.apply(look.counter().getSerializedName());
            Corner corner = look.corner();
            double left = corner == Corner.OUTSIDE_LEFT ? 16 - COUNTER_DEPTH : 0;
            double right = corner == Corner.OUTSIDE_RIGHT ? COUNTER_DEPTH : 16;
            // The rim of the hole for the sink: from the left, from the wall, to the right, to the front.
            double[] hole = switch (look.sink()) {
                case NONE -> null;
                case STAINLESS_SINK -> new double[] {2.4, 3.4, 13.6, 12.6};
                case FARMHOUSE_SINK -> new double[] {APRON, 2.9, 16 - APRON, COUNTER_DEPTH};
                case VANITY_SINK -> new double[] {3.6, 3.6, 12.4, 11.6};
            };
            if (hole == null) {
                main.board(stone, Grain.ACROSS, left, 16, 0, right, 16, COUNTER_DEPTH, Face.UP);
            } else {
                main.board(stone, Grain.ACROSS, left, 16, 0, right, 16, hole[1], Face.UP);
                main.board(stone, Grain.ACROSS, left, 16, hole[1], hole[0], 16, hole[3], Face.UP);
                main.board(stone, Grain.ACROSS, hole[2], 16, hole[1], right, 16, hole[3], Face.UP);
                if (hole[3] < COUNTER_DEPTH) {
                    main.board(stone, Grain.ACROSS, left, 16, hole[3], right, 16, COUNTER_DEPTH, Face.UP);
                }
            }

            double from = corner == Corner.INSIDE_LEFT ? COUNTER_DEPTH : left;
            double to = corner == Corner.INSIDE_RIGHT ? 16 - COUNTER_DEPTH : right;
            boolean cut = look.sink() == SinkLayer.FARMHOUSE_SINK;
            if (cut) {
                rim(stone, from, hole[0]);
                rim(stone, hole[2], to);
                main.block(out.flat(), stone, Grain.ACROSS, 0.9, hole[0], COUNTER, hole[1], hole[0], 16, COUNTER_DEPTH, Face.RIGHT);
                main.block(out.flat(), stone, Grain.ACROSS, 0.9, hole[2], COUNTER, hole[1], hole[2], 16, COUNTER_DEPTH, Face.LEFT);
            } else {
                rim(stone, from, to);
            }
            if (corner == Corner.INSIDE_LEFT) {
                main.board(stone, Grain.ACROSS, 0, COUNTER, COUNTER_DEPTH, COUNTER_DEPTH, 16, 16, Face.UP, Face.RIGHT);
            } else if (corner == Corner.INSIDE_RIGHT) {
                main.board(stone, Grain.ACROSS, 16 - COUNTER_DEPTH, COUNTER, COUNTER_DEPTH, 16, 16, 16, Face.UP, Face.LEFT);
            }
            if (corner.isInside() && !look.ahead()) {
                main.board(stone, Grain.ACROSS, corner == Corner.INSIDE_LEFT ? 0 : 16 - COUNTER_DEPTH, COUNTER, 16, corner == Corner.INSIDE_LEFT ? COUNTER_DEPTH : 16, 16, 16, ROOM);
            }
            if (corner == Corner.OUTSIDE_LEFT || look.left().endsCounter()) {
                main.board(stone, Grain.ALONG, left, COUNTER, 0, left, 16, corner == Corner.INSIDE_LEFT ? 16 : COUNTER_DEPTH, Face.LEFT);
            }
            if (corner == Corner.OUTSIDE_RIGHT || look.right().endsCounter()) {
                main.board(stone, Grain.ALONG, right, COUNTER, 0, right, 16, corner == Corner.INSIDE_RIGHT ? 16 : COUNTER_DEPTH, Face.RIGHT);
            }
            if (look.back()) {
                main.board(stone, Grain.ACROSS, left, COUNTER, 0, right, 16, 0, WALL);
            }
            if (look.sink() == SinkLayer.STAINLESS_SINK) {
                // It hangs under the stone, so that the edge of the hole can be seen.
                main.block(out.flat(), stone, Grain.ACROSS, 0.9, hole[0], COUNTER, hole[1], hole[2], 16, hole[1], ROOM);
                main.block(out.flat(), stone, Grain.ACROSS, 0.9, hole[0], COUNTER, hole[3], hole[2], 16, hole[3], WALL);
                main.block(out.flat(), stone, Grain.ACROSS, 0.9, hole[0], COUNTER, hole[1], hole[0], 16, hole[3], Face.RIGHT);
                main.block(out.flat(), stone, Grain.ACROSS, 0.9, hole[2], COUNTER, hole[1], hole[2], 16, hole[3], Face.LEFT);
            }
            sink(look.sink(), false);
        }

        /** @param alone without a cabinet around it, so that it can be seen from outside */
        private void sink(SinkLayer sink, boolean alone) {
            switch (sink) {
                case STAINLESS_SINK -> stainless(alone);
                case FARMHOUSE_SINK -> farmhouse();
                case VANITY_SINK -> vanity(alone);
                case NONE -> {
                }
            }
        }

        /** The front edge of the countertop, and what sticks out over the doors seen from below. */
        private void rim(TextureAtlasSprite stone, double from, double to) {
            main.board(stone, Grain.ACROSS, from, COUNTER, COUNTER_DEPTH, to, 16, COUNTER_DEPTH, ROOM);
            main.block(out.flat(), stone, Grain.ACROSS, 1, from, COUNTER, depth - DOOR, to, COUNTER, COUNTER_DEPTH, Face.DOWN);
        }

        private Pottery pottery(String sprite, int steps) {
            return new Pottery(main, sprites.apply(sprite), out.flat(), steps, Half.WHOLE);
        }

        private void stainless(boolean alone) {
            Pottery steel = pottery("stainless", 3);
            Ring rim = Ring.of(COUNTER, 2.2, 3.2, 13.8, 12.8, 1.2, 1.2);
            if (alone) {
                Ring edge = rim.at(COUNTER, 0.8);
                steel.cap(rim.at(11.2, -0.5), false);
                steel.skin(rim.at(11.2, -0.5), rim.at(11.7, 0.1), rim.at(14.2, 0.2), edge.at(14.3, 0), edge, rim);
            }
            basin(steel, rim, rim.at(11.9, -0.1).lit(0.85), rim.at(11.4, -0.7).lit(0.8));
            Fittings.drain(main, sprites.apply("chrome"), 8, 8, 11.4);
            faucet(true, alone ? 2.7 : 1.7, alone ? COUNTER : 16, 11.4);
        }

        /** Stands out from the doors, with its own front instead of drawers. */
        private void farmhouse() {
            Pottery white = pottery("porcelain", 3);
            Ring outer = Ring.of(9.6, APRON, 2.8, 16 - APRON, 15.7, 0.8, 0.8);
            white.cap(outer.at(9.3, -0.3), false);
            Ring rim = Ring.of(15.9, 2.8, 4, 13.2, 14.6, 1.3, 1.3);
            white.skin(outer.at(9.3, -0.3), outer, outer.at(15.6, 0), outer.at(15.9, -0.3), rim);
            basin(white, rim, rim.at(15.6, -0.2), rim.at(11.6, -0.4).lit(0.85), rim.at(11, -1.1).lit(0.8));
            Fittings.drain(main, sprites.apply("chrome"), 8, 9.3, 11);
            faucet(true, 1.5, 16, 11);
        }

        /** Set in from above, with its rim on the stone. */
        private void vanity(boolean alone) {
            Pottery white = pottery("porcelain", 6);
            Ring rim = Ring.of(16, 2.5, 2.5, 13.5, 12.7, 3.6, 3.6);
            Ring bowl = Ring.of(16.35, 3.7, 3.7, 12.3, 11.7, 3.6, 3.4);
            if (alone) {
                white.cap(rim.at(12.1, -3.4), false);
                white.skin(rim.at(12.1, -3.4), rim.at(12.6, -2.4), rim.at(14, -1.2), rim.at(15.7, -0.8), rim.at(15.8, 0), rim);
            }
            white.skin(rim, rim.at(16.2, 0), rim.at(16.35, -0.25), bowl);
            basin(white, bowl, bowl.at(15.9, -0.25), bowl.at(13.6, -0.9).lit(0.9), bowl.at(12.6, -2).lit(0.85), bowl.at(12.3, -3).lit(0.8));
            Fittings.drain(main, sprites.apply("chrome"), 8, 7.7, 12.3);
            faucet(false, 1.35, 16, 12.3);
        }

        private static void basin(Pottery pottery, Ring... rings) {
            pottery.skin(rings);
            pottery.cap(rings[rings.length - 1], true);
        }

        private void faucet(boolean kitchen, double f, double base, double floor) {
            TextureAtlasSprite chrome = sprites.apply("chrome");
            if (kitchen) {
                Fittings.swanNeck(main, chrome, f, base, look.running());
            } else {
                Fittings.spread(main, chrome, f, base, 4, look.running());
            }
            if (look.running()) {
                Fittings.stream(main, sprites.apply("water"), f + (kitchen ? 4.8 : 4), floor + 0.1, base + (kitchen ? 2.1 : 1.5));
            }
        }
    }
}
