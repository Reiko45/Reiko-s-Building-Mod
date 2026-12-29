package com.reiko.building.client;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.reiko.building.block.DrivewayBlock.Seams;
import com.reiko.building.block.DrivewaySlopeBlock;
import com.reiko.building.block.FloorFixtureBlock;
import com.reiko.building.block.Paving;
import com.reiko.building.block.WalkwayBlock;
import com.reiko.building.block.WalkwayBlock.Ground;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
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
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.geometry.IGeometryBakingContext;
import net.neoforged.neoforge.client.model.geometry.IGeometryLoader;
import net.neoforged.neoforge.client.model.geometry.IUnbakedGeometry;

/**
 * Driveways, their slopes and walkways. The picture of their surface covers four by four blocks.
 *
 * @param joints whether the surface is cut into panels, with a smooth band around each
 */
public record PavingModel(List<String> textures, Kind kind, boolean joints) implements IUnbakedGeometry<PavingModel> {
    public enum Kind {
        DRIVEWAY, SLOPE, WALKWAY
    }

    /** What is beside a block, or where two of them meet. */
    enum Side {
        /** The surface just goes on. */
        SAME,
        JOINT,
        /** Nothing more to drive on. */
        EDGE
    }

    /**
     * What decides the look of a block.
     *
     * @param x      which part of the picture it shows, 0 to 3
     * @param z      the same from north to south
     * @param sides  what is on each side of a driveway, by their numbers in the game. For a slope they are downhill, left, uphill and right
     * @param facing the way uphill
     * @param step   how high a slope is
     * @param ground what is beside a walkway
     * @param arms   where a walkway goes on: a bit for each side, then one for each corner between it and the next one clockwise
     * @param cuts   the sides on which a walkway has a joint
     */
    record Look(int x, int z, List<Side> sides, Direction facing, int step, Ground ground, int arms, int cuts) {
        static final int REPEAT = 4;

        static Look item(Kind kind) {
            List<Side> edges = List.of(Side.EDGE, Side.EDGE, Side.EDGE, Side.EDGE);
            // A walkway shows a straight piece.
            return new Look(0, 0, edges, Direction.NORTH, 1, Ground.GRASS, kind == Kind.WALKWAY ? 1 << Direction.NORTH.get2DDataValue() | 1 << Direction.SOUTH.get2DDataValue() : 0, 0);
        }
    }

    /** Half the width of a joint. */
    private static final double JOINT = 0.28;
    private static final double BAND = 1.3;

    @Override
    public BakedModel bake(IGeometryBakingContext context, ModelBaker baker, Function<Material, TextureAtlasSprite> sprites, ModelState state, ItemOverrides overrides) {
        return new Baked(context, sprites, this, overrides);
    }

    public static final class Loader implements IGeometryLoader<PavingModel> {
        @Override
        public PavingModel read(JsonObject json, JsonDeserializationContext context) {
            Kind kind = Kind.valueOf(GsonHelper.getAsString(json, "kind").toUpperCase(Locale.ROOT));
            return new PavingModel(BuiltModel.textures(json), kind, GsonHelper.getAsBoolean(json, "joints", true));
        }
    }

    /** The color of the grass beside a walkway. */
    static int color(BlockState state, @Nullable BlockAndTintGetter level, @Nullable BlockPos pos, int index) {
        if (index != 0 || state.getValue(WalkwayBlock.GROUND) != Ground.GRASS) {
            return -1;
        }
        return level == null || pos == null ? GrassColor.getDefaultColor() : BiomeColors.getAverageGrassColor(level, pos);
    }

    static final class Baked extends BuiltModel<Look> {
        private final Kind kind;
        private final boolean joints;

        private Baked(IGeometryBakingContext context, Function<Material, TextureAtlasSprite> sprites, PavingModel model, ItemOverrides overrides) {
            super(context, sprites, model.textures, overrides, Look.item(model.kind));
            kind = model.kind;
            joints = model.joints;
        }

