package com.reiko.building.client;

import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Taps, spouts, drains and the water that comes out, for everything that has a basin. Along is the way the water comes. */
final class Fittings {
    private static final double[][] THICK = pipe(0.5);
    private static final double[][] THIN = pipe(0.4);

    private Fittings() {
    }

    private static double[][] pipe(double radius) {
        double[][] profile = new double[8][];
        for (int k = 0; k < 8; k++) {
            double angle = (k + 0.5) * Math.PI / 4;
            profile[k] = new double[] {radius * Math.cos(angle), radius * Math.sin(angle)};
        }
        return profile;
    }

    /** A tall kitchen faucet with a swan neck and one lever. */
    static void swanNeck(Joinery place, TextureAtlasSprite metal, double f, double base, boolean running) {
        place.rod(metal, 8, f, base, base + 0.4, 1, 0.9, false, true);
        place.rod(metal, 8, f, base + 0.4, base + 2, 0.7, 0.6, false, true);
        double[][] line = new double[10][];
        double reach = 2.4;
        double height = base + 3.7;
        line[0] = new double[] {f, base + 1.8};
        for (int k = 0; k <= 7; k++) {
            double angle = Math.PI * k / 7;
            line[k + 1] = new double[] {f + reach - reach * Math.cos(angle), height + reach * Math.sin(angle)};
        }
        line[9] = new double[] {f + 2 * reach, height - 0.9};
        place.rail(metal, 8, THIN, line, false, false);
        place.rod(metal, 8, f + 2 * reach, height - 1.6, height - 0.8, 0.5, 0.55, true, true);
        double y = base + 1.1;
        double up = running ? 1.1 : 0.3;
        place.block(place.out().flat(), metal, Grain.ACROSS, 1, 8.6, y - 0.3, f - 0.3, 9.5, y + 0.3, f + 0.3, Face.UP, Face.DOWN, Face.FRONT, Face.BACK);
        place.block(place.out().flat(), metal, Grain.UP, 1, 9.3, y + 0.1 - 0.35, f - 0.25, 9.7, y + 1 + up, f + 0.25, Face.values());
    }

    /** A low spout between two handles, for a bathroom. */
    static void spread(Joinery place, TextureAtlasSprite metal, double f, double base, double reach, boolean running) {
        place.rod(metal, 8, f, base, base + 0.35, 0.95, 0.85, false, true);
        double[][] line = {{f, base + 0.2}, {f, base + 1.4}, {f + 0.35, base + 2.1}, {f + 1, base + 2.5}, {f + reach - 0.7, base + 2.5}, {f + reach, base + 2.1}, {f + reach, base + 1.5}};
        place.rail(metal, 8, THICK, line, false, true);
        for (int side = -1; side <= 1; side += 2) {
            double a = 8 + side * 2.6;
            place.rod(metal, a, f, base, base + 0.3, 0.8, 0.7, false, true);
            place.rod(metal, a, f, base + 0.3, base + 1.3, 0.35, 0.35, false, false);
            double along = running ? 0.95 : 0.25;
            double across = running ? 0.25 : 0.95;
            place.block(place.out().flat(), metal, Grain.ACROSS, 1, a - across, base + 1.3, f - along, a + across, base + 1.75, f + along, Face.values());
        }
    }

    /** A round chrome plate over the drain. */
    static void drain(Joinery place, TextureAtlasSprite metal, double a, double f, double y) {
        new Pottery(place, metal, place.out().flat(), 2, Pottery.Half.WHOLE).cap(Pottery.Ring.of(y + 0.05, a - 0.7, f - 0.7, a + 0.7, f + 0.7, 0.7, 0.7).lit(0.8), true);
    }

    static void stream(Joinery place, TextureAtlasSprite water, double f, double low, double high) {
        place.block(place.out().glass(), water, Grain.ACROSS, 1, 7.7, low, f - 0.3, 8.3, high, f + 0.3, Face.LEFT, Face.RIGHT, Face.FRONT, Face.BACK);
    }
}
