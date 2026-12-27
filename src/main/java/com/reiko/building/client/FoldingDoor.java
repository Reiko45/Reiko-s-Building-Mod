package com.reiko.building.client;

import com.reiko.building.client.Joinery.Face;
import com.reiko.building.client.Joinery.Grain;
import com.reiko.building.client.Joinery.Quads;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/**
 * A door that folds down into the room, like that of an oven. Places in it are given as across, up from its hinge, and
 * out from its inner side, whether it is open or not.
 *
 * @param low   the height of its hinge
 * @param back  how far its inner side is from the wall while it is shut
 * @param front the same for its outer side
 */
record FoldingDoor(Joinery place, Quads out, double low, double back, double front, boolean open) {
    /** How far in front of its place an open door begins. */
    static final double HINGE = 0.1;

    /** Some sides of a box in the door. Without a list to go to they get smooth lighting, if the door is shut. */
    void part(@Nullable List<BakedQuad> quads, TextureAtlasSprite sprite, double light, double a0, double u0, double w0, double a1, double u1, double w1, Face... faces) {
        for (Face face : faces) {
            if (open) {
                // Its inner side is up now, and its hinge just in front of what is below it.
                Face turned = switch (face) {
                    case UP -> ApplianceMesher.ROOM;
                    case DOWN -> ApplianceMesher.WALL;
                    case BACK -> Face.DOWN;
                    case FRONT -> Face.UP;
                    default -> face;
                };
                double hinge = front + HINGE;
                place.block(quads == null ? out.flat() : quads, sprite, Grain.ACROSS, light, a0, low - w1, hinge + u0, a1, low - w0, hinge + u1, turned);
            } else if (quads == null && face == ApplianceMesher.ROOM) {
                place.board(sprite, Grain.ACROSS, a0, low + u0, back + w0, a1, low + u1, back + w1, face);
            } else {
                place.block(quads == null ? out.flat() : quads, sprite, Grain.ACROSS, light, a0, low + u0, back + w0, a1, low + u1, back + w1, face);
            }
        }
    }
}
