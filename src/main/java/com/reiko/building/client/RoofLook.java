package com.reiko.building.client;

import com.reiko.building.block.RoofFrameBlock;
import com.reiko.building.block.WallFrameBlock;
import com.reiko.building.fireplace.Flue;
import com.reiko.building.layer.RoofLayer;
import com.reiko.building.layer.SoffitLayer;
import com.reiko.building.porch.Pitch;
import com.reiko.building.porch.Posts;
import com.reiko.building.roof.RoofShape;
import com.reiko.building.roof.RoofShape.Base;
import com.reiko.building.roof.RoofShape.Edge;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Everything that decides how a roof block is drawn. Blocks that agree on all of it share their quads.
 *
 * @param sides    what to draw at each side, sixteen bits each
 * @param phase    where the courses start, as a block is one and a half pictures long down the slope
 * @param variant  which painting of the covering to use
 * @param darkness how much darker than the open air it is behind each side, two bits each
 * @param low      what makes it a low porch roof, or null for a steep one
 */
record RoofLook(RoofLayer cover, SoffitLayer soffit, RoofShape shape, boolean upsideDown, long sides, int phase, int variant, int darkness, @Nullable Low low) {
    /** A free edge along the slope, for a trim board. */
    static final int RAKE = 1;
    /** Close the side under the roof. */
    static final int FILL = 2;
    /** Another roof comes up from the other side to the same height. */
    static final int RIDGE = 4;
    /** The next block up the slope is closed underneath, which shows the end of this one. */
    static final int STEP = 8;
    /** The roof just stops at its top. */
    static final int TOP = 16;
    /** The upright back of a closed block can be seen. */
    static final int BACK = 32;
    /** The wall under the slope shows on this side. Its finish may lie deeper than the roof beside it. */
    static final int WALL = 64;
    /** The game leaves out everything kept under this side. */
    static final int BLIND = 128;

    /** The top of the rafters rests against a wall, on a board that is fixed to it. */
    static final int LEDGER = 256;

    /** A low roof goes on under the eave of the main roof above it. */
    static final int TUCKED = 512;

    /** Metal over the joint with a chimney, and over that of a low roof with a wall. */
    static final int FLASHING = 1024;

    /**
     * @param step   the part of the block that the roof is in, counted in rows
     * @param closed where the gap up to an eave right above has to be closed: one bit for each side of the block, and four more for
     *               sides where the fascia of that eave is, which is a little way in
     */
    record Low(int step, Pitch pitch, List<Beam> beams, int closed) {
        /** The bottom of the roof over the bottom of the block. */
        double foot() {
            return step * pitch.rise();
        }
    }

    /** A beam over the posts below, with its height in the block. */
    record Beam(Posts.Wood wood, Direction.Axis axis, double across, double from, double to, double bottom, double top, boolean lowEnd, boolean highEnd) {
    }

    /** In the inventory: one framed piece of roof rising south, with boards all around so that it reads at that size. */
    static final RoofLook ITEM = new RoofLook(RoofLayer.RAFTERS, SoffitLayer.NONE, new RoofShape(0, Base.OPEN, 1 << Direction.SOUTH.get2DDataValue(), false), false,
            at(Direction.SOUTH, RIDGE) | at(Direction.WEST, RAKE) | at(Direction.EAST, RAKE), 0, 0, 0, null);
    static final RoofLook LOW_ITEM = new RoofLook(RoofLayer.RAFTERS, SoffitLayer.NONE, new RoofShape(0, Base.OPEN, 1 << Direction.SOUTH.get2DDataValue(), false), false,
            at(Direction.SOUTH, RIDGE) | at(Direction.WEST, RAKE) | at(Direction.EAST, RAKE), 0, 0, 0, new Low(1, Pitch.STEEP, List.of(), 0));
    private static final double[] LIGHT = {1, 0.75, 0.5, 0.3};

    boolean has(Direction side, int what) {
        return (sides & at(side, what)) != 0;
    }

    static long at(Direction side, int what) {
        return (long) what << 16 * side.get2DDataValue();
    }

    double lightBehind(Direction side) {
        return LIGHT[darkness >> 2 * side.get2DDataValue() & 3];
    }

    boolean isFinished() {
        return cover.stage() == 3;
    }

    /** A look, and the faces borrowed from the blocks around for this one place. */
    record Placed(RoofLook look, Map<Direction, List<BakedQuad>> borrowed) {
    }

