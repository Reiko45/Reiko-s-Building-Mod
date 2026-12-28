package com.reiko.building.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.porch.Gutters;
import com.reiko.building.porch.Gutters.End;
import com.reiko.building.porch.Gutters.Run;
import java.util.List;
import java.util.function.Function;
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

/** Gutters: a bent sheet of metal along the eave, mitred around the corners of the roof. */
public record GutterModel(List<String> textures) implements IUnbakedGeometry<GutterModel> {
    private static final End CLOSED = new End(16, 0, true);
    private static final List<Run> ITEM = List.of(new Run(Direction.NORTH, -5, 10, CLOSED, CLOSED));

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        return new Baked(context, sprites, textures, overrides);
    }

    public static final class Loader implements IGeometryLoader<GutterModel> {
        @Override
        public GutterModel read(JsonObject json, JsonDeserializationContext context) {
            return new GutterModel(BuiltModel.textures(json));
        }
    }

    private static final class Baked extends BuiltModel<List<Run>> {
        /** The sheet from the top of the back around to the front, as distance from the eave and height. Its back is clear of the board there. */
        private static final double[][] SHEET = {{0.1, 0}, {0.1, -Gutters.DEPTH}, {2.7, -Gutters.DEPTH}, {3, -2.3}, {3.9, -1.1}, {3.9, -0.6}};
        /** The rolled edge at the front, all the way round. */
        private static final double[][] LIP = {{3.6, -0.6}, {Gutters.WIDTH, -0.6}, {Gutters.WIDTH, 0}, {3.6, 0}};
        /** Metal reflects the sky, so it is lighter underneath than other things are. */
        private static final double INSIDE = 0.8;

        private Baked(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, List<String> textures, ItemOverrides overrides) {
            super(context, sprites, textures, overrides, ITEM);
        }

        @Override
        protected List<Run> lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            return Gutters.runs(level, pos, state);
        }

        @Override
        protected Quads build(List<Run> look) {
            Quads out = new Quads();
            for (Run run : look) {
                build(run, new Joinery(run.side().getOpposite(), run.along(), out), out.flat());
            }
            return out;
        }

        /** Where the gutter ends at a distance from the eave. */
        private static double low(Run run, double out) {
            return 16 - run.low().at() - run.low().cut() * out;
        }

        private static double high(Run run, double out) {
            return run.high().at() + run.high().cut() * out;
        }

        private void build(Run run, Joinery place, List<BakedQuad> quads) {
            TextureAtlasSprite metal = sprite("metal");
            for (int i = 0; i + 1 < SHEET.length; i++) {
                strip(run, place, quads, metal, SHEET[i], SHEET[i + 1], 1, i == 0);
                strip(run, place, quads, metal, SHEET[i], SHEET[i + 1], -1, false);
            }
            for (int i = 0; i < LIP.length; i++) {
                strip(run, place, quads, metal, LIP[i], LIP[(i + 1) % LIP.length], 1, false);
            }
            if (run.low().closed()) {
                cap(run, place, quads, metal, low(run, 0), Face.FRONT);
            }
            if (run.high().closed()) {
                cap(run, place, quads, metal, high(run, 0), Face.BACK);
            }
            // Straps that hold the front, clear of the corners.
            for (double f : new double[] {4, 12}) {
                if (f > low(run, Gutters.WIDTH) + 1 && f < high(run, Gutters.WIDTH) - 1) {
                    place.block(quads, metal, Grain.ACROSS, 0.95, run.out(), run.top() - 0.45, f - 0.4, run.out() + 3.6, run.top() - 0.15, f + 0.4, Face.UP, Face.FRONT, Face.BACK);
                }
            }
        }

        /** One flat part of the sheet, seen from below and in front, or from the inside. */
        private static void strip(Run run, Joinery place, List<BakedQuad> quads, TextureAtlasSprite metal, double[] p, double[] q, int facing, boolean hidden) {
            if (hidden) {
                return;
            }
            double width = Math.hypot(q[0] - p[0], q[1] - p[1]);
            double[][] corners = {place.at(run.out() + p[0], run.top() + p[1], low(run, p[0]), low(run, p[0]), 0), place.at(run.out() + p[0], run.top() + p[1], high(run, p[0]), high(run, p[0]), 0),
                    place.at(run.out() + q[0], run.top() + q[1], high(run, q[0]), high(run, q[0]), width), place.at(run.out() + q[0], run.top() + q[1], low(run, q[0]), low(run, q[0]), width)};
            Joinery.wrap(corners, 3);
            // To the right of the way the sheet goes is outside.
            double right = (q[1] - p[1]) * facing;
            double up = (p[0] - q[0]) * facing;
            Direction out = run.side().getOpposite();
            Polygons.addFacing(quads, corners, metal, facing > 0 ? 1 : INSIDE, right * out.getStepX(), up, right * out.getStepZ());
        }

        private static void cap(Run run, Joinery place, List<BakedQuad> quads, TextureAtlasSprite metal, double f, Face face) {
            double[][] outline = {{0, 0}, {0, -Gutters.DEPTH}, {2.7, -Gutters.DEPTH}, {3, -2.3}, {3.9, -1.1}, {Gutters.WIDTH, -0.6}, {Gutters.WIDTH, 0}};
            double[][] corners = new double[outline.length][];
            for (int k = 0; k < outline.length; k++) {
                corners[k] = place.at(run.out() + outline[k][0], run.top() + outline[k][1], f, outline[k][0], -outline[k][1]);
            }
            for (Face way : new Face[] {Face.FRONT, Face.BACK}) {
                place.piece(quads, metal, way == face ? 1 : INSIDE, way, corners);
            }
        }
    }
}
