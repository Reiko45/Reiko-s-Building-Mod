package com.reiko.building.climate;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/** How warm it is outdoors, in degrees Fahrenheit. The game only knows how warm a biome is, on a scale of its own. */
final class Weather {
    /** The game's own temperatures, and what they feel like: frozen peaks, snowy plains, windswept hills, forest, plains, savanna, desert. */
    private static final double[] SCALE = {-0.7, 0, 0.2, 0.5, 0.8, 1.2, 2};
    private static final double[] DEGREES = {-10, 18, 34, 56, 70, 86, 104};
    /** How much warmer it is at noon and colder at midnight. */
    private static final double DAY = 8;
    private static final double RAIN = 6;
    private static final double NETHER = 140;
    /** From this height on it gets colder the higher one goes, as fast as in the game. */
    private static final int HILLS = 80;
    private static final double PER_BLOCK = 0.00125;

    private Weather() {
    }

    static double at(Level level, BlockPos pos) {
        if (level.dimensionType().ultraWarm()) {
            return NETHER;
        }
        Biome biome = level.getBiome(pos).value();
        double temperature = degrees(biome.getBaseTemperature() - Math.max(0, pos.getY() - HILLS) * PER_BLOCK);
        if (level.dimensionType().hasFixedTime()) {
            return temperature;
        }
        temperature += DAY * Math.cos(level.getTimeOfDay(1) * 2 * Math.PI);
        return level.isRaining() && biome.hasPrecipitation() ? temperature - RAIN : temperature;
    }

    static double degrees(double biome) {
        for (int i = 1; i < SCALE.length; i++) {
            if (biome <= SCALE[i]) {
                return Mth.map(Math.max(biome, SCALE[0]), SCALE[i - 1], SCALE[i], DEGREES[i - 1], DEGREES[i]);
            }
        }
        return DEGREES[DEGREES.length - 1];
    }
}
