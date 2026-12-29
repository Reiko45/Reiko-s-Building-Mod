package com.reiko.building.porch;

import com.reiko.building.block.EdgeBlock;
import com.reiko.building.block.GutterBlock;
import com.reiko.building.block.PorchRoofBlock;
import com.reiko.building.block.PostBlock;
import com.reiko.building.roof.RoofShape;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Rebuilds a whole porch roof with the other slope. A roof that leans on a house keeps its upper end there. One that stands alone
 * keeps its eaves on their posts. The posts below, the gutters and their downspouts get as long or as short as the new slope needs.
 */
public final class PitchChange {
    private static final int LIMIT = 4096;

    private final Map<BlockPos, BlockState> before;
    /** What takes the place of something else. Air where a roof, post, gutter or downspout goes away. */
    private final Map<BlockPos, BlockState> after = new LinkedHashMap<>();
    /** Where each block of the roof goes. */
    private final Map<BlockPos, BlockPos> moves = new LinkedHashMap<>();
    private final List<Hung> gutters = new ArrayList<>();

    /** One side of a gutter. */
    private record Hung(BlockPos pos, BlockState state, BlockPos roof, Direction out) {
    }

    private PitchChange(Map<BlockPos, BlockState> before) {
        this.before = before;
    }

    /** The change for the roof that a block belongs to, or null if there is no room for it. */
    @Nullable
    public static PitchChange of(Level level, BlockPos start) {
        PitchChange change = new PitchChange(roof(level, start));
        return change.plan(level) ? change : null;
    }

    private static Map<BlockPos, BlockState> roof(Level level, BlockPos start) {
        Map<BlockPos, BlockState> found = new LinkedHashMap<>();
        Deque<BlockPos> open = new ArrayDeque<>();
        found.put(start.immutable(), level.getBlockState(start));
        open.add(start.immutable());
        while (!open.isEmpty() && found.size() < LIMIT) {
            BlockPos pos = open.remove();
            Row row = Row.of(pos, found.get(pos));
            for (Direction side : Direction.Plane.HORIZONTAL) {
                for (int up = -1; up <= 1; up++) {
                    BlockPos next = row.up(up).in(pos.relative(side));
                    BlockState state = PorchRoofs.roof(level, next, row.up(up));
                    if (state != null && found.putIfAbsent(next, state) == null) {
                        open.add(next);
                    }
                }
            }
        }
        return found;
    }

    private boolean plan(Level level) {
        Integer top = null;
        int bottom = Integer.MAX_VALUE;
        for (Map.Entry<BlockPos, BlockState> entry : before.entrySet()) {
            int height = Row.of(entry.getKey(), entry.getValue()).height();
            bottom = Math.min(bottom, height);
            if ((top == null || height > top) && leansOnHouse(level, entry.getKey(), entry.getValue())) {
                top = height;
            }
        }
        for (Map.Entry<BlockPos, BlockState> entry : before.entrySet()) {
            Row row = Row.of(entry.getKey(), entry.getValue());
            Pitch pitch = row.pitch().other();
            int height = top == null ? Math.floorDiv(bottom * pitch.rows(), row.pitch().rows()) + row.height() - bottom
                    : Math.floorDiv((top + 1) * pitch.rows(), row.pitch().rows()) - 1 + row.height() - top;
            Row changed = new Row(pitch, height);
            BlockPos pos = changed.in(entry.getKey());
            moves.put(entry.getKey(), pos);
            if (level.isOutsideBuildHeight(pos) || after.put(pos, changed.state(entry.getValue())) != null) {
                return false;
            }
        }
        return moves.entrySet().stream().allMatch(move -> fitPost(level, move.getKey(), move.getValue()));
    }

    /** Fits the post below a block of the roof to its new place. Returns false if something else is there. */
    private boolean fitPost(Level level, BlockPos from, BlockPos to) {
        BlockState post = level.getBlockState(from.below());
        boolean onPost = post.getBlock() instanceof PostBlock;
        for (BlockPos pos = to; pos.getY() < from.getY(); pos = pos.above()) {
            if (!(level.getBlockState(pos).getBlock() instanceof PostBlock) && !isFree(level, pos)) {
                return false;
            }
            after.putIfAbsent(pos, Blocks.AIR.defaultBlockState());
        }
        for (BlockPos pos = from; onPost && pos.getY() < to.getY(); pos = pos.above()) {
            after.putIfAbsent(pos, post.trySetValue(BlockStateProperties.WATERLOGGED, false));
        }
        return isFree(level, to) || to.getY() < from.getY();
    }

