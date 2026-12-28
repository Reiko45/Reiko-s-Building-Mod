package com.reiko.building.client;

import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockAndTintGetter;

/**
 * Light for a block that is darker inside than around it, as a deck is under its boards. What lies at one of its sides is as
 * bright as the space beyond that side.
 *
 * @param own   the light in the middle
 * @param sides the light beyond each side, by its number
 */
record LightAround(int own, int[] sides) implements PlacedLight {
    /** From here on, measured from the side of the block, only the block's own light counts. */
    private static final double DEEP = 0.4;

    static LightAround of(BlockAndTintGetter level, BlockPos pos) {
        int own = LevelRenderer.getLightColor(level, pos);
        int[] sides = new int[4];
        for (Direction side : Direction.Plane.HORIZONTAL) {
            sides[side.get2DDataValue()] = PlacedLight.brightest(own, LevelRenderer.getLightColor(level, pos.relative(side)));
        }
        return new LightAround(own, sides);
    }

    @Override
    public int at(double x, double z) {
        int light = own;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            double out = 0.5 + (x - 0.5) * side.getStepX() + (z - 0.5) * side.getStepZ();
            double share = Math.clamp((out - (1 - DEEP)) / (DEEP - 0.15), 0, 1);
            int there = sides[side.get2DDataValue()];
            light = PlacedLight.brightest(light, mix(share, there, 16) << 16 | mix(share, there, 0));
        }
        return light;
    }

    private int mix(double share, int there, int shift) {
        return (int) Math.round(Mth.lerp(share, own >> shift & 0xFFFF, there >> shift & 0xFFFF));
    }
}
