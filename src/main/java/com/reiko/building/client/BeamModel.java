package com.reiko.building.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.porch.Beams;
import com.reiko.building.porch.Beams.Piece;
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

/** Beams that are blocks of their own, see {@link Beams}. */
public record BeamModel(List<String> textures) implements IUnbakedGeometry<BeamModel> {
    private static final List<Piece> ITEM = List.of(new Piece(Direction.Axis.X, 8, 0, 16, true, true));

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        return new Baked(context, sprites, textures, overrides);
    }

    public static final class Loader implements IGeometryLoader<BeamModel> {
        @Override
        public BeamModel read(JsonObject json, JsonDeserializationContext context) {
            return new BeamModel(BuiltModel.textures(json));
        }
    }

    private static final class Baked extends BuiltModel<List<Piece>> {
        private Baked(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, List<String> textures, ItemOverrides overrides) {
            super(context, sprites, textures, overrides, ITEM);
        }

        @Override
        protected List<Piece> lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            return Beams.of(level, pos, state);
        }

        @Override
        protected Quads build(List<Piece> look) {
            Quads out = new Quads();
            for (Piece piece : look) {
                Timber.beam(new Joinery(Timber.across(piece.axis()), Timber.along(piece.axis()), out), out.flat(), sprite("beam"),
                        piece.across(), piece.from(), piece.to(), Beams.BOTTOM, 16, piece.lowEnd(), piece.highEnd());
            }
            return out;
        }
    }
}