        // ---------------------------------------------------------------- the blocks around it

        @Override
        protected Look lookOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            int x = Math.floorMod(pos.getX(), Look.REPEAT);
            int z = Math.floorMod(pos.getZ(), Look.REPEAT);
            return switch (kind) {
                case DRIVEWAY -> new Look(x, z, sidesOf(level, pos, state), Direction.NORTH, 0, Ground.GRASS, 0, 0);
                case SLOPE -> slope(level, pos, state, x, z);
                case WALKWAY -> walkway(level, pos, state, x, z);
            };
        }

        private List<Side> sidesOf(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            List<Side> sides = new ArrayList<>(4);
            for (int i = 0; i < 4; i++) {
                Direction side = Direction.from2DDataValue(i);
                BlockPos next = pos.relative(side);
                BlockState beside = level.getBlockState(next);
                if (beside.is(state.getBlock())) {
                    sides.add(Seams.between(level, pos, side) ? Side.JOINT : Side.SAME);
                } else {
                    boolean meets = beside.getBlock() instanceof Paving || beside.isSolidRender(level, next) && !beside.is(Paving.GROUND);
                    sides.add(meets ? Side.JOINT : Side.EDGE);
                }
            }
            return sides;
        }

        private static Look slope(BlockAndTintGetter level, BlockPos pos, BlockState state, int x, int z) {
            Direction facing = state.getValue(DrivewaySlopeBlock.FACING);
            int step = state.getValue(DrivewaySlopeBlock.STEP);
            Direction left = FloorFixtureBlock.across(facing).getOpposite();
            Side low = step > 0 ? Side.SAME : Side.JOINT;
            Side high = step < DrivewaySlopeBlock.LENGTH - 1 ? Side.SAME : Side.JOINT;
            return new Look(x, z, List.of(low, beside(level, pos, state, left), high, beside(level, pos, state, left.getOpposite())), facing, step, Ground.GRASS, 0, 0);
        }

        /** Slopes are divided evenly, like the rows of a level slab. */
        private static Side beside(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction side) {
            if (level.getBlockState(pos.relative(side)) != state) {
                return Side.EDGE;
            }
            int here = count(level, pos, state, side.getOpposite());
            int there = count(level, pos.relative(side), state, side);
            int all = here + there;
            int panels = Math.max(1, Math.round(all / 3F));
            // Counted from the same end by both blocks.
            int before = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? here : there;
            for (int k = 1; k < panels; k++) {
                if (Math.round(k * all / (double) panels) == before) {
                    return Side.JOINT;
                }
            }
            return Side.SAME;
        }

        private static int count(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction toward) {
            int count = 1;
            while (count < 12 && level.getBlockState(pos.relative(toward, count)) == state) {
                count++;
            }
            return count;
        }

        private static Look walkway(BlockAndTintGetter level, BlockPos pos, BlockState state, int x, int z) {
            int arms = 0;
            int cuts = 0;
            for (int i = 0; i < 4; i++) {
                Direction side = Direction.from2DDataValue(i);
                if (WalkwayBlock.leadsTo(level, pos.relative(side))) {
                    arms |= 1 << i;
                    // Every other block, or where it ends at something else.
                    BlockPos next = pos.relative(side);
                    int place = Math.max(pos.get(side.getAxis()), next.get(side.getAxis()));
                    if (!level.getBlockState(next).is(state.getBlock()) || Math.floorMod(place, 2) == 0) {
                        cuts |= 1 << i;
                    }
                }
                if (WalkwayBlock.leadsTo(level, pos.relative(side).relative(side.getClockWise()))) {
                    arms |= 16 << i;
                }
            }
            return new Look(x, z, List.of(), Direction.NORTH, 0, state.getValue(WalkwayBlock.GROUND), arms, cuts);
        }

        // ---------------------------------------------------------------- shapes

        @Override
        protected Quads build(Look look) {
            Quads out = new Quads();
            switch (kind) {
                case DRIVEWAY -> driveway(look, out);
                case SLOPE -> slope(look, out);
                case WALKWAY -> new Path(look, out).build();
            }
            return out;
        }

