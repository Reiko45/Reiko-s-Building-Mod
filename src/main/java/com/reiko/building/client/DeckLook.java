package com.reiko.building.client;

import com.reiko.building.block.DeckFrameBlock;
import com.reiko.building.client.RoofLook.Beam;
import com.reiko.building.layer.FloorLayer;
import com.reiko.building.layer.SkirtLayer;
import com.reiko.building.porch.Posts;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Everything that decides how a block of a deck is drawn.
 *
 * @param along    the way the joists run
 * @param sides    what is on each side, by its number
 * @param corners  where two sides go on but the block between them is missing, so that the boards around the outside turn inwards.
 *                 One bit for the corner clockwise of each side
 * @param grounded it lies right over the ground
 * @param piers    which piers it has: one bit for the corner clockwise of each side, then one for the middle of each side
 * @param beams    the beams over the posts below
 */
record DeckLook(Direction.Axis along, FloorLayer decking, SkirtLayer skirt, List<Side> sides, int corners, boolean grounded, int piers, List<Beam> beams) {
    enum Side {
        /** Nothing there: a board closes the framing, and the decking sticks out over it. */
        OPEN,
        /** A wall, with a ledger board on it. */
        WALL,
        /** The same framing goes on. */
        DECK,
        /** Another deck, whose joists run the other way. */
        TURNED
    }

    static final DeckLook ITEM = new DeckLook(Direction.Axis.Z, FloorLayer.NONE, SkirtLayer.NONE, List.of(Side.OPEN, Side.OPEN, Side.OPEN, Side.OPEN), 0, true, 0, List.of());

    Side side(Direction direction) {
        return sides.get(direction.get2DDataValue());
    }

    boolean isOpen(Direction direction) {
        return side(direction) == Side.OPEN;
    }

    static DeckLook of(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        Direction.Axis along = state.getValue(DeckFrameBlock.AXIS);
        List<Side> sides = new ArrayList<>(4);
        for (int i = 0; i < 4; i++) {
            sides.add(side(level, pos, along, Direction.from2DDataValue(i)));
        }
        boolean grounded = DeckFrameBlock.isOverGround(level, pos);
        int corners = 0;
        int piers = 0;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Direction next = side.getClockWise();
            Side here = sides.get(side.get2DDataValue());
            Side there = sides.get(next.get2DDataValue());
            int bit = 1 << side.get2DDataValue();
            boolean goesOn = here.ordinal() >= Side.DECK.ordinal() && there.ordinal() >= Side.DECK.ordinal();
            if (goesOn && side(level, pos.relative(side), along, next) == Side.OPEN && side(level, pos.relative(next), along, side) == Side.OPEN) {
                corners |= bit;
            }
            boolean ends = here == Side.OPEN && there == Side.OPEN;
            piers |= ends ? bit : 0;
            boolean alone = here == Side.OPEN && there != Side.OPEN && sides.get(side.getCounterClockWise().get2DDataValue()) != Side.OPEN;
            piers |= alone && Math.floorMod(pos.get(next.getAxis()), 2) == 0 ? bit << 4 : 0;
        }
        Direction.Axis across = along == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
        Posts.Beam beam = Posts.beam(level, pos, across, (next, other) -> other.getBlock() instanceof DeckFrameBlock && other.getValue(DeckFrameBlock.AXIS) == along);
        List<Beam> beams = beam == null ? List.of()
                : List.of(new Beam(beam.wood(), across, beam.across().at(), beam.from(), beam.to(), 0, DeckFrameBlock.CLEAR, beam.from() > 0, beam.to() < 16));
        return new DeckLook(along, state.getValue(DeckFrameBlock.DECKING), state.getValue(DeckFrameBlock.SKIRT), sides, corners, grounded, grounded ? piers : 0, beams);
    }

    private static Side side(BlockAndTintGetter level, BlockPos pos, Direction.Axis along, Direction side) {
        BlockPos beside = pos.relative(side);
        BlockState state = level.getBlockState(beside);
        if (state.getBlock() instanceof DeckFrameBlock) {
            return state.getValue(DeckFrameBlock.AXIS) == along ? Side.DECK : Side.TURNED;
        }
        return state.isFaceSturdy(level, beside, side.getOpposite()) ? Side.WALL : Side.OPEN;
    }
}
