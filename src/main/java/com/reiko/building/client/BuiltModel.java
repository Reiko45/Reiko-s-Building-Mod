package com.reiko.building.client;

import com.google.gson.JsonObject;
import com.reiko.building.client.Joinery.Quads;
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
import net.minecraft.client.resources.model.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.IDynamicBakedModel;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.common.util.ConcatenatedListView;
import net.neoforged.neoforge.common.util.TriState;

/**
 * A model that is built from code when a block is first seen, because its look depends on the blocks around it.
 *
 * @param <L> everything that decides the look. Blocks that agree on it share their quads
 */
abstract class BuiltModel<L> implements IDynamicBakedModel {
    /** Past this many looks, which no town has, the ones built so far are dropped. */
    private static final int KEPT = 4096;

    private final ModelProperty<L> look = new ModelProperty<>();
    private final ModelProperty<PlacedLight> lightBelow = new ModelProperty<>();
    private final ModelProperty<PlacedLight> light = new ModelProperty<>();
    private final Map<L, Quads> built = new ConcurrentHashMap<>();
    private final Map<String, TextureAtlasSprite> sprites;
    private final ItemTransforms transforms;
    private final ItemOverrides overrides;
    private final L item;

    /** @param item the look in the inventory */
    BuiltModel(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> loader, List<String> textures, ItemOverrides overrides, L item) {
        Map<String, TextureAtlasSprite> loaded = new HashMap<>();
        for (String name : textures) {
            loaded.put(name, loader.apply(context.getMaterial(name)));
        }
        this.sprites = loaded;
        this.transforms = context.getTransforms();
        this.overrides = overrides;
        this.item = item;
    }

    static List<String> textures(JsonObject json) {
        return List.copyOf(GsonHelper.getAsJsonObject(json, "textures").keySet());
    }

    protected abstract L lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state);

    protected abstract Quads build(L look);

    /** Light for the faces that are lit from the block below, or null to leave that to the game. */
    @Nullable
    protected PlacedLight lightBelow(BlockAndTintGetter level, BlockPos pos, L look) {
        return null;
    }

    /** Light for the other faces without smooth lighting, or null to give all of them that of this block. */
    @Nullable
    protected PlacedLight light(BlockAndTintGetter level, BlockPos pos, L look) {
        return null;
    }

    protected TextureAtlasSprite sprite(String name) {
        return sprites.get(name);
    }

    private Quads quads(ModelData data) {
        L wanted = data.get(look);
        L key = wanted == null ? item : wanted;
        Quads quads = built.get(key);
        if (quads == null) {
            if (built.size() >= KEPT) {
                built.clear();
            }
            quads = build(key);
            built.put(key, quads);
        }
        return quads;
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        L found = lookOf(level, pos, state);
        return data.derive().with(look, found).with(lightBelow, lightBelow(level, pos, found)).with(light, light(level, pos, found)).build();
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer) {
        Quads quads = quads(data);
        if (side != null) {
            Quads kept = quads.sides().get(side);
            List<BakedQuad> below = side != Direction.DOWN || layer != null && layer != ReliefModel.EDGE_LAYER ? List.of() : lit(quads.below(), data.get(lightBelow));
            if (kept == null) {
                return below;
            }
            List<BakedQuad> own = layer == null ? ConcatenatedListView.of(kept.smooth(), kept.flat())
                    : layer == RenderType.solid() ? kept.smooth() : layer == ReliefModel.EDGE_LAYER ? kept.flat() : List.of();
            return below.isEmpty() ? own : ConcatenatedListView.of(own, below);
        }
        if (layer == null) {
            return ConcatenatedListView.of(quads.smooth(), quads.flat(), quads.glass());
        }
        return layer == RenderType.solid() ? quads.smooth() : lit(layer == ReliefModel.EDGE_LAYER ? quads.flat() : quads.glass(), data.get(light));
    }

    private static List<BakedQuad> lit(List<BakedQuad> quads, @Nullable PlacedLight light) {
        return light == null ? quads : light.on(quads);
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        return quads(data).glass().isEmpty() ? ChunkRenderTypeSet.of(RenderType.solid(), ReliefModel.EDGE_LAYER)
                : ChunkRenderTypeSet.of(RenderType.solid(), ReliefModel.EDGE_LAYER, RenderType.translucent());
    }

    /** Only upright faces have smooth lighting, which is why the others are in a layer of their own. */
    @Override
    public TriState useAmbientOcclusion(BlockState state, ModelData data, RenderType layer) {
        return layer == RenderType.solid() ? TriState.DEFAULT : TriState.FALSE;
    }

    @Override
    public boolean useAmbientOcclusion() {
        return true;
    }

    protected TextureAtlasSprite particle(@Nullable L look) {
        return sprite("particle");
    }

    @Override
    public TextureAtlasSprite getParticleIcon(ModelData data) {
        return particle(data.get(look));
    }

    @Override
    public TextureAtlasSprite getParticleIcon() {
        return particle(null);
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
