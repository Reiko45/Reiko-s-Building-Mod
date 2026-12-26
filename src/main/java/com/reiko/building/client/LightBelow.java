package com.reiko.building.client;

import com.reiko.building.block.StairFrameBlock;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The light on the underside of a flight of stairs. The game takes it from the block below, so on its own it would change
 * in steps from one block of stairs to the next. Here every corner gets the brightest of the blocks of stairs that meet in it.
 *
 * @param facing the way the stairs rise
 * @param light  the light at the bottom left, bottom right, top left and top right
 */
record LightBelow(Direction facing, int[] light) {
    private static final int VERTEX_SIZE = 8;
    private static final int LIGHT = 6;

    /** Null if the light is the same everywhere, as it mostly is by day. */
    @Nullable
    static LightBelow of(BlockAndTintGetter level, BlockPos pos, Direction facing) {
        int own = LevelRenderer.getLightColor(level, pos.below());
        int[] light = new int[4];
        boolean even = true;
        for (int corner = 0; corner < 4; corner++) {
            Direction side = corner % 2 == 0 ? facing.getCounterClockWise() : facing.getClockWise();
            BlockPos next = corner < 2 ? pos.relative(facing.getOpposite()).below() : pos.relative(facing).above();
            light[corner] = brightest(brightest(own, at(level, pos.relative(side), facing)), brightest(at(level, next, facing), at(level, next.relative(side), facing)));
            even &= light[corner] == own;
        }
        return even ? null : new LightBelow(facing, light);
    }

    /** The light under a block of stairs of the same flight. */
    private static int at(BlockAndTintGetter level, BlockPos pos, Direction facing) {
        BlockState state = level.getBlockState(pos);
        boolean hangs = state.getBlock() instanceof StairFrameBlock && state.getValue(StairFrameBlock.FACING) == facing && !state.getValue(StairFrameBlock.RESTING);
        return hangs ? LevelRenderer.getLightColor(level, pos.below()) : 0;
    }

    private static int brightest(int a, int b) {
        return Math.max(a >> 16, b >> 16) << 16 | Math.max(a & 0xFFFF, b & 0xFFFF);
    }

    /** The same faces with this light on them. */
    List<BakedQuad> on(List<BakedQuad> quads) {
        List<BakedQuad> lit = new ArrayList<>(quads.size());
        for (BakedQuad quad : quads) {
            int[] vertices = quad.getVertices().clone();
            for (int at = 0; at < vertices.length; at += VERTEX_SIZE) {
                double x = Float.intBitsToFloat(vertices[at]) - 0.5;
                double z = Float.intBitsToFloat(vertices[at + 2]) - 0.5;
                Direction right = facing.getClockWise();
                double across = Math.clamp(0.5 + x * right.getStepX() + z * right.getStepZ(), 0, 1);
                double along = Math.clamp(0.5 + x * facing.getStepX() + z * facing.getStepZ(), 0, 1);
                vertices[at + LIGHT] = blend(across, along, 16) << 16 | blend(across, along, 0);
            }
            lit.add(new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), quad.getSprite(), quad.isShade(), quad.hasAmbientOcclusion()));
        }
        return lit;
    }

    private int blend(double across, double along, int shift) {
        double sum = 0;
        for (int corner = 0; corner < 4; corner++) {
            double weight = (corner % 2 == 0 ? 1 - across : across) * (corner < 2 ? 1 - along : along);
            sum += weight * (light[corner] >> shift & 0xFFFF);
        }
        return (int) Math.round(sum);
    }
}
