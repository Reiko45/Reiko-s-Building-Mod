package com.reiko.building.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import com.reiko.building.block.CavityFrameBlock;
import com.reiko.building.block.FloorFrameBlock;
import com.reiko.building.block.StairFrameBlock;
import com.reiko.building.block.WallFrameBlock;
import com.reiko.building.layer.BuildLayer;
import com.reiko.building.roof.RoofShape;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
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
 * Elements that name a gap ("closes") are only drawn where that gap shows, see Gap.
 *
 * A model marked "along_walls" is laid from west to east, and turns with the wall that its block is part of.
 */
public class ReliefModel implements IUnbakedGeometry<ReliefModel> {
    /** Vanilla draws grass blocks in this layer, so it is rarely an extra one. No other model of this mod uses it. */
    static final RenderType EDGE_LAYER = RenderType.cutoutMipped();
    private static final int VERTEX_SIZE = DefaultVertexFormat.BLOCK.getVertexSize() / Integer.BYTES;
    private static final int COLOR = DefaultVertexFormat.BLOCK.getOffset(VertexFormatElement.COLOR) / Integer.BYTES;

    /** Where a finish leaves hollows open that its own faces don't cover. */
    private enum Gap {
        /** Behind laps and battens at the top of a wall, or where a roof meets it. */
        TOP,
        /** Joints at the foot of a wall. */
        BOTTOM,
        /** Beside the edge of a corner whose other side is hidden. */
        CORNER,
        /** Joints that run into a wall at a right angle, as in the corner of a room. */
        INNER,
        /** Pieces that end in the open or beside another finish. */
        OUTER,
        /** The panel below the joints, where the next one hides its end but has a finish with deeper joints. */
        RIM
    }

    /**
     * A gap that shows in a wall.
     *
     * @param front  the side of the block that it is on
     * @param toward the end of that side where it is, for the kinds that can be at any of the four
     */
    private record Opening(Gap gap, Direction front, @Nullable Direction toward) {
        private Opening(Gap gap, Direction front) {
            this(gap, front, null);
        }

        private boolean isAtFoot() {
            return gap == Gap.BOTTOM || toward == Direction.DOWN;
        }
    }

    private static final ModelProperty<Set<Opening>> GAPS = new ModelProperty<>();
    /** The roof or stairs that rest on a wall. The wall carries on up to them. */
    private static final ModelProperty<SlopeAbove> SLOPE_ABOVE = new ModelProperty<>();

    private static final ModelProperty<RoughInLook> ROUGH_IN = new ModelProperty<>();

    private static final Set<Direction> ALL_SIDES = EnumSet.allOf(Direction.class);

    /**
     * @param eaves the slopes that end in an eave right over the wall, see {@link Polygons#carryUp}
     * @param gap   how far below the slope the wall stops
     */
    private record SlopeAbove(int slopes, int eaves, double gap) {
    }

    private record Part(BlockElement element, @Nullable Direction front, @Nullable Opening closes) {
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
        Map<Opening, BakedModel[]> closing = new HashMap<>();
        for (Part part : parts) {
            if (part.closes != null) {
                Direction toward = part.closes.toward;
                closing.computeIfAbsent(new Opening(part.closes.gap, state.getRotation().rotateTransform(part.front), toward == null ? null : state.getRotation().rotateTransform(toward)),
                        opening -> bake(context, sprites, state, overrides, other -> part.closes.equals(other.closes)));
            }
        }
        return new Baked(bake(context, sprites, state, overrides, part -> part.closes == null), closing);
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
                    // Smooth lighting would darken the corner of a room, but these don't have it.
                    boolean inCorner = part.closes != null && part.closes.gap == Gap.INNER;
                    quad = litFrom(quad, state.getRotation().rotateTransform(part.front), inCorner ? .8F : 1);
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
        return litFrom(edge, front, 1);
    }

