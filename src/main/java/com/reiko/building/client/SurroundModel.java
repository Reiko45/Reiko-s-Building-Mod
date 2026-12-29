package com.reiko.building.client;

import static com.reiko.building.block.FireplaceSurroundBlock.FRIEZE;
import static com.reiko.building.block.FireplaceSurroundBlock.LEG_DEPTH;
import static com.reiko.building.block.FireplaceSurroundBlock.LEG_FROM;
import static com.reiko.building.block.FireplaceSurroundBlock.LEG_TO;
import static com.reiko.building.block.FireplaceSurroundBlock.SHELF;
import static com.reiko.building.block.FireplaceSurroundBlock.SHELF_DEPTH;
import static com.reiko.building.block.FireplaceSurroundBlock.THICKNESS;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.reiko.building.block.FireplaceSurroundBlock;
import com.reiko.building.block.FloorFixtureBlock;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.layer.HearthLayer;
import com.reiko.building.layer.MantelLayer;
import com.reiko.building.registry.ModBlocks;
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

/** Mantels and hearths. They are measured across from the left, up, and from the wall into the room. */
public record SurroundModel(List<String> textures, MantelLayer mantel, HearthLayer hearth) implements IUnbakedGeometry<SurroundModel> {
    private static final Face ROOM = Face.BACK;
    private static final Face WALL = Face.FRONT;
    private static final Direction ITEM_FACING = Direction.NORTH;

