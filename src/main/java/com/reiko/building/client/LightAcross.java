package com.reiko.building.client;

import javax.annotation.Nullable;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.BlockAndTintGetter;

/**
 * The light on a thing that is two blocks long. Each block has light of its own, so the two halves would not match where
 * they meet. There both get that of the brighter one.
 *
 * @param toward the way to the other half
 * @param own    the light at the end
 * @param middle the light where the halves meet
 */
record LightAcross(Direction toward, int own, int middle) implements PlacedLight {
    /** Null if this half is the brighter one, as both are by day. */
    @Nullable
    static LightAcross of(BlockAndTintGetter level, BlockPos pos, Direction toward) {
        int own = LevelRenderer.getLightColor(level, pos);
        int middle = PlacedLight.brightest(own, LevelRenderer.getLightColor(level, pos.relative(toward)));
        return middle == own ? null : new LightAcross(toward, own, middle);
    }

    @Override
    public int at(double x, double z) {
        double share = Math.clamp(0.5 + (x - 0.5) * toward.getStepX() + (z - 0.5) * toward.getStepZ(), 0, 1);
        return mix(share, 16) << 16 | mix(share, 0);
    }

    private int mix(double share, int shift) {
        return (int) Math.round(Mth.lerp(share, own >> shift & 0xFFFF, middle >> shift & 0xFFFF));
    }
}
