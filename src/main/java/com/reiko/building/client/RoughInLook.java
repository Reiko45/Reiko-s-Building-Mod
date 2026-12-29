package com.reiko.building.client;

import com.mojang.math.Transformation;
import com.reiko.building.BuildingMod;
import com.reiko.building.block.BreakerPanelBlock;
import com.reiko.building.block.FloorFrameBlock;
import com.reiko.building.block.LightFixture;
import com.reiko.building.block.WallFrameBlock;
import com.reiko.building.climate.AirDucts;
import com.reiko.building.climate.Ducting;
import com.reiko.building.climate.VentFinish;
import com.reiko.building.compat.BuildCraftClient;
import com.reiko.building.layer.CeilingLayer;
import com.reiko.building.layer.FloorLayer;
import com.reiko.building.roughin.Cable;
import com.reiko.building.roughin.Device;
import com.reiko.building.roughin.RoughIn;
import com.reiko.building.roughin.Wiring;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.BlockElement;
import net.minecraft.client.renderer.block.model.BlockElementFace;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.BlockModel;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.BlockModelRotation;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.QuadTransformers;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * What is seen of the cables, boxes, ducts and pipes in one frame. All of it is lit from the open side of the frame, because
 * the light inside a wall is that of the wall and not of the room.
 *
 * @param wiring cables, devices, ducts and vents, drawn along with the edges of the finish
 * @param pipe the solid parts of a pipe
 * @param glass the clear parts of a pipe
 */
public record RoughInLook(List<BakedQuad> wiring, List<BakedQuad> pipe, List<BakedQuad> glass) {
    /** How deep the boards on a frame reach into its block. */
    public static final float BOARDS = 2;
    private static final float THICKNESS = 0.8F;
    /** Each cable has a corner of the frame to itself, so that colors never touch and always line up from frame to frame. */
    private static final float NEAR = 2.6F;
    private static final float FAR = 13.4F;
    private static final Map<Cable, Vector3f> LANES = new EnumMap<>(Map.of(
            Cable.YELLOW, new Vector3f(NEAR, NEAR, NEAR),
            Cable.RED, new Vector3f(FAR, FAR, NEAR),
            Cable.BLUE, new Vector3f(FAR, NEAR, FAR),
            Cable.WHITE, new Vector3f(NEAR, FAR, FAR)));
    /** Where cables go into a box: how far behind the face of the wall, how high for the first color, and its sides. */
    private static final float BOX_DEPTH = 3.6F;
    private static final float BOX_LOWEST = 6.5F;
    private static final float BOX_LEFT = 6;
    private static final float BOX_RIGHT = 10;

    private enum Fitting {
        ELECTRICAL_BOX_OPEN, ELECTRICAL_BOX_COVERED, OUTLET, LIGHT_SWITCH_OFF, LIGHT_SWITCH_ON;

