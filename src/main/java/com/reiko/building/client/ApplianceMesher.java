package com.reiko.building.client;

import com.reiko.building.block.FloorFixtureBlock;
import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import com.reiko.building.client.Pottery.Half;
import com.reiko.building.client.Pottery.Ring;
import com.reiko.building.layer.ApplianceFinish;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

/** Draws a part of a kitchen. Everything is measured across from the left, up, and from the wall into the room. */
class ApplianceMesher {
    /** The side of a piece that is turned to the room, and the one turned to the wall. */
    static final Face ROOM = Face.BACK;
    static final Face WALL = Face.FRONT;
    /** The sides stay a hair inside, or they would flicker against what stands beside them. */
    static final double LEFT_END = 0.03;
    static final double RIGHT_END = 16 - LEFT_END;

    final ApplianceLook look;
    final Function<String, TextureAtlasSprite> sprites;
    final Quads out;
    final Joinery place;
    /** What it is covered with, the metal of its handles, and the black of its gaps and feet. */
    final TextureAtlasSprite clad;
    final TextureAtlasSprite metal;
    final TextureAtlasSprite dark;

    ApplianceMesher(ApplianceLook look, Function<String, TextureAtlasSprite> sprites, Quads out) {
        this.look = look;
        this.sprites = sprites;
        this.out = out;
        place = facing(look.facing());
        clad = sprites.apply(ApplianceModel.clad(look.finish()));
        metal = sprites.apply(metal(look.finish()));
        dark = sprites.apply("black_metal");
    }

    static String metal(ApplianceFinish finish) {
        return switch (finish) {
            case STAINLESS, WHITE_PAINT, GRAY_PAINT, CHARCOAL_PAINT -> "chrome";
            case TERRACOTTA_PAINT -> "black_metal";
            case CREAM_PAINT, SAGE_PAINT, NAVY_PAINT, BLUSH_PAINT -> "brass";
        };
    }

    Joinery facing(Direction direction) {
        return new Joinery(FloorFixtureBlock.across(direction), direction, out);
    }

    /** Where faces go that shine by themselves, if they do. */
    void glow(boolean glows, Consumer<List<BakedQuad>> work) {
        if (!glows) {
            work.accept(out.flat());
            return;
        }
        List<BakedQuad> quads = new ArrayList<>();
        work.accept(quads);
        out.flat().addAll(PlacedLight.glowing(quads));
    }

    void fryingPan() {
        Pottery iron = new Pottery(place, dark, out.flat(), 3, Half.WHOLE);
        Ring bottom = Ring.of(0, 5.8, 5.8, 10.2, 10.2, 2.2, 2.2);
        Ring rim = bottom.at(1.2, 0.55);
        Ring floor = bottom.at(0.3, -0.05).lit(0.75);
        iron.skin(bottom, rim, rim.at(1.2, -0.3), floor);
        iron.cap(floor, true);
        place.block(out.flat(), dark, Grain.ALONG, 1, 7.6, 0.8, 10.6, 8.4, 1.15, 14, Face.LEFT, Face.RIGHT, Face.UP, Face.DOWN, ROOM);
    }
}
