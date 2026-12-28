package com.reiko.building.client;

import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.RoofLook.Beam;
import com.reiko.building.porch.Beams;
import com.reiko.building.porch.Posts;
import java.util.List;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/** What the beams of decks and porches have in common, whichever block draws them. */
final class Timber {
    private Timber() {
    }

    /** The picture of what a post and its beams are made of. */
    static String picture(Posts.Wood wood) {
        return switch (wood) {
            case TREATED -> "treated_lumber";
            case CEDAR -> "cedar_lumber";
            case WHITE -> "vinyl";
        };
    }

    static Direction along(Direction.Axis axis) {
        return axis == Direction.Axis.X ? Direction.EAST : Direction.SOUTH;
    }

    /** Places across a beam grow with x or z, so that they are the same numbers as in the block. */
    static Direction across(Direction.Axis axis) {
        return axis == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
    }

    static void beam(Joinery wood, List<BakedQuad> quads, TextureAtlasSprite sprite, double across, double from, double to, double bottom, double top, boolean lowEnd, boolean highEnd) {
        double a0 = across - Beams.HALF;
        double a1 = across + Beams.HALF;
        wood.block(quads, sprite, Grain.ALONG, 1, a0, bottom, from, a1, top, to, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN);
        if (lowEnd) {
            wood.block(quads, sprite, Grain.UP, 1, a0, bottom, from, a1, top, to, Face.FRONT);
        }
        if (highEnd) {
            wood.block(quads, sprite, Grain.UP, 1, a0, bottom, from, a1, top, to, Face.BACK);
        }
    }

    /** Adds a beam to those of a block. Where it meets one that runs the other way it ends at the side of that. */
    static void cross(List<Beam> beams, Beam beam) {
        for (Beam other : beams) {
            if (other.axis() != beam.axis() && other.from() <= beam.across() && other.to() >= beam.across()) {
                double low = other.across() - Beams.HALF;
                double high = other.across() + Beams.HALF;
                if (low - beam.from() > 0.5) {
                    beams.add(new Beam(beam.wood(), beam.axis(), beam.across(), beam.from(), low, beam.bottom(), beam.top(), beam.lowEnd(), false));
                }
                if (beam.to() - high > 0.5) {
                    beams.add(new Beam(beam.wood(), beam.axis(), beam.across(), high, beam.to(), beam.bottom(), beam.top(), false, beam.highEnd()));
                }
                return;
            }
        }
        beams.add(beam);
    }
}