        private ModelResourceLocation model() {
            return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "block/" + name().toLowerCase(Locale.ROOT)));
        }
    }

    /** Set whenever resources load, which is before any wall is drawn. */
    private static volatile Map<Cable, TextureAtlasSprite> jackets = Map.of();
    private static volatile Map<String, TextureAtlasSprite> metals = Map.of();
    private static volatile Map<Fitting, Map<Direction, List<BakedQuad>>> fittings = Map.of();

    static void registerModels(ModelEvent.RegisterAdditional event) {
        for (Fitting fitting : Fitting.values()) {
            event.register(fitting.model());
        }
    }

    static void collectModels(ModelEvent.ModifyBakingResult event) {
        Map<Cable, TextureAtlasSprite> sprites = new EnumMap<>(Cable.class);
        for (Cable cable : Cable.values()) {
            sprites.put(cable, sprite(event, cable.getSerializedName() + "_cable"));
        }
        jackets = sprites;
        Map<String, TextureAtlasSprite> sheets = new HashMap<>();
        for (VentFinish finish : VentFinish.values()) {
            sheets.put(DuctMesher.picture(finish), sprite(event, DuctMesher.picture(finish)));
        }
        sheets.put(DuctMesher.METAL, sprite(event, DuctMesher.METAL));
        sheets.put(DuctMesher.HOLLOW, sprite(event, DuctMesher.HOLLOW));
        metals = sheets;

        Map<Fitting, Map<Direction, List<BakedQuad>>> turned = new EnumMap<>(Fitting.class);
        for (Fitting fitting : Fitting.values()) {
            BakedModel model = event.getModels().get(fitting.model());
            Map<Direction, List<BakedQuad>> bySide = new EnumMap<>(Direction.class);
            for (Direction side : Direction.Plane.HORIZONTAL) {
                bySide.put(side, model.getQuads(null, null, RandomSource.create(), ModelData.EMPTY, null).stream().map(quad -> turn(quad, side)).toList());
            }
            turned.put(fitting, bySide);
        }
        fittings = turned;
    }

    private static TextureAtlasSprite sprite(ModelEvent.ModifyBakingResult event, String name) {
        return event.getTextureGetter().apply(new Material(TextureAtlas.LOCATION_BLOCKS, ResourceLocation.fromNamespaceAndPath(BuildingMod.MODID, "block/" + name)));
    }

    /** Turns a quad that was made for the north side of a wall. */
    private static BakedQuad turn(BakedQuad quad, Direction side) {
        float angle = (float) Math.toRadians(Direction.NORTH.toYRot() - side.toYRot());
        BakedQuad turned = QuadTransformers.applying(new Transformation(new Matrix4f().translate(0.5F, 0.5F, 0.5F).rotateY(angle).translate(-0.5F, -0.5F, -0.5F))).process(quad);
        Direction direction = quad.getDirection();
        for (Direction at = Direction.NORTH; at != side && direction.getAxis().isHorizontal(); at = at.getClockWise()) {
            direction = direction.getClockWise();
        }
        return new BakedQuad(turned.getVertices(), quad.getTintIndex(), direction, quad.getSprite(), quad.isShade(), false);
    }

    /** What to draw for a frame, or null if it holds nothing that can be seen. */
    @Nullable
    static RoughInLook of(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        RoughIn frame = RoughIn.at(level, pos);
        if (frame == null) {
            return null;
        }
        Wiring wiring = frame.wiring();
        List<BakedQuad> electrical = new ArrayList<>();
        Set<Direction> open = openSides(state);
        if (state.getBlock() instanceof WallFrameBlock wall && !wall.kind().isCorner()) {
            Direction facing = state.getValue(WallFrameBlock.FACING);
            for (int side = 0; side < Wiring.SIDES; side++) {
                addDevice(wiring, side, side == 0 ? facing : facing.getOpposite(), open, electrical);
            }
        }
        addVents(level, pos, state, frame.ducting(), electrical);
        List<BakedQuad> pipe = new ArrayList<>();
        List<BakedQuad> glass = new ArrayList<>();
        if (!open.isEmpty()) {
            Direction brightest = open.stream().max(Comparator.comparingInt(side -> level.getRawBrightness(pos.relative(side), 0))).orElseThrow();
            List<BakedQuad> cables = new ArrayList<>();
            for (Cable cable : Cable.values()) {
                if (wiring.has(cable)) {
                    new Route(cable, cables).draw(level, pos, state, wiring);
                }
            }
            if (frame.ducting().hasDuct()) {
                addDuct(level, pos, state, frame.ducting(), cables);
            }
            light(cables, open, brightest, electrical);
            light(BuildCraftClient.pipeQuads(data, RenderType.cutout()), open, brightest, pipe);
            light(BuildCraftClient.pipeQuads(data, RenderType.translucent()), open, brightest, glass);
        }
        return electrical.isEmpty() && pipe.isEmpty() && glass.isEmpty() ? null : new RoughInLook(electrical, pipe, glass);
    }

    /** Whether one can look between the studs or joists. */
    public static boolean isOpen(BlockState state) {
        return !openSides(state).isEmpty();
    }

    /** The sides through which one can look between the studs or joists. */
    private static Set<Direction> openSides(BlockState state) {
        return sides(state, false);
    }

    /** The sides that are hidden behind boards of BOARDS thickness, whatever finish is on them. */
    public static Set<Direction> closedSides(BlockState state) {
        return sides(state, true);
    }

    private static Set<Direction> sides(BlockState state, boolean closed) {
        Set<Direction> sides = EnumSet.noneOf(Direction.class);
        if (state.getBlock() instanceof WallFrameBlock wall) {
            Direction facing = state.getValue(WallFrameBlock.FACING);
            for (Direction side : new Direction[] {facing, wall.kind().isCorner() ? facing.getClockWise() : facing.getOpposite()}) {
                if (wall.covers(state, side) == closed) {
                    sides.add(side);
                }
            }
        } else if (state.getBlock() instanceof FloorFrameBlock) {
            if (state.getValue(FloorFrameBlock.FLOOR) != FloorLayer.NONE == closed) {
                sides.add(Direction.UP);
            }
            if (state.getValue(FloorFrameBlock.CEILING) != CeilingLayer.NONE == closed) {
                sides.add(Direction.DOWN);
            }
        }
        return sides;
    }

    private static void light(List<BakedQuad> quads, Set<Direction> open, Direction brightest, List<BakedQuad> lit) {
        for (BakedQuad quad : quads) {
            lit.add(ReliefModel.litFrom(quad, open.contains(quad.getDirection()) ? quad.getDirection() : brightest));
        }
    }

    private static void addDevice(Wiring wiring, int side, Direction face, Set<Direction> open, List<BakedQuad> quads) {
        Device device = wiring.device(side);
        List<Fitting> shown = new ArrayList<>(2);
        if (device != Device.NONE && !open.isEmpty()) {
            shown.add(Fitting.ELECTRICAL_BOX_OPEN);
        }
        switch (device) {
            case NONE -> {
            }
            case BOX -> {
                if (!open.contains(face)) {
                    shown.add(Fitting.ELECTRICAL_BOX_COVERED);
                }
            }
            case OUTLET -> shown.add(Fitting.OUTLET);
            case SWITCH -> shown.add(wiring.isOn(side) ? Fitting.LIGHT_SWITCH_ON : Fitting.LIGHT_SWITCH_OFF);
        }
        for (Fitting fitting : shown) {
            for (BakedQuad quad : fittings.get(fitting).get(face)) {
                quads.add(ReliefModel.litFrom(quad, face));
            }
        }
    }

    /** They are lit from the room. It is dark inside a closed wall or ceiling, and that is where the game would look for the slats. */
    private static void addVents(BlockAndTintGetter level, BlockPos pos, BlockState state, Ducting ducting, List<BakedQuad> quads) {
        if (!ducting.hasVents()) {
            return;
        }
        Direction.Axis joists = state.getBlock() instanceof FloorFrameBlock ? state.getValue(FloorFrameBlock.AXIS) : Direction.Axis.X;
        for (Direction face : Direction.values()) {
            int side = Ducting.sideAt(state, face);
            if (ducting.hasVent(side)) {
                List<BakedQuad> vent = new ArrayList<>();
                new DuctMesher(metals::get, vent).ventInFrame(face, joists, ducting.vent(side), ducting.isOpen(side));
                vent.replaceAll(quad -> ReliefModel.litFrom(quad, face));
                int room = LevelRenderer.getLightColor(level, pos.relative(face));
                PlacedLight light = (x, z) -> room;
                quads.addAll(light.on(vent));
            }
        }
    }

    /** It goes on into the next duct, and up to the vents. Behind boards it ends early, or it would show beside a narrower one. */
    private static void addDuct(BlockAndTintGetter level, BlockPos pos, BlockState state, Ducting ducting, List<BakedQuad> quads) {
        Set<Direction> arms = EnumSet.noneOf(Direction.class);
        for (Direction side : Direction.values()) {
            if (ducting.hasVent(Ducting.sideAt(state, side)) || AirDucts.leadsOn(level, pos, side)) {
                arms.add(side);
            }
        }
        Set<Direction> shortened = closedSides(state);
        for (Direction side : arms) {
            if (ducting.hasVent(Ducting.sideAt(state, side))) {
                shortened.add(side);
            }
        }
        new DuctMesher(metals::get, quads).duct(DuctMesher.SLIM, arms, shortened, Set.of());
    }

    List<BakedQuad> quads(@Nullable RenderType layer) {
        return layer == ReliefModel.EDGE_LAYER || layer == null ? wiring : layer == RenderType.cutout() ? pipe : layer == RenderType.translucent() ? glass : List.of();
    }

    ChunkRenderTypeSet layers() {
        return ChunkRenderTypeSet.union(
                wiring.isEmpty() ? ChunkRenderTypeSet.none() : ChunkRenderTypeSet.of(ReliefModel.EDGE_LAYER),
                pipe.isEmpty() ? ChunkRenderTypeSet.none() : ChunkRenderTypeSet.of(RenderType.cutout()),
                glass.isEmpty() ? ChunkRenderTypeSet.none() : ChunkRenderTypeSet.of(RenderType.translucent()));
    }

    /** One cable in one frame, made of small cubes with sleeves between them. */
    private static final class Route {
        private final Cable cable;
        private final TextureAtlasSprite jacket;
        private final List<BakedQuad> quads;
        /** Every cube, with the sides from which a sleeve comes. */
        private final Map<Vector3f, Set<Direction>> joints = new HashMap<>();

        private Route(Cable cable, List<BakedQuad> quads) {
            this.cable = cable;
            this.jacket = jackets.get(cable);
            this.quads = quads;
        }

        private void draw(BlockAndTintGetter level, BlockPos pos, BlockState state, Wiring wiring) {
            Vector3f lane = LANES.get(cable);
            Set<Direction> closed = closedSides(state);
            for (Direction side : Direction.values()) {
                if (leadsOn(level, pos.relative(side), side, wiring)) {
                    // Behind boards the end must not come out beside the light or the panel that hides the hole.
                    float beyond = closed.contains(side) ? -BOARDS / 2 : THICKNESS / 2;
                    float end = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16 + beyond : -beyond;
                    run(lane, with(lane, side.getAxis(), end), false);
                }
            }
            if (state.getBlock() instanceof WallFrameBlock) {
                Direction facing = state.getValue(WallFrameBlock.FACING);
                for (int side = 0; side < Wiring.SIDES; side++) {
                    if (wiring.device(side) != Device.NONE) {
                        runToBox(lane, side == 0 ? facing : facing.getOpposite());
                    }
                }
            }
            if (joints.isEmpty()) {
                // A lone piece still has to be seen.
                run(lane, with(lane, Direction.Axis.Y, 8), true);
            }
            joints.forEach((at, sleeves) -> addBox(at, at, EnumSet.complementOf(EnumSet.copyOf(sleeves)), Direction.Axis.X));
        }

        /** Whether this cable goes on into the next block: another frame, a light that it feeds, or the panel. */
        private boolean leadsOn(BlockAndTintGetter level, BlockPos next, Direction side, Wiring wiring) {
            RoughIn frame = RoughIn.at(level, next);
            if (frame != null) {
                return frame.wiring().has(cable);
            }
            BlockState state = level.getBlockState(next);
            if (state.getBlock() instanceof LightFixture light) {
                return light.facing(state) == side && (cable.isSwitched() || wiring.last() == cable);
            }
            return cable == Cable.POWER && state.getBlock() instanceof BreakerPanelBlock;
        }

        private void runToBox(Vector3f lane, Direction wall) {
            Direction.Axis along = wall.getClockWise().getAxis();
            Vector3f level = with(lane, Direction.Axis.Y, BOX_LOWEST + cable.ordinal());
            boolean goesBothWays = joints.containsKey(lane) && joints.get(lane).contains(level.y > lane.y ? Direction.UP : Direction.DOWN);
            if (goesBothWays) {
                joints.computeIfAbsent(level, at -> EnumSet.of(Direction.UP, Direction.DOWN));
            } else {
                run(lane, level, true);
            }
            float face = wall.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 16 : 0;
            Vector3f front = level;
            if (Math.abs(level.get(wall.getAxis().ordinal()) - face) > BOX_DEPTH) {
                front = with(level, wall.getAxis(), Math.abs(face - BOX_DEPTH));
                run(level, front, true);
            }
            run(front, with(front, along, front.get(along.ordinal()) < 8 ? BOX_LEFT + THICKNESS / 2 : BOX_RIGHT - THICKNESS / 2), false);
        }

        /** @param joins whether something may go on from the far end */
        private void run(Vector3f from, Vector3f to, boolean joins) {
            Vector3f way = new Vector3f(to).sub(from);
            Direction direction = Direction.getNearest(way.x, way.y, way.z);
            joints.computeIfAbsent(from, at -> EnumSet.noneOf(Direction.class)).add(direction);
            if (joins) {
                joints.computeIfAbsent(to, at -> EnumSet.noneOf(Direction.class)).add(direction.getOpposite());
            }
            Vector3f step = direction.step().mul(THICKNESS);
            Set<Direction> sides = EnumSet.allOf(Direction.class);
            sides.remove(direction);
            sides.remove(direction.getOpposite());
            addBox(new Vector3f(from).add(step), new Vector3f(to).sub(step), sides, direction.getAxis());
        }

        private void addBox(Vector3f from, Vector3f to, Set<Direction> sides, Direction.Axis along) {
            float half = THICKNESS / 2;
            Map<Direction, BlockElementFace> faces = new EnumMap<>(Direction.class);
            float length = from.distance(to) + THICKNESS;
            for (Direction side : sides) {
                // The picture runs along the cable. On these faces of the game's boxes that is the other way round.
                boolean isTurned = along == Direction.Axis.Y || along == Direction.Axis.Z && side.getAxis().isVertical();
                faces.put(side, new BlockElementFace(null, BlockElementFace.NO_TINT, "", new BlockFaceUV(new float[] {0, 0, length, 1}, isTurned ? 90 : 0)));
            }
            BlockElement element = new BlockElement(
                    new Vector3f(from).min(to).sub(half, half, half), new Vector3f(from).max(to).add(half, half, half), faces, null, true);
            faces.forEach((side, face) -> quads.add(BlockModel.bakeFace(element, face, jacket, side, BlockModelRotation.X0_Y0)));
        }

        private static Vector3f with(Vector3f point, Direction.Axis axis, float value) {
            return new Vector3f(point).setComponent(axis.ordinal(), value);
        }
    }
}
