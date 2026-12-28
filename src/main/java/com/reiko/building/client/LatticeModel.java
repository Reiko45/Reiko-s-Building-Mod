package com.reiko.building.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.reiko.building.block.DeckFrameBlock;
import com.reiko.building.block.EdgeBlock;
import com.reiko.building.block.LatticeBlock;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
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

/** Lattice panels, with a frame around as many of them as lie beside each other. */
public record LatticeModel(List<String> textures) implements IUnbakedGeometry<LatticeModel> {
    /**
     * One panel, seen from outside the block.
     *
     * @param left  whether it ends there. Beside another panel in the same block it ends behind that one
     * @param turns whether it is that panel that it ends behind, on the left and on the right
     */
    private record Panel(Direction side, boolean left, boolean right, boolean top, boolean bottom, boolean turnsLeft, boolean turnsRight, boolean underDeck) {
    }

    private static final List<Panel> ITEM = List.of(new Panel(Direction.SOUTH, true, true, true, true, false, false, false));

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
        private static final double FRAME = 1.8;

        private Baked(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, List<String> textures, ItemOverrides overrides) {
            super(context, sprites, textures, overrides, ITEM);
        }

        @Override
        protected List<Panel> lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            List<Panel> panels = new ArrayList<>(4);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (EdgeBlock.has(state, side)) {
                    Direction left = side.getClockWise();
                    boolean deck = level.getBlockState(pos.above()).getBlock() instanceof DeckFrameBlock;
                    panels.add(new Panel(side, !isOn(level, pos.relative(left), side), !isOn(level, pos.relative(left.getOpposite()), side), !isOn(level, pos.above(), side),
                            !isOn(level, pos.below(), side), EdgeBlock.has(state, left), EdgeBlock.has(state, left.getOpposite()), deck));
                }
            }
            return panels;
        }

        private static boolean isOn(BlockAndTintGetter level, BlockPos pos, Direction side) {
            BlockState state = level.getBlockState(pos);
            return state.getBlock() instanceof LatticeBlock && EdgeBlock.has(state, side);
        }

        @Override
        protected Quads build(List<Panel> look) {
            Quads out = new Quads();
            for (Panel panel : look) {
                build(panel, new Joinery(panel.side.getCounterClockWise(), panel.side.getOpposite(), out), out);
            }
            return out;
        }

        private void build(Panel panel, Joinery place, Quads out) {
            // Of two panels at a corner, the left one of the corner covers the end of the other.
            double a0 = panel.turnsLeft ? BACK : 0;
            double a1 = panel.turnsRight ? 16 - FRONT : 16;
            double top = panel.underDeck ? 16 + DeckFrameBlock.CLEAR : 16;
            TextureAtlasSprite lattice = sprite("lattice");
            TextureAtlasSprite frame = sprite("frame");
            for (double y0 = 0; y0 < top; y0 += 16) {
                double y1 = Math.min(top, y0 + 16);
                double middle = (FRONT + BACK) / 2;
                place.block(out.flat(), lattice, Grain.ACROSS, 1, a0, y0, middle, a1, y1, middle, Face.FRONT);
                place.block(out.flat(), lattice, Grain.ACROSS, 1, a0, y0, middle, a1, y1, middle, Face.BACK);
            }
            double low = panel.bottom ? FRAME : 0;
            double high = panel.top ? top - FRAME : top;
            if (panel.bottom) {
                place.block(out.flat(), frame, Grain.ACROSS, 1, a0, 0, FRONT, a1, FRAME, BACK, Face.values());
            }
            if (panel.top) {
                place.block(out.flat(), frame, Grain.ACROSS, 1, a0, high, FRONT, a1, top, BACK, Face.values());
            }
            if (panel.left) {
                place.block(out.flat(), frame, Grain.UP, 1, a0, low, FRONT, a0 + FRAME, high, BACK, Face.LEFT, Face.RIGHT, Face.FRONT, Face.BACK);
            }
            if (panel.right) {
                place.block(out.flat(), frame, Grain.UP, 1, a1 - FRAME, low, FRONT, a1, high, BACK, Face.LEFT, Face.RIGHT, Face.FRONT, Face.BACK);
            }
        }
    }
}
