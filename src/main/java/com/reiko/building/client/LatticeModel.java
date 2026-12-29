package com.reiko.building.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.reiko.building.block.LatticeBlock;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.client.LatticeLook.Panel;
import com.reiko.building.client.LatticeLook.Part;
import com.reiko.building.client.LatticeLook.Point;
import java.util.List;
import java.util.function.Function;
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

/** Lattice panels, with a frame around as many of them as lie beside each other. See {@link LatticeLook}. */
public record LatticeModel(List<String> textures) implements IUnbakedGeometry<LatticeModel> {
    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        return new Baked(context, sprites, textures, overrides);
    }

    public static final class Loader implements IGeometryLoader<LatticeModel> {
        @Override
        public LatticeModel read(JsonObject json, JsonDeserializationContext context) {
            return new LatticeModel(BuiltModel.textures(json));
        }
    }

    private static final class Baked extends BuiltModel<List<Panel>> {
        private static final double FRONT = LatticeBlock.FRONT;
        private static final double BACK = LatticeBlock.BACK;
        private static final double FRAME = LatticeLook.FRAME;

        private Baked(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, List<String> textures, ItemOverrides overrides) {
            super(context, sprites, textures, overrides, LatticeLook.ITEM);
        }

        @Override
        protected List<Panel> lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            return LatticeLook.of(level, pos, state);
        }

        @Override
        protected Quads build(List<Panel> look) {
            Quads out = new Quads();
            for (Panel panel : look) {
                build(panel, new Joinery(panel.side().getCounterClockWise(), panel.side().getOpposite(), out), out);
            }
            return out;
        }

        private void build(Panel panel, Joinery place, Quads out) {
            for (Part part : panel.parts()) {
                build(part, place, out);
            }
            Part first = panel.parts().getFirst();
            Part last = panel.parts().getLast();
            if (panel.left() > 0) {
                upright(first, first.left(), first.left() + panel.left(), place, out);
            }
            if (panel.right() > 0) {
                upright(last, last.right() - panel.right(), last.right(), place, out);
            }
        }

        private void build(Part part, Joinery place, Quads out) {
            TextureAtlasSprite frame = sprite("frame");
            for (int i = 1; i < part.head().size(); i++) {
                Point from = part.head().get(i - 1);
                Point to = part.head().get(i);
                lattice(from, to, place, out);
                if (part.top()) {
                    place.slanted(out.flat(), frame, Grain.ACROSS, from.across(), to.across(), from.height() - FRAME, to.height() - FRAME, from.height(), to.height(), FRONT, BACK, Face.values());
                }
            }
            if (part.bottom()) {
                place.block(out.flat(), frame, Grain.ACROSS, 1, part.left(), 0, FRONT, part.right(), FRAME, BACK, Face.values());
            }
        }

        private void lattice(Point from, Point to, Joinery place, Quads out) {
            double middle = (FRONT + BACK) / 2;
            double[][] whole = {{from.across(), 0}, {to.across(), 0}, {to.across(), to.height()}, {from.across(), from.height()}};
            // The picture is as large as a block.
            for (int up = 0; up < 32; up += 16) {
                double[][] piece = Polygons.clip(Polygons.clip(whole, 1, 1, 1, 0, up), 1, 1, -1, 0, -up - 16);
                if (piece.length == 0 || up >= Math.max(from.height(), to.height()) - 1e-3) {
                    continue;
                }
                for (Face face : new Face[] {Face.FRONT, Face.BACK}) {
                    double[][] corners = new double[piece.length][];
                    for (int k = 0; k < piece.length; k++) {
                        corners[k] = place.at(piece[k][0], piece[k][1], middle, piece[k][0], 16 - piece[k][1]);
                    }
                    place.piece(out.flat(), sprite("lattice"), 1, face, corners);
                }
            }
        }

        /** The frame at one end, between the boards at the top and the bottom. */
        private void upright(Part part, double from, double to, Joinery place, Quads out) {
            double gone = part.top() ? FRAME : 0;
            double low = part.bottom() ? FRAME : 0;
            double left = part.height(from) - gone;
            double right = part.height(to) - gone;
            double split = Math.min(left, right) > 16 ? 16 : low;
            if (split > low) {
                place.block(out.flat(), sprite("frame"), Grain.UP, 1, from, low, FRONT, to, split, BACK, Face.LEFT, Face.RIGHT, Face.FRONT, Face.BACK);
            }
            place.slanted(out.flat(), sprite("frame"), Grain.UP, from, to, split, split, left, right, FRONT, BACK, Face.LEFT, Face.RIGHT, Face.FRONT, Face.BACK);
        }
    }
}
