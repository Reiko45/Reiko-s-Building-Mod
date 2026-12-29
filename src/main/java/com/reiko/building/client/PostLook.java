package com.reiko.building.client;

import com.reiko.building.block.DeckFrameBlock;
import com.reiko.building.block.PorchBeamBlock;
import com.reiko.building.block.PorchRoofBlock;
import com.reiko.building.block.PostBlock;
import com.reiko.building.porch.Beams;
import com.reiko.building.porch.PorchRoofs;
import com.reiko.building.porch.Posts;
import com.reiko.building.porch.Row;
import com.reiko.building.porch.Posts.Place;
import com.reiko.building.roof.RoofShape;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Everything that decides how a post is drawn.
 *
 * @param foot   whether it starts here
 * @param ground whether that is on something solid that is not a deck
 * @param head   whether it ends here
 * @param free   whether it carries nothing there
 * @param top    how high it goes. Beams and rafters take it in, and may lie a little higher or lower than the block above
 * @param braces the ways a beam goes from it, one bit each
 */
record PostLook(Place x, Place z, boolean foot, boolean ground, boolean head, boolean free, double top, int braces) {
    static final PostLook ITEM = new PostLook(Place.MIDDLE, Place.MIDDLE, true, true, true, true, 16, 0);

    static PostLook of(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        Place x = state.getValue(PostBlock.X);
        Place z = state.getValue(PostBlock.Z);
        BlockPos under = pos.below();
        BlockPos over = pos.above();
        BlockState below = level.getBlockState(under);
        BlockState above = level.getBlockState(over);
        boolean foot = !goesOn(state, below);
        boolean ground = foot && !(below.getBlock() instanceof DeckFrameBlock) && below.isFaceSturdy(level, under, Direction.UP);
        if (goesOn(state, above)) {
            return new PostLook(x, z, foot, ground, false, false, 16, 0);
        }
        double top = 16;
        int braces = 0;
        boolean free = false;
        if (above.getBlock() instanceof PorchRoofBlock) {
            int slopes = PorchRoofs.slopes(level, over, above);
            // Without a beam it goes on up between the rafters.
            top = 16 + Row.foot(above) + RoofShape.height(slopes, x.at(), z.at()) * above.getValue(PorchRoofBlock.PITCH).slope() - 3;
            for (Posts.Beam beam : PorchRoofs.beams(level, over, above)) {
                Direction.Axis across = beam.axis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
                top = 16 + PorchRoofs.beamBottom(above, PorchRoofs.alongSlope(slopes, across, beam.across()));
                braces |= ways(beam.axis(), beam.from(), beam.to());
            }
        } else if (above.getBlock() instanceof PorchBeamBlock) {
            top = 16 + Beams.BOTTOM;
            List<Beams.Piece> pieces = Beams.of(level, over, above);
            for (Beams.Piece piece : pieces) {
                braces |= ways(piece.axis(), piece.from(), piece.to());
            }
        } else if (above.getBlock() instanceof DeckFrameBlock) {
            Direction.Axis along = above.getValue(DeckFrameBlock.AXIS);
            Direction.Axis across = along == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
            Posts.Beam beam = Posts.beam(level, over, across, (next, other) -> other.getBlock() instanceof DeckFrameBlock && other.getValue(DeckFrameBlock.AXIS) == along);
            top = beam == null ? 16 + DeckFrameBlock.CLEAR : 16;
        } else if (RoofShape.isRoof(above)) {
            RoofShape shape = RoofShape.of(level, over, above);
            top = shape.base() == RoofShape.Base.OPEN ? Math.max(8, 16 + RoofShape.height(shape.slopes(), x.at(), z.at()) - 3) : 16;
        } else {
            free = true;
        }
        return new PostLook(x, z, foot, ground, true, free, top, braces);
    }

    private static boolean goesOn(BlockState state, BlockState other) {
        return other.is(state.getBlock()) && other.getValue(PostBlock.X) == state.getValue(PostBlock.X) && other.getValue(PostBlock.Z) == state.getValue(PostBlock.Z);
    }

    private static int ways(Direction.Axis axis, double from, double to) {
        int low = 1 << Direction.fromAxisAndDirection(axis, Direction.AxisDirection.NEGATIVE).get2DDataValue();
        int high = 1 << Direction.fromAxisAndDirection(axis, Direction.AxisDirection.POSITIVE).get2DDataValue();
        return (from == 0 ? low : 0) | (to == 16 ? high : 0);
    }
}