    static Placed of(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        RoofLayer cover = state.getValue(RoofFrameBlock.COVER);
        SoffitLayer soffit = state.getValue(RoofFrameBlock.SOFFIT);
        boolean upsideDown = state.getValue(RoofFrameBlock.HALF) == Half.TOP;
        RoofShape shape = RoofShape.of(level, pos, state);
        int phase = (pos.getY() & 1) * 8;
        int variant = Math.floorMod((int) (state.getSeed(pos) >> 16), 3);
        if (cover == RoofLayer.RAFTERS && !upsideDown) {
            return new Placed(bare(level, pos, soffit, shape, phase), Collections.emptyMap());
        }

        Map<Direction, List<BakedQuad>> borrowed = new HashMap<>();
        BlockPos under = pos.below();
        BlockState below = level.getBlockState(under);
        boolean wall = shape.base() == Base.WALL;
        boolean borrows = !upsideDown && (wall || shape.base() == Base.FILLED && below.isSolidRender(level, under));
        long sides = 0;
        int darkness = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos beside = pos.relative(side);
            BlockState neighbor = level.getBlockState(beside);
            int blind = shape.base() == Base.SEATED && !Block.shouldRenderFace(state, level, pos, side, beside) ? BLIND : 0;
            sides |= at(side, blind);
            Edge edge = RoofShape.edge(shape.slopes(), side);
            boolean against = isAgainst(level, beside, neighbor, side);
            if (hides(level, beside, neighbor, side.getOpposite())) {
                sides |= at(side, (edge == Edge.HIGH ? LEDGER : 0) | (cover.stage() == 3 && !upsideDown && Flue.isMasonry(neighbor) ? FLASHING : 0));
                if (edge == Edge.HIGH && !upsideDown) {
                    showBack(level, pos, beside, neighbor, side, shape, borrowed);
                }
                continue;
            }
            boolean roof = neighbor.getBlock() instanceof RoofFrameBlock && neighbor.getValue(RoofFrameBlock.HALF) == state.getValue(RoofFrameBlock.HALF);
            RoofShape other = roof ? RoofShape.of(level, beside, neighbor) : null;
            boolean covered = roof && neighbor.getValue(RoofFrameBlock.COVER) != RoofLayer.RAFTERS;
            int what = 0;
            if (edge == Edge.SLOPED) {
                boolean meets = roof && RoofShape.meet(shape.slopes(), side, other.slopes());
                what = (meets || against ? 0 : RAKE) | (shape.base().isClosed() && !(meets && covered && other.base().isClosed()) ? FILL : 0);
                what |= shape.base() == Base.SEATED && below.getBlock() instanceof WallFrameBlock ? WALL : 0;
            } else if (edge == Edge.HIGH) {
                if (roof && RoofShape.edge(other.slopes(), side.getOpposite()) == Edge.HIGH) {
                    what = RIDGE | (shape.base().isClosed() && !(covered && other.base().isClosed()) ? BACK : 0);
                } else if (upsideDown) {
                    what = BACK;
                } else {
                    BlockState next = level.getBlockState(beside.above());
                    if (!RoofShape.isRoof(next)) {
                        what = TOP;
                    } else {
                        RoofShape above = RoofShape.of(level, beside.above(), next);
                        what = RoofShape.edge(above.slopes(), side.getOpposite()) != Edge.LOW ? TOP : above.base() != Base.OPEN ? STEP : 0;
                    }
                    what |= shape.base().isClosed() ? BACK : 0;
                    showBack(level, pos, beside, neighbor, side, shape, borrowed);
                }
                what = against && (what & (TOP | BACK)) != 0 ? what & ~TOP | LEDGER : what;
            }
            if ((what & (FILL | BACK)) != 0) {
                int dark = darkness(level, pos, under.relative(side));
                darkness |= dark << 2 * side.get2DDataValue();
                if (borrows) {
                    what = what & ~(FILL | BACK) | (wall && edge != Edge.HIGH ? WALL : 0);
                    // A closed wall draws its own top, except where the blocks beside it hide its face.
                    if (!wall || !Block.shouldRenderFace(below, level, under, side, under.relative(side))) {
                        boolean back = edge == Edge.HIGH;
                        double drop = (what & STEP) != 0 ? RoofShape.THICKNESS : RoofMesher.DECK;
                        Polygons.carryUp(quads(level, under, below, side), shape.slopes(), 0, 0, drop, back ? 1 : LIGHT[dark],
                                borrowed.computeIfAbsent(back ? side : null, key -> new ArrayList<>()));
                    }
                }
            }
            sides |= at(side, what);
        }
        RoofLook look = new RoofLook(cover, soffit, shape, upsideDown, sides, phase, variant, darkness, null);
        if (shape.base() == Base.BOXED) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                if (look.has(side, FILL)) {
                    showWall(level, pos, look, side, borrowed);
                }
            }
        }
        return new Placed(look, borrowed);
    }

    /** An open block is still taken to be closed at the back, so a wall there leaves out its face. This adds what can be seen of that from below. */
    private static void showBack(BlockAndTintGetter level, BlockPos pos, BlockPos beside, BlockState neighbor, Direction side, RoofShape shape, Map<Direction, List<BakedQuad>> borrowed) {
        if (shape.base() == Base.OPEN && !Block.shouldRenderFace(neighbor, level, beside, side.getOpposite(), pos)) {
            List<BakedQuad> faces = new ArrayList<>();
            // Beside a chimney the ends of the board across the rafters are open.
            double top = 16 - (Flue.isMasonry(neighbor) ? RoofMesher.DECK : RoofShape.THICKNESS);
            Polygons.carryOver(quads(level, beside, neighbor, side.getOpposite()), side, top, faces);
            borrowed.computeIfAbsent(Direction.DOWN, key -> new ArrayList<>()).addAll(faces);
        }
    }

    /**
     * At the end of a row the finish of the wall behind it can be seen from the side, though the game leaves out all that
     * lies behind a closed block. This adds what faces that way, except where the wall has a face of its own.
     */
    private static void showWall(BlockAndTintGetter level, BlockPos pos, RoofLook look, Direction end, Map<Direction, List<BakedQuad>> borrowed) {
        for (Direction side : List.of(end.getClockWise(), end.getCounterClockWise())) {
            BlockPos beside = pos.relative(side);
            BlockState neighbor = level.getBlockState(beside);
            if (!look.has(side, LEDGER) || Block.shouldRenderFace(neighbor, level, beside, side.getOpposite(), pos)) {
                continue;
            }
            List<BakedQuad> own = quads(level, beside, neighbor, end);
            List<BakedQuad> hidden = quads(level, beside, neighbor, side.getOpposite()).stream()
                    .filter(quad -> quad.getDirection() == end && !Polygons.isCovered(quad, own)).toList();
            Polygons.carryOver(hidden, side, 16, borrowed.computeIfAbsent(null, key -> new ArrayList<>()));
        }
    }

    /** Bare rafters can be seen through, so only the framing itself matters. */
    private static RoofLook bare(BlockAndTintGetter level, BlockPos pos, SoffitLayer soffit, RoofShape shape, int phase) {
        long sides = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState neighbor = level.getBlockState(pos.relative(side));
            boolean against = isAgainst(level, pos.relative(side), neighbor, side);
            RoofShape other = RoofShape.isRoof(neighbor) ? RoofShape.of(level, pos.relative(side), neighbor) : null;
            Edge edge = RoofShape.edge(shape.slopes(), side);
            int what = 0;
            if (edge == Edge.SLOPED && !(other != null && RoofShape.meet(shape.slopes(), side, other.slopes()))) {
                what = against ? 0 : RAKE;
            } else if (edge == Edge.HIGH) {
                what = other != null && RoofShape.edge(other.slopes(), side.getOpposite()) == Edge.HIGH ? RIDGE
                        : RoofShape.isRoof(level.getBlockState(pos.relative(side).above())) ? 0 : against ? LEDGER : TOP;
            }
            sides |= at(side, what);
        }
        Base base = shape.base() == Base.OPEN || shape.base() == Base.BOXED && soffit != SoffitLayer.NONE ? shape.base()
                : shape.base() == Base.BOXED ? Base.OPEN : Base.SEATED;
        return new RoofLook(RoofLayer.RAFTERS, soffit, new RoofShape(shape.slopes(), base, shape.eaves(), shape.reach()), false, sides, phase, 0, 0, null);
    }

    /** Whether a block other than a roof covers a whole side of the block next to it. */
    static boolean hides(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction side) {
        return !(state.getBlock() instanceof RoofFrameBlock) && state.canOcclude() && Block.isShapeFullBlock(state.getFaceOcclusionShape(level, pos, side));
    }

    /** Whether a side of the roof meets a wall, where boards on the outside would lie in the face of it. */
    static boolean isAgainst(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction toward) {
        return !(state.getBlock() instanceof RoofFrameBlock) && (hides(level, pos, state, toward.getOpposite()) || state.isFaceSturdy(level, pos, toward.getOpposite()));
    }

    static List<BakedQuad> quads(BlockAndTintGetter level, BlockPos pos, BlockState state, Direction side) {
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(state);
        ModelData data = Flue.isMasonry(state) ? model.getModelData(level, pos, state, ModelData.EMPTY) : ModelData.EMPTY;
        return model.getQuads(state, side, RandomSource.create(state.getSeed(pos)), data, null);
    }

    /**
     * Faces that look into the attic are lit from the roof block's own space, which counts as outdoors. This is how
     * much they have to be darkened to match the attic.
     */
    private static int darkness(BlockAndTintGetter level, BlockPos pos, BlockPos seenFrom) {
        if (hides(level, seenFrom, level.getBlockState(seenFrom), Direction.UP)) {
            return 0;
        }
        float ratio = brightness(level, seenFrom) / Math.max(0.05F, brightness(level, pos));
        return ratio > 0.87F ? 0 : ratio > 0.62F ? 1 : ratio > 0.4F ? 2 : 3;
    }

    private static float brightness(BlockAndTintGetter level, BlockPos pos) {
        float light = Math.max(level.getBrightness(LightLayer.SKY, pos), level.getBrightness(LightLayer.BLOCK, pos)) / 15F;
        return Mth.clamp(light / (4 - 3 * light), 0, 1);
    }

    /** Whether the wall below a roof block draws its own top, up to the slope. */
    static boolean carriesWall(BlockState wall, BlockState above) {
        return wall.getBlock() instanceof WallFrameBlock && RoofShape.isRoof(above);
    }
}
