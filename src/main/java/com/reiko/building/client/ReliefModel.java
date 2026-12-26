package com.reiko.building.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.reiko.building.block.CavityFrameBlock;
import com.reiko.building.block.FloorFrameBlock;
import com.reiko.building.block.RoofFrameBlock;
import com.reiko.building.block.StairFrameBlock;
import com.reiko.building.block.WallFrameBlock;
import com.reiko.building.roof.RoofShape;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelState;
import net.minecraft.client.resources.model.MultiPartBakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.RenderTypeGroup;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IModelBuilder;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;
import net.neoforged.neoforge.common.util.ConcatenatedListView;
import net.neoforged.neoforge.common.util.TriState;
import org.apache.commons.lang3.tuple.Pair;

/**
 * Ordinary block elements that stand out of a flat finish. The game lights the edge of a brick or a board from the
 * block beside it, which for a wall is the inside of the next wall, where it is dark. Elements here name the side
 * their finish faces ("front"). Edges that hide together with that side are drawn in a layer of their own without
 * smooth lighting, because only then does the game light them from the open side of the wall.
 *
 * Elements marked "open_top" close the hollows behind laps and battens at the top of a wall, or where a roof meets it.
 * They are left out where the finish goes on above.
 *
 * A model marked "along_walls" is laid from west to east, and turns with the wall that its block is part of.
 */
public class ReliefModel implements IUnbakedGeometry<ReliefModel> {
    /** Vanilla draws grass blocks in this layer, so it is rarely an extra one. No other model of this mod uses it. */
    static final RenderType EDGE_LAYER = RenderType.cutoutMipped();
    private static final int VERTEX_SIZE = DefaultVertexFormat.BLOCK.getVertexSize() / Integer.BYTES;
    private static final int COLOR = DefaultVertexFormat.BLOCK.getOffset(VertexFormatElement.COLOR) / Integer.BYTES;

    private static final ModelProperty<Set<Direction>> OPEN_TOP = new ModelProperty<>();
    /** The roof or stairs that rest on a wall. The wall carries on up to them. */
    private static final ModelProperty<SlopeAbove> SLOPE_ABOVE = new ModelProperty<>();

    /** The side of an outside corner that a roof hides. The other side still needs the edge of its finish. */
    private static final ModelProperty<Direction> HIDDEN_AT_CORNER = new ModelProperty<>();

    private static final ModelProperty<RoughInLook> ROUGH_IN = new ModelProperty<>();

    private static final Set<Direction> ALL_SIDES = EnumSet.allOf(Direction.class);

    /** @param gap how far below the slope the wall stops */
    private record SlopeAbove(int slopes, double gap) {
    }

    private record Part(BlockElement element, @Nullable Direction front, boolean onlyOpenTop) {
        boolean isEdge(Direction side, BlockElementFace face) {
            return front != null && side.getAxis() != front.getAxis() && face.cullForDirection() == front;
        }
    }

    private final List<Part> parts;
    private final boolean alongWalls;