    private static BakedQuad litFrom(BakedQuad edge, Direction front, float brightness) {
        if (edge.getDirection() == front || !edge.isShade()) {
            return new BakedQuad(edge.getVertices(), edge.getTintIndex(), front, edge.getSprite(), edge.isShade(), false);
        }
        int shade = Math.round(brightness * switch (edge.getDirection()) {
            case UP -> 240;
            case DOWN -> 140;
            default -> 190;
        });
        int[] vertices = edge.getVertices().clone();
        for (int i = COLOR; i < vertices.length; i += VERTEX_SIZE) {
            vertices[i] = 0xFF000000 | shade << 16 | shade << 8 | shade;
        }
        return new BakedQuad(vertices, edge.getTintIndex(), front, edge.getSprite(), edge.isShade(), false);
    }

    /** The faces of a finish, and its edges in their own layer. What closes a gap is kept by the place of the gap. */
    private static final class Baked extends BakedModelWrapper<BakedModel> {
        private final BakedModel edges;
        private final Map<Opening, BakedModel[]> closing;

        private Baked(BakedModel[] always, Map<Opening, BakedModel[]> closing) {
            super(always[0]);
            this.edges = always[1];
            this.closing = closing;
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
            Set<Opening> gaps = closing.isEmpty() ? null : data.get(GAPS);
            if (gaps != null) {
                for (Opening opening : gaps) {
                    BakedModel[] models = closing.get(opening);
                    if (models != null && showFaces) {
                        shown.add(models[0].getQuads(state, side, random, data, null));
                    }
                    if (models != null && showEdges) {
                        shown.add(models[1].getQuads(state, side, random, data, null));
                    }
                }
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
            if (above == null || side == Direction.UP || side == Direction.DOWN || layer != null && layer != EDGE_LAYER) {
                return super.getQuads(state, side, random, data, layer);
            }
            List<BakedQuad> quads = new ArrayList<>(super.getQuads(state, side, random, data, layer));
            // The top goes with the edges, as smooth lighting only works inside the block.
            Set<Opening> gaps = data.get(GAPS);
            if (gaps != null) {
                // What lies at the foot of this block has no place in the one above.
                Set<Opening> others = new HashSet<>(gaps);
                others.removeIf(Opening::isAtFoot);
                data = data.derive().with(GAPS, others).build();
            }
            Polygons.carryUp(super.getQuads(state, side, random, data, null), above.slopes, above.eaves, 16, above.gap, 1, quads);
            return quads;
        }

        @Override
        public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
            ChunkRenderTypeSet usual = super.getRenderTypes(state, random, data);
            if (data.has(SLOPE_ABOVE)) {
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
            Set<Opening> gaps = new HashSet<>();
            openBottoms(level, pos, state, wall).forEach(side -> gaps.add(new Opening(Gap.BOTTOM, side)));
            if (wall.kind().isCorner()) {
                besideHidden(level, pos, state).forEach(side -> gaps.add(new Opening(Gap.CORNER, side)));
            }
            addEnds(level, pos, state, wall, gaps);
            BlockState above = level.getBlockState(pos.above());
            SlopeAbove slope = null;
            if (RoofLook.carriesWall(state, above)) {
                RoofShape roof = RoofShape.of(level, pos.above(), above);
                slope = new SlopeAbove(roof.slopes(), roof.reach() ? 0 : roof.eaves(), RoofMesher.DECK);
            } else if (above.getBlock() instanceof StairFrameBlock) {
                slope = new SlopeAbove(RoofShape.uniform(above.getValue(StairFrameBlock.FACING)), 0, StairFrameBlock.DEPTH);
            } else {
                openTops(level, pos, state).forEach(side -> gaps.add(new Opening(Gap.TOP, side)));
            }
            if (slope != null) {
                own = own.derive().with(SLOPE_ABOVE, slope).build();
            }
            return gaps.isEmpty() ? own : own.derive().with(GAPS, gaps).build();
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

        /**
         * The sides of a wall with nothing to see at the bottom of their joints. A wall below only shows its top there
         * while its own side shows, which it doesn't in the ground.
         */
        private static Set<Direction> openBottoms(BlockAndTintGetter level, BlockPos pos, BlockState state, WallFrameBlock wall) {
            Set<Direction> open = EnumSet.noneOf(Direction.class);
            BlockPos below = pos.below();
            BlockState next = level.getBlockState(below);
            if (!(next.getBlock() instanceof WallFrameBlock) && Block.isFaceFull(next.getOcclusionShape(level, below), Direction.UP)) {
                return open;
            }
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (wall.covers(state, side) && !(next.getBlock() instanceof WallFrameBlock other && other.covers(next, side)
                        && Block.shouldRenderFace(next, level, below, side, below.relative(side)))) {
                    open.add(side);
                }
            }
            return open;
        }

        /** The ends of each side where its finish doesn't go on in the next block. */
        private static void addEnds(BlockAndTintGetter level, BlockPos pos, BlockState state, WallFrameBlock wall, Set<Opening> gaps) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                BuildLayer finish = wall.layerOn(state, side);
                if (finish == null || finish.stage() == 0) {
                    continue;
                }
                for (Direction toward : Direction.values()) {
                    if (toward.getAxis() == side.getAxis() || wall.kind().isCorner() && wall.covers(state, toward)) {
                        continue;
                    }
                    BlockPos beside = pos.relative(toward);
                    BlockState next = level.getBlockState(beside);
                    boolean endShows = Block.shouldRenderFace(state, level, pos, toward, beside);
                    boolean besideSlope = toward.getAxis().isHorizontal() && (RoofShape.isRoof(next) || next.getBlock() instanceof StairFrameBlock);
                    if (besideSlope && level.getBlockState(beside.below()).getBlock() instanceof WallFrameBlock) {
                        // The wall below goes on up to the slope.
                        beside = beside.below();
                        next = level.getBlockState(beside);
                    }
                    if (next.getBlock() instanceof WallFrameBlock other) {
                        BuildLayer carriesOn = other.layerOn(next, side);
                        if (carriesOn != null && carriesOn.stage() > 0 && Block.shouldRenderFace(next, level, beside, side, beside.relative(side))) {
                            if (carriesOn != finish) {
                                gaps.add(new Opening(Gap.OUTER, side, toward));
                                if (!endShows) {
                                    gaps.add(new Opening(Gap.RIM, side, toward));
                                }
                            }
                        } else if (carriesOn != null && carriesOn.stage() == 0) {
                            addOpenEnd(side, toward, gaps);
                        } else if (!other.covers(next, toward.getOpposite())) {
                            gaps.add(new Opening(Gap.INNER, side, toward));
                        }
                    } else if (!(next.getBlock() instanceof CavityFrameBlock) && !Block.isFaceFull(next.getOcclusionShape(level, beside), toward.getOpposite())) {
                        addOpenEnd(side, toward, gaps);
                        if (besideSlope) {
                            gaps.add(new Opening(Gap.INNER, side, toward));
                        }
                    }
                }
            }
        }

