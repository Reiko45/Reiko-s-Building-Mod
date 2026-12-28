package com.reiko.building.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.reiko.building.client.RoofMesher.Cap;
import com.reiko.building.client.RoofMesher.Materials;
import com.reiko.building.client.RoofMesher.Panel;
import com.reiko.building.porch.PorchRoofs;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.common.util.ConcatenatedListView;
import net.neoforged.neoforge.common.util.TriState;

/**
 * The model of every roof block, steep or low. The file lists the textures and draws the coverings and soffits flat; the rest is
 * built when a block is first seen, because slopes, trim and caps depend on the blocks around it.
 */
public record RoofModel(Map<String, Panel> panels, Map<String, Cap> caps, List<String> textures, boolean low) implements IUnbakedGeometry<RoofModel> {
    private static final ModelProperty<RoofLook.Placed> PLACED = new ModelProperty<>();

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        Map<String, TextureAtlasSprite> loaded = new HashMap<>();
        for (String name : textures) {
            loaded.put(name, sprites.apply(context.getMaterial(name)));
        }
        return new Baked(new Materials(panels, caps, loaded), context.getTransforms(), overrides, low ? RoofLook.LOW_ITEM : RoofLook.ITEM, new ConcurrentHashMap<>());
    }

    private record Baked(Materials materials, ItemTransforms transforms, ItemOverrides overrides, RoofLook item, Map<RoofLook, Map<Direction, List<BakedQuad>>> built)
            implements IDynamicBakedModel {
        /** Far more looks than a town has. Past this the oldest worlds' leftovers are dropped. */
        private static final int KEPT = 4096;

        private Map<Direction, List<BakedQuad>> quads(RoofLook look) {
            Map<Direction, List<BakedQuad>> quads = built.get(look);
            if (quads == null) {
                if (built.size() >= KEPT) {
                    built.clear();
                }
                quads = RoofMesher.build(look, materials);
                built.put(look, quads);
            }
            return quads;
        }

        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            return data.derive().with(PLACED, PorchRoofs.isRoof(state) ? PorchRoofLook.of(level, pos, state) : RoofLook.of(level, pos, state)).build();
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer) {
            RoofLook.Placed placed = data.get(PLACED);
            List<BakedQuad> own = quads(placed == null ? item : placed.look()).getOrDefault(side, List.of());
            List<BakedQuad> borrowed = placed == null ? null : placed.borrowed().get(side);
            return borrowed == null || borrowed.isEmpty() ? own : ConcatenatedListView.of(own, borrowed);
        }

        @Override
        public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
            return ChunkRenderTypeSet.of(RenderType.solid());
        }

        /** Slopes get their shading from their own faces. The game's smooth lighting only understands upright boxes. */
        @Override
        public TriState useAmbientOcclusion(BlockState state, ModelData data, RenderType layer) {
            return TriState.FALSE;
        }

        @Override
        public boolean useAmbientOcclusion() {
            return false;
        }

        @Override
        public TextureAtlasSprite getParticleIcon(ModelData data) {
            RoofLook.Placed placed = data.get(PLACED);
            TextureAtlasSprite covering = placed == null ? null : materials.sprites().get(placed.look().cover().getSerializedName());
            return covering == null ? getParticleIcon() : covering;
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            return materials.sprites().get("lumber");
        }

        @Override
        public boolean isGui3d() {
            return true;
        }

        @Override
        public boolean usesBlockLight() {
            return true;
        }

        @Override
        public boolean isCustomRenderer() {
            return false;
        }

        @Override
        public ItemTransforms getTransforms() {
            return transforms;
        }

        @Override
        public ItemOverrides getOverrides() {
            return overrides;
        }
    }

    public static final class Loader implements IGeometryLoader<RoofModel> {
        @Override
        public RoofModel read(JsonObject json, JsonDeserializationContext context) {
            Map<String, Panel> panels = new HashMap<>();
            GsonHelper.getAsJsonObject(json, "panels").entrySet().forEach(entry -> panels.put(entry.getKey(), new Panel(faces(entry.getValue().getAsJsonArray()))));
            Map<String, Cap> caps = new HashMap<>();
            GsonHelper.getAsJsonObject(json, "caps").entrySet().forEach(entry -> {
                JsonObject cap = entry.getValue().getAsJsonObject();
                caps.put(entry.getKey(), new Cap(GsonHelper.getAsDouble(cap, "edge"), GsonHelper.getAsDouble(cap, "low"), GsonHelper.getAsDouble(cap, "high"),
                        GsonHelper.getAsDouble(cap, "width"), GsonHelper.getAsDouble(cap, "left")));
            });
            return new RoofModel(panels, caps, GsonHelper.getAsJsonObject(json, "textures").keySet().stream().filter(name -> !name.equals("particle")).toList(),
                    GsonHelper.getAsBoolean(json, "low", false));
        }

        private static double[][][] faces(JsonArray json) {
            double[][][] faces = new double[json.size()][][];
            for (int i = 0; i < faces.length; i++) {
                JsonArray corners = json.get(i).getAsJsonArray();
                faces[i] = new double[corners.size()][];
                for (int k = 0; k < corners.size(); k++) {
                    faces[i][k] = corners.get(k).getAsJsonArray().asList().stream().mapToDouble(number -> number.getAsDouble()).toArray();
                }
            }
            return faces;
        }
    }
}
