package com.reiko.building.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.reiko.building.block.DownspoutBlock;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.porch.Gutters;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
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

/** Downspouts: a pipe from the gutter over to the wall, down it, and away from the house at the bottom. */
public record DownspoutModel(List<String> textures) implements IUnbakedGeometry<DownspoutModel> {
    private enum Foot {
        /** Goes on in the block below. */
        NONE,
        /** Turns away from the wall, onto a concrete splash block. */
        GROUND,
        /** Leads into a cauldron. */
        BARREL
    }

    /**
     * @param outlet distance from the wall and height of the hole in the gutter, or empty if the pipe goes on above
     */
    private record Look(Direction facing, List<Double> outlet, Foot foot, boolean open) {
    }

    private static final Look ITEM = new Look(Direction.SOUTH, List.of(), Foot.NONE, true);

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        return new Baked(context, sprites, textures, overrides);
    }

    public static final class Loader implements IGeometryLoader<DownspoutModel> {
        @Override
        public DownspoutModel read(JsonObject json, JsonDeserializationContext context) {
            return new DownspoutModel(BuiltModel.textures(json));
        }
    }

    private static final class Baked extends BuiltModel<Look> {
        /** Half its width, and half of how far it stands out from the wall. */
        private static final double WIDE = 1.5;
        private static final double DEEP = 1.1;
        private static final double[][] PIPE = {{-WIDE, -DEEP}, {WIDE, -DEEP}, {WIDE, DEEP}, {-WIDE, DEEP}};

        private Baked(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, List<String> textures, ItemOverrides overrides) {
            super(context, sprites, textures, overrides, ITEM);
        }

        @Override
        protected Look lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            Direction facing = state.getValue(DownspoutBlock.FACING);
            BlockPos under = pos.below();
            BlockState below = level.getBlockState(under);
            boolean goesOn = Gutters.isPipe(level, under, facing);
            Foot foot = goesOn ? Foot.NONE : Gutters.isBarrel(below) ? Foot.BARREL : below.isFaceSturdy(level, under, Direction.UP) ? Foot.GROUND : Foot.NONE;
            double[] outlet = Gutters.isPipe(level, pos.above(), facing) ? null : Gutters.outlet(level, pos, facing);
            return new Look(facing, outlet == null ? List.of() : List.of(outlet[0], outlet[1]), foot, !goesOn && foot == Foot.NONE);
        }

        @Override
        protected Quads build(Look look) {
            Quads out = new Quads();
            // Across the wall, up, and away from it.
            Joinery place = new Joinery(look.facing.getClockWise(), look.facing, out);
            TextureAtlasSprite metal = sprite("metal");
            List<double[]> line = new ArrayList<>();
            double pipe = Gutters.PIPE;
            double straight = 16;
            if (look.outlet.isEmpty()) {
                line.add(new double[] {pipe, 16});
            } else {
                double out0 = look.outlet.get(0);
                double top = look.outlet.get(1);
                double aside = Math.abs(out0 - pipe);
                line.add(new double[] {out0, top + 0.1});
                if (aside > 0.3) {
                    // At about 45 degrees, but never flatter than the room above the ground allows.
                    double bend = top - 1.2;
                    straight = Math.max(bend - Math.max(1, aside * 0.9), look.foot == Foot.NONE ? 0.5 : 5.5);
                    bend = Math.max(bend, straight + 0.5);
                    line.add(new double[] {out0, bend});
                    line.add(new double[] {pipe, straight});
                } else {
                    straight = top;
                }
            }
            switch (look.foot) {
                case NONE -> line.add(new double[] {pipe, 0});
                case GROUND -> {
                    line.add(new double[] {pipe, 3.4});
                    line.add(new double[] {pipe + 3.4, 1.9});
                    line.add(new double[] {pipe + 4.6, 1.8});
                }
                case BARREL -> {
                    line.add(new double[] {pipe, 5});
                    line.add(new double[] {6, 1.5});
                    line.add(new double[] {6, -2});
                }
            }
            place.rail(metal, 8, PIPE, line.toArray(double[][]::new), look == ITEM, false);
            opening(place, line, out);
            double strap = look.foot == Foot.GROUND ? 9 : 8;
            if (straight > strap + 2) {
                place.block(out.flat(), metal, Grain.ACROSS, 0.9, 8 - WIDE - 1.2, strap, 0, 8 + WIDE + 1.2, strap + 1.2, 0.25, Face.values());
                place.block(out.flat(), metal, Grain.ACROSS, 0.97, 8 - WIDE - 0.2, strap, 0.25, 8 + WIDE + 0.2, strap + 1.2, pipe + DEEP + 0.2, Face.values());
            }
            if (look.foot == Foot.GROUND) {
                splash(place, out);
            }
            return out;
        }

        /** The dark end of the pipe. */
        private void opening(Joinery place, List<double[]> line, Quads out) {
            double[] last = line.get(line.size() - 1);
            double[] before = line.get(line.size() - 2);
            double f = last[0] - before[0];
            double y = last[1] - before[1];
            double length = Math.hypot(f, y);
            // Across the way the pipe goes.
            double sf = -y / length * DEEP;
            double sy = f / length * DEEP;
            TextureAtlasSprite dark = sprite("dark");
            Face face = Math.abs(f) > Math.abs(y) ? Face.BACK : Face.DOWN;
            place.piece(out.flat(), dark, 1, face, place.at(8 - WIDE, last[1] - sy, last[0] - sf, 0, 0), place.at(8 + WIDE, last[1] - sy, last[0] - sf, 3, 0),
                    place.at(8 + WIDE, last[1] + sy, last[0] + sf, 3, 2), place.at(8 - WIDE, last[1] + sy, last[0] + sf, 0, 2));
        }

        /** A concrete tray that leads the water away from the wall, lower at its open end. */
        private void splash(Joinery place, Quads out) {
            TextureAtlasSprite concrete = sprite("concrete");
            double f0 = 2.8;
            double f1 = 14.5;
            double low = 0.25;
            for (int sign = -1; sign <= 1; sign += 2) {
                double outer = 8 + sign * 3.6;
                double inner = 8 + sign * 2.6;
                Face away = sign < 0 ? Face.LEFT : Face.RIGHT;
                Face toward = sign < 0 ? Face.RIGHT : Face.LEFT;
                place.piece(out.flat(), concrete, 1, away, place.strip(outer, f0, f1, 0, 0, 1.6, 0.9));
                place.piece(out.flat(), concrete, 0.95, toward, place.strip(inner, f0 + 1, f1, low, low, 1.55, 0.9));
                place.piece(out.flat(), concrete, 1, Face.UP, place.at(outer, 1.6, f0, outer, f0), place.at(inner, 1.6, f0, inner, f0), place.at(inner, 0.9, f1, inner, f1), place.at(outer, 0.9, f1, outer, f1));
                place.block(out.flat(), concrete, Grain.ACROSS, 1, Math.min(outer, inner), 0, f1, Math.max(outer, inner), 0.9, f1, Face.BACK);
            }
            place.block(out.flat(), concrete, Grain.ACROSS, 1, 8 - 3.6, 0, f0, 8 + 3.6, 1.6, f0, Face.FRONT);
            place.block(out.flat(), concrete, Grain.ACROSS, 0.95, 8 - 2.6, low, f0 + 1, 8 + 2.6, 1.55, f0 + 1, Face.BACK);
            place.block(out.flat(), concrete, Grain.ACROSS, 1, 8 - 2.6, 1.54, f0, 8 + 2.6, 1.54, f0 + 1, Face.UP);
            place.block(out.flat(), concrete, Grain.ACROSS, 1, 8 - 2.6, low, f0 + 1, 8 + 2.6, low, f1, Face.UP);
            place.block(out.flat(), concrete, Grain.ACROSS, 1, 8 - 2.6, 0, f1, 8 + 2.6, low, f1, Face.BACK);
        }
    }
}