    private boolean isFree(Level level, BlockPos pos) {
        return before.containsKey(pos) || level.getBlockState(pos).canBeReplaced() || level.getBlockState(pos).getBlock() instanceof GutterBlock;
    }

    private static boolean leansOnHouse(Level level, BlockPos pos, BlockState state) {
        Direction uphill = state.getValue(PorchRoofBlock.FACING);
        if (PorchRoofs.isUnderEave(level, pos, state, uphill)) {
            return true;
        }
        BlockPos behind = pos.relative(uphill);
        return RoofShape.edge(PorchRoofs.slopes(level, pos, state), uphill) == RoofShape.Edge.HIGH && !PorchRoofs.isRoof(level.getBlockState(behind))
                && level.getBlockState(behind).isFaceSturdy(level, behind, uphill.getOpposite());
    }

    public void apply(Level level) {
        takeGutters(level);
        before.keySet().forEach(pos -> after.putIfAbsent(pos, Blocks.AIR.defaultBlockState()));
        after.forEach((pos, state) -> put(level, pos, state));
        gutters.forEach(gutter -> hangGutter(level, gutter));
        // What hangs from the roof or stands on it finds out once all of it is in place.
        after.keySet().forEach(pos -> {
            BlockState state = level.getBlockState(pos);
            level.blockUpdated(pos, state.getBlock());
            state.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
        });
    }

    private static void put(Level level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private void takeGutters(Level level) {
        moves.forEach((from, to) -> {
            for (Direction out : Direction.Plane.HORIZONTAL) {
                BlockPos pos = Gutters.place(level, from, out);
                if (pos != null && Gutters.isOn(level, pos, out.getOpposite())) {
                    gutters.add(new Hung(pos, level.getBlockState(pos), to, out));
                }
            }
        });
        for (Hung gutter : gutters) {
            BlockState rest = EdgeBlock.with(level.getBlockState(gutter.pos), gutter.out.getOpposite(), false);
            put(level, gutter.pos, EdgeBlock.hasNone(rest) ? Blocks.AIR.defaultBlockState() : rest);
        }
    }

    private void hangGutter(Level level, Hung gutter) {
        BlockPos pos = Gutters.place(level, gutter.roof, gutter.out);
        if (pos == null) {
            return;
        }
        int up = pos.getY() - gutter.pos.getY();
        for (Direction wall : Direction.Plane.HORIZONTAL) {
            if (EdgeBlock.has(gutter.state, wall)) {
                fitDownspout(level, gutter.pos, wall, up);
            }
        }
        BlockState there = level.getBlockState(pos);
        if (there.is(gutter.state.getBlock()) || there.canBeReplaced()) {
            BlockState base = there.is(gutter.state.getBlock()) ? there : gutter.state.getBlock().defaultBlockState();
            put(level, pos, EdgeBlock.with(base, gutter.out.getOpposite(), true));
        } else {
            Block.popResource(level, pos, new ItemStack(gutter.state.getBlock()));
        }
    }

    /** Makes the downspout below a gutter longer or shorter at the top. */
    private static void fitDownspout(Level level, BlockPos gutter, Direction wall, int up) {
        for (BlockPos below : new BlockPos[] {gutter.relative(wall).below(), gutter.relative(wall), gutter.below()}) {
            if (!Gutters.isPipe(level, below, wall.getOpposite()) || Gutters.isPipe(level, below.above(), wall.getOpposite())) {
                continue;
            }
            BlockState pipe = level.getBlockState(below);
            for (int i = 1; i <= up && level.getBlockState(below.above(i)).canBeReplaced(); i++) {
                put(level, below.above(i), pipe);
            }
            for (int i = 0; i < -up && Gutters.isPipe(level, below.below(i), wall.getOpposite()); i++) {
                put(level, below.below(i), Blocks.AIR.defaultBlockState());
            }
            return;
        }
    }
}
