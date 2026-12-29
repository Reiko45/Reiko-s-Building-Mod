package com.reiko.building.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.client.MasonryMesher.Facing;
import com.reiko.building.client.MasonryMesher.Stone;
import com.reiko.building.layer.ChimneyCap;
import com.reiko.building.registry.ModBlocks;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;

/** Chimneys, fireplaces and chimney caps. The file says where the bricks and stones of each finish are. */
public record MasonryModel(List<String> textures, Map<String, Facing> facings, boolean fireplace, ChimneyCap cap) implements IUnbakedGeometry<MasonryModel> {
    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        return new Baked(context, sprites, this, overrides);
    }

    public static final class Loader implements IGeometryLoader<MasonryModel> {
        @Override
        public MasonryModel read(JsonObject json, JsonDeserializationContext context) {
            Map<String, Facing> facings = new HashMap<>();
            GsonHelper.getAsJsonObject(json, "facings").entrySet().forEach(entry -> facings.put(entry.getKey(), facing(entry.getValue().getAsJsonObject())));
            ChimneyCap cap = ChimneyCap.valueOf(GsonHelper.getAsString(json, "cap", "none").toUpperCase(Locale.ROOT));
            return new MasonryModel(BuiltModel.textures(json), facings, GsonHelper.getAsBoolean(json, "fireplace", false), cap);
        }

        private static Facing facing(JsonObject json) {
            List<Stone> stones = new ArrayList<>();
            for (double[] n : numbers(GsonHelper.getAsJsonArray(json, "stones"))) {
                stones.add(new Stone(n[0], n[1], n[2], n[3], n[4], n[5]));
            }
            return new Facing(GsonHelper.getAsDouble(json, "base"), stones, numbers(GsonHelper.getAsJsonArray(json, "bricks")));
        }

        private static List<double[]> numbers(JsonArray rows) {
            List<double[]> out = new ArrayList<>();
            for (JsonElement row : rows) {
                out.add(row.getAsJsonArray().asList().stream().mapToDouble(JsonElement::getAsDouble).toArray());
            }
            return out;
        }
    }

    private static final class Baked extends BuiltModel<MasonryLook> {
        private final Map<String, Facing> facings;

        private Baked(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, MasonryModel model, ItemOverrides overrides) {
            super(context, sprites, model.textures, overrides, MasonryLook.ofItem((model.fireplace ? ModBlocks.FIREPLACE : ModBlocks.CHIMNEY).get().defaultBlockState(), model.cap));
            facings = model.facings;
        }

        @Override
        protected MasonryLook lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            return MasonryLook.of(level, pos, state);
        }

        /** A cap on its own is moved down to the middle of the picture in the inventory. */
        @Override
        protected Quads build(MasonryLook look) {
            Quads out = new Quads();
            new MasonryMesher(look, facings.get(look.finish().shape().getSerializedName()), this::sprite, out).build();
            if (!look.capOnly()) {
                return out;
            }
            Quads moved = new Quads();
            moved.addMoved(out, 0, -5, 0);
            return moved;
        }

        @Override
        protected TextureAtlasSprite particle(@Nullable MasonryLook look) {
            return look == null ? super.particle(null) : sprite(MasonryMesher.picture(look.finish(), 0));
        }
    }
}
