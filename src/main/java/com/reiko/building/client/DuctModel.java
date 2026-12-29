package com.reiko.building.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.reiko.building.block.CentralFurnaceBlock;
import com.reiko.building.block.DuctBlock;
import com.reiko.building.climate.VentFinish;
import com.reiko.building.client.Joinery.Quads;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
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

/** A duct in the open, with what holds it up and the vent in it. */
public record DuctModel(List<String> textures) implements IUnbakedGeometry<DuctModel> {
    private enum Support {
        NONE, STRAPS, LEGS
    }

    /**
     * @param arms the sides on which it goes on
     * @param ends those of them where it goes into a wall, floor or ceiling
     */
    private record Look(Set<Direction> arms, Set<Direction> ends, Support support, VentFinish vent, Direction side, boolean open) {
    }

    private static final Look ITEM = new Look(Set.of(Direction.NORTH, Direction.SOUTH), Set.of(Direction.NORTH, Direction.SOUTH), Support.NONE, VentFinish.NONE, Direction.DOWN, true);

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        return new Baked(context, sprites, textures, overrides);
    }

    public static final class Loader implements IGeometryLoader<DuctModel> {
        @Override
        public DuctModel read(JsonObject json, JsonDeserializationContext context) {
            return new DuctModel(BuiltModel.textures(json));
        }
    }

    private static final class Baked extends BuiltModel<Look> {
        private Baked(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, List<String> textures, ItemOverrides overrides) {
            super(context, sprites, textures, overrides, ITEM);
        }

        @Override
        protected Look lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            int mask = DuctBlock.arms(level, pos, state);
            Set<Direction> arms = EnumSet.noneOf(Direction.class);
            Set<Direction> ends = EnumSet.noneOf(Direction.class);
            for (Direction side : Direction.values()) {
                if ((mask & 1 << side.ordinal()) != 0) {
                    arms.add(side);
                    BlockState next = level.getBlockState(pos.relative(side));
                    if (!(next.getBlock() instanceof DuctBlock) && !(next.getBlock() instanceof CentralFurnaceBlock)) {
                        ends.add(side);
                    }
                }
            }
            return new Look(arms, ends, support(level, pos, state, arms), state.getValue(DuctBlock.VENT), state.getValue(DuctBlock.SIDE), state.getValue(DuctBlock.OPEN));
        }

        /** Only what lies between two others, or ends in the air, needs holding up. */
        private static Support support(BlockAndTintGetter level, BlockPos pos, BlockState state, Set<Direction> arms) {
            if (arms.contains(Direction.UP) || arms.contains(Direction.DOWN)) {
                return Support.NONE;
            }
            if (!DuctBlock.hasVent(state, Direction.UP) && level.getBlockState(pos.above()).isFaceSturdy(level, pos.above(), Direction.DOWN)) {
                return Support.STRAPS;
            }
            return !DuctBlock.hasVent(state, Direction.DOWN) && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP) ? Support.LEGS : Support.NONE;
        }

        @Override
        protected Quads build(Look look) {
            Quads out = new Quads();
            DuctMesher mesher = new DuctMesher(this::sprite, out.flat());
            mesher.duct(DuctBlock.NEAR, look.arms, Set.of(), look.ends);
            if (look.vent != VentFinish.NONE) {
                mesher.ventOnDuct(look.side, look.vent, look.open);
            }
            if (look.support != Support.NONE) {
                boolean alongX = look.arms.contains(Direction.EAST) || look.arms.contains(Direction.WEST);
                boolean alongZ = look.arms.contains(Direction.SOUTH) || look.arms.contains(Direction.NORTH);
                boolean ventOnX = look.vent != VentFinish.NONE && look.side.getAxis() == Direction.Axis.X;
                if (!alongX || !alongZ) {
                    mesher.support(alongX || !alongZ && ventOnX ? Direction.Axis.X : Direction.Axis.Z, look.support == Support.STRAPS);
                }
            }
            return out;
        }
    }
}
