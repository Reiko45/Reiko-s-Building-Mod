package com.reiko.building.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.reiko.building.block.FridgeBlock;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.layer.ApplianceFinish;
import com.reiko.building.registry.ModBlocks;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;

/** The appliances, and the pans on the stove. What changes while one is in use is up to its renderer. */
public record ApplianceModel(List<String> textures, Kind kind) implements IUnbakedGeometry<ApplianceModel> {
    public enum Kind {
        STOVE(ModBlocks.STOVE),
        FRIDGE(ModBlocks.FRIDGE),
        RANGE_HOOD(ModBlocks.RANGE_HOOD),
        DISHWASHER(ModBlocks.DISHWASHER),
        /** In the middle of the block, on its floor. */
        FRYING_PAN(ModBlocks.STOVE);

        private final Supplier<? extends Block> block;

        Kind(Supplier<? extends Block> block) {
            this.block = block;
        }
    }

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        return new Baked(context, sprites, this, overrides);
    }

    public static final class Loader implements IGeometryLoader<ApplianceModel> {
        @Override
        public ApplianceModel read(JsonObject json, JsonDeserializationContext context) {
            return new ApplianceModel(BuiltModel.textures(json), Kind.valueOf(GsonHelper.getAsString(json, "kind").toUpperCase(Locale.ROOT)));
        }
    }

    static String clad(ApplianceFinish finish) {
        return finish == ApplianceFinish.STAINLESS ? "stainless" : finish.getSerializedName();
    }

    private static final class Baked extends BuiltModel<ApplianceLook> {
        private final Kind kind;

        private Baked(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, ApplianceModel model, ItemOverrides overrides) {
            super(context, sprites, model.textures, overrides, ApplianceLook.ofItem(model.kind.block.get().defaultBlockState()));
            this.kind = model.kind;
        }

        @Override
        protected ApplianceLook lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            return ApplianceLook.of(level, pos, state);
        }

        /** Both halves of a fridge get the light of the brighter one. */
        @Nullable
        @Override
        protected PlacedLight light(BlockAndTintGetter level, BlockPos pos, ApplianceLook look) {
            if (kind != Kind.FRIDGE) {
                return null;
            }
            int own = LevelRenderer.getLightColor(level, pos);
            int both = PlacedLight.brightest(own, LevelRenderer.getLightColor(level, FridgeBlock.isUpper(look.state()) ? pos.below() : pos.above()));
            return both == own ? null : (x, z) -> both;
        }

        /** What does not fill its block, or fills two, is moved to the middle of the picture in the inventory. */
        @Override
        protected Quads build(ApplianceLook look) {
            if (!look.item()) {
                return built(look);
            }
            Quads whole = new Quads();
            switch (kind) {
                case FRIDGE -> {
                    whole.addMoved(built(look), 0, -8, 0);
                    whole.addMoved(built(look.otherHalf()), 0, 8, 0);
                }
                case RANGE_HOOD -> whole.addMoved(built(look), 0, -3.5, 0);
                default -> {
                    return built(look);
                }
            }
            return whole;
        }

        private Quads built(ApplianceLook look) {
            Quads out = new Quads();
            switch (kind) {
                case STOVE -> new StoveMesher(look, this::sprite, out).build();
                case FRIDGE -> new FridgeMesher(look, this::sprite, out).build();
                case RANGE_HOOD -> new HoodMesher(look, this::sprite, out).build();
                case DISHWASHER -> new DishwasherMesher(look, this::sprite, out).build();
                case FRYING_PAN -> new ApplianceMesher(look, this::sprite, out).fryingPan();
            }
            return out;
        }

        @Override
        protected TextureAtlasSprite particle(@Nullable ApplianceLook look) {
            return look == null ? super.particle(null) : sprite(clad(look.finish()));
        }
    }
}