        /** The place on the large picture for a place in the block. */
        private static double[] surface(Look look, double x, double y, double z) {
            return new double[] {x, y, z, 4 * look.x + x / 4, 4 * look.z + z / 4};
        }

        private void driveway(Look look, Quads out) {
            Joinery sides = new Joinery(Direction.EAST, Direction.SOUTH, out);
            for (Direction side : Direction.values()) {
                if (side != Direction.UP) {
                    Quads there = out.side(side);
                    new Joinery(Direction.EAST, Direction.SOUTH, there).board(sprite("side"), Grain.ACROSS, 0, 0, 0, 16, 16, 16, faceOf(side));
                }
            }
            Joinery top = new Joinery(sides.across(), sides.along(), out.side(Direction.UP));
            // By their numbers: south, west, north and east.
            panel(look.sides.get(1), look.sides.get(2), look.sides.get(3), look.sides.get(0), (picture, x0, z0, x1, z1) -> top.smooth(sprite(picture), Face.UP, picture.equals("surface")
                    ? new double[][] {surface(look, x0, 16, z0), surface(look, x1, 16, z0), surface(look, x1, 16, z1), surface(look, x0, 16, z1)}
                    : new double[][] {{x0, 16, z0, x0, z0}, {x1, 16, z0, x1, z0}, {x1, 16, z1, x1, z1}, {x0, 16, z1, x0, z1}}));
        }

        private static Face faceOf(Direction side) {
            return switch (side) {
                case DOWN -> Face.DOWN;
                case UP -> Face.UP;
                case NORTH -> Face.FRONT;
                case SOUTH -> Face.BACK;
                case WEST -> Face.LEFT;
                case EAST -> Face.RIGHT;
            };
        }

        private interface Piece {
            void add(String picture, double x0, double z0, double x1, double z1);
        }

        /** Divides the top of a block into its joints, the smooth bands beside them and the rest. */
        private void panel(Side left, Side front, Side right, Side back, Piece out) {
            if (!joints) {
                out.add("surface", 0, 0, 16, 16);
                return;
            }
            double x0 = left == Side.JOINT ? JOINT : 0;
            double x1 = right == Side.JOINT ? 16 - JOINT : 16;
            double z0 = front == Side.JOINT ? JOINT : 0;
            double z1 = back == Side.JOINT ? 16 - JOINT : 16;
            strips("joint", 0, 0, 16, 16, x0, z0, x1, z1, out);
            double a0 = left == Side.SAME ? x0 : BAND;
            double a1 = right == Side.SAME ? x1 : 16 - BAND;
            double b0 = front == Side.SAME ? z0 : BAND;
            double b1 = back == Side.SAME ? z1 : 16 - BAND;
            strips("smooth", x0, z0, x1, z1, a0, b0, a1, b1, out);
            out.add("surface", a0, b0, a1, b1);
        }

        /** What is in the first rectangle and not in the second. */
        private static void strips(String picture, double x0, double z0, double x1, double z1, double a0, double b0, double a1, double b1, Piece out) {
            if (b0 > z0) {
                out.add(picture, x0, z0, x1, b0);
            }
            if (b1 < z1) {
                out.add(picture, x0, b1, x1, z1);
            }
            if (a0 > x0) {
                out.add(picture, x0, b0, a0, b1);
            }
            if (a1 < x1) {
                out.add(picture, a1, b0, x1, b1);
            }
        }