    private ReliefModel(List<Part> parts, boolean alongWalls) {
        this.parts = parts;
        this.alongWalls = alongWalls;
    }

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites,
                           ModelState state, ItemOverrides overrides) {
        BakedModel model = bake(context, sprites, state, overrides);
        return alongWalls ? new AlongWalls(model, bake(context, sprites, BlockModelRotation.X0_Y90, overrides)) : model;
    }

    private BakedModel bake(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        Map<Direction, BakedModel[]> openTop = new EnumMap<>(Direction.class);
        for (Part part : parts) {
            if (part.onlyOpenTop) {
                openTop.computeIfAbsent(state.getRotation().rotateTransform(part.front),
                        side -> bake(context, sprites, state, overrides, other -> other.onlyOpenTop && other.front == part.front));
            }
        }
        return new Baked(bake(context, sprites, state, overrides, part -> !part.onlyOpenTop), openTop);
    }

    /** The faces and the edges of some of the parts. */
    private BakedModel[] bake(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, ModelState state,
                              ItemOverrides overrides, Predicate<Part> chosen) {
        TextureAtlasSprite particle = sprites.apply(context.getMaterial("particle"));
        IModelBuilder<?> faces = IModelBuilder.of(context.useAmbientOcclusion(), context.useBlockLight(), context.isGui3d(),
                context.getTransforms(), overrides, particle, RenderTypeGroup.EMPTY);
        IModelBuilder<?> edges = IModelBuilder.of(false, context.useBlockLight(), context.isGui3d(),
                context.getTransforms(), overrides, particle, RenderTypeGroup.EMPTY);
        for (Part part : parts) {
            if (!chosen.test(part)) {
                continue;
            }
            part.element.faces.forEach((side, face) -> {
                BakedQuad quad = BlockModel.bakeFace(part.element, face, sprites.apply(context.getMaterial(face.texture())), side, state);
                boolean edge = part.isEdge(side, face);
                IModelBuilder<?> builder = edge ? edges : faces;
                if (edge) {
                    quad = litFrom(quad, state.getRotation().rotateTransform(part.front));
                }
                if (face.cullForDirection() == null) {
                    builder.addUnculledFace(quad);
                } else {
                    builder.addCulledFace(state.getRotation().rotateTransform(face.cullForDirection()), quad);
                }
            });
        }
        return new BakedModel[] {faces.build(), edges.build()};
    }

    /** Lights a face from the block in front of the wall, but shades it by the way that it faces itself. */
    static BakedQuad litFrom(BakedQuad edge, Direction front) {
        if (edge.getDirection() == front || !edge.isShade()) {
            return new BakedQuad(edge.getVertices(), edge.getTintIndex(), front, edge.getSprite(), edge.isShade(), false);
        }
        int shade = switch (edge.getDirection()) {
            case UP -> 240;
            case DOWN -> 140;
            default -> 190;
        };
        int[] vertices = edge.getVertices().clone();
        for (int i = COLOR; i < vertices.length; i += VERTEX_SIZE) {
            vertices[i] = 0xFF000000 | shade << 16 | shade << 8 | shade;
        }
        return new BakedQuad(vertices, edge.getTintIndex(), front, edge.getSprite(), edge.isShade(), false);
    }

    /** The faces of a finish, and its edges in their own layer. What shows on an open top is kept by the side it faces. */
    private static final class Baked extends BakedModelWrapper<BakedModel> {
        private final BakedModel edges;
        private final Map<Direction, BakedModel[]> openTop;

        private Baked(BakedModel[] always, Map<Direction, BakedModel[]> openTop) {
            super(always[0]);
            this.edges = always[1];
            this.openTop = openTop;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
            return getQuads(state, side, random, ModelData.EMPTY, null);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer) {
            List<List<BakedQuad>> shown = new ArrayList<>(4);
            boolean showFaces = layer != EDGE_LAYER;
            boolean showEdges = layer == EDGE_LAYER || layer == null;
            if (showFaces) {
                shown.add(originalModel.getQuads(state, side, random, data, null));
            }
            if (showEdges) {
                shown.add(edges.getQuads(state, side, random, data, null));
            }
            Set<Direction> open = openTop.isEmpty() ? null : data.get(OPEN_TOP);
            if (open != null) {
                openTop.forEach((front, models) -> {
                    if (showFaces && open.contains(front)) {
                        shown.add(models[0].getQuads(state, side, random, data, null));
                    }
                    if (showEdges && open.contains(front)) {
                        shown.add(models[1].getQuads(state, side, random, data, null));
                    }
                });
            }
            return shown.size() == 1 ? shown.getFirst() : ConcatenatedListView.of(shown);
        }

        @Override
        public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
            return ChunkRenderTypeSet.union(super.getRenderTypes(state, random, data), ChunkRenderTypeSet.of(EDGE_LAYER));
        }

        @Override
        public TriState useAmbientOcclusion(BlockState state, ModelData data, RenderType layer) {
            return smoothLighting(super.useAmbientOcclusion(state, data, layer), layer);
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
            originalModel.applyTransform(context, pose, leftHand);
            return this;
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            return List.of(this);
        }
    }

    /** Runs along x, or along z where only that way the same block goes on. Corners and single blocks run along x. */
    private static final class AlongWalls extends BakedModelWrapper<BakedModel> {
        private static final ModelProperty<Boolean> ALONG_Z = new ModelProperty<>();

        private final BakedModel alongZ;

        private AlongWalls(BakedModel alongX, BakedModel alongZ) {
            super(alongX);
            this.alongZ = alongZ;
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
            return originalModel.getQuads(state, side, random);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer) {
            return (data.has(ALONG_Z) ? alongZ : originalModel).getQuads(state, side, random, data, layer);
        }

        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            boolean x = false;
            boolean z = false;
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (level.getBlockState(pos.relative(side)).is(state.getBlock())) {
                    x |= side.getAxis() == Direction.Axis.X;
                    z |= side.getAxis() == Direction.Axis.Z;
                }
            }
            return z && !x ? data.derive().with(ALONG_Z, true).build() : data;
        }

        @Override
        public BakedModel applyTransform(ItemDisplayContext context, PoseStack pose, boolean leftHand) {
            originalModel.applyTransform(context, pose, leftHand);
            return this;
        }

        @Override
        public List<BakedModel> getRenderPasses(ItemStack stack, boolean fabulous) {
            return List.of(this);
        }
    }

    /** A multipart asks only its first part about smooth lighting, so it has to be told about the edges. It also looks above walls, and adds what runs through them. */
    static final class MultiPart extends MultiPartBakedModel {
        MultiPart(List<Pair<Predicate<BlockState>, BakedModel>> selectors) {
            super(selectors);
        }

        @Override
        public TriState useAmbientOcclusion(BlockState state, ModelData data, RenderType layer) {
            return layer == RenderType.cutout() && data.has(ROUGH_IN) ? TriState.FALSE : smoothLighting(super.useAmbientOcclusion(state, data, layer), layer);
        }

        @Override
        public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer) {
            List<BakedQuad> frame = frameQuads(state, side, random, data, layer);
            RoughInLook roughIn = side == null ? data.get(ROUGH_IN) : null;
            return roughIn == null ? frame : ConcatenatedListView.of(frame, roughIn.quads(layer));
        }

        private List<BakedQuad> frameQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random, ModelData data, @Nullable RenderType layer) {
            SlopeAbove above = data.get(SLOPE_ABOVE);
            Direction hidden = data.get(HIDDEN_AT_CORNER);
            if (above == null && hidden == null || side == Direction.UP || side == Direction.DOWN || layer != null && layer != EDGE_LAYER) {
                return super.getQuads(state, side, random, data, layer);
            }
            List<BakedQuad> quads = new ArrayList<>(super.getQuads(state, side, random, data, layer));
            if (hidden != null && side != null && side.getAxis() != hidden.getAxis()) {
                for (BakedQuad quad : super.getQuads(state, hidden, random, data, layer)) {
                    if (Polygons.isOn(quad, side)) {
                        quads.add(quad);
                    }
                }
            }
            if (above == null) {
                return quads;
            }
            // The top goes with the edges, as smooth lighting only works inside the block.
            Polygons.carryUp(super.getQuads(state, side, random, data, null), above.slopes, 16, above.gap, 1, quads);
            return quads;
        }

        @Override
        public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
            ChunkRenderTypeSet usual = super.getRenderTypes(state, random, data);
            if (data.has(SLOPE_ABOVE) || data.has(HIDDEN_AT_CORNER)) {
                usual = ChunkRenderTypeSet.union(usual, ChunkRenderTypeSet.of(EDGE_LAYER));
            }
            RoughInLook roughIn = data.get(ROUGH_IN);
            return roughIn == null ? usual : ChunkRenderTypeSet.union(usual, roughIn.layers());
        }

        @Override
        public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
            ModelData own = super.getModelData(level, pos, state, data);
            RoughInLook roughIn = state.getBlock() instanceof CavityFrameBlock ? RoughInLook.of(level, pos, state, data) : null;
            if (roughIn != null) {
                own = own.derive().with(ROUGH_IN, roughIn).build();
            }
            if (!(state.getBlock() instanceof WallFrameBlock wall)) {
                return own;
            }
            if (wall.kind() == WallFrameBlock.Kind.OUTSIDE_CORNER) {
                Direction facing = state.getValue(WallFrameBlock.FACING);
                for (Direction side : new Direction[] {facing, facing.getClockWise()}) {
                    if (level.getBlockState(pos.relative(side)).getBlock() instanceof RoofFrameBlock && !Block.shouldRenderFace(state, level, pos, side, pos.relative(side))) {
                        own = own.derive().with(HIDDEN_AT_CORNER, side).build();
                    }
                }
            }
            BlockState above = level.getBlockState(pos.above());
            if (RoofLook.carriesWall(state, above)) {
                return own.derive().with(SLOPE_ABOVE, new SlopeAbove(RoofShape.slopes(level, pos.above(), above), RoofMesher.DECK)).build();
            }
            if (above.getBlock() instanceof StairFrameBlock) {
                return own.derive().with(SLOPE_ABOVE, new SlopeAbove(RoofShape.uniform(above.getValue(StairFrameBlock.FACING)), StairFrameBlock.DEPTH)).build();
            }
            Set<Direction> open = openTops(level, pos, state);
            return open.isEmpty() ? own : own.derive().with(OPEN_TOP, open).build();
        }

        /**
         * The sides of a wall whose finish ends at its top. Joists over a wall cover its top but leave the hollows in
         * front of it open, and so does an eave in front of the wall above.
         */
        private static Set<Direction> openTops(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            BlockPos above = pos.above();
            BlockState next = level.getBlockState(above);
            WallFrameBlock wall = next.getBlock() instanceof WallFrameBlock frame ? frame : null;
            if (next.getBlock() instanceof FloorFrameBlock || wall == null && Block.shouldRenderFace(state, level, pos, Direction.UP, above)) {
                return ALL_SIDES;
            }
            Set<Direction> open = EnumSet.noneOf(Direction.class);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (wall != null && !wall.covers(next, side) || !Block.shouldRenderFace(next, level, above, side, above.relative(side))) {
                    open.add(side);
                }
            }
            return open;
        }
    }

    private static TriState smoothLighting(TriState usual, RenderType layer) {
        return layer == EDGE_LAYER ? TriState.FALSE : usual;
    }

    public static final class Loader implements IGeometryLoader<ReliefModel> {
        @Override
        public ReliefModel read(JsonObject json, JsonDeserializationContext context) {
            List<Part> parts = new ArrayList<>();
            for (JsonElement element : GsonHelper.getAsJsonArray(json, "elements")) {
                String front = GsonHelper.getAsString(element.getAsJsonObject(), "front", null);
                boolean openTop = GsonHelper.getAsBoolean(element.getAsJsonObject(), "open_top", false);
                parts.add(new Part(context.deserialize(element, BlockElement.class), front == null ? null : Direction.byName(front), openTop));
            }
            return new ReliefModel(parts, GsonHelper.getAsBoolean(json, "along_walls", false));
        }
    }
}
