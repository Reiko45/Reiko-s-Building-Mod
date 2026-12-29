package com.reiko.building.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.reiko.building.block.AirConditionerBlock;
import com.reiko.building.block.CentralFurnaceBlock;
import com.reiko.building.block.FloorFixtureBlock;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.climate.AirDucts;
import com.reiko.building.registry.ModBlocks;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;

/** The furnace and the air conditioner. AirConditionerRenderer adds the fan of the second one. */
public record ClimateModel(List<String> textures, Kind kind) implements IUnbakedGeometry<ClimateModel> {
    private enum Kind {
        CENTRAL_FURNACE(ModBlocks.CENTRAL_FURNACE), AIR_CONDITIONER(ModBlocks.AIR_CONDITIONER);

        private final Supplier<? extends Block> block;

        Kind(Supplier<? extends Block> block) {
            this.block = block;
        }
    }

    enum Wall { NONE, WALL, FOUNDATION }

    /**
     * @param ducts the sides on which ducts start
     * @param wall  what is behind it, for its lines to go into
     * @param item  whether it is the one in the inventory
     */
    record Look(BlockState state, Set<Direction> ducts, Wall wall, boolean item) {
        Direction facing() {
            return state.getValue(FloorFixtureBlock.FACING);
        }
    }

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        return new Baked(context, sprites, this, overrides);
    }

    public static final class Loader implements IGeometryLoader<ClimateModel> {
        @Override
        public ClimateModel read(JsonObject json, JsonDeserializationContext context) {
            return new ClimateModel(BuiltModel.textures(json), Kind.valueOf(GsonHelper.getAsString(json, "kind").toUpperCase(Locale.ROOT)));
        }
    }

    private static final class Baked extends BuiltModel<Look> {
        private Baked(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, ClimateModel model, ItemOverrides overrides) {
            super(context, sprites, model.textures, overrides,
                    new Look(model.kind.block.get().defaultBlockState().setValue(FloorFixtureBlock.FACING, Direction.NORTH), Set.of(), Wall.NONE, true));
        }

        @Override
        protected Look lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            Set<Direction> ducts = EnumSet.noneOf(Direction.class);
            for (Direction side : Direction.values()) {
                if (CentralFurnaceBlock.takesDuct(state, side) && AirDucts.isDuct(level, pos.relative(side))) {
                    ducts.add(side);
                }
            }
            Direction facing = state.getValue(FloorFixtureBlock.FACING);
            BlockPos behind = pos.relative(facing.getOpposite());
            Wall wall = !level.getBlockState(behind).isFaceSturdy(level, behind, facing) ? Wall.NONE
                    : AirConditionerBlock.isOverFoundation(level, pos, state) ? Wall.FOUNDATION : Wall.WALL;
            return new Look(state, ducts, wall, false);
        }

        /** Both halves of a furnace are one thing in the inventory. */
        @Override
        protected Quads build(Look look) {
            Quads out = new Quads();
            if (look.item && look.state.getBlock() instanceof CentralFurnaceBlock) {
                out.addMoved(built(look), 0, -8, 0);
                out.addMoved(built(new Look(look.state.setValue(CentralFurnaceBlock.HALF, DoubleBlockHalf.UPPER), look.ducts, Wall.NONE, true)), 0, 8, 0);
                return out;
            }
            return built(look);
        }

        private Quads built(Look look) {
            Quads out = new Quads();
            if (look.state.getBlock() instanceof CentralFurnaceBlock) {
                new FurnaceMesher(look, this::sprite, out).build();
            } else {
                new ConditionerMesher(look, this::sprite, out).build();
            }
            return out;
        }
    }
}