        private static void addOpenEnd(Direction side, Direction toward, Set<Opening> gaps) {
            // The top of a wall is closed in its own way there, see openTops.
            if (toward != Direction.UP) {
                gaps.add(new Opening(Gap.OUTER, side, toward));
            }
        }

        /** The sides of a corner that show while the other one is hidden by a neighbour. */
        private static Set<Direction> besideHidden(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            Direction facing = state.getValue(WallFrameBlock.FACING);
            Direction other = facing.getClockWise();
            boolean facingShows = Block.shouldRenderFace(state, level, pos, facing, pos.relative(facing));
            boolean otherShows = Block.shouldRenderFace(state, level, pos, other, pos.relative(other));
            return facingShows == otherShows ? Set.of() : EnumSet.of(facingShows ? facing : other);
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
                String closes = GsonHelper.getAsString(element.getAsJsonObject(), "closes", null);
                String toward = GsonHelper.getAsString(element.getAsJsonObject(), "toward", null);
                parts.add(new Part(context.deserialize(element, BlockElement.class), front == null ? null : Direction.byName(front), closes == null ? null
                        : new Opening(Gap.valueOf(closes.toUpperCase(Locale.ROOT)), Direction.byName(front), toward == null ? null : Direction.byName(toward))));
            }
            return new ReliefModel(parts, GsonHelper.getAsBoolean(json, "along_walls", false));
        }
    }
}