    /** @param edges the sides where the hearth ends, one bit each */
    record Look(BlockState state, int edges, boolean item) {
    }

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        BlockState shown = ModBlocks.FIREPLACE_SURROUND.get().defaultBlockState().setValue(FireplaceSurroundBlock.FACING, ITEM_FACING)
                .setValue(FireplaceSurroundBlock.MANTEL, mantel).setValue(FireplaceSurroundBlock.HEARTH, hearth);
        return new Baked(context, sprites, textures, overrides, new Look(shown, 15, true));
    }

    public static final class Loader implements IGeometryLoader<SurroundModel> {
        @Override
        public SurroundModel read(JsonObject json, JsonDeserializationContext context) {
            return new SurroundModel(BuiltModel.textures(json), MantelLayer.valueOf(GsonHelper.getAsString(json, "mantel", "none").toUpperCase(Locale.ROOT)),
                    HearthLayer.valueOf(GsonHelper.getAsString(json, "hearth", "none").toUpperCase(Locale.ROOT)));
        }
    }

    private static final class Baked extends BuiltModel<Look> {
        private Baked(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, List<String> textures, ItemOverrides overrides, Look item) {
            super(context, sprites, textures, overrides, item);
        }

        @Override
        protected Look lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            int edges = 0;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                edges |= FireplaceSurroundBlock.hasHearth(level.getBlockState(pos.relative(side))) ? 0 : 1 << side.get2DDataValue();
            }
            return new Look(state, edges, false);
        }

        @Override
        protected Quads build(Look look) {
            Quads out = new Quads();
            BlockState state = look.state;
            Direction facing = state.getValue(FireplaceSurroundBlock.FACING);
            HearthLayer hearth = state.getValue(FireplaceSurroundBlock.HEARTH);
            if (hearth != HearthLayer.NONE) {
                hearth(out, sprite(hearth.getSerializedName()), look.edges);
            }
            MantelLayer mantel = state.getValue(FireplaceSurroundBlock.MANTEL);
            if (mantel != MantelLayer.NONE) {
                mantel(out, sprite(mantel.getSerializedName()), facing, !state.getValue(FireplaceSurroundBlock.LEFT), !state.getValue(FireplaceSurroundBlock.RIGHT),
                        hearth == HearthLayer.NONE ? 0 : THICKNESS);
            }
            if (!look.item) {
                return out;
            }
            // What lies against a wall or on the floor is moved to the middle of the picture in the inventory.
            Quads moved = new Quads();
            moved.addMoved(out, 0, mantel == MantelLayer.NONE ? 6 : 0, mantel == MantelLayer.NONE ? 0 : -4);
            return moved;
        }

        private static void hearth(Quads out, TextureAtlasSprite sprite, int edges) {
            new Joinery(Direction.EAST, Direction.SOUTH, out).block(out.flat(), sprite, Grain.ACROSS, 1, 0, 0, 0, 16, THICKNESS, 16, Face.UP);
            new Joinery(Direction.EAST, Direction.SOUTH, out).block(out.below(), sprite, Grain.ACROSS, 1, 0, 0, 0, 16, THICKNESS, 16, Face.DOWN);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if ((edges & 1 << side.get2DDataValue()) != 0) {
                    Quads to = out.side(side);
                    new Joinery(side.getCounterClockWise(), side.getOpposite(), to).block(to.flat(), sprite, Grain.ACROSS, 1, 0, 0, 0, 16, THICKNESS, 16, Face.FRONT);
                }
            }
        }

        /**
         * A shelf on two steps of molding, over a plain board, on two legs with a foot and a head.
         *
         * @param left  whether it ends on the left
         * @param right the same on the right
         */
        private static void mantel(Quads out, TextureAtlasSprite wood, Direction facing, boolean left, boolean right, double floor) {
            Direction across = FloorFixtureBlock.across(facing);
            Joinery place = new Joinery(across, facing, out);
            // Its back and ends can only be seen where no wall is.
            Quads behind = out.side(facing.getOpposite());
            Joinery back = new Joinery(across, facing, behind);
            boolean[] ends = {left, right};

            place.board(wood, Grain.ACROSS, 0, SHELF, 0, 16, 16, SHELF_DEPTH, Face.UP, ROOM);
            place.block(out.flat(), wood, Grain.ACROSS, 1, 0, SHELF, 0, 16, 16, SHELF_DEPTH, Face.DOWN);
            place.block(out.flat(), wood, Grain.ACROSS, 1, 0, SHELF - 0.7, 0, 16, SHELF, 4.8, ROOM, Face.DOWN);
            place.block(out.flat(), wood, Grain.ACROSS, 1, 0, SHELF - 1.4, 0, 16, SHELF - 0.7, 3, ROOM, Face.DOWN);
            back.block(behind.flat(), wood, Grain.ACROSS, 1, 0, SHELF - 1.4, 0, 16, 16, 0, WALL);
            double from = left ? LEG_FROM : 0;
            double to = right ? 16 - LEG_FROM : 16;
            place.block(out.flat(), wood, Grain.ACROSS, 1, from, FRIEZE, 0, to, SHELF - 1.4, LEG_DEPTH, Face.DOWN);
            place.board(wood, Grain.ACROSS, from, FRIEZE, 0, to, SHELF - 1.4, LEG_DEPTH, ROOM);
            back.block(behind.flat(), wood, Grain.ACROSS, 1, from, FRIEZE, 0, to, SHELF - 1.4, 0, WALL);
            for (int i = 0; i < 2; i++) {
                if (!ends[i]) {
                    continue;
                }
                Face end = i == 0 ? Face.LEFT : Face.RIGHT;
                double a = i == 0 ? 0 : 16;
                Quads beside = out.side(i == 0 ? across.getOpposite() : across);
                Joinery there = new Joinery(across, facing, beside);
                for (double[] step : new double[][] {{SHELF, 16, SHELF_DEPTH}, {SHELF - 0.7, SHELF, 4.8}, {SHELF - 1.4, SHELF - 0.7, 3}}) {
                    there.block(beside.flat(), wood, Grain.ACROSS, 1, a, step[0], 0, a, step[1], step[2], end);
                }
                double inset = i == 0 ? LEG_FROM : 16 - LEG_FROM;
                place.block(out.flat(), wood, Grain.ACROSS, 1, inset, FRIEZE, 0, inset, SHELF - 1.4, LEG_DEPTH, end);
                leg(place, out, wood, i == 0 ? LEG_FROM : 16 - LEG_TO, floor);
                back.block(behind.flat(), wood, Grain.UP, 1, i == 0 ? LEG_FROM : 16 - LEG_TO, floor, 0, i == 0 ? LEG_TO : 16 - LEG_FROM, FRIEZE, 0, WALL);
            }
        }

        private static void leg(Joinery place, Quads out, TextureAtlasSprite wood, double from, double floor) {
            double to = from + LEG_TO - LEG_FROM;
            double foot = floor + 2;
            double head = FRIEZE - 1.1;
            place.board(wood, Grain.UP, from, foot, 0, to, head, LEG_DEPTH, ROOM);
            place.block(out.flat(), wood, Grain.UP, 1, from, foot, 0, to, head, LEG_DEPTH, Face.LEFT, Face.RIGHT);
            // A narrow raised strip runs up the leg.
            place.block(out.flat(), wood, Grain.UP, 1, from + 0.6, foot + 0.6, LEG_DEPTH, to - 0.6, head - 0.6, LEG_DEPTH + 0.3, ROOM, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
            for (double[] block : new double[][] {{floor, foot}, {head, FRIEZE}}) {
                place.block(out.flat(), wood, Grain.UP, 1, from - 0.3, block[0], 0, to + 0.3, block[1], LEG_DEPTH + 0.5, ROOM, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
            }
        }

        @Override
        protected TextureAtlasSprite particle(@Nullable Look look) {
            if (look == null) {
                return super.particle(null);
            }
            MantelLayer mantel = look.state.getValue(FireplaceSurroundBlock.MANTEL);
            HearthLayer hearth = look.state.getValue(FireplaceSurroundBlock.HEARTH);
            return mantel != MantelLayer.NONE ? sprite(mantel.getSerializedName()) : hearth != HearthLayer.NONE ? sprite(hearth.getSerializedName()) : super.particle(look);
        }
    }
}
