package com.reiko.building.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.reiko.building.block.DeckFrameBlock;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.layer.FloorLayer;
import com.reiko.building.layer.SkirtLayer;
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
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;

/** Decks: joists between the boards around the outside, decking on top, and beams, piers or lattice below. */
public record DeckModel(List<String> textures) implements IUnbakedGeometry<DeckModel> {
    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        return new Baked(context, sprites, textures, overrides);
    }

    public static final class Loader implements IGeometryLoader<DeckModel> {
        @Override
        public DeckModel read(JsonObject json, JsonDeserializationContext context) {
            return new DeckModel(BuiltModel.textures(json));
        }
    }

    private static final class Baked extends BuiltModel<DeckLook> {
        private Baked(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, List<String> textures, ItemOverrides overrides) {
            super(context, sprites, textures, overrides, DeckLook.ITEM);
        }

        @Override
        protected DeckLook lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            return DeckLook.of(level, pos, state);
        }

        @Override
        protected PlacedLight light(BlockAndTintGetter level, BlockPos pos, DeckLook look) {
            return look.decking() == FloorLayer.NONE ? null : LightAround.of(level, pos);
        }

        @Override
        protected Quads build(DeckLook look) {
            return new Mesher(look, this::sprite).build();
        }

        @Override
        protected TextureAtlasSprite particle(@Nullable DeckLook look) {
            return look == null || look.decking() == FloorLayer.NONE ? super.particle(look) : sprite(look.decking().getSerializedName());
        }
    }

    /** Everything is measured across the joists, up, and along them. */
    private static final class Mesher {
        private static final double LOW = DeckFrameBlock.CLEAR;
        /** The top of the framing, which the boards lie on. */
        private static final double TOP = 15;
        /** How far the boards stick out over the framing, and how thick that is around the outside. */
        private static final double PAST = 0.8;
        private static final double RIM = 1.5;
        private static final double GAP = 0.4;
        /** How far behind the framing the lattice stands. */
        private static final double SKIRT = 1.3;
        private static final double[] JOISTS = {3.25, 11.25};

        private final DeckLook look;
        private final Quads out = new Quads();
        private final Joinery wood;
        /** What can only be seen from under the deck, and how light it is there. */
        private final List<BakedQuad> under;
        private final double shade;
        private final boolean bare;
        private final TextureAtlasSprite lumber;
        private final Function<String, TextureAtlasSprite> sprites;

        private Mesher(DeckLook look, Function<String, TextureAtlasSprite> sprites) {
            this.look = look;
            this.sprites = sprites;
            Direction along = Timber.along(look.along());
            wood = new Joinery(Timber.across(look.along()), along, out);
            bare = look.decking() == FloorLayer.NONE;
            under = look.grounded() || bare ? out.flat() : out.below();
            shade = look.grounded() && !bare ? 0.55 : 1;
            lumber = sprites.apply(Decking.lumber(look.decking()));
        }

        private Quads build() {
            Direction along = wood.along();
            double start = joistEnd(along.getOpposite());
            double end = 16 - joistEnd(along);
            for (double a : JOISTS) {
                wood.block(under, sprites.apply("treated_lumber"), Grain.ALONG, shade, a, LOW, start, a + RIM, TOP, end, Face.LEFT, Face.RIGHT, Face.DOWN);
                if (bare) {
                    wood.block(under, sprites.apply("treated_lumber"), Grain.ALONG, shade, a, LOW, start, a + RIM, TOP, end, Face.UP);
                }
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                switch (look.side(side)) {
                    case OPEN -> rim(side);
                    case WALL, TURNED -> ledger(side);
                    case DECK -> {
                    }
                }
                if ((look.corners() >> side.get2DDataValue() & 1) != 0) {
                    innerCorner(side);
                }
            }
            if (!bare) {
                boards();
            }
            for (RoofLook.Beam beam : look.beams()) {
                Timber.beam(new Joinery(Timber.across(beam.axis()), Timber.along(beam.axis()), out), out.flat(), sprites.apply(Timber.picture(beam.wood())),
                        beam.across(), beam.from(), beam.to(), beam.bottom(), beam.top(), beam.lowEnd(), beam.highEnd());
            }
            piers();
            return out;
        }

        /** How far from a side of the block the joists end. */
        private double joistEnd(Direction side) {
            return switch (look.side(side)) {
                case OPEN -> PAST + RIM;
                case WALL, TURNED -> RIM;
                case DECK -> 0;
            };
        }

        /** Seen from outside: across from the left, and along into the deck. */
        private Joinery facing(Direction side) {
            return new Joinery(side.getCounterClockWise(), side.getOpposite(), out);
        }

        private double inset(Direction side) {
            return look.isOpen(side) ? PAST : 0;
        }

        /** Where the board along a side starts at a corner. One of the two boards there runs on, and the other one ends against it. */
        private double corner(Direction side, Direction next) {
            return side.getAxis() == Direction.Axis.X ? joistEnd(next) : inset(next);
        }

        /** The board along an open side, and the lattice below it. */
        private void rim(Direction side) {
            Joinery board = facing(side);
            board.block(out.flat(), lumber, Grain.ACROSS, 1, inset(side.getClockWise()), LOW, PAST, 16 - inset(side.getCounterClockWise()), TOP, PAST + RIM, Face.FRONT);
            double a0 = corner(side, side.getClockWise());
            double a1 = 16 - corner(side, side.getCounterClockWise());
            board.block(under, lumber, Grain.ACROSS, shade, a0, LOW, PAST, a1, TOP, PAST + RIM, Face.BACK, Face.DOWN);
            if (bare) {
                board.block(under, lumber, Grain.ACROSS, 1, a0, LOW, PAST, a1, TOP, PAST + RIM, Face.UP);
            }
            if (look.skirt() != SkirtLayer.NONE && look.grounded()) {
                skirt(board, look.isOpen(side.getClockWise()) ? SKIRT : 0, look.isOpen(side.getCounterClockWise()) ? 16 - SKIRT : 16);
            }
        }

        private void skirt(Joinery board, double a0, double a1) {
            TextureAtlasSprite lattice = sprites.apply(look.skirt().getSerializedName());
            TextureAtlasSprite frame = sprites.apply(look.skirt() == SkirtLayer.WHITE_LATTICE ? "vinyl" : "cedar_lumber");
            board.block(out.flat(), lattice, Grain.ACROSS, 1, a0, 0, SKIRT, a1, LOW, SKIRT, Face.FRONT);
            board.block(out.flat(), lattice, Grain.ACROSS, 0.7, a0, 0, SKIRT, a1, LOW, SKIRT, Face.BACK);
            board.block(out.flat(), frame, Grain.ACROSS, 1, a0 == 0 ? 0 : a0 - 0.4, 0, SKIRT - 0.4, a1 == 16 ? 16 : a1 + 0.4, 1, SKIRT + 0.2, Face.FRONT, Face.BACK);
            double past = board.along().getAxis() == Direction.Axis.X ? -0.2 : 0.4;
            board.block(out.flat(), frame, Grain.ACROSS, 1, a0 == 0 ? 0 : a0 - past, 0, SKIRT - 0.4, a1 == 16 ? 16 : a1 + past, 1, SKIRT + 0.2, Face.UP);
        }

        private void ledger(Direction side) {
            Joinery board = facing(side);
            double a0 = corner(side, side.getClockWise());
            double a1 = 16 - corner(side, side.getCounterClockWise());
            board.block(under, sprites.apply("treated_lumber"), Grain.ACROSS, shade, a0, LOW, 0, a1, TOP, RIM, Face.BACK, Face.DOWN);
            if (bare) {
                board.block(under, sprites.apply("treated_lumber"), Grain.ACROSS, 1, a0, LOW, 0, a1, TOP, RIM, Face.UP);
            }
        }

        /** Where the boards along the outside of the decks beside this one meet, a little way into this block. */
        private void innerCorner(Direction side) {
            Direction next = side.getClockWise();
            facing(side).block(out.flat(), lumber, Grain.ACROSS, 1, 0, LOW, PAST, PAST, TOP, PAST, Face.FRONT);
            facing(next).block(out.flat(), lumber, Grain.ACROSS, 1, 16 - PAST, LOW, PAST, 16, TOP, PAST, Face.FRONT);
            if (look.skirt() != SkirtLayer.NONE && look.grounded()) {
                TextureAtlasSprite lattice = sprites.apply(look.skirt().getSerializedName());
                facing(side).block(out.flat(), lattice, Grain.ACROSS, 1, 0, 0, SKIRT, SKIRT, LOW, SKIRT, Face.FRONT);
                facing(next).block(out.flat(), lattice, Grain.ACROSS, 1, 16 - SKIRT, 0, SKIRT, 16, LOW, SKIRT, Face.FRONT);
            }
        }

        /** The boards end just before a wall, whose siding can stick out a little and end at the same height, as below a door. */
        private double gap(Direction side) {
            return look.side(side) == DeckLook.Side.WALL ? GAP : 0;
        }

        private void boards() {
            TextureAtlasSprite boards = sprites.apply(look.decking().getSerializedName());
            Direction along = wood.along();
            Direction across = wood.across();
            wood.board(boards, Grain.ACROSS, gap(across.getOpposite()), TOP, gap(along.getOpposite()), 16 - gap(across), 16, 16 - gap(along), Face.UP);
            wood.block(under, boards, Grain.ACROSS, shade * 0.9, 0, TOP, 0, 16, TOP, 16, Face.DOWN);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (look.side(side) == DeckLook.Side.WALL) {
                    facing(side).block(under, lumber, Grain.ACROSS, 0.6, 0, TOP, 0, 16, 16 - GAP / 2, GAP, Face.UP);
                }
                if (look.isOpen(side)) {
                    // The ends of the boards, or the side of the last one.
                    facing(side).block(out.flat(), lumber, Grain.ACROSS, side.getAxis() == look.along() ? 1 : 0.92, 0, TOP, 0, 16, 16, 0, Face.FRONT);
                }
            }
        }

        /** Concrete blocks that carry a deck close to the ground. */
        private void piers() {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                int n = side.get2DDataValue();
                Joinery place = facing(side);
                if ((look.piers() >> n & 1) != 0) {
                    pier(place, 4);
                }
                if ((look.piers() >> n + 4 & 1) != 0) {
                    pier(place, 8);
                }
            }
        }

        private void pier(Joinery place, double a) {
            place.rod(sprites.apply("concrete"), a, 4.4, 0, 0.8, 3, 3, false, true);
            place.rod(sprites.apply("concrete"), a, 4.4, 0.8, LOW, 2.7, 1.9, false, false);
        }
    }}