        /** Everything is measured across, up and uphill. */
        private void slope(Look look, Quads out) {
            Direction right = FloorFixtureBlock.across(look.facing);
            Joinery place = new Joinery(right, look.facing, out);
            double low = 4 * look.step;
            panel(look.sides.get(1), look.sides.get(0), look.sides.get(3), look.sides.get(2), (picture, a0, f0, a1, f1) -> {
                double[][] corners = {place.at(a0, low + f0 / 4, f0, a0, f0), place.at(a1, low + f0 / 4, f0, a1, f0), place.at(a1, low + f1 / 4, f1, a1, f1), place.at(a0, low + f1 / 4, f1, a0, f1)};
                if (picture.equals("surface")) {
                    for (double[] corner : corners) {
                        double[] onPicture = surface(look, corner[0], 0, corner[2]);
                        corner[3] = onPicture[3];
                        corner[4] = onPicture[4];
                    }
                }
                Polygons.addFacing(out.flat(), corners, sprite(picture), 1, 0, 1, 0);
            });
            TextureAtlasSprite side = sprite("side");
            // The two sides, the end up the hill, and the front edge.
            for (Direction toward : new Direction[] {right, right.getOpposite()}) {
                double a = toward == right ? 16 : 0;
                double[][] corners = {place.at(a, 0, 0, 0, 16), place.at(a, 0, 16, 16, 16), place.at(a, low + 4, 16, 16, 12 - low), place.at(a, low, 0, 0, 16 - low)};
                Polygons.addFacing(out.side(toward).flat(), corners, side, 1, toward.getStepX(), 0, toward.getStepZ());
            }
            new Joinery(right, look.facing, look.step == DrivewaySlopeBlock.LENGTH - 1 ? out.side(look.facing) : out).board(side, Grain.ACROSS, 0, 0, 16, 16, low + 4, 16, Face.BACK);
            if (low > 0) {
                new Joinery(right, look.facing, out).board(side, Grain.ACROSS, 0, 0, 0, 16, low, 0, Face.FRONT);
            }
            new Joinery(right, look.facing, out.side(Direction.DOWN)).board(side, Grain.ACROSS, 0, 0, 0, 16, 0, 16, Face.DOWN);
        }

        @Override
        protected TextureAtlasSprite particle(@Nullable Look look) {
            return sprite("side");
        }

        // ---------------------------------------------------------------- walkways

        /** The top of a walkway is put together from its four corners, whose places are measured from the middle of the block outwards. */
        private final class Path {
            /** Half the width of the path. */
            private static final double HALF = 6;
            private static final int PIECES = 6;

            private final Look look;
            private final Quads out;
            private final Quads top;
            private final TextureAtlasSprite earth;
            private final boolean tinted;

            private Path(Look look, Quads out) {
                this.look = look;
                this.out = out;
                top = out.side(Direction.UP);
                BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(look.ground.state());
                RandomSource random = RandomSource.create(42);
                TextureAtlasSprite found = null;
                for (Direction side : Direction.values()) {
                    List<BakedQuad> quads = model.getQuads(look.ground.state(), side, random, ModelData.EMPTY, null);
                    if (side == Direction.UP) {
                        found = quads.isEmpty() ? model.getParticleIcon(ModelData.EMPTY) : quads.getFirst().getSprite();
                    } else {
                        out.side(side).flat().addAll(quads);
                    }
                }
                earth = found;
                tinted = look.ground == Ground.GRASS;
            }

            private boolean goesOn(Direction side) {
                return (look.arms >> side.get2DDataValue() & 1) != 0;
            }

            private void build() {
                for (int i = 0; i < 4; i++) {
                    Direction p = Direction.from2DDataValue(i);
                    Direction q = p.getClockWise();
                    corner(p, q, goesOn(p), goesOn(q), (look.arms >> 4 + i & 1) != 0);
                }
            }

            private void corner(Direction p, Direction q, boolean a, boolean b, boolean between) {
                double endP = a ? 8 - cut(p) : HALF;
                double endQ = b ? 8 - cut(q) : HALF;
                boolean filled = a && b && between;
                if (a && endP < 8) {
                    rectangle(p, q, "joint", endP, 0, 8, filled ? 8 : HALF);
                }
                if (b && endQ < 8) {
                    rectangle(p, q, "joint", 0, endQ, filled ? endP : HALF, 8);
                }
                if (filled) {
                    rectangle(p, q, "surface", 0, 0, endP, endQ);
                } else if (a && b) {
                    rectangle(p, q, "surface", 0, 0, HALF, endQ);
                    rectangle(p, q, "surface", HALF, 0, endP, HALF);
                    rectangle(p, q, "earth", HALF, HALF, 8, 8);
                } else if (a) {
                    rectangle(p, q, "surface", 0, 0, endP, HALF);
                    rectangle(p, q, "earth", 0, HALF, 8, 8);
                } else if (b) {
                    rectangle(p, q, "surface", 0, 0, HALF, endQ);
                    rectangle(p, q, "earth", HALF, 0, 8, 8);
                } else {
                    outside(p, q);
                }
            }

            private double cut(Direction side) {
                return joints && (look.cuts >> side.get2DDataValue() & 1) != 0 ? JOINT : 0;
            }

            /** Neither side goes on: the outside of a curve, or the end of the path with its corners just rounded off. */
            private void outside(Direction p, Direction q) {
                boolean curve = goesOn(p.getOpposite()) && goesOn(q.getOpposite());
                double radius = curve ? HALF : 1.5;
                List<double[]> path = new ArrayList<>();
                path.add(new double[] {0, 0});
                List<double[]> rim = new ArrayList<>();
                for (int i = 0; i <= PIECES; i++) {
                    double angle = Math.PI / 2 * i / PIECES;
                    rim.add(new double[] {HALF - radius + radius * Math.cos(angle), HALF - radius + radius * Math.sin(angle)});
                }
                if (radius < HALF) {
                    path.add(new double[] {HALF, 0});
                }
                path.addAll(rim);
                if (radius < HALF) {
                    path.add(new double[] {0, HALF});
                }
                polygon(p, q, "surface", path.toArray(double[][]::new));
                for (int i = 0; i < PIECES; i++) {
                    polygon(p, q, "earth", new double[][] {{HALF, HALF}, rim.get(i + 1), rim.get(i)});
                }
                rectangle(p, q, "earth", HALF, 0, 8, 8);
                rectangle(p, q, "earth", 0, HALF, HALF, 8);
            }

            private double[] place(Direction p, Direction q, String picture, double a, double b) {
                double x = 8 + p.getStepX() * a + q.getStepX() * b;
                double z = 8 + p.getStepZ() * a + q.getStepZ() * b;
                return picture.equals("surface") ? surface(look, x, 16, z) : new double[] {x, 16, z, x, z};
            }

            private void rectangle(Direction p, Direction q, String picture, double a0, double b0, double a1, double b1) {
                if (a1 - a0 < 1e-6 || b1 - b0 < 1e-6) {
                    return;
                }
                Quads made = new Quads();
                new Joinery(Direction.EAST, Direction.SOUTH, made).smooth(picture.equals("earth") ? earth : sprite(picture), Face.UP, new double[][] {
                        place(p, q, picture, a0, b0), place(p, q, picture, a1, b0), place(p, q, picture, a1, b1), place(p, q, picture, a0, b1)});
                keep(picture, made.smooth(), top.smooth());
            }

            private void polygon(Direction p, Direction q, String picture, double[][] outline) {
                double[][] corners = new double[outline.length][];
                for (int k = 0; k < corners.length; k++) {
                    corners[k] = place(p, q, picture, outline[k][0], outline[k][1]);
                }
                List<BakedQuad> made = new ArrayList<>();
                Polygons.addFacing(made, corners, picture.equals("earth") ? earth : sprite(picture), 1, 0, 1, 0);
                keep(picture, made, top.flat());
            }

            /** Grass has the color of its biome. */
            private void keep(String picture, List<BakedQuad> made, List<BakedQuad> to) {
                for (BakedQuad quad : made) {
                    to.add(tinted && picture.equals("earth") ? new BakedQuad(quad.getVertices(), 0, quad.getDirection(), quad.getSprite(), quad.isShade(), quad.hasAmbientOcclusion()) : quad);
                }
            }
        }
    }
}
